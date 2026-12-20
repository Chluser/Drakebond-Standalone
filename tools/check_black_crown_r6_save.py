#!/usr/bin/env python3
"""Read-only QA of a flushed R6 world directory or clean demo ZIP."""
import argparse, functools, gzip, hashlib, io, pathlib, struct, uuid, zipfile, zlib
p=argparse.ArgumentParser()
p.add_argument('world',type=pathlib.Path)
p.add_argument('--expect',choices=['fresh','active','victory','claimed'],default='fresh')
args=p.parse_args()
archive=None
if args.world.is_file():
 archive=zipfile.ZipFile(args.world)
 level,= [name for name in archive.namelist() if name.endswith('/level.dat')]
 root=level.rsplit('/',1)[0]+'/'
def read(name,optional=False):
 try:
  return archive.read(root+name) if archive else (args.world/name).read_bytes()
 except (KeyError,FileNotFoundError):
  if optional:return None
  raise
def pop(f,fmt):
 pack=struct.Struct('>'+fmt)
 return pack.unpack(f.read(pack.size))[0]
def string(f):return f.read(pop(f,'H')).decode(errors='replace')
def nbtd(f,t):
 if t in range(1,7): return pop(f,' bhiqfd'[t])
 if t==8:return string(f)
 if t in (7,11,12):return f.read(pop(f,'i')*{7:1,11:4,12:8}[t])
 if t==9:
  u=pop(f,'B'); return [nbtd(f,u) for _ in range(pop(f,'i'))]
 if t==10:
  d={}
  while (u:=pop(f,'B')):
   n=string(f);d[n]=nbtd(f,u)
  return d
 raise ValueError(t)
def nbt(raw):
 f=io.BytesIO(raw)
 t=pop(f,'B');string(f)
 return nbtd(f,t)
@functools.cache
def chunk(folder,x,z,optional=False):
 filename=f'{folder}/r.{x>>5}.{z>>5}.mca'
 b=read(filename,optional)
 if not b:return None
 i=4*((x&31)+32*(z&31))
 at=(int.from_bytes(b[i:i+4],'big')>>8)*4096
 if not at:
  if optional:return None
  raise RuntimeError(f'Missing {folder} chunk {x},{z}')
 size=int.from_bytes(b[at:at+4],'big')
 codec=b[at+4]
 blob=b[at+5:at+4+size]
 return nbt({1:gzip.decompress,2:zlib.decompress,3:lambda a:a}[codec](blob))
def pack(x,y,z):
 raw=((x & 0x3ffffff)<<38)|((z & 0x3ffffff)<<12)|(y & 0xfff)
 return raw-(1<<64) if raw>>63 else raw
def entity_uuid(e):
 return uuid.UUID(bytes=e['UUID'])
def be(x,y,z):
 c=chunk('region',x>>4,z>>4)
 return next((a for a in c['block_entities'] if [a['x'],a['y'],a['z']]==[x,y,z]),None)

level=nbt(gzip.decompress(read('level.dat')))['Data']
seed=level['WorldGenSettings']['seed']
assert seed==2193118321,seed
anchor=(-760,72,488); egg=(-760,72,611)
saved=read('data/drakebond_black_crown_encounters.dat',True)
states=nbt(gzip.decompress(saved))['data']['Arenas'] if saved else []
stage=next((x['state'] for x in states if x['egg']==pack(*egg)),0)
b=be(*egg)
if args.expect=='claimed':
 assert stage==3 and b is None,(stage,b)
else:
 assert b and b['id']=='drakebond:black_crown_egg' and b['NaturalCrown']==1,b
 if args.expect=='fresh': assert stage in (0,1),stage
 elif args.expect=='active': assert stage==1,stage
 else: assert stage==2,stage
q=-(1<<999)
mothers=[]
for x in range((-760-49)>>4,((-760+49)>>4)+1):
 for zc in range((593-39)>>4,((593+39)>>4)+1):
  c=chunk('entities',x,zc,True)
  if c:
   mothers.extend(e for e in c['Entities'] if e['id']=='drakebond:crown_mother' and e.get('CrownAnchor',q)==pack(*anchor))
if args.expect in ('claimed','victory'):
 # A death animation can be saved just before removal. No live duplicate is allowed.
 assert not any(e.get('Health',0)>0 for e in mothers),mothers
else:
 assert len(mothers)==(1 if stage==1 else 0),mothers
 for e in mothers:
  expected=uuid.UUID(bytes=hashlib.md5(f'drakebond:black_crown:minecraft:overworld:{seed}:{pack(*anchor)}'.encode()).digest(),version=3)
  assert entity_uuid(e)==expected
  assert e['Health']>0
  print('Persistent mother',expected,e['Pos'],e.get('MotherMode'),e['Health'])
legacy_chests=([(x,75,509,'hall') for x in (-781,-739)]
        +[(x,66,z,'crypt') for x in (-787,-733) for z in (538,548)]
        +[(x,68,597,'arena') for x in (-794,-726)])
# A generated world may still have the original R6 layout. Identify it by
# its cage location rather than the mod version that last saved the world.
legacy_cages=[(-779,73,503,'zombie'),(-741,73,516,'skeleton'),(-787,65,536,'skeleton'),(-733,65,553,'zombie')]
if (be(-779,73,503) or {}).get('id')=='minecraft:mob_spawner':
 chests,cages=legacy_chests,legacy_cages
else:
 from build_black_crown import VAULTS, SPAWNERS
 ax,ay,az=anchor
 chests=[(ax+k*x,ay+y,az+z,'hall') for k in (-1,1) for x,y,z in [(21,2,19),(27,-6,43),(27,-6,62)]]
 chests.extend((ax+x,ay-3,az+z,'arena') for x,z in VAULTS)
 cages=[(ax+x,ay+y,az+z,mob) for (x,y,z),mob in SPAWNERS.items()]
if args.expect=='fresh':
 seeds=[]
 for x,y,z,tier in chests:
  data=be(x,y,z)
  assert data and data['LootTable']=='drakebond:chests/black_crown/'+tier,(x,y,z,data)
  seeds.append(data['LootTableSeed'])
 assert len(set(seeds))==len(chests)
for x,y,z,species in cages:
 data=be(x,y,z)
 assert data and data['SpawnData']['entity']['id']=='minecraft:'+species,(x,y,z,data)
print(f'Checks passed: {args.expect}, egg state={stage}, {len(mothers)} saved mother entities, {len(cages)} cages, {len(chests) if args.expect=="fresh" else 0} loot seeds checked.')

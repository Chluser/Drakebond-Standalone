import json, re, struct, sys, zipfile
from pathlib import Path
from hashlib import sha256
p=Path(sys.argv[1])
properties=(Path(__file__).resolve().parents[2]/'gradle.properties').read_text(encoding='utf-8')
version=re.search(r'^mod_version=(\d+\.\d+\.\d+)$',properties,re.M).group(1)
assert p.name==f'drakebond-{version}.jar', p.name
with zipfile.ZipFile(p) as z:
 files=set(z.namelist()); assert z.testzip() is None
 def read(k): return z.read(k).decode('utf-8')
 def obj(k): return json.loads(read(k))
 assert 'ru/drakebond/EndDrake.class' in files
 for k in ['client/DragonModel','client/DragonAnimator','client/DragonRenderer','dragon/TameableDragon','dragon/ai/DragonMoveController','dragon/egg/HatchableEggBlock','client/KeyMappings']:
  assert 'ru/drakebond/legacy/'+k+'.class' in files, k
 for k in ['Drakebond','Rider','Gates','GateStaff','CargoMenu','Net','BondScreen','Sigils']:
  assert 'ru/drakebond/'+k+'.class' in files, k
 meta=read('META-INF/mods.toml')
 assert f'version="{version}"' in meta.splitlines() and 'modId="dragonmounts"' not in meta
 assert 'drakebond.legacy.mixins.json' in read('META-INF/MANIFEST.MF')
 assert len(obj('drakebond.legacy.refmap.json')['mappings'])>0
 assert not any(n.endswith(('.ogg','.jar')) or n.startswith(('assets/dragonmounts/','example_addon/')) for n in files)
 assert all(p in files for p in ['LICENSE-Dragon-Mounts-Legacy.txt','THIRD-PARTY-NOTICES.txt'])
 breeds=('aether','end','fire','forest','ghost','ice','nether','water')
 root='assets/drakebond/textures/entity/dragon/'
 expected={name+'/'+layer+'.png' for name in breeds for layer in ('body','glow','saddle')}|{'dissolve.png'}
 assets=obj('assets/drakebond/dragon-art-origins.json')['textures']
 assert set(assets)==expected and len(set(assets.values()))==25
 boss={'crown_mother/body.png','crown_mother/glow.png'}
 hooks=obj('assets/drakebond/worldgen/crown_claws.json')
 assert len(hooks)==len({tuple(h[0]) for h in hooks})==10
 assert all(len(h)==5 and all(len(point)==3 for point in h) for h in hooks)
 assert 'assets/drakebond/worldgen/black_crown.bin' in files
 assert 'ru/drakebond/worldgen/boss/client/CrownRadiance.class' in files
 assert 'ru/drakebond/worldgen/boss/CrownClaws.class' in files
 assert {n.removeprefix(root) for n in files if n.startswith(root) and n.endswith('.png')}==expected|boss
 for k in expected|boss:
  b=z.read(root+k)
  if k in assets: assert sha256(b).hexdigest()==assets[k],k
  assert b[:16].hex()=='89504e470d0a1a0a0000000d49484452',k
  assert struct.unpack('>IIBB',b[16:26])==(256,256,8,6),k
 for name in breeds:
  assert obj('data/drakebond/drakebond/dragon_breeds/'+name+'.json')
  for lang in ['ru_ru','en_us']:
   assert 'dragon_breed.drakebond.'+name in obj('assets/drakebond/lang/'+lang+'.json')
 for n in files:
  if n.endswith('.json'): obj(n)
 print(f'OK: Drakebond {version}, 8 breeds, 25 atlas maps, 2 boss textures, dragon classes, JSON and mixin refmap.')

import json, re, struct, sys, zipfile
from pathlib import Path
from hashlib import sha256
p=Path(sys.argv[1])
project=Path(__file__).resolve().parents[2]
properties=(project/'gradle.properties').read_text(encoding='utf-8')
version=re.search(r'^mod_version=(\d+\.\d+\.\d+)$',properties,re.M).group(1)
if sys.argv[2:] == ['--dev']:
 assert re.fullmatch(r'drakebond-'+re.escape(version)+r'-[a-z][a-z0-9-]*-dev\.jar',p.name),p.name
 version=p.stem.removeprefix('drakebond-')
assert p.name==f'drakebond-{version}.jar', p.name
with zipfile.ZipFile(p) as z:
 files=set(z.namelist()); assert z.testzip() is None
 def read(k): return z.read(k).decode('utf-8')
 def obj(k):
  def unique(pairs):
   value=dict(pairs)
   assert len(value)==len(pairs),f'Duplicate JSON key in {k}'
   return value
  return json.loads(read(k),object_pairs_hook=unique)
 assert 'ru/drakebond/EndDrake.class' in files
 for name in ('WildPopulation','WildDragon','SkyRoute'):
  assert 'ru/drakebond/'+name+'.class' in files
 assert 'ru/drakebond/EndCombat.class' in files
 damage='data/minecraft/tags/damage_type/'
 dragon_tag=obj(damage+'always_hurts_ender_dragons.json')
 assert dragon_tag['replace'] is False
 assert set(dragon_tag['values'])=={'drakebond:companion_melee','drakebond:companion_arcane','drakebond:breath','drakebond:elemental'}
 for source in dragon_tag['values']:
  assert obj('data/drakebond/damage_type/'+source.split(':')[1]+'.json')['message_id']
 assert {'drakebond:crown_magic','drakebond:breath','drakebond:companion_arcane'} <= set(obj(damage+'bypasses_cooldown.json')['values'])
 assert 'drakebond:companion_melee' not in obj(damage+'bypasses_cooldown.json')['values']
 for k in ['client/DragonModel','client/DragonAnimator','client/DragonRenderer','dragon/TameableDragon','dragon/ai/DragonMoveController','dragon/egg/HatchableEggBlock','client/KeyMappings']:
  assert 'ru/drakebond/legacy/'+k+'.class' in files, k
 for k in ['Drakebond','Rider','Gates','GateStaff','CargoMenu','Net','BondScreen','Sigils']:
  assert 'ru/drakebond/'+k+'.class' in files, k
 meta=read('META-INF/mods.toml')
 assert f'version="{version}"' in meta.splitlines() and 'modId="dragonmounts"' not in meta
 assert 'drakebond.legacy.mixins.json' in read('META-INF/MANIFEST.MF')
 assert len(obj('drakebond.legacy.refmap.json')['mappings'])>0
 assert not any(n.endswith('.jar') or n.startswith(('assets/dragonmounts/','example_addon/')) for n in files)
 assert 'ru/drakebond/worldgen/boss/client/CrownBattleMusic.class' in files
 sounds=obj('assets/drakebond/sounds.json')
 original={
  'entity.crown_mother.awakening':('entity/crown_mother/awakening',1,202860),
  'music.crown_of_ash':('music/crown_of_ash',2,5292000),
 }
 prefix='assets/drakebond/sounds/'
 school_keys = ('flame fang trail mantle meteor phoenix frost lance prison shell blizzard zero '
                'jet vortex wave cleanse dome depths roots spores grace guards thorns tree').split()
 skills=obj('breed_abilities.json')['skills']
 assert set(skills)==set(school_keys) and len(skills)==24
 more=('leech veil dread double echo army blast erupt chains wither bastion rift '
       'bolt blade roar dash dive tempest arcane blink miasma gravity seal collapse').split()
 others=obj('otherworld_abilities.json')['skills']
 assert not (set(skills) & set(others)) and set(others)==set(more) and len(others)==24
 school_keys.extend(more)
 skills.update(others)
 assert len(skills)==48
 realm_icons=z.read('assets/drakebond/textures/gui/realms.png')
 assert struct.unpack_from('>II',realm_icons,16)==(168,72)
 for name in ('BreedBanner','DragonTheme','AbilityKeys','Sigils$Quick','SaddleLayout'):
  assert 'ru/drakebond/'+name+'.class' in files
 headers=z.read('assets/drakebond/textures/gui/breeds.png')
 w,h=struct.unpack_from('>II',headers,16)
 assert headers.startswith(b'\x89PNG') and w>=252 and h>=8*62 and h==w*2
 assert 'assets/drakebond/textures/gui/sky.png' in files
 assert 'assets/drakebond/textures/gui/crest.png' in files
 for name in ('Otherworld','Revenant','SpectralRenderer','RealmVisuals','RealmCast','RealmSpace','RealmRules'):
  assert 'ru/drakebond/'+name+'.class' in files
 icons=z.read('assets/drakebond/textures/gui/elements.png')
 assert struct.unpack_from('>II',icons,16)==(168,72)
 assert 'assets/drakebond/textures/item/sunfruit.png' in files
 assert 'assets/drakebond/models/item/sunfruit.json' in files
 extra_cues=('ice_hit ice_tap shatter fire_hit bite water_hit decay wood_hit ritual arcane_hit '
             'ghost_hit soul_break magma_hit chain_snap thunder_hit gale_hit warp_hit void_break').split()
 clips={prefix+'skills/'+key+'.ogg' for key in school_keys+extra_cues}
 assert {n for n in files if n.endswith('.ogg')}=={prefix+name+'.ogg' for name,_,_ in original.values()}|clips
 assert len(clips)==len({sha256(z.read(path)).digest() for path in clips})==66
 for key in extra_cues:
  name='skills/'+key
  assert sounds['skill.'+key]['sounds'][0]['name']=='drakebond:'+name
  data=z.read(prefix+name+'.ogg')
  assert data[:4]==b'OggS' and struct.unpack_from('<BI',data,39)==(1,44100)
  assert data[data.rfind(b'OggS')+5]&4
  for locale in ('ru_ru','en_us'):
   assert obj('assets/drakebond/lang/'+locale+'.json')[sounds['skill.'+key]['subtitle']]
 canopy=['life_leaves','sunfruit_leaves','fading_leaves','rotten_leaves']
 assert {f'drakebond:{n}' for n in canopy}<=set(obj('data/minecraft/tags/blocks/leaves.json')['values'])
 root='assets/drakebond/'
 artwork=set()
 for block in canopy+['tree_heart']:
  assert obj(root+'blockstates/'+block+'.json')['variants']['']['model']=='drakebond:block/'+block
  model=obj(root+'models/block/'+block+'.json')
  assert 'drakebond:block/'+block in model['textures'].values()
  raw=z.read(root+'textures/block/'+block+'.png')
  assert struct.unpack_from('>II',raw,16)==(16,16)
  artwork.add(sha256(raw).digest())
 assert len(artwork)==5
 for name in ('CrownLocator','CrownSignal','LocatorPath','worldgen/CrownSearch'):
  assert 'ru/drakebond/'+name+'.class' in files
 for name in ('gate_staff','crown_locator'):
  raw=z.read(root+'textures/item/'+name+'.png')
  assert struct.unpack_from('>II',raw,16)==(16,16)
  assert obj(root+'models/item/'+name+'.json')['textures']['layer0']=='drakebond:item/'+name
 locator=obj('data/drakebond/recipes/crown_locator.json')
 assert locator['type']=='minecraft:crafting_shaped' and locator['pattern']==[' A ','CEC',' O ']
 assert {k:v['item'] for k,v in locator['key'].items()}==dict(A='minecraft:amethyst_shard',C='minecraft:copper_ingot',E='minecraft:ender_eye',O='minecraft:obsidian')
 assert locator['result']==dict(item='drakebond:crown_locator',count=4)
 assert obj('data/drakebond/advancements/recipes/tools/crown_locator.json')['rewards']['recipes']==['drakebond:crown_locator']
 for locale in ('ru_ru','en_us'):
  labels=obj(root+'lang/'+locale+'.json')
  assert labels['item.drakebond.crown_locator'] and labels['entity.drakebond.crown_locator']
  assert all(labels['drakebond.locator.'+k] for k in ('usage','chance','missing','overworld','search'))
  assert all(labels['block.drakebond.'+k] for k in canopy+['tree_heart'])
  assert labels['key.drakebond.reset_equipped']
  assert all(labels['drakebond.mount.'+k] for k in ('owner_first','full','occupied','passenger'))
  assert all(labels['key.drakebond.slot_'+str(i)] for i in range(1,4))
  assert all(labels['drakebond.bind.'+k] for k in ('title','current','prompt','scope','cancel','hint','set','swapped','none'))
 for key,spec in skills.items():
  assert 1<=spec['levels'][0]<spec['levels'][1]<spec['levels'][2]<=50 and 1<=spec['cooldown']<=600
  assert len(spec['recipes'])==3
  for ingredients in spec['recipes']:
   assert 1<=len(ingredients)<=3 and all(0<count<=64 for count in ingredients.values())
  event=sounds['skill.'+key]
  assert event['sounds'][0]['name']=='drakebond:skills/'+key
  data=z.read(prefix+'skills/'+key+'.ogg')
  assert data[:4]==b'OggS' and struct.unpack_from('<BI',data,39)==(1,44100)
  assert data[data.rfind(b'OggS')+5]&4
  for lang in ('ru_ru','en_us'):
   text=obj('assets/drakebond/lang/'+lang+'.json')
   assert text[event['subtitle']] and text['drakebond.ability.'+key] and text['drakebond.ability_full.'+key]
   assert text['drakebond.slot_name.'+key]
   assert all(text['drakebond.element.'+key+'.'+k] for k in ('story','base','master'))
 for event,(name,channels,frames) in original.items():
  clip,=sounds[event]['sounds']
  assert clip['name']=='drakebond:'+name and clip.get('stream',False)==(channels==2),event
  data=z.read(prefix+name+'.ogg')
  assert data.startswith(b'OggS') and data[28:35]==b'\x01vorbis',event
  assert struct.unpack_from('<BI',data,39)==(channels,44100),event
  end=data.rfind(b'OggS')
  assert data[end+5]&4 and struct.unpack_from('<Q',data,end+6)==(frames,),event
 for lang in ('ru_ru','en_us'):
  assert sounds['entity.crown_mother.awakening']['subtitle'] in obj('assets/drakebond/lang/'+lang+'.json')
 assert all(p in files for p in ['LICENSE-Dragon-Mounts-Legacy.txt','THIRD-PARTY-NOTICES.txt'])
 breeds=('aether','end','fire','forest','ghost','ice','nether','water')
 root='assets/drakebond/textures/entity/dragon/'
 expected={name+'/'+layer+'.png' for name in breeds for layer in ('body','glow','saddle','dissolve')}|{'dissolve.png'}
 manifest=obj('assets/drakebond/dragon-art-origins.json')
 model=(project/'src/main/java/ru/drakebond/legacy/client/DragonModel.java').read_text(encoding='utf-8')
 assert manifest['model_java_sha256']==sha256(model.encode('utf-8')).hexdigest(),'Dragon model and art manifest disagree'
 assets=manifest['textures']
 boss={'crown_mother/body.png','crown_mother/glow.png','crown_mother/dissolve.png'}
 assert set(assets)==expected|boss and len(set(assets.values()))==36
 assert manifest['atlas_size']==[256,256] and len(set(manifest['finger_panels']))==4
 hooks=obj('assets/drakebond/worldgen/crown_claws.json')
 assert len(hooks)==len({tuple(h[0]) for h in hooks})==10
 assert all(len(h)==5 and all(len(point)==3 for point in h) for h in hooks)
 assert 'assets/drakebond/worldgen/black_crown.bin' in files
 placement=obj('data/drakebond/worldgen/structure_set/black_crown.json')['placement']
 assert placement['type']=='drakebond:black_crown' and placement['spacing']==500
 assert placement['locate_offset']==[8,0,-8]
 assert 'ru/drakebond/worldgen/CrownPlacement.class' in files
 for name in ('DragonRealm','DragonCrystal','DragonPortal','RealmTravel','RealmRenderers','Fountain','CragTerrain','CragLandscape','CragFlora','CragGenerator','TwilightSky'):
  assert 'ru/drakebond/realm/'+name+'.class' in files
 realm=obj('data/drakebond/dimension/dragon_realm.json')
 dims=obj('data/drakebond/dimension_type/dragon_realm.json')
 assert realm['type']=='drakebond:dragon_realm' and realm['generator']['type']=='drakebond:dragon_crags'
 arrival=obj('data/drakebond/advancements/enter_dragon_realm.json')
 assert arrival['parent']=='drakebond:defeat_dragon_mother'
 assert 'data/drakebond/advancements/defeat_dragon_mother.json' in files
 assert arrival['criteria']=={'first_arrival':{'trigger':'minecraft:changed_dimension','conditions':{'to':realm['type']}}}
 assert arrival['display']['frame']=='challenge' and arrival['display']['show_toast'] and arrival['display']['hidden']
 assert arrival['rewards']['function']=='drakebond:dragon_realm/first_arrival'
 assert 'data/drakebond/functions/dragon_realm/first_arrival.mcfunction' in files
 for locale in ('ru_ru','en_us'):
  labels=obj('assets/drakebond/lang/'+locale+'.json')
  for field in ('title','description'):
   assert labels[arrival['display'][field]['translate']]
 assert dims['min_y']==-96 and dims['height']==400 and dims['logical_height']==400
 assert dims['fixed_time']==12350 and dims['effects']=='drakebond:dragon_realm'
 assert realm['generator']['biome_source']==dict(type='minecraft:fixed',biome='drakebond:dragon_crags')
 assert not obj('data/drakebond/worldgen/biome/dragon_crags.json')['features']
 stone_root='assets/drakebond/'
 picks=obj('data/minecraft/tags/blocks/mineable/pickaxe.json')['values']
 assert 'ru/drakebond/realm/OreBand.class' in files
 assert 'ru/drakebond/realm/DragonBlood.class' in files
 bucket=obj(stone_root+'models/item/dragon_blood_bucket.json')
 assert bucket['fluid']=='drakebond:dragon_blood' and bucket['loader']=='forge:fluid_container'
 for variant,size in [('still',16),('flow',32)]:
  name=stone_root+'textures/block/dragon_blood_'+variant+'.png'
  assert struct.unpack_from('>II',z.read(name),16)==(size,32*size)
  assert obj(name+'.mcmeta')['animation']['frametime']>0
 solid='solidified_dragon_blood'
 assert 'drakebond:'+solid in obj('data/minecraft/tags/blocks/mineable/pickaxe.json')['values']
 assert obj('data/drakebond/loot_tables/blocks/'+solid+'.json')['pools'][0]['entries'][0]['name']=='drakebond:'+solid
 assert struct.unpack_from('>II',z.read(stone_root+'textures/block/'+solid+'.png'),16)==(16,16)
 for mineral in ('adamant','tungsten','bismuth','draconite'):
  for rock in ('dragonstone','ash_tuff','lilac_shale','night_basalt'):
   ore=f'{rock}_{mineral}_ore'
   item='drakebond:'+ore
   assert item in picks
   layered=rock in ('lilac_shale','night_basalt')
   states=obj(stone_root+'blockstates/'+ore+'.json')['variants']
   assert set(states)==({'axis=y','axis=x','axis=z'} if layered else {''})
   model='drakebond:block/'+ore
   assert all(v['model']==model for v in states.values())
   assert obj(stone_root+'models/item/'+ore+'.json')['parent']==model
   tex=obj(stone_root+'models/block/'+ore+'.json')['textures']
   assert tex==({'side':model,'end':model+'_top'} if layered else {'all':model})
   for name in tex.values():
    assert struct.unpack_from('>II',z.read(stone_root+'textures/'+name.split(':')[1]+'.png'),16)==(16,16)
   pools=obj('data/drakebond/loot_tables/blocks/'+ore+'.json')['pools']
   if mineral=='bismuth':
    assert item in obj('data/forge/tags/blocks/needs_netherite_tool.json')['values']
    pool,=pools
    alternatives,=pool['entries']
    silk,raw=alternatives['children']
    assert alternatives['type']=='minecraft:alternatives' and pool['rolls']==1
    assert silk['name']==item and silk['conditions'][0]['predicate']['enchantments'][0]['enchantment']=='minecraft:silk_touch'
    assert raw['name']=='drakebond:raw_bismuth' and raw['functions'][0]==dict(function='minecraft:apply_bonus',enchantment='minecraft:fortune',formula='minecraft:ore_drops')
   else:
    tier={'tungsten':'bismuth','adamant':'tungsten','draconite':'adamant'}[mineral]
    assert item in obj('data/drakebond/tags/blocks/needs_'+tier+'_tool.json')['values']
    pool,=pools
    assert pool['rolls']==1 and pool['entries']==[{'type':'minecraft:item','name':item}]
   for locale in ('ru_ru','en_us'):
    assert obj(stone_root+'lang/'+locale+'.json')['block.drakebond.'+ore]
 for cls in ('MetalGear','OreHarvest','MetalArmorRenderer','DragonFurnace','DragonFurnace$Tile','DragonFurnace$Refining'):
  assert 'ru/drakebond/realm/'+cls+'.class' in files
 sprites=set()
 for src in obj('assets/minecraft/atlases/blocks.json')['sources']:
  for suffix,palette in src.get('permutations',{}).items():
   if not suffix.startswith('drakebond_'):continue
   sprites.update(name+'_'+suffix for name in src['textures'])
   def palette_size(name):
    return struct.unpack_from('>II',z.read(stone_root+'textures/'+name.split(':')[1]+'.png'),16)
   assert palette_size(src['palette_key'])==palette_size(palette)
 for metal in ('bismuth','tungsten','adamant','draconite'):
  if metal=='adamant':
   assert obj(stone_root+'models/item/raw_adamant.json')['textures']['layer0'] in sprites
  else:
   furnace=obj('data/drakebond/recipes/'+metal+'_ingot.json')
   assert furnace['type']=='minecraft:smelting' and furnace['result']=='drakebond:'+metal+'_ingot'
   input_item=dict(item='drakebond:raw_'+metal)
   if metal in ('tungsten','draconite'):
    blast=obj('data/drakebond/recipes/'+metal+'_ingot_from_blasting.json')
    assert blast['type']=='minecraft:blasting' and blast['ingredient']==input_item and blast['result']==furnace['result']
   assert input_item in furnace['ingredient'] if metal=='bismuth' else input_item==furnace['ingredient']
   assert obj(stone_root+'models/item/'+metal+'_ingot.json')['textures']['layer0'] in sprites
  for layer in (1,2):
   assert f'minecraft:models/armor/iron_layer_{layer}_drakebond_{metal}' in sprites
  for key,count in dict(helmet=5,chestplate=8,leggings=7,boots=4,pickaxe=3,axe=3,shovel=1,hoe=2,sword=2).items():
   name=metal+'_'+key
   assert obj(stone_root+'models/item/'+name+'.json')['textures']['layer0'] in sprites
   recipe=obj('data/drakebond/recipes/'+name+'.json')
   assert recipe['type']=='minecraft:crafting_shaped' and recipe['result']==dict(item='drakebond:'+name)
   assert recipe['key']['X']==dict(item='drakebond:raw_adamant' if metal=='adamant' else 'drakebond:'+metal+'_ingot') and ''.join(recipe['pattern']).count('X')==count
   for locale in ('ru_ru','en_us'):
    assert obj(stone_root+'lang/'+locale+'.json')['item.drakebond.'+name]
 for mineral in ('bismuth','tungsten','adamant','draconite'):
  if mineral!='adamant':assert struct.unpack_from('>II',z.read(stone_root+'textures/item/raw_'+mineral+'.png'),16)==(16,16)
  if mineral=='bismuth':continue
  refine=obj('data/drakebond/recipes/dragon_smelting/raw_'+mineral+'.json')
  assert refine['type']=='drakebond:dragon_smelting' and refine['result']=='drakebond:raw_'+mineral
  assert {x['item'] for x in refine['ingredient']}=={f'drakebond:{site}_{mineral}_ore' for site in ('dragonstone','ash_tuff','lilac_shale','night_basalt')}
 forge=obj('data/drakebond/recipes/dragon_furnace.json')
 assert forge['pattern']==['NBN','BFB','NBN'] and forge['key']=={'N':{'item':'minecraft:netherite_ingot'},'B':{'item':'drakebond:bismuth_ingot'},'F':{'item':'minecraft:furnace'}}
 assert forge['result']=={'item':'drakebond:dragon_furnace'} and 'drakebond:dragon_furnace' in picks
 assert len(obj(stone_root+'blockstates/dragon_furnace.json')['variants'])==8
 for tile in ('crest','crest_on','wing','seal'):
  assert struct.unpack_from('>II',z.read(stone_root+'textures/block/dragon_furnace_'+tile+'.png'),16)==(16,16)
 for suffix in ('','_on'):
  assert obj(stone_root+'models/block/dragon_furnace'+suffix+'.json')['textures']['front'] in sprites
 for stone in ('dragonstone','ash_tuff','lilac_shale','night_basalt'):
  assert 'drakebond:'+stone in picks
  states=obj(stone_root+'blockstates/'+stone+'.json')['variants']
  assert set(states)==({'axis=y','axis=x','axis=z'} if stone in ('lilac_shale','night_basalt') else {''})
  assert obj(stone_root+'models/item/'+stone+'.json')['parent']=='drakebond:block/'+stone
  for texture in obj(stone_root+'models/block/'+stone+'.json')['textures'].values():
   assert struct.unpack_from('>II',z.read(stone_root+'textures/'+texture.split(':')[1]+'.png'),16)==(16,16)
  assert obj('data/drakebond/loot_tables/blocks/'+stone+'.json')['pools'][0]['entries'][0]['name']=='drakebond:'+stone
  for locale in ('ru_ru','en_us'):
   assert obj(stone_root+'lang/'+locale+'.json')['block.drakebond.'+stone]
 crystal=obj('data/drakebond/recipes/dragon_crystal.json')
 assert crystal['pattern']==['ACA','CHC','OCO'] and crystal['key']['H']['item']=='drakebond:dragon_heart'
 assert crystal['result']==dict(item='drakebond:dragon_crystal',count=4)
 for item in ('item/dragon_crystal','item/dragon_heart','block/crystal_dais','block/crystal_foot','block/crystal_trim','block/crystal_facets'):
  assert struct.unpack_from('>II',z.read('assets/drakebond/textures/'+item+'.png'),16)==(16,16)
 assert 'ru/drakebond/worldgen/boss/client/CrownRadiance.class' in files
 assert 'ru/drakebond/worldgen/boss/CrownClaws.class' in files
 assert {n.removeprefix(root) for n in files if n.startswith(root) and n.endswith('.png')}==expected|boss
 for k in expected|boss:
  b=z.read(root+k)
  assert sha256(b).hexdigest()==assets[k],k
  assert b[:16].hex()=='89504e470d0a1a0a0000000d49484452',k
  assert struct.unpack('>IIBB',b[16:26])==(256,256,8,6),k
 en,ru=(obj('assets/drakebond/lang/'+locale+'.json') for locale in ('en_us','ru_ru'))
 assert en.keys()==ru.keys(),en.keys()^ru.keys()
 # A key missing in both files still breaks the English client. Derive the
 # required entries from the packaged resources as well as the two locale maps.
 assert obj('pack.mcmeta')['pack']['description']['translate'] in en
 for path in files:
  if path.startswith('assets/drakebond/models/item/') and path.endswith('.json'):
   assert any(f'{kind}.drakebond.{Path(path).stem}' in en for kind in ('block','item')),path
  if path.startswith('assets/drakebond/blockstates/') and path.endswith('.json'):
   assert 'block.drakebond.'+Path(path).stem in en,path
  if path.startswith('data/drakebond/advancements/') and path.endswith('.json'):
   display=obj(path).get('display')
   if display:
    for field in ('title','description'):
     assert display[field]['translate'] in en,(path,field)
 for sound,event in sounds.items():
  if 'subtitle' in event:
   assert event['subtitle'] in en,sound
 for breed in breeds:
  assert en['drakebond.breed.'+breed]==en['dragon_breed.drakebond.'+breed],breed
 for stage in range(4):
  assert f'block.drakebond.dragon_egg.hatch_stage.{stage}' in en
 for i in range(1,4):
  assert f'key.drakebond.slot_{i}' in en
  assert f'drakebond.element.rank{i}' in en
 for key in en:
  assert not re.search(r'[\u0400-\u04ff\ufffd]',en[key]),(key,en[key])
  assert en[key].strip() and ru[key].strip(),key
  assert sorted(re.findall(r'%(?:\d+\$)?[sd]',en[key]))==sorted(re.findall(r'%(?:\d+\$)?[sd]',ru[key])),key
 for key in ('block.drakebond.dragon_egg','item.drakebond.spawn_egg'):
  assert key in en,key
 for name in breeds:
  assert obj('data/drakebond/drakebond/dragon_breeds/'+name+'.json')
  for prefix in ('dragon_breed','block.drakebond.dragon_egg','item.drakebond.spawn_egg'):
   assert prefix+'.drakebond.'+name in en,(prefix,name)
 for n in files:
  if n.endswith('.json'): obj(n)
 print(f'OK: Drakebond {version}, 8 breeds, 48 elemental arts, 144 recipes, 66 spell cues, 5 grove tiles, 36 verified dragon maps incl. boss and fallback, awakening, 120s score, {len(en)} EN/RU keys, dragon classes, JSON and mixin refmap.')

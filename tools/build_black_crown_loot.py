#!/usr/bin/env python3
"""Build the two Black Crown loot tiers and a fallback for unopened R5 crypt chests."""
from argparse import ArgumentParser
import json
from pathlib import Path
from zipfile import ZipFile

DEST = Path(__file__).resolve().parents[1] / "src/main/resources/data/drakebond/loot_tables/chests/black_crown"
MC = 'minecraft:'
def span(lo, hi):
    return {'type': MC+'uniform', 'min': lo, 'max': hi}
def item(name, weight, count=None, ench=None, levels=None, potion=None):
    entry = {'type': MC+'item', 'name': MC+name, 'weight': weight}
    functions = []
    if count: functions.append({'function': MC+'set_count', 'count': span(*count)})
    if ench: functions.append({'function': MC+'enchant_randomly', 'enchantments': [MC+e for e in ench]})
    if levels: functions.append({'function': MC+'enchant_with_levels', 'levels': span(*levels), 'treasure': True})
    if potion: functions.append({'function': MC+'set_potion', 'id': MC+potion})
    if functions: entry['functions'] = functions
    return entry
def pool(rolls, *entries):
    return {'rolls': rolls, 'entries': entries}
def bonus(total, *entries):
    remaining = total - sum(e['weight'] for e in entries)
    assert remaining > 0
    return pool(1, *entries, {'type': MC+'empty', 'weight': remaining})

GEAR = ('helmet','chestplate','leggings','boots','sword','pickaxe','axe','shovel')
def table(*pools):
    return {'type': MC+'chest', 'pools': pools}

TABLES = {
  # Provisions for the approach, with an occasional upgrade.
  'hall': table(
    pool(span(2,3), item('arrow',24,(6,15)), item('cooked_beef',18,(2,5)),
         item('iron_ingot',18,(2,5)), item('gold_ingot',12,(1,4)), item('torch',13,(5,12)),
         item('experience_bottle',8,(2,4)), item('golden_carrot',7,(1,3))),
    pool(span(1,2), item('ender_pearl',34,(1,2)), item('blaze_powder',32,(1,3)),
         item('obsidian',17,(1,3)), item('ender_eye',4),
         item('potion',7,potion='healing'), item('potion',6,potion='fire_resistance')),
    bonus(100, item('golden_apple',12), item('diamond',6),
          item('bow',8,levels=(8,16)), item('iron_sword',8,levels=(9,16)),
          item('book',10,ench=['power','protection','unbreaking','feather_falling']))),
  'arena': table(
    pool(span(2,3), item('ender_pearl',25,(1,3)), item('blaze_powder',21,(2,5)),
         item('ender_eye',8,(1,2)), item('magma_cream',9,(2,4)),
         item('potion',11,potion='long_fire_resistance'), item('potion',10,potion='strong_healing'),
         item('golden_apple',16,(1,2))),
    pool(span(2,3), item('diamond',24,(1,3)), item('gold_ingot',21,(3,8)),
         item('experience_bottle',23,(4,9)), item('golden_carrot',17,(3,6)),
         item('spectral_arrow',15,(6,14))),
    bonus(100, item('book',24,ench=['mending','fortune','looting','power','protection','unbreaking']),
          item('diamond_sword',6,levels=(21,30)), item('diamond_pickaxe',6,levels=(21,30)),
          item('diamond_boots',6,levels=(21,30)), item('diamond_chestplate',5,levels=(21,30)),
          item('crossbow',7,levels=(22,30)), item('enchanted_golden_apple',2),
          item('netherite_upgrade_smithing_template',4),item('rib_armor_trim_smithing_template',5)),
    # One mutually exclusive roll. Eight equal gear entries together weigh 3%.
    bonus(800, item('netherite_scrap',112,(1,2)),item('netherite_ingot',24),
          *(item('netherite_'+slot,3,levels=(24,30)) for slot in GEAR))),
  'crypt': table(pool(1,{'type': MC+'loot_table','name':'drakebond:chests/black_crown/hall'})),
}

def roll_bounds(r):
    return (int(r['min']),int(r['max'])) if isinstance(r,dict) else (int(r),int(r))
def odds(data,name):
    miss=1.
    expected=0.
    for p in data['pools']:
        w=sum(e.get('weight',1) for e in p['entries'])
        lo,hi=roll_bounds(p['rolls'])
        chance=0.
        for e in p['entries']:
            if e.get('name') != MC+name: continue
            e_prob=e.get('weight',1)/w
            chance+=e_prob
            count=next((f['count'] for f in e.get('functions',[]) if f['function']==MC+'set_count'),1)
            expected += ((lo+hi)/2)*e_prob*(sum(roll_bounds(count))/2)
        miss *= sum((1-chance)**n for n in range(lo,hi+1))/(hi-lo+1)
    return 1-miss,expected
def check_balance():
    outside, arena = TABLES['hall'], TABLES['arena']
    assert 'echo_shard' not in json.dumps(TABLES)
    assert 'netherite' not in json.dumps(outside)
    for name in ('hall','arena'):
        data=TABLES[name]
        assert 0 < odds(data,'ender_eye')[0] < odds(data,'ender_pearl')[0]
        assert odds(data,'blaze_powder')[0]>0
        print(name,', '.join(f'{k} {odds(data,k)[0]:.1%}' for k in
              ('ender_pearl','blaze_powder','ender_eye','diamond','netherite_scrap','netherite_ingot')))
    assert odds(outside,'diamond')[1]<odds(arena,'diamond')[1]
    gear=[e for e in arena['pools'][-1]['entries'] if e.get('name','').split('_')[-1] in GEAR]
    assert len(gear)==len(GEAR)
    assert all(any(f['function']==MC+'enchant_with_levels' for f in e['functions']) for e in gear)
    assert abs(sum(odds(arena,'netherite_'+k)[0] for k in GEAR)-.03)<1e-8
    assert abs(odds(arena,'netherite_scrap')[0]-.14)<1e-8 and abs(odds(arena,'netherite_ingot')[0]-.03)<1e-8

if __name__ == '__main__':
    a=ArgumentParser()
    a.add_argument('--check', action='store_true')
    a.add_argument('--vanilla', type=Path, help='Validate item ids against Minecraft client item models')
    args=a.parse_args()
    check_balance()
    if args.vanilla:
        with ZipFile(args.vanilla) as jar:
            for data in TABLES.values():
                for group in data['pools']:
                    for e in group['entries']:
                        if e['type']==MC+'item':
                            assert 'assets/minecraft/models/item/'+e['name'].split(':')[1]+'.json' in jar.namelist(),e
    for name,value in TABLES.items():
        p=DEST/f'{name}.json'
        content=json.dumps(value,ensure_ascii=True,indent=2)+'\n'
        if args.check: assert p.read_text()==content,p
        else: p.write_bytes(content.encode())

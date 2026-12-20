#!/usr/bin/env python3
"""Generate and validate the three R5 chest tiers. Run with --vanilla /path/to/1.20.1.jar to compare."""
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
def reliquary(chance, *alternatives):
    """One separate roll; total weight 100, so unmodified survival chest odds are explicit."""
    remaining = 100 - chance - sum(a['weight'] for a in alternatives)
    assert remaining > 0
    return pool(1, item('enchanted_golden_apple', chance),
                *alternatives, {'type': MC+'empty', 'weight': remaining})
def table(*pools):
    return {'type': MC+'chest', 'pools': pools}

TABLES = {
  'hall': table(
    pool(span(3,4), item('gold_ingot',18,(4,9)), item('experience_bottle',15,(3,6)),
         item('diamond',9,(1,3)), item('golden_apple',8,(1,2)), item('echo_shard',9,(1,3)),
         item('book',8,ench=['silk_touch','unbreaking','protection','feather_falling','power']),
         item('amethyst_shard',7,(4,10)), item('crossbow',5,levels=(20,28)),
         item('potion',6,potion='long_night_vision')),
    reliquary(4,item('music_disc_otherside',2),item('ward_armor_trim_smithing_template',5))),
  'crypt': table(
    pool(span(4,5), item('diamond',17,(1,4)), item('echo_shard',15,(2,4)), item('golden_apple',12,(1,2)),
         item('gold_ingot',11,(5,10)), item('experience_bottle',12,(4,9)),
         item('book',10,ench=['swift_sneak','mending','fortune','looting','feather_falling','silk_touch']),
         item('disc_fragment_5',6,(1,3)), item('potion',5,potion='strong_regeneration')),
    reliquary(9,item('music_disc_otherside',3),item('silence_armor_trim_smithing_template',2),
              item('ward_armor_trim_smithing_template',5))),
  'arena': table(
    pool(span(4,6), item('diamond',21,(2,5)), item('echo_shard',14,(2,5)), item('golden_apple',12,(1,3)),
         item('gold_ingot',8,(7,14)), item('experience_bottle',10,(5,12)), item('emerald',8,(4,9)),
         item('potion',5,potion='strong_regeneration')),
    pool(1, item('diamond_chestplate',8,levels=(30,42)), item('diamond_pickaxe',9,levels=(30,42)),
         item('diamond_sword',8,levels=(30,42)), item('diamond_boots',7,levels=(30,42)),
         item('book',8,ench=['swift_sneak','mending','fortune','looting','feather_falling'])),
    reliquary(22,item('silence_armor_trim_smithing_template',3),item('music_disc_otherside',4),
              item('ward_armor_trim_smithing_template',7),item('disc_fragment_5',5,(2,4)))),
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
def print_metrics(name, data):
    print(name, '|', ', '.join(f'{item}: {odds(data,item)[0]:.2%}, E={odds(data,item)[1]:.3f}'
                               for item in ('enchanted_golden_apple','diamond','echo_shard','golden_apple')))

if __name__ == '__main__':
    a=ArgumentParser()
    a.add_argument('--check', action='store_true')
    a.add_argument('--vanilla', type=Path)
    args=a.parse_args()
    for name,value in TABLES.items():
        p=DEST/f'{name}.json'
        content=json.dumps(value,ensure_ascii=True,indent=2)+'\n'
        if args.check: assert p.read_text()==content,p
        else: p.write_text(content)
        print_metrics(name,value)
    if args.vanilla:
        with ZipFile(args.vanilla) as jar:
            vanilla=json.loads(jar.read('data/minecraft/loot_tables/chests/ancient_city.json'))
        print_metrics('ancient_city',vanilla)
        assert odds(TABLES['hall'],'diamond')[0]>odds(vanilla,'diamond')[0]
        assert odds(TABLES['arena'],'enchanted_golden_apple')[0]>2.5*odds(vanilla,'enchanted_golden_apple')[0]
        assert all(odds(v,'echo_shard')[1]>odds(vanilla,'echo_shard')[1] for v in TABLES.values())
    apple=lambda k: odds(TABLES[k],'enchanted_golden_apple')[0]
    assert .03 < apple('hall') < apple('crypt') < apple('arena') < .25
    print(f'At least one EGA across 2 hall + 4 crypt + 2 arena: {1-(1-apple("hall"))**2*(1-apple("crypt"))**4*(1-apple("arena"))**2:.2%}')

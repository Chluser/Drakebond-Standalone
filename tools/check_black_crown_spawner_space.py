#!/usr/bin/env python3
"""Conservative authored-volume check: natural/unwritten blocks pass all light."""
from collections import deque
from build_black_crown import (AIR, SPAWNERS, get, threshold, facade, hall, ossuary, arena, fixtures)

def token(p):
    return (get(*p) or AIR).split(':')[0].removeprefix('@')

EMITTER={'soul_lantern':10,'lantern':15,'shroomlight':15,'magma_block':3,'crying_obsidian':10,
         'sea_lantern':15,'ochre_froglight':15,'lava':15,'amethyst_block':0}
def transparent(p):
    b=token(p)
    return b in (AIR,'chain','soul_lantern','lantern','iron_bars','spawner','cobweb') or b.endswith(('_stairs','_slab','_glass'))

def simulate(sx,sy,sz):
    crop=range(-17,18)
    ceiling=range(-8,26)
    domain={(sx+x,sy+y,sz+z) for x in crop for z in crop for y in ceiling}
    sky,torch={},{}
    for x in crop:
        for z in crop:
            for y in reversed(ceiling):
                p=sx+x,sy+y,sz+z
                if not transparent(p):break
                sky[p]=15
    for p in domain:
        n=EMITTER.get(token(p),0)
        if n: torch[p]=n
    def propagate(d):
        q=deque(d)
        while q:
            x,y,z=q.popleft()
            v=d[x,y,z]-1
            if v<=0:continue
            for a,b,c in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
                p=x+a,y+b,z+c
                if p in domain and transparent(p) and d.get(p,0)<v:
                    q.append(p);d[p]=v
    propagate(sky);propagate(torch)
    habitable=[]
    for dx in range(-4,5):
        for dz in range(-4,5):
            for dy in (-1,0,1):
                p=sx+dx,sy+dy,sz+dz
                below=p[0],p[1]-1,p[2]
                guard=SPAWNERS[sx,sy,sz]
                height=3 if guard=='wither_skeleton' else 2
                width=1 if guard=='spider' else 0
                if (all(token((p[0]+u,p[1]+h,p[2]+v))==AIR for h in range(height)
                        for u in range(-width,width+1) for v in range(-width,width+1)) and not transparent(below)
                        and sky.get(p,0)<=7 and torch.get(p,0)==0):
                    habitable.append((sky.get(p,0),p))
    return sorted(habitable)

if __name__=='__main__':
    threshold(); facade(); hall(); ossuary(); arena(); fixtures()
    outcomes=[]
    for p,species in SPAWNERS.items():
        found=simulate(*p)
        print(f'{p} {species}: {len(found)} candidate spaces at noon, darkest {found[:2]}')
        outcomes.append(len(found))
    assert min(outcomes)>=4, outcomes

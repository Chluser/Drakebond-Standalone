#!/usr/bin/env python3
"""Check the 1.5x adult hull against the authored floor and a sampled flight oval."""
import math
from build_black_crown import AIR, get, threshold, facade, hall, ossuary, arena, fixtures
def hull(x,y,z):
    return ((i,j,k) for i in range(math.floor(x-2.0625),math.ceil(x+2.0625))
            for j in range(math.floor(y),math.ceil(y+4.125))
            for k in range(math.floor(z-2.0625),math.ceil(z+2.0625)))
if __name__=='__main__':
    threshold(); facade(); hall(); ossuary(); arena(); fixtures()
    for sample in range(256):
        a=math.tau*sample/256.
        x,z=.5+17*math.cos(a),105.5+14*math.sin(a)
        for h in (3.2,5.4,7.6):
            assert all(get(*p)==AIR for p in hull(x,h,z)), (sample,x,h,z)
    for x in range(-17,18):
        for z in range(95,114):
            assert all(get(*p)==AIR for p in hull(x+.5,-5,z+.5)), (x,z)
    assert get(0,-1,123)=='obsidian'
    print('PASS: 768 4.125-block flight hulls and 665 landing hulls in authored terrain')

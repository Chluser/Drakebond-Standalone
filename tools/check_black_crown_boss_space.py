#!/usr/bin/env python3
"""Check the 1.5x adult hull against the floor and the CrownFlightCheck envelope."""
import math
from build_black_crown import AIR, get, threshold, facade, hall, ossuary, arena, fixtures
def hull(x,y,z):
    return ((i,j,k) for i in range(math.floor(x-2.0625),math.ceil(x+2.0625))
            for j in range(math.floor(y),math.ceil(y+4.125))
            for k in range(math.floor(z-2.0625),math.ceil(z+2.0625)))
if __name__=='__main__':
    threshold(); facade(); hall(); ossuary(); arena(); fixtures()
    # Flight centre within radius 24, |z| <= 19, feet 9..16 above floor -5.
    # Test the whole swept hull, including partial cells on the boundary.
    cells=0
    for dx in range(-27,28):
        for dz in range(-22,23):
            if math.hypot(max(0,abs(dx)-2.5625),max(0,abs(dz)-2.5625))>24 or abs(dz)>21: continue
            for h in range(4,16):
                assert get(dx,h,105+dz)==AIR, (dx,h,105+dz)
                cells+=1
    for x in range(-17,18):
        for z in range(95,114):
            assert all(get(*p)==AIR for p in hull(x+.5,-5,z+.5)), (x,z)
    assert get(0,-1,123)=='obsidian'
    print(f'PASS: {cells} clear flight cells and 665 landing hulls in authored terrain')

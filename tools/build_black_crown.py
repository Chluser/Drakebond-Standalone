#!/usr/bin/env python3
"""Deterministic authoring source for the Black Crown structure (standard Python 3).
Output: DBC1 big-endian palette / sorted columns / vertical runs, gzipped mtime=0.
Local origin is center of the threshold. North (negative Z) is the way in.
"""
from collections import defaultdict, Counter
from pathlib import Path
from math import hypot, sin, cos, pi, atan2
import gzip
import json
import struct

C = defaultdict(dict)
CLAWS = []
AIR = "air"
BRICK = "polished_blackstone_bricks"
BLACK = "blackstone"
CRACK = "cracked_polished_blackstone_bricks"
SMOOTH = "polished_blackstone"
DEEP = "deepslate_bricks"
TILE = "deepslate_tiles"
BASALT = "polished_basalt"
GILD = "gilded_blackstone"
GOLD = "waxed_weathered_cut_copper"
ASH = "smooth_basalt"
OBSIDIAN = "obsidian"
CRY = "crying_obsidian"
AMBER = "shroomlight"
RED = "red_nether_bricks"
BONE = "bone_block"
SOUL = "soul_lantern"
CHAIN = "chain"

def noise(x, y, z, seed=0):
    h = (x*0x85ebca77 ^ y*0xc2b2ae3d ^ z*0x9e3779b1 ^ seed*0x27d4eb2d) & 0xFFFFFFFF
    h ^= h >> 16
    h = (h * 0x45d9f3b) & 0xFFFFFFFF
    return (h ^ (h >> 16)) % 100

def stone(x, y, z):
    n = noise(x,y,z,9)
    return GILD if n < 3 else CRACK if n < 19 else BLACK if n < 35 else DEEP if n < 43 else BRICK

def put(x,y,z,b):
    if not (-58 <= x <= 58 and -40 <= y <= 48 and -33 <= z <= 148):
        raise ValueError((x,y,z,b))
    C[x,z][y] = b

def get(x,y,z):
    return C.get((x,z),{}).get(y)

def fill(x1,x2,y1,y2,z1,z2,b):
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            values = C[x,z]
            if isinstance(b,str):
                values.update(dict.fromkeys(range(y1,y2+1), b))
            else:
                values.update((y,b(x,y,z)) for y in range(y1,y2+1))

def foundation(x,z,top,depth):
    values=C[x,z]
    for y in range(max(-40,top-depth),top+1):
        values.setdefault(y,"@smooth_basalt" if noise(x,y,z,11)<25 else "@blackstone")

def lantern(x,y,z,soul=True,hanging=False):
    put(x,y,z,(SOUL if soul else "lantern")+":hanging="+str(hanging).lower())

def chest(x,y,z,face):
    put(x,y,z,"chest:facing="+face)

def arch(z0,z1,center,rad,base,shoulder,thick,kind=stone):
    """Band around a semicircular opening, alongside square lower jambs."""
    for z in range(z0,z1+1):
        for x in range(center-rad-thick,center+rad+thick+1):
            for y in range(base,shoulder+rad+thick+1):
                d = hypot(x-center,max(0,y-shoulder))
                if rad <= d < rad+thick:
                    put(x,y,z,kind(x,y,z) if callable(kind) else kind)

def obelisk(x,z,base,height,w,accent=GOLD):
    for n in range(height):
        width = max(0,w - (n*2//max(1,height)))
        for dx in range(-width,width+1):
            for dz in range(-width,width+1):
                if abs(dx)+abs(dz) > width+1: continue
                edge = abs(dx)+abs(dz) >= width or n in (0,2,height-3,height-1)
                put(x+dx,base+n,z+dz,(BASALT if n%4<3 else SMOOTH) if edge else BLACK)
        if n in (3,height-4):
            put(x,base+n,z-width,accent)
            put(x,base+n,z+width,accent)
    put(x,base+height,z,BLACK)
    put(x,base+height+1,z,"iron_bars")

def pier(x,z,y,low=-27):
    fill(x-1,x+1,max(low,y-17),y,z-1,z+1,stone)
    for dx in (-1,0,1):
        for dz in (-1,0,1):
            foundation(x+dx,z+dz,max(low,y-17)-1,12)

def path(z_min,z_max,width,height):
    for z in range(z_min,z_max+1):
        y=height(z)
        before=height(max(z_min,z-1))
        after=height(min(z_max,z+1))
        for x in range(-width,width+1):
            foundation(x,z,y-3,13 if abs(x)>=width-1 else 6)
            fill(x,x,y-2,y-1,z,z,stone)
            if before<y:
                f="polished_blackstone_brick_stairs:facing=south"
            elif after<y:
                f="polished_blackstone_brick_stairs:facing=north"
            elif abs(x)==width:
                f=SMOOTH
            elif abs(x)==3:
                f=TILE
            elif x==0 and z%6 in (0,1):
                f=GOLD
            else:
                f=BRICK if noise(x,y,z)<77 else CRACK
            put(x,y,z,f)
            fill(x,x,y+1,y+7,z,z,AIR)

def threshold():
    # The fixed copper threshold is the only approach geometry in the prefab.
    # A separate Forge piece grades and supports the external stairs at generation time.
    for z in range(3):
        for x in range(-5,6):
            foundation(x,z,-3,13 if abs(x)>=4 else 6)
            fill(x,x,-2,-1,z,z,stone)
            if abs(x)==5: b=SMOOTH
            elif abs(x)==3: b=TILE
            elif x==0 and z%6 in (0,1): b=GOLD
            else: b=BRICK if noise(x,0,z)<77 else CRACK
            put(x,0,z,b)


def tower(cx,cz,base,height,r):
    for n in range(height):
        shell = r + (1 if n in (0,1,7,height-6,height-5) else 0)
        if n > height-5:
            shell = max(2,shell - (n-height+5)//2)
        for dx in range(-shell,shell+1):
            for dz in range(-shell,shell+1):
                d = hypot(dx,dz)
                if d > shell+.2: continue
                if d < shell-1.6 and n not in (0,1,height-7): continue
                if n%8 in (2,3,4) and ((abs(dx)<=1 and abs(dz)>=shell-1) or (abs(dz)<=1 and abs(dx)>=shell-1)):
                    if n%8 in (2,3):
                        put(cx+dx,base+n,cz+dz,"iron_bars" if abs(dx)+abs(dz)==shell else AMBER)
                    continue
                block=SMOOTH if n in (7,height-6,height-5) else stone(cx+dx,base+n,cz+dz)
                put(cx+dx,base+n,cz+dz,block)
    for k in (-1,1):
        for dx,dz in ((k*r,0),(0,k*r),(k*(r-2),k*(r-2)),(k*(r-2),-k*(r-2))):
            spike = max(2,6-abs(dx)%3)
            for upper in range(spike):
                put(cx+dx,base+height+upper-3,cz+dz,BASALT)
            if (dx==0 and k>0) or (dz==0 and k<0):
                put(cx+dx,base+height+spike-3,cz+dz,"lightning_rod:facing=up")
    for dx in range(-r,r+1):
        for dz in range(-r,r+1):
            if hypot(dx,dz)<r+.5:
                foundation(cx+dx,cz+dz,base-1,15)

def facade():
    # Broken wing-walls fan out on both sides, keeping the large central gate as the only obvious approach.
    for k in (-1,1):
        fill(13*k if k==1 else -38,38*k if k==1 else -13,-2,13,3,6,stone)
        for x in range(13,39):
            q=14+(x%5<3)*3+max(0,7-abs(x-20))
            fill(k*x,k*x,14,q,3,5,stone)
            if x%4==0:
                fill(k*x,k*x,0,11,2,2,BASALT)
                put(k*x,12,2,GOLD)
            for z in range(3,7):
                foundation(k*x,z,-3,14)
        tower(k*22,7,-2,31,5)
        tower(k*37,13,-4,25,5)
        obelisk(k*12,2,0,24,2,CRY)
    fill(-11,11,0,23,2,8,stone)
    for z in range(2,10):
        for x in range(-11,12):
            for y in range(1,21):
                if hypot(x,max(0,y-8)) < (9.5 if z in (2,3,8,9) else 8.5):
                    put(x,y,z,AIR)
    arch(2,2,0,9,1,7,2,SMOOTH)
    arch(5,5,0,8,1,6,1,GOLD)
    arch(8,8,0,8,1,6,1,BASALT)
    for x in range(-6,7):
        put(x,20+abs(x)//3,2,GOLD if abs(x)%3==0 else OBSIDIAN)
    for k in (-1,1):
        for n in range(7):
            fill(k*(3+n),k*(3+n),22+n,23+n,3,4,BASALT)
        put(k*8,9,1,CRY)
    for x in (-5,0,5):
        for y in range(15 if x else 16,18):
            put(x,y,5,CHAIN)
        lantern(x,14 if x else 15,5,soul=x!=0,hanging=True)

def hall():
    for z in range(9,35):
        for x in range(-23,24):
            roof=16+round(6*(1-(abs(x)/23)**1.4))
            foundation(x,z,-3,15 if abs(x) in (0,18,21) else 7)
            f=GOLD if (abs(x) in (3,8) and z%8 in (0,1,2)) else TILE if abs(x)<9 else DEEP
            fill(x,x,-2,-1,z,z,stone)
            put(x,0,z,f)
            if abs(x)>=22:
                fill(x,x,1,roof,z,z,stone)
            else:
                fill(x,x,1,roof-1,z,z,AIR)
            for y in range(roof,roof+3):
                if z not in (17,18) or abs(x)<4 or abs(x)>12:
                    put(x,y,z,stone(x,y,z) if y>roof else TILE)
    # Long bridge in the nave, flanked by ornamental ember trenches and tall slanted buttresses.
    for z in range(11,33):
        for k in (-1,1):
            for x1 in range(10,14):
                x=k*x1
                put(x,0,z,"iron_bars:north=true,south=true,east=true,west=true" if z%5!=0 else BASALT)
                put(x,-1,z,AMBER if (z+x1)%4!=0 else "magma_block")
                if x1 in (10,13):
                    put(x,0,z,RED)
            if z in (12,18,24,30):
                for x1 in (16,20):
                    x=k*x1
                    fill(x-1,x+1,1,3,z-1,z+1,SMOOTH)
                    fill(x,x,4,14,z-1,z+1,BASALT)
                    fill(x-1,x+1,15,16,z-1,z+1,stone)
                    put(x-k,10,z,GOLD)
                    put(x-k,9,z,CRY)
                for n in range(9):
                    x=k*(16-n*2)
                    y=15+round(6*sin(n*pi/16))
                    for dz in (-1,0,1):
                        fill(x-1,x+1,y,y+1,z+dz,z+dz,SMOOTH if dz==0 else BRICK)
            if z in (13,22,31):
                lantern(k*7,1,z,soul=z==22)
    for z in (15,23,31):
        for k in (-1,1):
            x=k*5
            fill(x,x,12,20,z,z,CHAIN)
            put(x,11,z,GOLD)
            lantern(x,10,z,soul=z==23,hanging=True)
    # Two accessible storerooms in the aisles and a clean line of sight toward the stair.
    for k in (-1,1):
        for z in (15,21,28):
            x=k*21
            put(x,1,z,TILE)
            put(x,2,z,RED)
            if z==21:
                chest(x,3,z,"west" if k==1 else "east")
            else:
                lantern(x,3,z,soul=True)
    fill(-21,21,1,10,34,35,stone)
    fill(-7,7,1,8,34,35,AIR)
    arch(34,35,0,7,1,5,2,SMOOTH)

def ossuary():
    def h(z):
        if z <= 36: return 0
        if z < 54: return max(-8,-((z-35)//2))
        if z <= 60: return -8
        return min(-5,-8+(z-60)//2)
    for z in range(35,70):
        for x in range(-33,34):
            if abs(x)<24+min(9,(z-35)//2) or z>54:
                for y in range(-6,8):
                    put(x,y,z,AIR)
                fill(x,x,-11,-9,z,z,stone)
                put(x,-8,z,TILE if abs(x)<12 else ASH)
                put(x,-7,z,AIR)
                if abs(x)>6 and noise(x,-8,z,1)<8:
                    put(x,-8,z,RED if abs(x)<19 else BLACK)
                foundation(x,z,-12,9)
            if abs(x)>30:
                for y in range(-7,3+(abs(x)-30)//2):
                    put(x,y,z,stone(x,y,z))
    path(35,69,5,h)
    # Tread-side supports and braziers frame the descent and rise, without blocking cross aisles.
    for z in (39,46,53,60,67):
        for k in (-1,1):
            x=k*7
            pier(x,z,h(z)-1)
            put(x,h(z),z,SMOOTH)
            put(x,h(z)+1,z,SMOOTH)
            lantern(x,h(z)+2,z,soul=z in (46,53,60))
    for k in (-1,1):
        # Exposed rib cages look toward the walkway; light at their bases.
        for z in (44,49,54,59):
            for n in range(7):
                x=k*(22-n)
                y=-7+round(10*sin(n*pi/15))
                fill(x,x,y,y+1,z,z,BONE+(":axis=x" if n>=4 else ":axis=y"))
                if n<=2:
                    fill(x,x,-7,y,z,z,BONE)
        # Side crypt: floor minus two steps, decorated niche and two supply caches.
        for z in (50,60):
            x=k*27
            fill(x-2,x+2,-8,-8,z-2,z+2,SMOOTH)
            fill(x-1,x+1,-7,-7,z-1,z+1,DEEP)
            chest(x,-6,z,"west" if k==1 else "east")
            lantern(x,-6,z+1,soul=True)
            fill(k*30,k*30,-7,4,z-3,z+3,stone)
            for dz in (-3,3):
                obelisk(k*29,z+dz,-7,5,1,CRY)

def arena():
    az=105
    rx,rz=46,36
    for z in range(68,145):
        for x in range(-52,53):
            dz=z-az
            theta=atan2(dz*rx,x*rz)
            r=hypot(x/rx,dz/rz)
            jag=1.0+.022*cos(12*theta)+.017*sin(7*theta)
            if r>jag+0.07: continue
            if z<73 and abs(x)<9: continue # open throat; connect below separately
            if r<0.92:
                y=-6 if r<.72 else (-5 if r<.83 else -4)
                fill(x,x,-10,y-1,z,z,stone)
                fill(x,x,y+1,48,z,z,AIR)  # Keep the arena open to the sky even where terrain rises.
                foundation(x,z,-11,11 if abs(x)%5<2 else 4)
                f=TILE if (abs(x)+z)%6<5 else DEEP
                # Concentric broken rings, eye motif, and four carved spokes.
                if (abs(r-.71)<.017 or abs(r-.61)<.015) and abs(x)>4: f=RED
                if abs(r-.87)<.018: f=GOLD if noise(x,y,z,6)>36 else BRICK
                if (abs(x)<2 or abs(dz)<2) and .30<r<.84: f=SMOOTH
                if r<.30:
                    eye=hypot(x/15,dz/8.5)
                    if abs(eye-1)<.12: f=GOLD
                    elif eye<1 and hypot(x/3,dz/7)<1: f=CRY
                    elif eye<1: f=OBSIDIAN
                put(x,y,z,f)
            else:
                h=15+round(5*cos(12*theta)+4*sin(7*theta)) + (3 if r<1.005 else 0)
                fill(x,x,h+1,48,z,z,AIR)
                for y in range(-9,h+1):
                    fill_open = y>6 and noise(x,y,z,1)<12 and (abs(x)+z)%6==0
                    if not fill_open:
                        b=SMOOTH if y in (-3,0,9) else stone(x,y,z)
                        put(x,y,z,b)
                foundation(x,z,-10,11)
    # Main approach preserves the stairs and continues onto the arena floor (no drops).
    path(68,83,5,lambda z:-5 if z<=75 else -6)
    arch(72,73,0,8,-4,5,2,SMOOTH)
    arch(74,74,0,8,-4,5,1,GOLD)
    for k in (-1,1):
        obelisk(k*10,74,-5,18,2,RED)
        lantern(k*10,-4,76,soul=True)
    # Uneven guardian teeth grow into hooked, fully attached ribs over the playable arena.
    CLAWS.clear()
    for i in range(12):
        t=2*pi*i/12 + pi/24
        x=round(45.2*cos(t)); z=round(az+36*sin(t))
        if z<75 and abs(x)<18: continue
        ht=29 + (i*7%10)
        tower(x,z,-8,ht,5 if i%3==0 else 4)
        claw=[]
        for n in range(11):
            a=round((45.2-n*1.35)*cos(t))
            b=round(az+(36-n*1.1)*sin(t))
            y=ht-12+round(11*sin(n*pi/16))
            fill(a-1,a+1,y-1,y+1,b-1,b+1,BASALT)
            if n>=6: claw.append((a,y,b))
            if n in (4,8): put(a,y-1,b,RED)
            if n==10:
                fill(a,a,y-3,y-1,b,b,CHAIN)
                lantern(a,y-4,b,soul=i%3!=0,hanging=True)
        # Seal the reservoir after overlapping segments have been placed.
        put(*claw[0],"lava")
        CLAWS.append(claw)
    # Raised empty egg plinth. The stand has broad steps in front and no egg or other reward.
    for z in range(116,131):
        for x in range(-13,14):
            rr=hypot(x/13,(z-123)/7)
            if rr>1.05: continue
            floor_y=-5 if rr>.7 else -4 if rr>.4 else -3
            fill(x,x,-6,floor_y,z,z,OBSIDIAN if rr>.81 else RED if rr>.7 else SMOOTH)
            if abs(x)<6 and rr>.81:
                put(x,floor_y,z,"polished_blackstone_stairs:facing="+("south" if z<123 else "north"))
            if abs(x)>10 and z%3==0:
                put(x,floor_y+1,z,CRY)
    fill(-2,2,-2,-2,121,125,BRICK)
    fill(-1,1,-1,-1,122,124,OBSIDIAN)
    for k in (-1,1):
        # Arena side platforms with treasure chests and ember accents.
        for z in (90,109,126):
            x=k*(34 if z!=126 else 28)
            fill(x-2,x+2,-5,-5,z-2,z+2,SMOOTH)
            if z==109:
                chest(x,-4,z,"west" if k==1 else "east")
            else:
                for dz in (-1,1):
                    put(x,-4,z+dz,RED)
                    lantern(x,-3,z+dz,soul=z!=126)
        for x,z in ((k*18,91),(k*21,107),(k*16,122),(k*12,129)):
            put(x,-5,z,RED)
            lantern(x,-4,z,soul=z!=122)

# Vanilla spawners: two opposite hall corners and two off the ossuary descent.
# These anchors are also dispatched by BlackCrownPiece; deliberately no cage in the entrance or arena.
SPAWNERS = {(-19,1,15): "zombie", (19,1,28): "skeleton",
            (-27,-7,48): "skeleton", (27,-7,65): "zombie"}

def dark_alcove(x,y,z):
    k = 1 if x>0 else -1
    crypt = y<0
    inner, outer = (23,31) if crypt else (15,22)
    front = -1 if x>0 else 1
    for ax in range(inner,outer+1):
        for dz in range(-4,5):
            # A broad canopy and an opaque baffle keep noon light and the hall braziers
            # out of the spawning pocket. The end opening remains at least 2x3.
            put(k*ax,y+4,z+dz,BRICK if abs(dz)==4 else TILE)
            for py in range(y,y+4):
                wall = ax in (inner,outer) or abs(dz)==4
                entry = dz==4*front and (outer-4 <= ax <= outer-2) and py<y+3
                previous = get(k*ax,py,z+dz)
                if previous == CRY:
                    put(k*ax,py,z+dz,OBSIDIAN)
                elif (previous or "").startswith(("soul_lantern", "lantern")):
                    put(k*ax,py,z+dz,"chiseled_polished_blackstone")
                if wall and not entry:
                    put(k*ax,py,z+dz,BASALT if ax in (inner,outer) and abs(dz)==4 else BRICK)
                elif entry:
                    put(k*ax,py,z+dz,AIR)
            if abs(dz)==4 and ax in (inner,outer):
                put(k*ax,y+5,z+dz,GILD)
    if crypt and x<0:
        # Move the old left-side niche lamp outside the baffle. Its original chests
        # and both platforms remain, and the chamber is now lightable from inside.
        put(x,-6,51,CRACK)
        lantern(x,-7,43,soul=True)

def fixtures():
    for x,y,z in SPAWNERS:
        dark_alcove(x,y,z)
        put(x,y,z,"spawner")

def verify():
    assert len(CLAWS)==10
    for claw in CLAWS:
        x,y,z=claw[0]
        assert get(x,y,z)=="lava"
        for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
            assert get(x+dx,y+dy,z+dz)==BASALT
        assert all(get(x,h,z)==AIR for h in range(1,y-3))
    placed=Counter(v.split(':')[0] for col in C.values() for v in col.values())
    assert placed["chest"]==8, placed
    assert placed["spawner"] == len(SPAWNERS) == 4, placed
    assert not any("egg" in b for b in placed)
    for x,y,z in SPAWNERS:
        assert get(x,y,z)=="spawner"
        assert get(x,y-1,z) not in (None,AIR)
        assert any(get(x,w,z) not in (None,AIR) for w in range(y+3,23)), (x,y,z)
        assert (get(x-(1 if x>0 else -1),y,z) in (None,AIR)), (x,y,z)
    for (x,z),col in C.items():
        for y,b in col.items():
            if b.startswith("chest:"):
                assert get(x,y-1,z) not in (None,AIR) and get(x,y+1,z) in (None,AIR),(x,y,z)
    # Center-line continuous floor, at least two blocks clear, max 1 whole block change.
    last=None
    for z in range(0,116):
        levels=[y for y in range(-15,1) if get(0,y,z) not in (None,AIR)
                and not (get(0,y,z) or '').startswith('@') and get(0,y+1,z) in (None,AIR) and get(0,y+2,z) in (None,AIR)]
        assert levels, z
        y=max(levels)
        assert last is None or abs(y-last)<=1,(z,last,y)
        last=y
    print(f"{len(C)} columns; {sum(placed.values())} intentional cells incl. air/support; {placed['chest']} treasure chests, {placed['spawner']} vanilla spawners")

def emit():
    dest=Path(__file__).resolve().parents[1]/"src/main/resources/assets/drakebond/worldgen/black_crown.bin"
    palette=sorted(set(v for col in C.values() for v in col.values()))
    assert len(palette)<256
    idx={v:i for i,v in enumerate(palette)}
    raw=bytearray(struct.pack(">IH",0x44424331,len(palette)))
    for p in palette:
        s=p.encode("ascii")
        raw+=struct.pack(">H",len(s))+s
    raw+=struct.pack(">I",len(C))
    for (x,z),col in sorted(C.items()):
        runs=[]
        for y,b in sorted(col.items()):
            o=idx[b]
            if runs and runs[-1][1]==y-1 and runs[-1][2]==o:
                runs[-1]=(runs[-1][0],y,o)
            else: runs.append((y,y,o))
        raw+=struct.pack(">hhB",x,z,len(runs))
        for run in runs:
            raw+=struct.pack(">bbB",*run)
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_bytes(gzip.compress(raw,compresslevel=9,mtime=0))
    # Start on the east side of the entrance and circle the arena to the west.
    ordered=sorted(CLAWS,key=lambda a:(atan2(a[0][2]-105,a[0][0])+pi/2)%(2*pi))
    dest.with_name("crown_claws.json").write_bytes((json.dumps(ordered,indent=None).replace("]], [[","]],\n [[")+"\n").encode())
    print(dest, dest.stat().st_size,"bytes")

if __name__=="__main__":
    threshold()
    facade()
    hall()
    ossuary()
    arena()
    fixtures()
    verify()
    emit()

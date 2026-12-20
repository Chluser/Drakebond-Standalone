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
                if d < shell-1.6 and n not in (0,1,height-7,height-1):
                    if get(cx+dx,base+n,cz+dz) is None: put(cx+dx,base+n,cz+dz,AIR)
                    continue
                if n%8 in (2,3,4) and ((abs(dx)<=1 and abs(dz)>=shell-1) or (abs(dz)<=1 and abs(dx)>=shell-1)):
                    if n%8 in (2,3):
                        put(cx+dx,base+n,cz+dz,"orange_stained_glass" if max(abs(dx),abs(dz))==shell else AMBER)
                    else:
                        put(cx+dx,base+n,cz+dz,CARVED)
                    continue
                block=SMOOTH if n in (7,height-6,height-5) else stone(cx+dx,base+n,cz+dz)
                put(cx+dx,base+n,cz+dz,block)
    for k in (-1,1):
        for dx,dz in ((k*r,0),(0,k*r),(k*(r-2),k*(r-2)),(k*(r-2),-k*(r-2))):
            spike = max(2,6-abs(dx)%3)
            fill(cx+dx,cx+dx,base+height-5,base+height-4,cz+dz,cz+dz,SMOOTH)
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
    arch(5,5,0,9,1,6,1,SMOOTH)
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

# Blue copper patina marks the route. Gold is reserved for the crown and vaults.
CUT="waxed_cut_copper"
CARVED="chiseled_polished_blackstone"
PATINA="waxed_oxidized_cut_copper"
GLOW="ochre_froglight"
STEP="polished_blackstone_brick_stairs"
TOP="polished_blackstone_brick_slab:type=top"
SLAB="polished_blackstone_brick_slab:type=bottom"

def wall_eye(cx,cy,z):
    # A slit pupil with light behind the red glass and copper eyelids.
    for dx in range(-6,7):
        r=abs(dx)
        lid=3 if r<=2 else 2 if r<=4 else 1 if r==5 else 0
        for y in range(-lid,lid+1):
            frame=abs(y)==lid
            block=GOLD if frame else OBSIDIAN if dx==0 else "orange_stained_glass" if r==1 else "red_stained_glass"
            put(cx+dx,cy+y,z,block)
            if not frame: put(cx+dx,cy+y,z+1,AMBER)
        for k in (-1,1):
            put(cx+dx,cy+k*(lid+1),z,CARVED if r in (0,5) else BLACK)

def pendant(x,y,z,length,warm=False):
    fill(x,x,y-length+1,y,z,z,CHAIN)
    put(x,y-length,z,CUT if warm else GOLD)
    lantern(x,y-length-1,z,not warm,True)

def relief(z,top,design):
    # Inlaid insignia set into the backs of the arches.
    palette={'b':BLACK,'g':GOLD,'c':CUT,'s':'sea_lantern','o':GLOW,'p':PATINA,'r':RED,'a':'amethyst_block'}
    for row,line in enumerate(design):
        for i,key in enumerate(line):
            if key!=' ':
                put(i-len(line)//2,top-row,z,palette[key])

def threshold_trim():
    for k in (-1,1):
        for x in range(6,10):
            fill(k*x,k*x,-3,0,0,2,stone)
            for z in range(3): foundation(k*x,z,-4,16)
        # Layered shoulders around the arch; continuous, attached crown tips.
        for x in (9,12,16,27,32,36):
            high=21 if x in (9,12) else 12
            fill(k*x,k*x,0,high,1,2,BASALT)
            for y in (1,high-1):
                fill(k*x-1,k*x+1,y,y,1,2,SMOOTH)
                put(k*x,y,1,CARVED)
            if x!=9:
                put(k*x,high-2,0,CARVED)
                pendant(k*x,high-3,0,3,True)
        for x in (14,18,26,30,34):
            for y in range(2,12):
                put(k*x,y,3,"orange_stained_glass" if 3<=y<10 else CARVED)
                put(k*x,y,4,AMBER)
                if y in (3,9): put(k*x,y,2,"iron_bars:east=true,west=true")
                for edge in (-1,1):
                    put(k*x+edge,y,3,RED if y<10 else BLACK)
        for x in range(10):
            cap=23+int(5*(x/9)**2)+(4 if x==0 else 0)
            for y in range(22,cap+1):
                fill(k*x,k*x,y,y,2,6,BASALT if y==cap else stone)
            put(k*x,cap,2,GOLD if x%3==0 else CUT)
    wall_eye(0,20,1)
    arch(1,1,0,9,1,7,1,SMOOTH)
    arch(1,1,0,8,1,7,1,CUT)
    for x in (-5,0,5):
        fill(x,x,17,19,5,5,CHAIN)
        put(x,20,5,SMOOTH)

def pillar(k,x,z,base,top):
    # Load-bearing pier with recessed bands, splayed base and corbelled capital.
    for y in range(base,top+1):
        band=y in (base,base+3,top-2,top)
        for dx in (-1,0,1):
            for dz in (-1,0,1):
                b=SMOOTH if band else BASALT if dx*dz else BRICK
                if dx==-k and dz==0: b=CARVED if band else RED
                put(k*x+dx,y,z+dz,b)
        if y in (base,top):
            for dx,dz in ((2,0),(-2,0),(0,2),(0,-2)):
                put(k*x+dx,y,z+dz,STEP+':facing='+('west' if dx>0 else 'east' if dx<0 else 'north' if dz>0 else 'south')+(',half=top' if y==top else ''))
    for y in (base+3,top-2):
        put(k*(x-1),y,z,GOLD if y==base+3 else CUT)
    for y in range(base+5,top-3):
        put(k*(x-1),y,z,BLACK if y%3 else CARVED)

def hall():
    threshold_trim()
    # Close both gables all the way to the vault, including the side aisles.
    for z in range(8,35):
        for x in range(-23,24):
            r=abs(x)
            roof=16+round(6*(1-(r/23)**1.4))
            foundation(x,z,-3,17)
            fill(x,x,-2,-1,z,z,stone)
            edge=z in (8,34)
            f=DEEP if r>=10 else TILE
            if r<=2: f=RED if r<2 else BLACK
            if r==3: f=CUT if z%6 else CARVED
            if r in (8,19): f=SMOOTH
            if (r+abs((z-9)%8-4))==2: f=GOLD
            if r==0 and z%8==5: f=CARVED
            put(x,0,z,f)
            if r>=22:
                fill(x,x,1,roof,z,z,stone)
                for y in (1,5,12): put(x,y,z,SMOOTH)
            else:
                fill(x,x,1,roof-1,z,z,AIR)
                if edge: fill(x,x,y_arch(x,z),roof,z,z,stone)
            fill(x,x,roof,roof+2,z,z,stone)
            put(x,roof,z,RED if r in (3,11,19) else TILE)
            roof_trim(x,z,roof,23,10,6)
    for k in (-1,1):
        # Ember channels are flush with the aisle. Leave the far side of the piers dark.
        for z in range(9,34):
            for r in (7,9): put(k*r,0,z,SMOOTH)
            if z%6 in (0,1,5):
                put(k*8,0,z,'orange_stained_glass')
                put(k*8,-1,z,"magma_block")
            else: put(k*8,0,z,CARVED if z%6==3 else RED)
        for z in (10,16,22,28,32):
            pillar(k,14,z,1,15)
            # Structural ribs rise to a central ridge, with hooked copper joints.
            for r in range(0,15):
                high=15+round(6*(1-(r/14)**1.8))
                for dz in (-1,0,1):
                    fill(k*r,k*r,high-1,high+1,z+dz,z+dz,SMOOTH if dz==0 else BRICK)
                put(k*r,high-2,z,GOLD if r in (0,6,12) else CARVED if r%3==0 else RED)
            for r in range(16,23):
                fill(k*r,k*r,13,16,z,z,BRICK)
                put(k*r,12,z,CARVED if r==19 else BASALT)
        # Tall recessed clerestory, crimson glass and a dark, navigable arcade below.
        for z in range(9,34):
            for y in range(2,15):
                if z%6==4:
                    put(k*21,y,z,BASALT)
                elif abs(z%6-1)<=1 and 8<=y<=13-abs(z%6-1):
                    put(k*22,y,z,"red_stained_glass")
                    put(k*23,y,z,AMBER if y==12 else RED)
            if z%6==4: put(k*21,1,z,SMOOTH)
        for z in (13,25,31):
            pendant(k*5,21,z,12,True)
        for z in (10,16,22,28,32):
            put(k*13,12,z,GLOW)
            put(k*12,9,z,CARVED)
            lantern(k*12,8,z,True,True)
        for z in (18,20):
            put(k*21,3,z,TOP)
        put(k*22,4,19,CRY)
        for z in (13,25):
            for r in (5,6):
                put(k*r,1,z,SLAB)
                put(k*6,1,z,CARVED)
            lantern(k*6,2,z)
        fill(k*21,k*21,1,1,18,20,SMOOTH)
        put(k*21,1,19,CARVED)
        chest(k*21,2,19,"west" if k==1 else "east")
        put(k*21,1,18,CUT)
        put(k*21,1,20,CUT)
    for z in (16,28):
        fill(0,0,12,19,z,z,CHAIN)
        fill(-2,2,11,11,z,z,CUT)
        fill(0,0,11,11,z-2,z+2,CUT)
        put(0,11,z,GLOW)
        for x,dz in ((2,0),(-2,0),(0,2),(0,-2)):
            lantern(x,10,z+dz,True,True)
        pendant(0,10,z,2,True)
    arch(33,34,0,7,1,5,2,SMOOTH)
    arch(33,33,0,7,1,5,1,CUT)
    for z in (10,18,26,32):
        put(0,0,z,"orange_stained_glass")
        put(0,-1,z,AMBER)
    relief(33,21,[
        "      o      ",
        " o   coc   o ",
        " cc  crc  cc ",
        " bcoocacoocb ",
        "  cccrcrccc  ",
        "  bgggogggb  ",
        "   bbbbbbb   ",
    ])

def roof_trim(x,z,y,width,start,period):
    """Stone ribs across a slate roof. Copper seams run up to the lantern ridge."""
    r=abs(x)
    span=(z-start)%period
    put(x,y+2,z,TILE if span else SMOOTH)
    if span==0:
        put(x,y+3,z,CARVED if r%5==0 else ASH)
    elif span in (1,period-1):
        put(x,y+2,z,RED)
    if r==0:
        put(x,y+3,z,GLOW if span==0 else GOLD)
        put(x,y+4,z,SLAB if span else "orange_stained_glass")
    elif r==1:
        put(x,y+3,z,CUT)
    elif r==width:
        put(x,y+3,z,CARVED if span==0 else BRICK)
    elif abs(r-width//2)+abs(span-period//2)<=2:
        gem=abs(r-width//2)+abs(span-period//2)
        put(x,y+2,z,[GLOW,CUT,PATINA][gem])

def buttresses(wall,z0,z1,bottom,top,interval):
    for k in (-1,1):
        for z in range(z0,z1+1):
            span=(z-z0)%interval
            edge=min(span,interval-span)
            middle=abs(span-interval//2)
            # Solid foundation down to natural terrain, with a projecting foot
            # and progressively shallower steps under the cornice.
            depth=4 if edge==0 else 3 if edge==1 else 1
            for dx in range(1,depth+1):
                x=k*(wall+dx)
                foundation(x,z,bottom-1,21)
                cap=top-max(0,dx-1)*3
                fill(x,x,bottom,cap,z,z,stone)
                for y in range(bottom,cap+1):
                    if y in (bottom+2,bottom+4,cap-1):
                        put(x,y,z,SMOOTH)
                    elif dx>1:
                        put(x,y,z,BASALT if edge==0 else BLACK)
                put(x,cap,z,CARVED if not edge else ASH)
                if dx>1: put(x,cap+1,z,CUT if edge==0 else SLAB)
            x=k*(wall+1)
            if middle<=1:
                # Tall slit windows share the interior's warm/cool colour split.
                for y in range(bottom+6,top-3-middle):
                    put(k*wall,y,z,AMBER if y>=top-6 or y==bottom+6 else RED)
                    put(x,y,z,'orange_stained_glass' if middle==0 else 'red_stained_glass')
                put(x,top-3-middle,z,GOLD)
                put(x,bottom+5,z,CARVED)
            put(x,top-2,z,RED)
            put(x,top,z,CARVED)
            if edge==0:
                fill(x,x,top+1,top+3,z,z,BASALT)
                put(x,top+4,z,GOLD)
                put(x,top+5,z,"lightning_rod:facing=up")

def y_arch(x,z):
    rad=8 if z==8 else 7
    return (7 if z==8 else 5)+round(max(0,rad**2-x*x)**.5) if abs(x)<rad else 1

def crypt_floor(z):
    if z<=36: return 0
    if z<54: return max(-8,-((z-35)//2))
    if z<=60: return -8
    return min(-5,-8+(z-60)//2)

def ossuary():
    # A continuous barrel vault encloses the crypt. The entire descending
    # staircase is supported down to the crypt floor. No open terrain behind it.
    for z in range(35,68):
        for x in range(-33,34):
            r=abs(x)
            roof=7+round(8*(1-(min(30,r)/30)**1.5))
            foundation(x,z,-12,14)
            fill(x,x,-11,-9,z,z,stone)
            f=TILE if r<12 else DEEP
            if r in (10,18,29) or z in (38,54,65): f=SMOOTH
            if r in (11,28) and z%4==0: f=CARVED
            put(x,-8,z,f)
            fill(x,x,-7,roof-1,z,z,AIR)
            if r>=31 or z in (35,36,66,67):
                start=-7 if r>6 else (y_arch(x,34) if z<40 else 6)
                fill(x,x,start,roof,z,z,stone)
                for y in (-7,-4,2,6):
                    if y>=start: put(x,y,z,SMOOTH)
            fill(x,x,roof,roof+2,z,z,stone)
            put(x,roof,z,TILE)
            roof_trim(x,z,roof,33,35,8)
    path(35,67,5,crypt_floor)
    for z in range(35,68):
        h=crypt_floor(z)
        for k in (-1,1):
            fill(k*5,k*5,-8,h-1,z,z,BRICK)
            if h>-7:
                fill(k*6,k*6,-8,h,z,z,SMOOTH)
                put(k*6,h+1,z,SLAB)
            if h==crypt_floor(z-1)==crypt_floor(z+1):
                for r in (-3,3): put(r,h,z,CUT if z%2 else CARVED)
            if z in (38,44,50,62,66):
                fill(k*6,k*6,-8,h+1,z,z,CARVED)
                lantern(k*6,h+2,z,True)
            if z in (53,57,60):
                put(k*4,h,z,"light_blue_stained_glass")
                put(k*4,h-1,z,"sea_lantern")
    # Two arcades of vertebrae grow into the masonry. Successive sections
    # overlap vertically, so there are no floating bone fragments.
    for k in (-1,1):
        for z in (39,46,54,62,65):
            pillar(k,14,z,-7,12)
            for r in range(15,32):
                y=5+round(3*sin(pi*(r-15)/16))
                fill(k*r,k*r,y,y+2,z,z,BRICK)
                put(k*r,y-1,z,CARVED if r%4==0 else RED)
            for r in range(14,-1,-1):
                y=5+round(7*(1-(r/14)**2))
                fill(k*r,k*r,y,y+1,z,z,BONE+(':axis=x' if r<10 else ':axis=y'))
                put(k*r,y+2,z,BASALT)
                if r%4==0: put(k*r,y-1,z,CUT)
        for z in (41,48,55,62):
            for r in range(23,16,-1):
                y=-5+round(9*sin((23-r)*pi/14))
                low=-7 if r==23 else -5+round(9*sin((22-r)*pi/14))
                fill(k*r,k*r,low,y+1,z,z,BONE+(':axis=x' if r<=19 else ':axis=y'))
            for dz in (-1,1):
                put(k*23,-7,z+dz,RED)
                put(k*23,-6,z+dz,CARVED)
        for z in range(37,66):
            if z%4==1:
                fill(k*30,k*30,-7,6,z,z,BASALT)
                put(k*30,-4,z,CUT)
            elif z%4==3:
                for y in (-5,-2,1):
                    put(k*31,y,z,CARVED)
                    put(k*31,y-1,z,RED)
                    put(k*31,y+1,z,BLACK)
            for y in (-7,4): put(k*31,y,z,SMOOTH)
        for z in (43,62):
            x=k*27
            fill(x-1,x+1,-7,-7,z-1,z+1,SMOOTH)
            put(x,-7,z,CUT)
            chest(x,-6,z,"west" if k==1 else "east")
            for dz in (-2,2):
                fill(x+k,x+k,-7,-5,z+dz,z+dz,CARVED)
                put(x+k,-4,z+dz,BONE)
            lantern(x,-6,z-1)
        for z in (42,49,57,64):
            pendant(k*4,15,z,11,True)
        for z in (39,46,54,62,65):
            put(k*12,1,z,CARVED)
            lantern(k*12,0,z,True,True)
            put(k*13,5,z,'sea_lantern')
        for z in (41,48,55,62):
            put(k*19,3,z,CRY)
            put(k*23,-4,z,CRY)
        for z in (43,54,62):
            put(k*30,1,z,CARVED)
            lantern(k*30,0,z,True,True)
            put(k*31,3,z,'sea_lantern')
        for z in (41,51,60):
            for y in (0,1,2): put(k*14,y,z,"cobweb")
            fill(k*14,k*14,3,13,z,z,CHAIN)
    # A lit keystone frames the last landing.
    arch(65,66,0,6,-6,0,2,SMOOTH)
    arch(65,65,0,6,-6,0,1,GOLD)
    relief(65,13,[
        "     g     ",
        "p   gsg   p",
        "gsg gag gsg",
        " psggsggsp ",
        "   pgagp   ",
        "     g     ",
    ])
    buttresses(23,10,34,-3,18,6)
    buttresses(33,35,67,-9,10,8)
    # Tie the two different widths together across the exposed end faces.
    for k in (-1,1):
        for r in range(24,34):
            for z in (35,67):
                for y in range(-7,8):
                    if r in (24,27,32): put(k*r,y,z,BASALT)
                    elif y in (0,6): put(k*r,y,z,CARVED)
                    elif y==4 and r in (25,29,30): put(k*r,y,z,AMBER)
                    elif 1<=y<=5: put(k*r,y,z,RED)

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
                    b=SMOOTH if y in (-3,0,9,h) else stone(x,y,z)
                    # Fluted pilasters and ember slits give a rhythm to the inner wall.
                    panel=abs(sin(18*theta))
                    if y==h-1: b=CARVED
                    elif y in (-2,8): b=RED
                    elif y==1: b=CUT if panel<.43 else BLACK
                    elif panel<.23: b=BASALT
                    elif panel<.43 and 1<y<8: b=CARVED if y in (2,7) else RED
                    elif panel>.977 and 2<y<7: b=GLOW if y in (4,5) else CUT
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
    # A continuous collar joins the crypt to the arena throat.
    for z in range(68,76):
        for k in (-1,1):
            for r in range(6,9):
                fill(k*r,k*r,-10,-5,z,z,BRICK)
                if z<=72: fill(k*r,k*r,-4,9,z,z,AIR)
                put(k*r,-4,z,SLAB)
            if z<=71:
                fill(min(k*8,k*10),max(k*8,k*10),-8,6,z,z,stone)
        if z<=71:
            fill(-9,9,7,9,z,z,BRICK)
            for x in (-5,0,5): put(x,7,z,RED if x else CARVED)
    # The central circle stays flush. Ember veins and four directional
    # diamond motifs meet the eye without obstructing the Mother's landing.
    for x in range(-32,33):
        for dz in range(-25,26):
            d=hypot(x/46,dz/36)
            if d>=.71: continue
            r=abs(x); h=abs(dz)
            tile=None
            if .56<d<.59: tile=CUT
            if .46<d<.49: tile=BLACK
            if .315<d<.35: tile=RED
            if d>.31 and (r==2 or h==2) and min(r,h)<=2: tile=CARVED if (r+h)%3==0 else RED
            if d>.32 and abs(r*4-h*5)<=2: tile=GOLD
            lens=r/14+(h/7)**1.5
            if lens<=1.17: tile=GOLD if lens>1.0 else OBSIDIAN
            if lens<.87: tile=BLACK
            if r<=6 and r+h<=6: tile=CUT if r+h>=5 else "amethyst_block"
            if r<=1 and h<=5-r: tile=CRY if r==1 else OBSIDIAN
            if r==0 and h<2: tile=GLOW
            if tile: put(x,-6,105+dz,tile)
    for k in (-1,1):
        for x,z in ((k*22,105),(0,105+k*17)):
            for dx in range(-3,4):
                for dz in range(-3,4):
                    ring=abs(dx)+abs(dz)
                    if ring<=3: put(x+dx,-6,z+dz,[GLOW, CARVED, RED, CUT][ring])
    # Decorated shrines with inward-facing stairs and unobstructed lids.
    for x,z in VAULTS: vault(x,z)
    for k in (-1,1):
        # Paired lamps either side of the egg. The pole and steps stay clear.
        for r,dz in ((5,2),(8,-2)):
            x,z=k*r,123+dz
            fill(x,x,-6,-2,z,z,SMOOTH)
            put(x,-1,z,CARVED)
            put(x,0,z,GOLD)
            lantern(x,1,z,True)
        for z in range(117,121):
            r=3*k
            y=max(j for j in range(-6,0) if get(r,j,z)!=AIR)
            if 'stairs' not in get(r,y,z): put(r,y,z,CUT)
    for x in (-2,2):
        for z in (121,125): put(x,-2,z,GOLD)

# Six embedded cages: the aisle-facing stones of two load-bearing piers
# in each hall, and a recessed stone on each of the deep outer walls.
SPAWNERS={
    (-13,2,16):'zombie', (13,2,28):'skeleton',
    (13,-6,46):'spider', (-13,-6,62):'stray',
    (-31,-6,54):'cave_spider', (31,-6,54):'wither_skeleton',
}
VAULTS=[(k*x,z) for k in (-1,1) for x,z in ((25,92),(32,105),(25,116),(17,124))]

def vault(x,z):
    k=1 if x>0 else -1
    # The pair flanking the egg faces north, down the central aisle.
    by_egg = z == 124
    face = "north" if by_egg else ("west" if k>0 else "east")
    rise = "south" if by_egg else ("east" if k>0 else "west")
    def p(depth,y,side,block):
        if by_egg:
            put(x+side,y,z+depth,block)
        else:
            put(x+k*depth,y,z+side,block)
    for depth in range(-2,3):
        for dz in range(-3,4):
            if abs(dz)==3 and depth<0: continue
            p(depth,-6,dz,BRICK)
            p(depth,-5,dz,STEP+":facing="+rise
              if depth==-2 else CUT if abs(dz)==3 or depth==2 else SMOOTH)
    for dz in range(-2,3):
        height=2-abs(dz)
        for y in range(-4,height+1):
            p(2,y,dz,BASALT if abs(dz)==2 else RED)
        p(2,height,dz,CUT)
        p(2,height+1,dz,SLAB)
        p(0,-4,dz,CARVED if dz else GILD)
    p(1,-2,0,GLOW if z in (92,116) else 'sea_lantern')
    p(1,-1,0,GOLD if z in (92,116) else 'amethyst_block')
    p(1,0,0,CARVED)
    p(1,1,0,TOP)
    for end in (-1,1):
        for y in range(-4,1):
            p(1,y,2*end,BASALT if y<-1 else GOLD if y==-1 else CARVED)
        p(1,1,end*2,SOUL+":hanging=false")
        p(0,-3,end*2,CUT)
        p(0,-2,end*2,SLAB)
        side_face = ("east" if end==1 else "west") if by_egg else ("south" if end==1 else "north")
        p(0,-3,end,STEP+":facing="+side_face)
        p(-1,-4,end*2,SLAB)
    chest(x,-3,z,face)

def fixtures():
    for (x,y,z),species in SPAWNERS.items():
        assert get(x,y,z) not in (AIR,None), (x,y,z)
        k=1 if x>0 else -1
        put(x,y,z,"spawner:"+species)
        put(x,y-1,z,CARVED)
        put(x,y+1,z,CARVED)
        for dz in (-1,1):
            put(x,y,z+dz,RED)
            put(x,y+1,z+dz,SMOOTH)
        # Keep a clear front even at the edge of a buttress.
        fill(x-k,x-k,y-1,y+1,z,z,AIR)

def verify():
    assert len(CLAWS)==10
    for claw in CLAWS:
        x,y,z=claw[0]
        assert get(x,y,z)=="lava"
        for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
            assert get(x+dx,y+dy,z+dz)==BASALT
        assert all(get(x,h,z)==AIR for h in range(1,y-3))
    # Traverse the walking layer. Require room for feet and head at each
    # step, including the side aisles and the approaches to the eight vaults.
    reachable={(0,1,1)}
    pending=list(reachable)
    while pending:
        x,y,z=pending.pop()
        for u,w in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            for v in (y,y-1,y+1):
                if (u,v,w) in reachable: continue
                if get(u,v-1,w) in (None,AIR) or get(u,v,w)!=AIR or get(u,v+1,w)!=AIR: continue
                reachable.add((u,v,w))
                pending.append((u,v,w))
    assert (0,-5,105) in reachable and any(abs(x)<=1 and z==120 for x,y,z in reachable)
    placed=Counter(v.split(':')[0] for col in C.values() for v in col.values())
    assert placed["chest"]==6+len(VAULTS), placed
    assert placed["spawner"] == len(SPAWNERS) == 6, placed
    assert not any("egg" in b for b in placed)
    for x,y,z in SPAWNERS:
        assert get(x,y,z)=="spawner:"+SPAWNERS[x,y,z]
        assert get(x,y-1,z) not in (None,AIR)
        assert any(get(x,w,z) not in (None,AIR) for w in range(y+3,23)), (x,y,z)
        assert (get(x-(1 if x>0 else -1),y,z) in (None,AIR)), (x,y,z)
    for (x,z),col in C.items():
        for y,b in col.items():
            if b.startswith(("lantern:","soul_lantern:")):
                assert get(x,y+(1 if "hanging=true" in b else -1),z) not in (None,AIR), (x,y,z)
            if b.startswith("chest:"):
                dx,dz={'north':(0,-1),'east':(1,0),'west':(-1,0)}[b.split('facing=')[1]]
                assert any((x+dx,v,z+dz) in reachable for v in range(y-1,y+2)), (x,y,z)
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

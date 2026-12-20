#!/usr/bin/env python3
"""Original hand-authored procedural pixel materials. No upstream pixel inputs."""
from uv_layout import *
from PIL import Image
import argparse
from math import *
from pathlib import Path
C=lambda s:tuple(bytes.fromhex(s))
def pal(s):return tuple(C(a) for a in s.split())
DESIGN = {
 # hide (five ramps), wing (five ramps), eyes/emissive, claw/horn, riding tack, unique pattern
 'ghost':('242c47 3d536e 668aa0 99c8d0 d3f1ed','304361 4c6a85 658fa8 8dc9c9 c4f4e3','90f1e7','e3fff3','963fba 2b354e 645c87 aab9bc','requiem'),
 'fire':('181b20 292d35 43454f 69636a a49d9b','3c171d 682128 a43a2d d95e33 fdb252','ff5e27','ffe194','a5211f 321e21 68443b ef9951','cinderglass'),
 'aether':('373b61 536785 8699a9 bfc7bb f5e9be','52668b 6589a0 a5c2c7 d2dfc9 fbebbe','ffdd80','ffffde','384770 4e5271 8792a3 e1bc65','updraft'),
 'end':('1b152d 2e2144 503267 765195 b48ccc','211a32 382a54 754185 9b67a9 e5aeef','c58bff','f1c7ff','452653 222039 654f9b bf8fdb','event_horizon'),
 'forest':('222b1e 354631 56693d 829356 b9b367','25352b 36523a 5e7942 8a9b50 d1bf6d','bee465','fff0b0','405b40 3c3230 74624b cea356','bracken'),
 'ice':('203b60 3b6389 609cc4 98d4e9 defaff','3e739e 5da5c5 7bc9dd a8e5ee e3f7ff','87d7ff','e4ffff','3e7d99 253e58 6682a1 bddef2','rime'),
 'nether':('2f1724 4c2632 713b45 9e5757 d1906e','391f32 5b2938 8b3748 b95353 dc8c69','ff424e','ffd0a3','7d3440 35252b 805450 d9ad77','rosenether'),
 'water':('173746 235568 357c82 5fa39e a7d5ae','1a4b63 286984 4596a3 70bdb5 bfe6cd','70e7c2','e6f4cf','294956 25384a 527784 bdc38c','tidepool'),
}
def mix(a,b,q):
    return tuple(round(x+(y-x)*max(0,min(1,q))) for x,y in zip(a,b))
def tone(c,k):
    return tuple(max(0,min(255,round(a*k))) for a in c)
def hashp(a,b,c=0):
    return ((a*73856093)^(b*19349663)^(c*83492791))&0x7fffffff
def sq(x): return x*x
def r4(f):return int(max(0,min(4,f)))
def rgb_from_design(k):
    s,m,e,h,g,n=DESIGN[k]
    return pal(s),pal(m),C(e),C(h),pal(g),n
def atlas_coord(i,j,face,box):
    w,h,d=box.size
    if face in ('up','down'): return (i+.5,h if face=='up' else 0,d-j-.5)
    if face=='north': return (i+.5,j+.5,0)
    if face=='south':return (w-i-.5,j+.5,d)
    if face=='west':return (0,j+.5,d-i-.5)
    return (w,j+.5,i+.5)
def scale_glyph(name,s,t,mat,face):
    """Textile/scale facet authored in local coordinates; a value and an emissive accent."""
    a=int(s); b=int(t); coarse=hashp(a//8,b//6,17); glow=False
    if name=='cinderglass':
        row=b//7; sh=(a+(row%2)*5)%11; sy=b%7
        rim=sh in (0,10) or (sh in (1,9) and sy in (0,6))
        corner=sy==0 or sy==6
        vein=(rim or corner) and (sin(a*.43+b*.16)+cos(b*.73-a*.14)>.27)
        if vein:return (0,True)
        val=3 if (sy in (1,2) and 2<sh<9) else 2 if not rim else 0
        if not corner and not rim and (coarse%11==0): val-=1
        return (val,False)
    if name=='requiem':
        row=b//9; px=(a+row*4)%13-6; py=b%9-4
        arc=abs(py-(2.1-.09*px*px))<=.55; seam=py==-4 and abs(px)<5
        mark=arc and coarse%8 in (2,4) and abs(px)<4
        return (3 if arc or seam else 2 if py<2 else 1,mark)
    if name=='updraft':
        row=b//8; px=(a+(row%2)*4)%9-4; py=b%8
        rib=abs(px)==0 or py==(7-abs(px)); shade=3 if py<=2 else 2
        return (4 if rib and py<6 else 1 if py>=6 else shade, bool(rib and px==0 and py==1 and coarse%3==0))
    if name=='event_horizon':
        px=(a+(b//9)*3)%13-6; py=b%9-4
        glyph=abs(px)+abs(py)==3 or px==0==py
        tile=1 if (a//13+b//9)%3==0 else 2
        return (4 if glyph and coarse%4==0 else tile+(abs(px)>4), bool(glyph and coarse%9==2))
    if name=='bracken':
        row=a//7; px=a%7; py=(b+4*(row%2))%11-5
        vein=(px==1 or abs(py)==px-2) and py<3
        return (4 if vein else 3 if (abs(py)+px)<7 else 1 if px>5 else 2,
                bool(vein and coarse%15==3 and py==0))
    if name=='rime':
        px=(a+(b//8)*4)%11;py=b%8
        line=(px+2*py)%9<=1 or (px-py)%13==0
        tip=px+py>11
        return (4 if line else 3 if tip else 2 if px>3 else 1,bool(line and coarse%17==1))
    if name=='rosenether':
        px=(a+2*b)%14;py=b%10
        rib=px in (0,1,2); gran=(b+a//4)%4
        glow=rib and py in (3,4) and (a//5+b//8)%4==2
        return (0 if px>=12 else 4 if px==2 else 1 if gran==0 else 2+(rib),glow)
    if name=='tidepool':
        row=b//5; px=(a+3*(row%2))%7-3;py=b%5
        rim=abs(py-int(4-px*px/3))<=0; tide=sin(.22*a+.31*b)>.68
        return (4 if tide and rim else 3 if rim else 1 if py==4 else 2,
                bool(rim and tide and coarse%7==5))
    raise ValueError(name)
def armour(box,face,x,y,z,breed):
    P,W,E,H,T,name=rgb_from_design(breed)
    m=box.material; w,h,d=box.size
    s,t=(z,x) if face in ('up','down') else ((z,y) if face in ('west','east') else (x,y))
    val,em=scale_glyph(name,s,t,m,face)
    c=P[r4(val)]; g=(0,0,0,0)
    if m.startswith('fire_'):
        # Obsidian sockets and dorsum, tiger-eye growth rings, amber blade, pale hot tips.
        band=m[5:]; k=int(z); top=face=='down'
        if breed!='fire':
            # Six material stations per breed: socket, dark ring, shaft, bright ridge, tip and nail.
            stops={
                'ghost':('324353','496072','758f9c','b1d5d9','e9fff0','cfddd8'),
                'aether':('665043','92724b','c69a55','f0cb75','fff2b1','f9e7bc'),
                'end':('332745','4c385f','755491','ae89c8','ebc5fc','bba6ca'),
                'forest':('483c2c','735337','906c46','c4a06a','e7c68c','cfb182'),
                'ice':('365e76','548399','82b3bf','b7dce0','e8ffff','cde9e9'),
                'nether':('482c32','674540','8d685a','b5967a','d9c4a2','c8ac92'),
                'water':('234e57','396871','609698','97c3b9','cde6d1','aad8c5')
            }
            R=list(map(C,stops[breed]))
            if band=='socket':col=[R[0],R[1],R[2],R[0],R[1],R[1]][min(k,5)]
            elif band=='shaft':col=[R[1],R[2],R[2],R[1],R[2],R[2],R[3]][min(k,6)]
            elif band=='blade':col=[R[2],R[3],R[2],R[3],R[4]][min(k,4)]
            elif band=='point':col=R[4]
            elif band=='brow':col=[P[1],P[2],R[1],P[1],P[2],R[2],R[1]][min(k,6)]
            elif band.endswith('pad') or band=='digit':
                col=P[2] if int(z)%4 in (0,1) else P[1]
                if top and int(z)%4==1:col=P[3]
                if band=='digit' and k==0:col=R[1]
            elif band=='nail':col=[R[5],R[3],R[2]][min(k,2)]
            else:col=R[4] if z<1.6 else R[5]
            shade={'down':1.06,'up':.80,'east':.92,'west':.97,'north':1.03,'south':1.0}[face]
            emit=band=='blade' and k==1 and face in ('down','east','west') and breed in ('end','ghost','ice','nether')
            return (*tone(col,shade),255),((*mix(col,E,.35),95) if emit else (0,0,0,0))
        if band=='socket': col=pal('38353d 65545a 9b6b52 5b4341 915d48 4c4349')[min(k,5)]
        elif band=='shaft': col=pal('674b45 8f6049 b56e4d 6c4d48 97604a bb774d c58450')[min(k,6)]
        elif band=='blade': col=pal('b77747 d89050 b9804e e3a45e f5c27b')[min(k,4)]
        elif band=='point': col=pal('e4a95c f3c783 fddda1')[min(k,2)]
        elif band=='brow': col=pal('473b40 685155 865e52 5a4648 755047 674b49 9e6551')[min(k,6)]
        elif band.endswith('pad') or band in ('digit','heel'):
            col=P[2] if int(z)%4 in (0,1) else P[1]
            if top and int(z)%4==1:col=P[3]
            if band=='digit' and k==0:col=C('80594b')
        elif band=='nail':col=pal('e6af79 c08a66 987055')[min(k,2)]
        else:col=C('f3d09b') if z<1.6 else C('d7a975')
        shade={'down':1.06,'up':.80,'east':.92,'west':.97,'north':1.03,'south':1.0}[face]
        return (*tone(col,shade),255),(0,0,0,0)
    if m in ('foot','toe'):
        if (m=='toe' and z<=d*.44) or (m=='foot' and z<d*.23 and not props(breed)['fire_details']):
            c=mix(P[1],H,.69+(.24 if face=='down' else .04))
        else: c=mix(c,P[0],.18)
    if m in ('bone','horn'):
        f=(z/d if d>=w else x/w)
        span=max(w,d)
        if m=='horn':
            c=mix(P[1],H,.38+.56*sin(pi*min(1.0,f)/2)**2)
            if int(f*span)%4==1: c=tone(c,.79)
            if breed=='fire': c=mix(C('5d4946'),C('ff953f'),max(0,f-.17)*1.1)
            if breed=='ice': c=mix(P[2],H,.71 if (int(z)+int(x))%5!=0 else .2)
            if breed=='nether': c=mix(C('89605b'),H,.75 if f>.20 else .22)
        else:
            c=mix(P[1],P[3],.47+(.21 if int(f*span)%8<3 else 0))
            if breed=='fire': c=mix(P[1],W[3],.36 if int(f*span)%10 in (0,1) else .08)
    if m in ('neck','tail') and face in ('down','up'):
        if face=='down' and abs(x-w*.5)<1:
            c=P[3]
        elif face=='up': c=mix(c,P[3],.33)
    if m=='body':
        if y>=h*.72 or face=='up':
            # Raised belly scutes, spaced along the spine and continued onto the flank.
            c=mix(c,P[3],.28)
            if int(z)%7 in (0,1):c=mix(c,P[0],.36)
        if face=='down' and abs(x-w*.5)<3:
            c=mix(c,P[3],.28)
            if int(z)%8 in (1,2):c=P[0]
        if face in ('east','west') and abs(y-(8+.07*z+1.6*sin(z/12)))<1:
            c=mix(c,P[3],.31)
    if m=='muzzle':
        c=mix(c,P[1],.35)
        if face in ('east','west') and int(y)==4:c=P[0]
    if m=='jaw':
        c=mix(c,P[3],.20)
        if face not in ('down','up') and y<1 and int(s)%4==1:c=H
    if m=='nostril':c=P[0]
    if em and m in ('body','neck','tail','head','leg','bone'):
        mild=breed in ('forest','aether','water','ice')
        glow=mix(c,E,.58 if mild else .82)
        c=mix(c,E,.21 if mild else .40)
        g=(*glow,146 if mild else 211)
    if face=='up': c=tone(c,.88)
    if m=='head':
        if face in ('west','east'):
            # Slit pupil inset in a raised 7×4 eye socket facing the snout.
            ix=int(z); iy=int(y)
            if 1<=ix<=9 and 3<=iy<=7 and not (ix in (1,9) and iy in (3,7)):
                c=P[0] if iy in (3,7) or ix in (1,9) else mix(P[1],E,.36)
            if 2<=ix<=8 and (iy==5 or (iy in (4,6) and 3<=ix<=7)):
                pupil=ix in (4,5) and iy!=4
                c=P[0] if pupil else mix(E,H,.73 if (ix,iy)==(3,4) else .23)
                g=(0,0,0,0) if pupil else (*c,246)
        if face=='north' and y>=h*.64:c=mix(c,P[1],.3)
    return (*c,255),g
def membrane(box,face,x,y,z,breed):
    P,W,E,H,T,name=rgb_from_design(breed)
    w,h,d=box.size
    span=1-x/w; trail=z/d     # length from finger pivot and depth away from leading bone
    phi=atan2((z/d)*d,w*span)
    radius=hypot(w*span,z)/w
    wave=.5+.5*sin(2.4*pi*span-.9*pi*trail)
    if box.name=='arm_membrane':
        silhouette=(trail<=.72+.21*span-.17*sin(pi*span)**2 and span<.976)
        edge= min(.72+.21*span-.17*sin(pi*span)**2-trail,.976-span)
    else:
        end=.979-.093*sin(min(phi*pi/(.94 if box.name=='finger_membrane' else .95),pi))**2
        silhouette=(radius<end and trail<min(.969,(w*span*.96+2)/d))
        edge=min(end-radius,(w*span*.96+2)/d-trail,.969-trail)
    if not silhouette or x<1 or (box.name!='arm_membrane' and x>=w-.35):
        return (0,0,0,0),(0,0,0,0)
    dist=z
    near=trail<.07 or edge<.035
    point=sin((span*2.9+trail*.8)*pi)
    scallop=sin((span*2.0-trail*1.1)*pi)
    glow=False; mark=False
    if name=='requiem':
        # Repeated original six-stroke curls, enclosed glyph knots and flowing wave bands.
        u=(span*2.15+.13)%1-.5;v=(trail*1.48-.13)%1-.5
        angle=atan2(v,u); k=hypot(u,v)
        curl=abs(k-(.22+.055*sin(angle*.7)))<.025 and -2.72<angle<2.32
        eye=(u+.11)**2+(v-.03)**2<.0019
        mark=curl or eye or abs(trail-(.48+.12*sin(span*pi*2)))<.023
        glow=eye or (curl and angle>1.3)
        f=1+int((span*.42+trail*.38+wave*.15)*3.2)
    elif name=='cinderglass':
        flow=abs(sin(span*11.3+trail*7.3+.38*sin(trail*13.9)))
        branch=abs(sin(span*21.5-trail*9.5+sin(trail*6)))
        mark=flow<.12 or (branch<.13 and flow<.54)
        glow=flow<.085 and (wave>.65 or trail<.54)
        f=1+int((trail*.32+span*.43+wave*.24)*3.1)
    elif name=='updraft':
        mark=abs(sin(pi*(trail*3.2+span*.45-.3*sin(span*3))))<.12
        glow=mark and trail>.41 and wave>.82
        f=2+int(wave*2.2)
    elif name=='event_horizon':
        u=(span*1.95)%1-.5;v=(trail*1.26)%1-.5
        r=hypot(u,v)
        mark=abs(r-.28)<.025 or abs(r-.16)<.016
        glow=(u*u+v*v<.006 or (mark and abs(u)<.045 and v>0))
        f=1+int((trail*.54+abs(scallop)*.40)*3)
    elif name=='bracken':
        u=span-.53;v=trail-.49
        mark=abs(v-(.52*abs(u)-.06))<.035 or abs(v+.30*sin(u*8))<.023
        glow=mark and span>.7 and trail>.35 and wave>.88
        f=1+int((trail*.48+wave*.4)*3.0)
    elif name=='rime':
        j=sin(18*span+14*trail)
        k=sin(24*span-13*trail)
        mark=abs(j)<.18 or abs(k)<.13
        glow=abs(j)<.095 and abs(k)<.44
        f=2+int((wave*.55+trail*.35)*2.1)
    elif name=='rosenether':
        mark=abs(sin(22*trail+span*7))<.20
        glow=mark and span>.21 and trail>.57 and scallop>.72
        f=1+int((abs(scallop)*.54+trail*.38)*3.3)
    else: # tidepool
        mark=abs(sin(20*span+trail*5+.72*sin(trail*9)))<.14
        glow=mark and span>.44 and wave>.71
        f=1+int((abs(point)*.48+trail*.48)*3.15)
    c=W[r4(f)]
    if near:c=mix(c,W[0],.49 if trail<.07 else .33)
    if mark:c=mix(c,W[4],.52 if breed in ('ghost','aether','water','ice') else .32)
    if glow:c=mix(c,E,.51 if breed!='ghost' else .41)
    if face=='down':c=tone(c,.91) # underside, UV is separate
    if breed=='ice':
        a=190 if mark else 157+6*r4(f)
        return (0,0,0,0),(*c,a)
    if breed=='ghost':
        return (0,0,0,0),(*c,250 if glow else 253)
    return (*c,255),(*mix(c,E,.5),155 if glow else 0)
def saddle(box,face,x,y,z,breed):
    if box.name!='body':return (0,0,0,0)
    P,W,E,H,T,name=rgb_from_design(breed)
    accent,leather,strap,metal=T
    rx=abs(x-12)
    if face=='down' and 8<=z<34 and rx<8:
        trim=z<10 or z>=32 or rx>=6.5
        c=strap if not trim else accent
        if not trim and (int(z)+int(x)*2)%7==1:c=mix(c,metal,.23)
        if name in ('requiem','event_horizon','rime'):
            if abs(rx-abs(z-20)*.4)<.8 and rx<5: c=metal
        elif (rx<2 and int(z)%7<3) or (rx<5 and z>=11 and z<13):c=metal
        return (*c,255)
    band=(10<=z<13 or 29<=z<32)
    if band and face in ('down','up','east','west'):
        c=leather if int(z) in (10,29) else strap
        if face in ('east','west') and 7<=y<13:
            c=metal if int(y) in (7,12) or int(z) in (10,29) else leather
        return (*c,255)
    return (0,0,0,0)
def paint(breed,out):
    dst=out/breed
    dst.mkdir(parents=True,exist_ok=True)
    im={k:Image.new('RGBA',(SIZE,SIZE)) for k in ('body','glow','saddle')}
    pix={k:v.load() for k,v in im.items()}
    for box in boxes(breed).values():
        for face,(u,v,x2,y2) in box.faces().items():
            for j in range(y2-v):
                for i in range(x2-u):
                    ax,ay=u+i,v+j
                    if not (0<=ax<SIZE and 0<=ay<SIZE):continue
                    xyz=atlas_coord(i,j,face,box)
                    if box.material=='membrane':
                        q,g=membrane(box,face,*xyz,breed)
                        # Upper/lower membrane rectangles only. Atlas cells outside authored
                        # membrane profiles remain transparent, not sampled from any PNG.
                    else:q,g=armour(box,face,*xyz,breed)
                    pix['body'][ax,ay]=q
                    pix['glow'][ax,ay]=g if g[3] else (0,0,0,0)
                    r=saddle(box,face,*xyz,breed)
                    if r[3]:pix['saddle'][ax,ay]=r
    for k,i in im.items():i.save(dst/(k+'.png'),optimize=True)
def dissolve(out):
    # Shared for all breeds; our authored membrane coverage prevents rectangular flashes.
    im=Image.new('RGBA',(SIZE,SIZE))
    p=im.load()
    covered=set()
    for breed in ('fire','ghost','water'):
        for box in boxes(breed).values():
            for face,(u,v,x2,y2) in box.faces().items():
                for j in range(y2-v):
                    for i in range(x2-u):
                        x,y=u+i,v+j
                        if not (0<=x<SIZE and 0<=y<SIZE):continue
                        if box.material=='membrane':
                            q,g=membrane(box,face,*atlas_coord(i,j,face,box),'ghost')
                            if not g[3]:continue
                        covered.add((x,y))
    for x,y in covered:
        h=hashp(x//5,y//5,131); n=hashp(x,y,121)
        metal=mix(C('7e75a2'),C('f7e6bf'),((h>>3)&255)/255)
        p[x,y]=(*metal,42+((h+(n>>11))%207))
    im.save(out/'dissolve.png',optimize=True)
def main():
    a=argparse.ArgumentParser()
    a.add_argument('--breeds',nargs='+',choices=BREEDS,default=BREEDS)
    a.add_argument('--out',type=Path,default=ASSETS/'textures/entity/dragon')
    a.add_argument('--layout',type=Path)
    p=a.parse_args()
    prove_java()
    for k in p.breeds:paint(k,p.out)
    if set(p.breeds)==set(BREEDS):dissolve(p.out)
    if p.layout:p.layout.write_text(json.dumps(uv_inventory(),indent=2)+'\n')
if __name__=='__main__':main()


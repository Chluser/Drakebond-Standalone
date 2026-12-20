#!/usr/bin/env python3
"""The Black Crown Mother-atlas authoring source; geometry inputs only."""
from argparse import ArgumentParser
from pathlib import Path
from math import sin, cos, pi
from PIL import Image
from paint_atlas import atlas_coord, membrane, tone, mix, hashp
from uv_layout import ASSETS, SIZE, boxes, prove_java

def ramp(s): return tuple(tuple(bytes.fromhex(c)) for c in s.split())
HIDE=ramp('151521 282639 494457 696276 8b8191')
GILT=ramp('513326 795038 a77542 d3a761 f2d18a')
ASH=ramp('211a25 462937 633945 8e5152 b8755c')
CINDER=ramp('a74329 d47031 ff9f42 ffd980')
EMPTY=(0,0,0,0)
L={'down':1.06,'up':.79,'west':.94,'east':.94,'north':1.03,'south':.93}

def paint_texel(box,face,x,y,z):
    w,h,d=box.size; m=box.material
    p,q=(z,y) if face in ('east','west') else ((x,z) if face in ('down','up') else (x,y))
    i,j=int(p),int(q)
    n=hashp(i,j,84)%7
    if m=='membrane':
        silhouette,_=membrane(box,face,x,y,z,'fire')
        if not silhouette[3]: return EMPTY,EMPTY
        u=1-x/w; v=z/d
        # Serrated gilded bands on a smoked garnet membrane. Veins branch
        # into each finger rather than laying a uniform emissive sheet.
        ray=abs(sin(pi*(4.8*v+1.25*u+.2*sin(9*u))))
        ribbon=abs(v-(.52-.31*u+.097*sin(u*8.6)))
        trim=v<.066 or (ribbon<.017 and u>.21)
        c=mix(ASH[2],ASH[3],.48+.38*cos(13*u-11*v))
        c=mix(c,ASH[0],.46 if ray<.23 else .12)
        if trim:c=mix(c,GILT[3],.66 if ribbon<.017 else .43)
        scar=abs(v-(.31+.20*u+.13*sin(8*u))) < .013 and .35<u<.79
        if scar:c=mix(c,CINDER[1],.71)
        gleam=scar and n>3
        return (*tone(c,.9 if face=='down' else 1),255),((*CINDER[1],129) if gleam else EMPTY)
    row=j//5; px=(i+3*(row%2))%7
    scute=(j%5 in (1,2) and px in (1,2,3,4,5))
    c=HIDE[3] if scute else HIDE[2] if j%5!=4 else HIDE[1]
    if n==0:c=mix(c,HIDE[1],.38)
    glow=EMPTY
    if m=='body':
        if face in ('east','west'):
            line=11+.075*z+1.6*sin(z/11)
            if abs(y-line)<1.07:c=GILT[2 if n>1 else 1]
            if abs(y-line-3)<.66 and int(z)%8 in (2,3):c=GILT[3]
        if face=='down' and 7<=z<=53 and abs(x-w/2)<.18*w:
            c=GILT[2 if int(z)%6 in (1,2) else 1]
    if m in ('neck','tail'):
        plate=abs(x-w*.5)<2.05 if face in ('down','up') else y>h*.64
        if plate:c=GILT[2 if j%3!=0 else 1]
    if m=='head':
        if face in ('east','west'):
            ix,iy=int(z),int(y)
            crest=ix>=8 and abs(iy-(7+.46*(ix-8)))<1.10
            if crest or (ix>=10 and iy in (12,13)):c=GILT[3 if n>1 else 2]
            if 1<=ix<=9 and 3<=iy<=7 and not (ix in (1,9) and iy in (3,7)):
                c=GILT[1] if iy in (3,7) or ix in (1,9) else HIDE[0]
            if 2<=ix<=8 and (iy==5 or (iy in (4,6) and 3<=ix<=7)):
                c=HIDE[0] if ix in (4,5) and iy!=4 else mix(CINDER[2],CINDER[3],.69 if (ix,iy)==(3,4) else .19)
                if c!=HIDE[0]:glow=(*c,220)
        elif face=='down':
            if abs(x-w/2)<2.5 and z>=4:
                c=GILT[3 if abs(x-w/2)<1 else 2]
                if abs(x-w/2)<1 and int(z) in (7,8):c=CINDER[3];glow=(*c,175)
    if m=='muzzle':
        c=HIDE[2 if j!=4 else 0]
        if face in ('east','west') and int(z) in (4,8):c=mix(HIDE[2],GILT[1],.68)
    if m=='jaw':
        c=mix(c,HIDE[3],.38)
        if y<1 and i%4==1:c=GILT[4]
    if m=='nostril':c=HIDE[0]
    if m=='horn' or m.startswith('fire_'):
        band=m[5:] if m.startswith('fire_') else 'horn'
        n=int(x if w>d else z)
        if band in ('horn','socket','shaft','blade','point','brow'):
            if band=='brow': c=GILT[2 if n%4 in (1,2) else 1]
            elif band=='point':c=GILT[4]
            else:
                c=GILT[min(4,1+int(3*n/max(1,max(w,d)-1)))]
                if n%5==1:c=mix(c,GILT[0],.45)
            if band=='blade' and face=='down' and n==2:c=CINDER[2];glow=(*c,150)
        elif band in ('nail','spur'):c=GILT[3 if n<=1 else 2]
        else:
            c=HIDE[3 if n%4 in (1,2) else 2]
            if band.endswith('pad') and n%4==1:c=mix(c,GILT[2],.63)
    if m=='bone':
        c=mix(c,GILT[2 if i%10 in (0,1,2) else 1],.55)
    if m=='leg' and j>=h*.70 and j%5==2:c=mix(c,GILT[2],.60)
    if m in ('foot','toe') and z<=d*.34:c=mix(c,GILT[4],.85)
    if m in ('body','neck','tail') and n==2 and px==1 and j%5==2 and face in ('west','east'):
        c=mix(c,CINDER[1],.75); glow=(*CINDER[0],91)
    return (*tone(c,L[face]),255),glow

def paint(dst):
    dst.mkdir(parents=True,exist_ok=True)
    b,g=(Image.new('RGBA',(SIZE,SIZE)) for _ in range(2))
    bp,gp=b.load(),g.load()
    for box in boxes('fire').values():
        for face,(u,v,x2,y2) in box.faces().items():
            for j in range(y2-v):
                for i in range(x2-u):
                    x,y=u+i,v+j
                    if 0<=x<SIZE and 0<=y<SIZE:
                        bp[x,y],gp[x,y]=paint_texel(box,face,*atlas_coord(i,j,face,box))
    for image,name in ((b,'body'),(g,'glow')):image.save(dst/(name+'.png'),optimize=True)

if __name__=='__main__':
    a=ArgumentParser()
    a.add_argument('--out',type=Path,default=ASSETS/'textures/entity/dragon/crown_mother')
    args=a.parse_args()
    prove_java()
    paint(args.out)

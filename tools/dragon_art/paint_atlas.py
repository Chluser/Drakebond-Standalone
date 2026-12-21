#!/usr/bin/env python3
"""Compile the shared model's material program to 256x256 RGBA8 from scratch.

No existing image or stencil is sampled. Build time only; the client reads
ordinary vanilla-sized pixel textures with the default nearest filtering.
"""
import argparse
import json
from pathlib import Path
from PIL import Image
from uv_layout import ASSETS, SIZE, ALL_DRAGONS, active_boxes, prove_java, uv_inventory
from pigments import MATERIALS, NONE, hashp
from hides import surface
from saddlery import saddle
from wing_patterns import web


def atlas_coord(i,j,face,box):
    w,h,d=box.size
    if face in ('up','down'): return (i+.5,h if face=='up' else 0,d-j-.5)
    if face=='north': return (i+.5,j+.5,0)
    if face=='south':return (w-i-.5,j+.5,d)
    if face=='west':return (0,j+.5,d-i-.5)
    return (w,j+.5,i+.5)

def ash(x,y):
    # Randomized threshold for the death transition. Missing parts of the
    # membrane are always empty, even during the first flash.
    n=hashp(x//5,y//5,131)
    return (126+n%115,110+(n>>9)%102,139+(n>>17)%77,42+((n+hashp(x,y,121))%207))


def samples(k):
    d=MATERIALS[k]
    for box in active_boxes(k):
        for face,(u,v,x2,y2) in box.faces().items():
            for j in range(y2-v):
                for i in range(x2-u):
                    xyz=atlas_coord(i,j,face,box)
                    if box.material=='membrane':
                        q,g=web(k,d,box,face,xyz[0],xyz[2])
                    else:
                        q,g=surface(k,d,box,face,*xyz)
                    yield u+i,v+j,q,g,saddle(k,d,box,face,*xyz)


def paint(breed,out):
    compile_set(breed,out/breed)


def compile_set(breed,dst):
    dst.mkdir(parents=True,exist_ok=True)
    names=['body','glow','dissolve']
    if breed!='crown_mother':names.append('saddle')
    layers=[Image.new('RGBA',(SIZE,SIZE),NONE) for _ in names]
    pix=[layer.load() for layer in layers]
    for x,y,q,g,s in samples(breed):
        pix[0][x,y]=q
        pix[1][x,y]=g
        pix[2][x,y]=ash(x,y) if q[3] or g[3] else NONE
        if s[3]:pix[3][x,y]=s
    for name,layer in zip(names,layers):
        layer.save(dst/(name+'.png'),optimize=True)


def dissolve(out):
    # Fallback for third-party breeds, kept free of web-specific cutouts.
    im=Image.new('RGBA',(SIZE,SIZE),NONE)
    p=im.load()
    for box in active_boxes('fire'):
        if box.material=='membrane':continue
        for u,v,r,d in box.faces().values():
            for x in range(u,r):
                for y in range(v,d):
                    p[x,y]=ash(x,y)
    im.save(out/'dissolve.png',optimize=True)


def main():
    a=argparse.ArgumentParser()
    a.add_argument('--breeds',nargs='+',choices=ALL_DRAGONS,default=ALL_DRAGONS)
    a.add_argument('--out',type=Path,default=ASSETS/'textures/entity/dragon')
    a.add_argument('--layout',type=Path)
    p=a.parse_args()
    prove_java()
    for k in p.breeds:paint(k,p.out)
    if set(p.breeds)==set(ALL_DRAGONS):dissolve(p.out)
    if p.layout:p.layout.write_text(json.dumps(uv_inventory(),indent=2)+'\n')


if __name__=='__main__':main()

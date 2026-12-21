#!/usr/bin/env python3
"""Round-trip, geometry support and manifest checks for the original atlas edition."""
import argparse, tempfile
from itertools import combinations
from hashlib import sha256
from pathlib import Path
from PIL import Image
from uv_layout import *
from paint_atlas import paint, dissolve
SKINS=ASSETS/'textures/entity/dragon'
MANIFEST=ASSETS/'dragon-art-origins.json'
EXPECTED={f'{b}/{l}.png' for b in ALL_DRAGONS for l in ('body','glow','dissolve','saddle')
          if (b,l)!=('crown_mother','saddle')}|{'dissolve.png'}
def manifest():
    return {
     'artwork':'Drakebond / Wing patterns and nine individual hides',
     'attribution':'Original pixel material code for Drakebond. Wing silhouette planning used a generated concept study. No upstream or concept art pixels sampled.',
     'artwork_license':'GPL-3.0-only (this source distribution); see LICENSE and historical third-party notices',
     'generator':'tools/dragon_art/paint_atlas.py',
     'model_java_sha256':prove_java(),
     'atlas_size':[SIZE,SIZE],
     'finger_panels':list(PANELS),
     'textures':{k:sha256((SKINS/k).read_bytes()).hexdigest() for k in sorted(EXPECTED)}
    }



def layout_signature(img,pixels):
    # Number each colour by first encounter. Pure palette swaps have exactly
    # the same signature, independently of RGB and of light/dark ordering.
    table={}
    return bytes(table.setdefault(img.getpixel(t),len(table)) for t in sorted(pixels))


def region(box,face=None):
    return {(x,y) for key,(u,v,x2,y2) in box.faces().items() if face in (None,key)
            for x in range(u,x2) for y in range(v,y2)}


def occupied(im):
    return {(x,y) for y in range(SIZE) for x in range(SIZE) if im.getpixel((x,y))[3]}


def inspect():
    active=active_boxes('fire')
    shared={'back1':'back','back2':'back','tail_scale':'neck_scale','nostril_mirror':'nostril'}
    atlas={}
    membranes=set()
    all_cells={(x,y) for x in range(SIZE) for y in range(SIZE)}
    for b in active:
        assert region(b)<=all_cells,b.name
        if b.material=='membrane':membranes.update(region(b))
        for t in region(b):
            name=shared.get(b.name,b.name)
            assert atlas.setdefault(t,name)==name,(t,b.name,atlas[t])
    solids=set(atlas)-membranes
    assert len(atlas)==44620
    parts=boxes('fire')
    styles={part:set() for part in ('head','body','tail','fore_thigh')}
    outlines={}
    for breed in ALL_DRAGONS:
        folder=SKINS/breed
        body,glow,mask=(Image.open(folder/(k+'.png')) for k in ('body','glow','dissolve'))
        saddle=Image.open(folder/'saddle.png') if breed in BREEDS else None
        for img in (body,glow,mask,saddle):
            if img is None:continue
            assert img.format=='PNG' and img.size==(SIZE,SIZE) and img.mode=='RGBA'
            assert all(p[3]>0 or p[:3]==(0,0,0) for n,p in img.getcolors(SIZE*SIZE))
            assert 0<len(occupied(img))<SIZE*SIZE
        base=occupied(body)
        lit=occupied(glow)
        assert base|lit<=set(atlas)
        assert solids<=base and {a for _,(*c,a) in body.getcolors(SIZE*SIZE)}=={0,255}
        assert occupied(mask)==base|lit
        assert len(mask.getcolors(SIZE*SIZE))>120
        if saddle is not None:assert occupied(saddle)<=region(parts['body'])
        skin=(base|lit)&membranes
        assert 8700<len(skin)<15000,(breed,len(skin))
        if breed in ('ghost','ice'):
            assert not base&membranes
            alpha={glow.getpixel(t)[3] for t in skin}
            if breed=='ghost':assert min(alpha)>=246
            else:assert 100<min(alpha)<max(alpha)<210
        else:assert not (lit-base)
        for part,keys in styles.items():
            sig=layout_signature(body,region(parts[part],'east'))
            assert sig not in keys,(part,breed,'duplicate pattern')
            keys.add(sig)
        panel_masks=[]
        for panel in (*PANELS,'arm_membrane'):
            box=parts[panel]
            sides=[]
            for face in ('down','up'):
                u,v,x,y=box.faces()[face]
                sides.append({(a-u,b-v) for a,b in region(box,face)&skin})
            assert sides[0]==sides[1] and len(sides[0])>250,(breed,panel)
            check=sides[0].copy()
            to_visit=[check.pop()]
            while to_visit:
                x,y=to_visit.pop()
                for pt in ((x+1,y),(x-1,y),(x,y+1),(x,y-1)):
                    if pt in check:
                        check.remove(pt)
                        to_visit.append(pt)
            assert not check,(breed,panel,'detached texels')
            panel_masks.append(sides[0])
        assert all(a!=b for a,b in combinations(panel_masks[:3],2)),breed
        outlines[breed]=skin
        print(f'{breed:12s}  wing coverage {len(skin):5d}   lit {len(lit):5d}   solid, mirrored, saddle and dissolve OK')
    for a,b in combinations(ALL_DRAGONS,2):
        assert len(outlines[a]^outlines[b])>120,(a,b,'too few distinct edge pixels')
    assert len(set(manifest()['textures'].values()))==len(EXPECTED)
    assert occupied(Image.open(SKINS/'dissolve.png'))==solids
    print('PASS 44,620 mapped texels, matching upper/lower masks and 9 independent material patterns.')


def rebuild():
    with tempfile.TemporaryDirectory() as folder:
        fresh=Path(folder)
        for k in ALL_DRAGONS:paint(k,fresh)
        dissolve(fresh)
        for k in sorted(EXPECTED):
            with Image.open(fresh/k) as check,Image.open(SKINS/k) as shipped:
                assert check.tobytes()==shipped.tobytes(), k
    print('All 36 surfaces rebuilt from source, including the Mother and the fallback.')


if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('--write-manifest',action='store_true')
    a.add_argument('--rebuild',action='store_true')
    args=a.parse_args()
    inspect()
    if args.rebuild:rebuild()
    if args.write_manifest:MANIFEST.write_text(json.dumps(manifest(),indent=2)+'\n',encoding='utf-8',newline='\n')
    assert manifest()==json.loads(MANIFEST.read_text(encoding='utf-8'))

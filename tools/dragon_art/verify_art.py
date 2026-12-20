#!/usr/bin/env python3
"""Round-trip, geometry support and manifest checks for the original atlas edition."""
import argparse, io, re, tempfile, zipfile
from collections import Counter
from hashlib import sha256
from pathlib import Path
from PIL import Image,ImageDraw
from uv_layout import *
from paint_atlas import paint, dissolve
SKINS=ASSETS/'textures/entity/dragon'
MANIFEST=ASSETS/'dragon-art-origins.json'
ROOTDIR=ROOT
EXPECTED={f'{b}/{l}.png' for b in BREEDS for l in ('body','glow','saddle')}|{'dissolve.png'}
BASESHA='240832d431b869327617ab4e2ba613fea515aa6a6f89f1758507c2a0b8cc341b'
def manifest():
    return {
     'artwork':'Drakebond Original Breed Atlases on the shared approved model, 2026-12-19',
     'attribution':'Original procedural texture design authored for this Drakebond work; no upstream PNG, stencil or mask used in generation.',
     'artwork_license':'GPL-3.0-only (this source distribution); see LICENSE and historical third-party notices',
     'generator':'tools/dragon_art/paint_atlas.py',
     'model_java_sha256':prove_java(),
     'base_source_zip_sha256':'621d839d18a25be53bcdcfb3ab6efe1441dec9abc55c3f52ec56e341481d5b7b',
     'textures':{k:sha256((SKINS/k).read_bytes()).hexdigest() for k in sorted(EXPECTED)}
    }
def pixels(image):
    if hasattr(image, 'get_flattened_data'):
        return image.get_flattened_data()
    return list(image.getdata())
def alpha_mask(boxes,only_membrane=False):
    im=Image.new('1',(SIZE,SIZE))
    d=ImageDraw.Draw(im)
    for box in boxes:
        if only_membrane and box.material!='membrane':continue
        for u,v,x,y in box.faces().values():
            if x>u and y>v:d.rectangle((max(0,u),max(0,v),min(255,x-1),min(255,y-1)),fill=1)
    return pixels(im)
def inspect():
    for breed in BREEDS:
        a={l:Image.open(SKINS/breed/(l+'.png')) for l in ('body','glow','saddle')}
        bounds=alpha_mask(boxes(breed).values())
        membrane=alpha_mask(boxes(breed).values(),True)
        values={}
        for layer,i in a.items():
            assert i.format=='PNG' and i.size==(256,256) and i.mode=='RGBA'
            px=pixels(i)
            assert all(p[3]>0 or p[:3]==(0,0,0) for p in px)
            assert all(p[3]==0 or bounds[k] for k,p in enumerate(px))
            assert 0<sum(p[3]>0 for p in px)<65536
            values[layer]=[p[3] for k,p in enumerate(px) if membrane[k] and p[3]]
        if breed in ('ghost','ice'):
            assert not values['body'] and 4500 < len(values['glow']) < 16000
            assert min(values['glow'])>=246 if breed=='ghost' else (100<min(values['glow'])<max(values['glow'])<210)
        else:
            assert 4500<len(values['body'])<16000 and set(values['body'])=={255}
        assert not values['saddle']
        galpha=tuple(minmax(values['glow'])) if values['glow'] else None
        print(f'{breed:8s} membrane body={len(values["body"]):5d} glow={len(values["glow"]):5d} alpha={galpha} bounds=pass')
    o=Image.open(SKINS/'dissolve.png')
    assert o.format=='PNG' and o.size==(SIZE,SIZE) and o.mode=='RGBA'
    assert len(set(pixels(o.getchannel('A'))))>120
    assert len(set(manifest()['textures'].values()))==25
def minmax(x):return min(x),max(x)
def proof(base):
    """Compare shared mesh and texture set with the accepted Fire-only edition."""
    assert sha256(base.read_bytes()).hexdigest()=='621d839d18a25be53bcdcfb3ab6efe1441dec9abc55c3f52ec56e341481d5b7b'
    z=zipfile.ZipFile(base);assert z.testzip() is None
    pref=z.namelist()[0].split('/')[0]+'/'; root='src/main/resources/assets/drakebond/'
    keep=['src/main/java/ru/drakebond/legacy/client/DragonAnimator.java','src/main/java/ru/drakebond/legacy/client/FireDragonDetails.java',
        'src/main/java/ru/drakebond/legacy/dragon/TameableDragon.java','LICENSE',
        'src/main/resources/THIRD-PARTY-NOTICES.txt']
    for n in z.namelist():
        k=n.removeprefix(pref)
        if k.startswith(('src/main/java/ru/drakebond/legacy/dragon/','src/main/resources/data/')):keep.append(k)
    for k in keep:
        assert (ROOTDIR/k).read_bytes()==z.read(pref+k),k
    rend='src/main/java/ru/drakebond/legacy/client/DragonRenderer.java'
    for text in ['public final RenderLayer<TameableDragon, DragonModel> GLOW_LAYER','public final RenderLayer<TameableDragon, DragonModel> SADDLE_LAYER','public final RenderLayer<TameableDragon, DragonModel> DEATH_LAYER','private static class CustomRenderTypes']:
        assert (ROOTDIR/rend).read_text().split(text,1)[1]==z.read(pref+rend).decode().split(text,1)[1]
    def old(k):return Image.open(io.BytesIO(z.read(pref+root+'textures/entity/dragon/'+k))).convert('RGBA')
    for breed in BREEDS:
        for lay in (('body','glow','saddle') if breed=='fire' else ('saddle',)):
            k=breed+'/'+lay+'.png';assert (SKINS/k).read_bytes()==z.read(pref+root+'textures/entity/dragon/'+k),k
    # Active Fire UVs use the identical old dissolve mask even after retiring unused Water islands.
    im=Image.open(SKINS/'dissolve.png')
    prev=old('dissolve.png')
    for box in boxes('fire').values():
        for u,v,r,d in box.faces().values():
            if r>u and d>v:
                rect=(max(0,u),max(0,v),min(256,r),min(256,d))
                assert im.crop(rect).tobytes()==prev.crop(rect).tobytes(),box.name
    print('PASS: identical accepted Fire art on all active UVs, same static detail builder, unchanged ghost depth and gameplay.')
def rebuild():
    with tempfile.TemporaryDirectory() as d:
        q=Path(d)
        for k in BREEDS:paint(k,q)
        dissolve(q)
        for k in sorted(EXPECTED):assert (q/k).read_bytes()==(SKINS/k).read_bytes(), k
    print('Every PNG deterministically rebuilt from geometry and authored functions, independent of upstream images.')
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('--base-zip',type=Path)
    a.add_argument('--write-manifest',action='store_true')
    a.add_argument('--rebuild',action='store_true')
    p=a.parse_args()
    if p.write_manifest:MANIFEST.write_text(json.dumps(manifest(),indent=2)+'\n')
    assert manifest()==json.loads(MANIFEST.read_text())
    inspect()
    if p.base_zip:proof(p.base_zip)
    if p.rebuild:rebuild()


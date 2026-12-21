"""Offline geometry/regression probes for the Fire pilot. Also verifies the review and Java share a spec."""
import hashlib,itertools,json,sys,zipfile
from pathlib import Path
import numpy as np
from PIL import Image
from fire_detail_def import generate,UV,head,toes
from fire_pilot_preview import geom,ROOT,ASSETS
from uv_layout import BREEDS,boxes,props
SKINS=ASSETS/'textures/entity/dragon'
def vertices(b,m,fx=False,mir=False):
    a=np.array(b.origin).copy()
    if fx:a[0]=0
    return (np.array([(*[a[i]+b.size[i]*mask[i] for i in range(3)],1.) for mask in itertools.product((0,1),repeat=3)])@m.T)[:,:3]
def boxoverlap(a,b):
    # Separating axis test for OBBs, including flat membranes.
    Ax=a[[4,2,1]]-a[0];Bx=b[[4,2,1]]-b[0]
    norms=[*np.cross(Ax,np.roll(Ax,1,axis=0)),*np.cross(Bx,np.roll(Bx,1,axis=0))]
    norms.extend(np.cross(x,y) for x in Ax for y in Bx)
    for n in norms:
        if np.linalg.norm(n)<1e-8:continue
        n=n/np.linalg.norm(n);ap=a@n;bp=b@n
        if ap.max()<bp.min()-1e-7 or bp.max()<ap.min()-1e-7:return False
    return True
def run():
    j=ROOT/'src/main/java/ru/drakebond/legacy/client/FireDragonDetails.java'
    assert j.read_text()==generate()
    assert all(props(b)==props('fire') for b in BREEDS)
    renderer=ROOT/'src/main/java/ru/drakebond/legacy/client/DragonRenderer.java'
    assert 'modelCache' not in renderer.read_text() and 'bakeLayer(MODEL_LOCATION)' in renderer.read_text() and 'DragonModel> bakeModels' not in renderer.read_text()
    shared=ROOT/'src/main/java/ru/drakebond/legacy/client/DragonModel.java'
    assert 'createSharedBodyLayer()' in shared.read_text() and 'fireDetails' not in shared.read_text()
    assert not list((ASSETS/'models/entity/dragon/breed/properties').glob('*.json'))
    b=boxes('fire'); bounds=set(); old=set(); detail={}
    for box in b.values():
        uvs=set()
        for u,v,r,d in box.faces().values():
            uvs|={(x,y) for x in range(u,r) for y in range(v,d)}
        if box.name.startswith('fire_'):
            assert not uvs&bounds,box.name
            for px in uvs:detail[px]=box.name[5:]
            bounds|=uvs
        else:old|=uvs
    assert not old&bounds
    for px in bounds: assert min(px)>=0 and max(px)<256
    expected={'ghost':{'shaft':210,'blade':210,'point':210,'brow':173,'tip':165},
              'end':{'blade':151,'point':151}}
    unused={mat for mat in UV}-{p.mat for p in [*head(),*toes(False),*toes(True)]}
    assert not unused,unused
    swatches=[]
    for breed in BREEDS:
        imgs=[Image.open(SKINS/breed/(k+'.png')) for k in ('body','glow','saddle')]
        found={}
        for px in bounds:
            assert imgs[0].getpixel(px)[3]==255 and imgs[2].getpixel(px)[3]==0
            alpha=imgs[1].getpixel(px)[3]
            if alpha:
                assert alpha==expected[breed][detail[px]],(breed,px)
                found[detail[px]]=alpha
        assert found==expected.get(breed,{})
        swatches.append(hashlib.sha256(bytes(c for px in sorted(bounds) for c in imgs[0].getpixel(px))).hexdigest())
    assert len(set(swatches))==8
    joints=0; separations=0
    for pose in ('stand','glide'):
        nt=geom(pose); groups={}
        for box,mat,g,fx,mir in nt:
            verts=vertices(box,mat,fx,mir)
            assert np.isfinite(verts).all()
            groups.setdefault(g,[]).append((box.name,verts))
        # Ten head pieces; each horn's four pieces must connect to head/root/previous.
        hh=groups['head'];skull=next(v for k,v in hh if k=='head')
        for side in (-1,1):
            cand=[(k,v) for k,v in hh if k.startswith('fire_') and np.sign(v[:,0].mean())==side]
            assert len(cand)==5
            horn=dict(cand)
            for part,prev in [('socket',skull),('shaft',horn['fire_socket']),('blade',horn['fire_shaft']),('point',horn['fire_blade']),('brow',skull)]:
                assert boxoverlap(horn['fire_'+part],prev),(pose,side,part)
                joints+=1
            for k,wing in (e for g,ee in groups.items() if g.startswith('wing') for e in ee):
                for dk,dv in cand:
                    assert not boxoverlap(dv,wing),(pose,side,dk,k)
                    separations+=1
        for g in ('fore-1','fore1','hind-1','hind1'):
            ds=groups[g+'-tips']; assert len(ds)==10
            pad=ds[0][1]
            assert boxoverlap(pad,groups[g][-1][1]); joints+=1
            for j in (1,4,7):
                digit,nail,tip=ds[j][1],ds[j+1][1],ds[j+2][1]
                for a,c in ((digit,pad),(nail,digit),(tip,nail)):
                    assert boxoverlap(a,c)
                    joints+=1
            for i,j in itertools.combinations((3,6,9),2):
                assert not boxoverlap(ds[i][1],ds[j][1]);separations+=1
    print('PASS: shared Java geometry definition, one registered/common baked mesh, nonoverlapping atlas islands, opaque detail UVs, eight distinct palettes, only intended glow, no saddle bleed; %d attachment / %d clearance checks across ground and glide.'%(joints,separations))
if __name__=='__main__':run()

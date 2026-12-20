"""Geometry-only UV map of the shared Drakebond model and its active detail islands."""
from dataclasses import dataclass
from math import *
from pathlib import Path
import hashlib, json
ROOT=Path(__file__).resolve().parents[2]
JAVA=ROOT/'src/main/java/ru/drakebond/legacy/client/DragonModel.java'
ASSETS=ROOT/'src/main/resources/assets/drakebond'
BREEDS=('ghost','fire','aether','end','forest','ice','nether','water')
SIZE=256
UV_NAMES=('down','up','west','north','east','south')
@dataclass(frozen=True)
class Box:
    name:str
    tex:tuple
    origin:tuple
    size:tuple
    material:str
    def faces(self):
        u,v=self.tex; w,h,d=self.size
        return dict(zip(UV_NAMES,(
          (u+d,v,u+d+w,v+d), (u+d+w,v,u+d+2*w,v+d),
          (u,v+d,u+d,v+d+h), (u+d,v+d,u+d+w,v+d+h),
          (u+d+w,v+d,u+2*d+w,v+d+h), (u+2*d+w,v+d,u+2*d+2*w,v+d+h)
        )))
def B(name,u,v,x,y,z,w,h,d,m):
    return Box(name,(u,v),(x,y,z),(w,h,d),m)
# CubeListBuilder calls in buildBody, buildNeck, buildHead, addHorns, buildTail,
# addTailSpikes, buildWing. addBox origins are in ModelPart local coordinates.
STATIC=[
 B('body',0,0,-12,0,-16,24,24,64,'body'),
 B('back1',0,32,-1,-6,10,2,6,12,'horn'),
 B('back2',0,32,-1,-6,30,2,6,12,'horn'),
 B('back',0,32,-1,-6,-10,2,6,12,'horn'),
 B('neck',112,88,-5,-5,-5,10,10,10,'neck'),
 B('neck_scale',0,0,-1,-7,-3,2,4,6,'horn'),
 B('upper_jaw',56,88,-6,-1,-24,12,5,16,'muzzle'),
 B('head',0,0,-8,-8,-10,16,16,16,'head'),
 B('nostril',48,0,-5,-3,-6,2,2,4,'nostril'),
 B('nostril_mirror',48,0,3,-3,-6,2,2,4,'nostril'),
 B('horn',28,32,-1.5,-1.5,0,3,3,12,'horn'),
 B('jaw',0,88,-6,0,-16,12,4,16,'jaw'),
 B('tail',152,88,-5,-5,-5,10,10,10,'tail'),
 B('tail_scale',0,0,-1,-8,-3,2,4,6,'horn'),
 B('arm_bone',0,152,-28,-3,-3,28,6,6,'bone'),
 B('arm_membrane',116,232,-28,0,2,28,0,24,'membrane'),
 B('forearm_bone',0,164,-48,-2,-2,48,4,4,'bone'),
 B('finger_bone',0,172,-70,-1,-1,70,2,2,'bone'),
 B('finger_membrane',-49,176,-70,0,1,70,0,48,'membrane'),
 B('last_membrane',-32,224,-70,0,1,70,0,32,'membrane'),
]
def props(breed):
    if breed not in BREEDS: raise ValueError(breed)
    return {'fire_details':True, 'middle_tail_scales':False, 'tail_horns':False, 'thin_legs':False}

def leg(hind,thin):
    length=int(26*(.9 if hind else .77))
    th=9-(2 if thin else 0)+hind
    ofs=-th/2
    yield B(('hind' if hind else 'fore')+'_thigh',112,29 if hind else 0,ofs,0,ofs,th,length,th,'leg')
    ct=th-2-hind
    cl=int(26*(.7 if hind else .8))-2*hind
    co=-ct/2
    yield B(('hind' if hind else 'fore')+'_crus',152 if hind else 148,29 if hind else 0,co,0,co,ct,cl,ct,'leg')
    fw=ct+2
    fl=int(26*(.67 if hind else .34))
    fy=4
    fz=fl*-.75
    yield B(('hind' if hind else 'fore')+'_foot',180 if hind else 210,29 if hind else 0,-fw/2,-fy/2,fz,fw,fy,fl,'foot')
    tl=int(26*(.27 if hind else .33))
    yield B(('hind' if hind else 'fore')+'_toe',215 if hind else 176,29 if hind else 0,-fw/2,-fy/2,-tl,fw,fy,tl,'toe')
def boxes(breed):
    b=list(STATIC)
    p=props(breed)
    if p.get('tail_horns'): b.append(B('tail_horn',0,117,-2,0,0,4,4,32,'horn'))
    for hind in (False,True): b+=list(leg(hind,p.get('thin_legs',False)))
    if p.get('fire_details'):
        from fire_detail_def import UV
        for mat,(u,v,size) in UV.items():
            b.append(B('fire_'+mat,u,v,0,0,0,*size,'fire_'+mat))
    return {i.name:i for i in b}
def prove_java():
    j=JAVA.read_text(encoding="utf-8")
    assert 'LayerDefinition.create(mesh, 256, 256)' in j
    import re
    compact=re.sub(r'\s+','',j)
    for check in [
      'texOffs(0,0).addBox(-12,0,-16,24,24,64)',
      'texOffs(0,32).addBox(-1,-6,10,2,6,12).addBox(-1,-6,30,2,6,12)',
      'texOffs(0,32).addBox(-1,-6,-10,2,6,12)',
      'texOffs(112,88).addBox(-5,-5,-5,NECK_SIZE,NECK_SIZE,NECK_SIZE)',
      'texOffs(56,88).addBox(-6,-1,-8+HEAD_OFS,12,5,16)',
      'texOffs(0,0).addBox(-8,-8,6+HEAD_OFS,16,16,16)',
      'texOffs(0,88).addBox(-6,0,-16,12,4,16)',
      'FireDragonDetails.head(head);', 'FireDragonDetails.hind(toe);', 'FireDragonDetails.fore(toe);',
      'texOffs(152,88).addBox(-5,-5,-5,TAIL_SIZE,TAIL_SIZE,TAIL_SIZE)',
      'texOffs(116,232),mirror,-28,0,2,28,0,24)',
      'texOffs(-49,176),mirror,-70,0,1,70,0,48)',
      'texOffs(-32,224),mirror,-70,0,1,70,0,32)',
      'texOffs(112,hind?29:0)', 'texOffs(hind?152:148,hind?29:0)',
      'texOffs(hind?180:210,hind?29:0)',
      'if(mirror)pOriginX=0', 'if(mirror)x=-x', 'if(hind)thighThick++', 'HEAD_OFS=-16'
    ]:
        if check=='if(hind)thighThick++':
            assert 'if(hind){thighThick++' in compact
        else: assert check in compact, check
    # Match the source checked into Git even on Windows checkouts with CRLF.
    return hashlib.sha256(j.encode("utf-8")).hexdigest()
def uv_inventory():
    return {'java_sha256':prove_java(),'atlas':[SIZE,SIZE],
         'breeds':{k:{'properties':props(k),'boxes':{x.name:{'rects':x.faces(),'size':x.size,'origin':x.origin,'material':x.material}
              for x in boxes(k).values()}} for k in BREEDS}}


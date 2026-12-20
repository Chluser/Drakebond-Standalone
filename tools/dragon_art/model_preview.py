#!/usr/bin/env python3
"""Orthographic review of the Java-derived box mesh. Fixed sample poses, not the live Forge renderer."""
from uv_layout import *
from PIL import Image,ImageDraw,ImageFont
import numpy as np
from pathlib import Path
import argparse
ASSETDIR=ASSETS/'textures/entity/dragon'
def trans(*t):
    m=np.eye(4,dtype=float);m[:3,3]=t;return m
def scale(*t):return np.diag((*t,1.0))
def rot(x=0,y=0,z=0):
    a,b,c=cos(x),cos(y),cos(z);d,e,f=sin(x),sin(y),sin(z)
    rx=np.array([[1,0,0,0],[0,a,-d,0],[0,d,a,0],[0,0,0,1]])
    ry=np.array([[b,0,e,0],[0,1,0,0],[-e,0,b,0],[0,0,0,1]])
    rz=np.array([[c,-f,0,0],[f,c,0,0],[0,0,1,0],[0,0,0,1]])
    return rz@ry@rx
def geometry(breed,pose,phase=0,saddled=True):
    """Literal Java boxes with set rotations in the animator's conventions."""
    if props(breed).get('fire_details'):
        from fire_pilot_preview import geom
        return [(b,m,fx,mir) for b,m,group,fx,mir in geom('stand' if pose=='folded' else 'glide',phase) if b.name!='back' or not saddled]
    b=boxes(breed); nodes=[]
    def add(key,m=None,flip=False,mirror=False):
        nodes.append((b[key],np.eye(4) if m is None else m,flip,mirror))
    body=trans(0,4,8)
    for k in ('body','back1','back2','back'):
        if k!='back' or not saddled:add(k,body)
    n=np.array([0.,14.,-8.])
    for i in range(7):
        a=i/6;p=.11*cos(i*.45+phase)-(.30*sin(a*pi*.9) if pose=='folded' else .035)
        tr=trans(*n)@rot(p)@scale(1.6-.6*(i+1)/7,1.6-.6*(i+1)/7,.6)
        add('neck',tr)
        if i%2 or i==0:add('neck_scale',tr)
        n[1]+=sin(p)*4.6;n[2]-=cos(p)*4.6
    m=trans(*n)@rot(.09 if pose!='folded' else -.06)
    add('head',m);add('upper_jaw',m)
    add('nostril',m);add('nostril_mirror',m,mirror=True)
    add('horn',m@trans(-5,-8,0)@rot(.523599,-.523599,0))
    add('horn',m@trans(5,-8,0)@rot(.523599,.523599,0),mirror=True)
    add('jaw',m@trans(0,4,-8)@rot(.12 if pose=='flap' else .025))
    p=np.array([0.,16.,62.])
    for i in range(12):
        s=1.5-1.2*(i+1)/12
        pitch=.16*sin(i*.36+phase)-.06
        yaw=pi+(.22+i*.021)*sin(i*.33+phase*.28)
        ta=trans(*p)@rot(pitch,yaw,0)@scale(s,s,s)
        add('tail',ta)
        if props(breed).get('middle_tail_scales',True):add('tail_scale',ta)
        else:
            add('tail_scale',ta@rot(0,0,.785398));add('tail_scale',ta@rot(0,0,-.785398))
        if breed=='water' and 5<i<9:
            add('tail_horn',ta@rot(-.261799,-.261799,0))
            add('tail_horn',ta@rot(-.261799,.261799,0),mirror=True)
        l=10*s-.7
        p[1]+=sin(pitch)*l;p[2]-=cos(yaw)*cos(pitch)*l;p[0]-=sin(yaw)*cos(pitch)*l
    for side in (-1,1):
        m=side==1
        if pose=='folded':
            a=(0,1.4,.8);f=(0,-2.8,0);fingers=(2.7,2.8,2.9,3.0)
        elif pose=='flap':
            a=(.125-.2*cos(phase),.25,(sin(phase)+.125)*.8)
            f=(0,-.5,-(sin(phase+2)+.5)*.75);fingers=(.1,.9,1.7,2.5)
        else:
            a=(-.25-cos(phase*2)*cos(phase*1.5)*.04,.25,.35+.05*sin(phase))
            f=(0,-.5,-.25+(sin(phase+2)+.5)*.05);fingers=(.1,.9,1.7,2.5)
        arm=scale(1.1,1.1,1.1)@trans(10*side,5,4)@rot(a[0],-side*a[1],-side*a[2])
        fore=arm@trans(28*side,0,0)@rot(f[0],-side*f[1],-side*f[2])
        add('arm_bone',arm,m,m);add('arm_membrane',arm,m,m);add('forearm_bone',fore,m,m)
        for i,angle in enumerate(fingers):
            child=fore@trans(47*side,0,0)@rot(.005*(i+1),-angle*side,0)
            add('finger_bone',child,m,m);add('last_membrane' if i==3 else 'finger_membrane',child,m,m)
        for hind,key in ((False,'fore'),(True,'hind')):
            T,C,F,O=(b[f'{key}_{k}'] for k in ('thigh','crus','foot','toe'))
            if pose=='folded':
                r=(.18,-.34,.16,0) if not hind else (.75,-1.28,.53,0)
            else: r=(1.3,-.8,.75,.375) if not hind else (.60,.80,.75,.375)
            l=trans(11*side,18-2*hind,46 if hind else 4)@rot(r[0],-.16*side)
            j=l@trans(0,T.size[1]-T.size[0]/2,0)@rot(r[1])
            k=j@trans(0,C.size[1]-C.size[0]/2,0)@rot(r[2])
            toe=k@trans(0,F.origin[1],F.origin[2]-F.origin[1]/2)@rot(r[3])
            for box,mm in zip((T,C,F,O),(l,j,k,toe)):
                add(box.name,mm)
    return nodes
POLYS={
 'down':(5,4,0,1), 'up':(2,3,7,6), 'west':(0,4,7,3), 'north':(1,0,3,2),
 'east':(5,1,2,6), 'south':(4,5,6,7)
}
def mesh(breed,pose,phase,saddled):
    out=[]
    for box,m,fx,mir in geometry(breed,pose,phase,saddled):
        x,y,z=box.origin;w,h,d=box.size
        if fx:x=0
        x1=x+w
        if mir:x,x1=x1,x
        pts=np.array([(x,y,z,1),(x1,y,z,1),(x1,y+h,z,1),(x,y+h,z,1),
                      (x,y,z+d,1),(x1,y,z+d,1),(x1,y+h,z+d,1),(x,y+h,z+d,1)])
        xyz=(pts@m.T)[:,:3]
        for face,(u,v,x2,y2) in box.faces().items():
            if x2<=u or y2<=v:continue
            q=np.array([xyz[k] for k in POLYS[face]])
            if face=='up':v,y2=y2,v
            uv=np.array([(x2,v),(u,v),(u,y2),(x2,y2)],float)
            if mir:q,uv=q[::-1],uv[::-1]
            n=np.cross(q[1]-q[0],q[2]-q[0]); n/=np.linalg.norm(n)
            out.append((q,uv,n))
    return out
def render(breed,pose,phase,view,night,saddle,size=(470,270),assets=ASSETDIR):
    W,H=size
    tex=[np.asarray(Image.open(assets/breed/(layer+'.png')).convert('RGBA'),dtype=np.float32)/255
         for layer in ('body','glow','saddle')]
    v=np.array(view,float);v/=np.linalg.norm(v)
    u=np.cross(v,(0,-1,0));u/=np.linalg.norm(u)
    up=np.cross(u,v)
    meshq=[]
    for q,uv,n in mesh(breed,pose,phase,saddle):
        if n@v<=0:continue
        sc=np.stack([q@u,-q@up,q@v],axis=1)
        meshq.append((sc,uv,n))
    a=np.concatenate([z for z,uv,n in meshq],axis=0)
    corner=a[:,:2].min(axis=0);span=a[:,:2].max(axis=0)-corner
    mag=min((W-32)/span[0],(H-36)/span[1])
    shift=(np.array((W,H))-span*mag)*.5
    dep=np.full((H,W),-np.inf)
    # Neutral gradient backdrop; no game UI or environmental simulation.
    arr=np.broadcast_to(np.linspace(44,23,H)[:,None,None],(H,W,3)).copy()*np.array([.88,1.0,1.24])/255
    if night:arr*=.58
    translucent=[]
    sun=np.array([-5.,-12.,-7.]);sun/=np.linalg.norm(sun)
    def drawt(q,uv,n,t):
        z=q[list(t)]
        vv=uv[list(t)]
        p0=np.maximum(0,np.floor(z[:,:2].min(axis=0)).astype(int))
        p1=np.minimum([W-1,H-1],np.ceil(z[:,:2].max(axis=0)).astype(int))
        if np.any(p1<p0):return
        xs,ys=np.meshgrid(np.arange(p0[0],p1[0]+1),np.arange(p0[1],p1[1]+1))
        x0,y0=z[0,:2];x1,y1=z[1,:2];x2,y2=z[2,:2]
        det=(y1-y2)*(x0-x2)+(x2-x1)*(y0-y2)
        if abs(det)<.01:return
        au=((y1-y2)*(xs+.5-x2)+(x2-x1)*(ys+.5-y2))/det
        bu=((y2-y0)*(xs+.5-x2)+(x0-x2)*(ys+.5-y2))/det
        cu=1-au-bu
        inside=(au>=0)&(bu>=0)&(cu>=0)
        if not inside.any():return
        xs,ys=xs[inside],ys[inside]
        co=np.stack((au[inside],bu[inside],cu[inside]),axis=1)
        uvpx=np.floor(co@vv).astype(int)
        x=np.clip(uvpx[:,0],0,255);y=np.clip(uvpx[:,1],0,255)
        depths=co@z[:,2]
        base,gl,sa=[l[y,x,:] for l in tex]
        tbase=base[:,3]>=.1
        tsad=(sa[:,3]>=.1)&saddle
        lit=.51+.49*max(0.,dot(n,sun))
        lit=lit if not night else lit*.20+.015
        col=np.where(tsad[:,None],sa[:,:3],base[:,:3])*lit
        ga=gl[:,3,None]
        # True translucent colors are composited only when no base depth owns the texel.
        rgb=col*(1-ga)+gl[:,:3]*ga
        solid=(tbase|tsad)|((breed=='ghost')&(gl[:,3]>=246/255))
        update=solid&(depths>=dep[ys,xs])
        arr[ys[update],xs[update]]=rgb[update]
        dep[ys[update],xs[update]]=depths[update]
        trans=(~solid)&(gl[:,3]>0)
        if trans.any():translucent.append((float(depths[trans].mean()),ys[trans],xs[trans],depths[trans],gl[trans]))
    for q,uv,n in meshq:
        q=q.copy()
        q[:,:2]=(q[:,:2]-corner)*mag+shift
        drawt(q,uv,n,(0,1,2))
        drawt(q,uv,n,(0,2,3))
    for _,ys,xs,d,g in sorted(translucent,key=lambda t:t[0]):
        ok=d>=dep[ys,xs]+1e-4
        yy,xx,gg=ys[ok],xs[ok],g[ok]
        arr[yy,xx]=arr[yy,xx]*(1-gg[:,3,None])+gg[:,:3]*gg[:,3,None]
    return Image.fromarray(np.uint8(np.clip(arr*255,0,255)),'RGB')
def dot(a,b):return float(np.dot(a,b))
def font(n,bold=False):
    for p in (f"/usr/share/fonts/truetype/dejavu/DejaVuSans{'-Bold' if bold else ''}.ttf",):
        if Path(p).exists():return ImageFont.truetype(p,n)
    return ImageFont.load_default(size=n)
def compose(breeds,out):
    specs=(
       ('Stand / side','folded',.12,(-11,-3,-5),False,False),
       ('Glide / high','glide',.41,(-8,-12,-11),False,True),
       ('Flight phase / night','flap',1.17,(-11,-4,-7),True,True)
    )
    xgap,ygap,t=15,18,80
    w,h=440,242
    out.parent.mkdir(parents=True,exist_ok=True)
    paper=Image.new('RGB',(3*w+4*xgap,t+len(breeds)*(h+ygap+34)+30),'#121926')
    d=ImageDraw.Draw(paper)
    d.text((xgap,12),'DRAKEBOND / SURFACE STUDIES',font=font(30,True),fill='#e8f4fb')
    d.text((xgap,50),'Java-derived 3D model render • fixed pose samples • not a Minecraft screenshot',
           font=font(14),fill='#adc3d3')
    for row,name in enumerate(breeds):
        y=t+row*(h+ygap+34)
        for col,(label,pose,phase,v,night,saddle) in enumerate(specs):
            x=xgap+col*(w+xgap)
            im=render(name,pose,phase,v,night,saddle,size=(w,h))
            paper.paste(im,(x,y+27))
            tag=f"{name.upper()} / {label}" + (" / saddle" if saddle else "")
            d.text((x,y+2),tag,font=font(16,True),fill='#dceffa')
    paper.save(out,optimize=True)
if __name__=='__main__':
    a=argparse.ArgumentParser()
    a.add_argument('--breeds',choices=BREEDS,nargs='+',default=BREEDS)
    a.add_argument('--out',type=Path,required=True)
    p=a.parse_args();compose(p.breeds,p.out)


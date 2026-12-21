"""Orthographic review of the Fire pilot Java cubes. This is a fixed-pose model view, not Minecraft."""
from model_preview import *
from fire_detail_def import head as headparts, toes as toeparts, UV
from dataclasses import replace
from math import radians
from functools import lru_cache

def geom(pose='stand',phase=.38,original=False):
    b=boxes('fire'); nodes=[]
    def add(key,tr,group,fx=False,mir=False,origin=None):
        box=b[key]
        if origin is not None:box=replace(box,origin=origin)
        nodes.append((box,tr,group,fx,mir))
    def detail(group,base,specs):
        frame={'mount':base}
        for part in specs:
            frame[part.name]=frame[part.parent]@trans(*part.pos)@rot(*(radians(i) for i in part.angles))
            add('fire_'+part.mat,frame[part.name],group,origin=part.origin)
    body=trans(0,4,8)
    for k in ('body','back1','back2','back'):add(k,body,'body')
    n=np.array([0.,14.,-8.]); fly=pose=='glide'; speedy=1.
    for i in range(7):
        a=(i+1)/7
        r=cos(i*.45+phase)*.03-(0 if fly else .75*sin(a*pi*.9))
        tr=trans(*n)@rot(r)@scale(1.6-.6*a,1.6-.6*a,.6)
        add('neck',tr,'neck')
        if i%2 or i==0:add('neck_scale',tr,'neck')
        n[1]+=sin(r)*4.6;n[2]-=cos(r)*4.6
    m=trans(*n)
    for k in ('head','upper_jaw'):add(k,m,'head')
    add('nostril',m,'head',origin=(-5,-3,-22))
    add('nostril_mirror',m,'head',mir=True,origin=(3,-3,-22))
    if original:
        for sign in (-1,1):
            add('horn',m@trans(sign*5,-8,0)@rot(.523599,sign*.523599,0),'head',mir=sign==1,origin=(-1.5,-1.5,-1.5))
    else: detail('head',m,headparts())
    add('jaw',m@trans(0,4,-8),'head')
    p=np.array([0.,16.,62.]); ay=0.;ax=0.
    for i in range(12):
        a=(i+1)/12;s=1.5-1.2*a;amp=.1+i/24
        ax-=sin(i*.45+phase)*.012; rx=ax if fly else (i-7.2)*(-amp)*.4+(sin(phase*.2)*sin(phase*.37)*.4*amp-.1)
        ay=(ay+sin(i*.45+phase*.5))*amp*.4;ry=pi+(0 if fly else ay)
        ta=trans(*p)@rot(rx,ry,0)@scale(s,s,s)
        add('tail',ta,'tail')
        add('tail_scale',ta@rot(0,0,.785398),'tail');add('tail_scale',ta@rot(0,0,-.785398),'tail')
        l=10*s-.7;p+=np.array([-sin(ry)*cos(rx)*l,sin(rx)*l,-cos(ry)*cos(rx)*l])
    for side in (-1,1):
        mir=side==1
        if not fly:
            a=(0,1.4-sin(phase*.35)*sin(phase*.5)*.02,.8+sin(phase*.5)*sin(phase*.75)*.05)
            f=(0,-a[1]*2,0);fings=(2.7,2.8,2.9,3.0)
        else:
            a=(-.25-cos(phase*2)*cos(phase*1.5)*.04,.25,.35+.05*sin(phase));f=(0,-.5,-.25+(sin(phase+2)+.5)*.05);fings=(.1,.9,1.7,2.5)
        wing='wing'+str(side)
        arm=scale(1.1,1.1,1.1)@trans(10*side,5,4)@rot(a[0],-side*a[1],-side*a[2])
        fore=arm@trans(28*side,0,0)@rot(f[0],-side*f[1],-side*f[2])
        add('arm_bone',arm,wing,mir,mir);add('arm_membrane',arm,wing,mir,mir);add('forearm_bone',fore,wing,mir,mir)
        for i,angle in enumerate(fings):
            child=fore@trans(47*side,0,0)@rot(.005*(i+1),-angle*side,0)
            add('finger_bone',child,wing,mir,mir);add(PANELS[i],child,wing,mir,mir)
        for hind,key in ((False,'fore'),(True,'hind')):
            g=key+str(side)
            T,C,F,O=(b[key+'_'+k] for k in ('thigh','crus','foot','toe'))
            if not fly:
                r=(.8,-1.5,1.3,-.6) if not hind else (-.3,1.5,-.2,-1.)
                yaw=.25 if hind else -.25
            else:
                r=(1.3,-.8,.75,.375) if not hind else (.6,.8,.75,.375);yaw=.10
            l=trans(11*side,13 if hind else 18,46 if hind else 4)@rot(r[0],-side*yaw)
            j=l@trans(0,T.size[1]-T.size[0]/2,0)@rot(r[1])
            k=j@trans(0,C.size[1]-C.size[0]/4,0)@rot(r[2])
            toe=k@trans(0,0,F.origin[2]+1)@rot(r[3])
            add(T.name,l,g,origin=(-T.size[0]/2,)*3);add(C.name,j,g,origin=(-C.size[0]/2,)*3);add(F.name,k,g)
            if original: add(O.name,toe,g+'-tips')
            else:detail(g+'-tips',toe,toeparts(hind))
    return nodes

def faces(nodes):
    out=[]
    for box,m,group,fx,mir in nodes:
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
            out.append((q,uv,n,group,box.name))
    return out

@lru_cache
def getfaces(pose,original):return faces(geom(pose,original=original))

def image_view(size,view,pose='stand',group=None,padding=.85,original=False,isolated=False,light=(.15,-.94,-.55),breed='fire',saddled=False,night=False):
    W,H=size
    tex=[np.asarray(Image.open(ASSETDIR/breed/(x+'.png')).convert('RGBA'),dtype=np.float32)/255 for x in ('body','glow')]
    tex.append(np.zeros_like(tex[0]) if breed=='crown_mother' else np.asarray(Image.open(ASSETDIR/breed/'saddle.png'),dtype=np.float32)/255)
    v=np.array(view,float);v/=np.linalg.norm(v);u=np.cross(v,(0,-1,0));u/=np.linalg.norm(u);up=np.cross(u,v)
    meshq=[]
    translucent=[]
    for q,uv,n,g,key in getfaces(pose,original):
        if saddled and key=='back':continue
        if n@v<=0:continue
        show=not group or group(g,key)
        if isolated and not show:continue
        sc=np.stack([q@u,-q@up,q@v],axis=1)
        meshq.append((sc,uv,n,g,key,show))
    a=np.concatenate([q[:,:2] for q,uv,n,g,key,show in meshq if show])
    mn=a.min(0);span=a.max(0)-mn;mag=min(W/span[0],H/span[1])*padding
    shift=(np.array((W,H))-span*mag)*.5
    dep=np.full((H,W),-np.inf)
    # Slate studio background with warm-neutral side lighting; no generated art.
    yy,xx=np.mgrid[0:H,0:W]
    radial=np.sqrt(((xx-W*.48)/W)**2+((yy-H*.47)/H*.78)**2)
    fac=np.clip(1.-radial*1.45,0,1)[:,:,None]
    arr=(np.array([28,35,43])+(np.array([67,76,80])-np.array([28,35,43]))*fac)/255.
    light=np.array(light);light/=np.linalg.norm(light)
    fill=np.array([-1.,-.25,.35]);fill/=np.linalg.norm(fill)
    for q,uv,n,g,key,show in meshq:
        q=q.copy();q[:,:2]=(q[:,:2]-mn)*mag+shift
        for t in ((0,1,2),(0,2,3)):
            z=q[list(t)];vv=uv[list(t)]
            p0=np.maximum(0,np.floor(z[:,:2].min(0)).astype(int))
            p1=np.minimum([W-1,H-1],np.ceil(z[:,:2].max(0)).astype(int))
            if np.any(p1<p0):continue
            xs,ys=np.meshgrid(np.arange(p0[0],p1[0]+1),np.arange(p0[1],p1[1]+1))
            x0,y0=z[0,:2];x1,y1=z[1,:2];x2,y2=z[2,:2]
            det=(y1-y2)*(x0-x2)+(x2-x1)*(y0-y2)
            if abs(det)<.01:continue
            au=((y1-y2)*(xs+.5-x2)+(x2-x1)*(ys+.5-y2))/det
            bu=((y2-y0)*(xs+.5-x2)+(x0-x2)*(ys+.5-y2))/det
            cu=1-au-bu;inside=(au>=0)&(bu>=0)&(cu>=0)
            if not inside.any():continue
            xs,ys=xs[inside],ys[inside];co=np.stack((au[inside],bu[inside],cu[inside]),axis=1)
            px=np.floor(co@vv).astype(int);x,y=px[:,0].clip(0,255),px[:,1].clip(0,255)
            depth=co@z[:,2];base,gl,sa=(l[y,x,:] for l in tex)
            sa_ok=(sa[:,3]>=.1)&saddled
            rgbbase=np.where(sa_ok[:,None],sa[:,:3],base[:,:3])
            solid=(base[:,3]>=.1)|sa_ok|((breed=='ghost')&(gl[:,3]>=246/255))
            keep=(depth>=dep[ys,xs])&solid
            lit=.60+.37*max(0.,n@light)+.14*max(0.,n@fill)
            col=rgbbase*lit*(.24 if night else 1.)
            rgb=col*(1-gl[:,3,None])+gl[:,:3]*gl[:,3,None]
            arr[ys[keep],xs[keep]]=rgb[keep];dep[ys[keep],xs[keep]]=depth[keep]
            tr=(~solid)&(gl[:,3]>0)
            if tr.any():translucent.append((float(depth[tr].mean()),ys[tr],xs[tr],depth[tr],gl[tr]))
    for _,ys,xs,ds,g in sorted(translucent,key=lambda t:t[0]):
        ok=ds>=dep[ys,xs]+1e-4
        yy,xx,gg=ys[ok],xs[ok],g[ok]
        arr[yy,xx]=arr[yy,xx]*(1-gg[:,3,None])+gg[:,:3]*gg[:,3,None]
    return Image.fromarray(np.uint8(np.clip(arr*255,0,255)),'RGB')

def sheet(out):
    W=1180;m=40;gap=18;w=(W-2*m-gap)//2
    paper=Image.new('RGB',(W,1500),'#101820');d=ImageDraw.Draw(paper)
    def label(x,y,t,k,c):d.text((x,y),t,font=font(k,k>18),fill=c)
    label(m,29,'D R A K E B O N D     /     2 . 0',17,'#e5a165')
    label(m,59,'Огненный дракон',53,'#f5f0e5')
    label(m,131,'Пилот геометрии   /   3D-рендер модели, не кадр из игры',24,'#aebac4')
    def panel(x,y,s,txt,v,**kw):
        im=image_view(s,v,**kw);paper.paste(im,(x,y))
        d.line((x,y,x+s[0]-1,y),fill='#667079',width=1)
        label(x+2,y+s[1]+8,txt,21,'#e9dfd0')
    panel(m,197,(W-2*m,345),'01   Три четверти • стойка',(-.71,-.25,-.98),padding=.90)
    panel(m,603,(w,263),'02   Профиль',(-1,-.10,.07),padding=.93)
    panel(m+w+gap,603,(w,263),'03   Со спины • планирование',(.53,-.42,1),pose='glide',padding=.88)
    panel(m,925,(w,375),'04   Рога и скуловые щитки',(-.84,-.47,-1),group=lambda g,k:g=='head',padding=.79,isolated=True)
    panel(m+w+gap,925,(w,375),'05   Передняя лапа',(-.61,-.58,-1),group=lambda g,k:g=='fore-1-tips' or (g=='fore-1' and k=='fore_foot'),padding=.74,isolated=True)
    d.line((m,1368,W-m,1368),fill='#4c575c')
    label(m,1390,'Обратно загнутые рога  /  три раздельных когтя на каждой лапе',23,'#c7c6ba')
    label(m,1440,'FIRE   /   MODEL STUDY 01',15,'#cb916d')
    paper.save(out,optimize=True)
if __name__=='__main__':
    import sys
    sheet(Path(sys.argv[1]))

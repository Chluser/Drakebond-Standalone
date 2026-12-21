"""Hand-authored fan of four independent, double-sided wing panels.

r measures distance from the wrist. t runs from the leading spar to the next
spar. Cross-panel bands use this common polar frame while the medallions use
the local, undistorted (u,v) pixel grid of an individual panel.
"""
from pigments import *
from hides import basalt
from uv_layout import PANELS


class Fan(NamedTuple):
    i: int
    r: float
    t: float
    edge: float
    spar: float
    u: int
    v: int
    a: int
    b: int


def triangle(t):
    return 1-abs(t%1-.5)*2


def tooth(t,n):
    return triangle(t*n)


def radius(k,i,t):
    # The tips meet the four articulated finger bones. Carve the material
    # only along the free edge, never at the hinge.
    a=sin(pi*t)
    if k=='fire':return 68-a*(7+5*tooth(t+.025*i,5)+2*sin(t*34+i))
    if k=='ice':return 68-a*(5+11*tooth(t,3+i%2)+i*1.35)
    if k=='water':return 67.7-a*(9+3.1*sin(17*t+i)+1.2*sin(34*t))
    if k=='forest':return 68-a*(5+7*tooth(t+.015*i,5)+.9*sin(41*t))
    if k=='ghost':return 68-a*(13+5*sin(14*t+i)+5*tooth(t+.02*i,6))
    if k=='nether':return 68-a*(10.8+3.2*sin(15*t+i)+2*tooth(t,3))
    if k=='aether':return 68-a*(3.7+6*tooth(t+.015*i,5))
    if k=='end':return 68-a*(9+3.7*tooth(t,4+i%2)+1.2*sin(19*t+i))
    return 68-a*(6+4*tooth(t,3)+1.5*cos(16*t+i*2))


def wing_cell(k,i,x,z):
    # Local +Z points away from the spar. The final vane ends in a free tip.
    length=70-x
    trail=z+1
    r=hypot(length,trail)
    aperture=.8 if i<3 else .51
    angle=atan2(trail,length)
    spar=min(trail,r*sin(aperture-angle))
    if i<3:
        if spar<-.42:return None
    elif trail>min(32,2+.62*length):return None
    t=min(1.,angle/aperture)
    depth=radius(k,i,t)-r
    if i==3:depth=min(depth,32.45-trail,2.4+.62*length-trail)
    if depth<0:return None
    # Centre of each local crest. v points toward the wrist.
    u=round(r*sin(angle-.5*aperture))
    v=round(40-r*cos(angle-.5*aperture))
    return Fan(i,r,t,depth,spar,u,v,int(length),int(trail))


def ember(w,d):
    p=d.wing
    i,r,t,edge,sp,u,v,x,y=w
    wave=sin(t*22+i+.21*r)
    fire=4+3.5*sin(t*17+i)+wave*2.7+2*sin(45*t+r*.34)
    if sp>3 and edge<6 and sin(.47*x-.58*y+i*2)>.72 and edge>1.8:return None
    if edge<1.1:return d.hide[1]
    if edge<fire+2.7 and r>=35 and sp>2:
        if edge<fire*.5+.75:return lit(p[6],213)
        if edge<fire:return lit(p[5],160)
        return p[4]
    # Branches are wider toward the wrist, tapering into cracks between plates.
    if sp<1.65:return d.hide[0]
    path=t-abs(.42+.23*sin(.16*r+1.93*i)+.053*sin(.64*r+i))
    fork=t-(.52+(r-38)*.033+.04*sin(.5*r+i))
    gap=abs(path*r*.8)
    if 22<=r<=49:gap=min(gap,abs(fork*r*.8))
    if r>10 and gap<1:return lit(p[6] if gap<.44 and r>24 else p[5],217)
    if gap<2.1:return p[4]
    split,branch,_,dy,seed=basalt((x+7*i)//2,(y+5*i)//2)
    if split<.8 and r>21:
        if gap<5.4:return lit(d.gem[2],169)
        return p[3 if r>42 else 2]
    tile=int(dy<0)+int(seed%4==0 and split>2)
    return p[min(3,tile+int(r>23)+int(r>48))]


def snow(u,v,r):
    a,b=sorted([abs(u),abs(v)])
    if b>r:return False
    if a==0 or (a==b and b<r*.8):return True
    if b-a==r-4 and a<=2:return True
    if b==r-4 and a in (b-1,b-2):return True
    return False


def glacier(w,d):
    p=d.wing
    i,r,t,edge,sp,u,v,x,y=w
    if i in (0,1,2):
        sx,sy=y-(18,16,14)[i],x-(40,37,35)[i]
        n=(7,11,8)[i]
        if snow(sx,sy,n):return p[6]
        if snow(sx-1,sy-1,n):return p[1]
    if i==3 and star(y-10,x-39,5):return p[6]
    if sp<1.85:return p[5]
    if edge<1.4:return p[6]
    # Fan of facets with hard pixel boundaries and glints at the crystal tips.
    q=(t*(3+i%2)+.004*(r-62))%1
    if r>44+11*triangle(q):
        if q<.05:return p[6]
        return p[5 if q<.43 else 3 if q<.76 else 4]
    cleave=(v*2+u+7*i)%23
    if abs(u)>4 and (cleave==0 or (2*u-v)%24==3):return p[4]
    band=1+int(v<9)+int(v<0)+int((11<u-v<22) or q<.33)
    return p[clamp(band)]


def breaker(w,d):
    p=d.wing
    i,r,t,edge,sp,u,v,x,y=w
    # Pearls fading in size toward the hinge.
    for j in range(4):
        a,b=u+5-j*2,v-(14-j*6+i%2*4)
        sz=(1,1.3,1.7,2.2)[j]
        delta=hypot(a,b)
        if delta<sz+.94:
            if delta<sz*.66:return lit(p[6],224)
            if delta<=sz:return lit(d.gem[2],189)
            return p[3]
    if sp<1.65:return p[1]
    if edge<1.3:return p[6]
    # Each panel has its own curling breaker and a stepped band of foam.
    a=u+(6 if i==0 else -2 if i==2 else 1)
    b=v+10+i%2*2
    sw=hypot(a,b)
    phi=atan2(b,a)
    crest=6.7+1.12*phi
    if i!=3 and sw<11 and -.94*pi<phi<pi*.71:
        if abs(sw-crest)<1.07:return p[6]
        if sw<crest:return p[2 if sw<crest-2 else 4]
        if sw<crest+2:return p[5]
    line=r-49-3.1*sin(11*t+1.5*i)-1.4*sin(29*t+.2*r)
    if line>1:return p[5 if line<4 else 4 if edge>3 else 3]
    if line>-.8:return p[6]
    phase=t*6+.08*r+.28*sin(.24*r+t*3)
    level=1+int(r>14)+int(r>32)+int(r>42)
    if phase%1<.14:level+=1
    if phase%1>.78:level-=1
    return p[clamp(level)]


def canopy(w,d):
    p,h=d.wing,d.horn
    i,r,t,edge,sp,u,v,x,y=w
    # An individual flower cluster on selected branches.
    centres=(((3,-6),(-3,-8)),((-7,-4),),((4,2),(9,-1)),((0,5),))
    for cx,cy in centres[i]:
        bud=flower(u-cx,v-cy)
        if bud:return bud
    if sp<1.45:return h[2]
    # The major vein and paired sets of 8-texel leaflets.
    axis=u-round(sin(.19*v+i)*1.5)
    width=abs(axis)
    if width<=.5:return h[3] if v>1 else (235,206,75)
    if width<2 and v>-6:return h[2]
    phase=(v+round(width*.89)+(4 if axis<0 else 0)+i*2)%9
    if edge<1.4:return p[1]
    if edge<5 and phase==7 and r>43:return None
    if phase==0:return p[5] if width<9 else p[4]
    if phase==1 and width<10:return p[4]
    level=2+int(phase<=5)+int(r>40)+int(axis>0)
    if phase in (7,8):level-=2
    if sp<3:level-=1
    return p[clamp(level)]


def spiral(a,b,r):
    angle=(atan2(b,a)+pi)%(2*pi)
    length=hypot(a,b)
    return min(abs(length-r*(.16+.48*angle/(2*pi))),
               abs(length-r*(.64+.48*angle/(2*pi))) if angle<pi*1.6 else 999)


def spirit(w,d):
    p,e=d.wing,d.gem
    i,r,t,edge,sp,u,v,x,y=w
    # A lit coil at each lobe, trailing into a frayed ribbon.
    cx,cy,rad=((-2,-2,9),(0,-1,12),(-2,3,10),(0,5,7))[i]
    a,b=u-cx,v-cy
    dist=spiral(a,b,rad)
    if dist<.62:return e[3]
    if dist<1.32:return e[2]
    if dist<2.28:return p[4]
    if hypot(a,b)<rad:return p[2 if dist<5 else 1]
    stream=abs(u-3.5*sin(v*.41+i)-.12*v)
    if v<-5 and stream<1.58:return e[3 if stream<.72 else 2]
    if sp>2.6 and r>42:
        for hx,hy,rx,ry in [(-11,-9,4,5),(10,-13,3,6),(-4,-15,2,3)]:
            hole=hypot((u-hx)/rx,(v-hy)/ry)
            if hole<1:return None
            if hole<1.24:return p[4]
        if edge<4 and stream>4 and sin(r*.49+18*t+i)>.31:return None
    if edge<1.5:return e[3]
    if edge<3:return e[1]
    if sp<1.6:return p[3]
    return p[clamp(1+(r>43)+int(sin(t*16+r*.31+i)>.32))]

def linked(w,d):
    p,m,e=d.wing,d.metal,d.gem
    i,r,t,edge,sp,u,v,x,y=w
    # Hot fortress arches behind a distinct catenary. The middle panel
    # carries the keystone, the two outside ones carry small stud links.
    if i==1:
        z=gem(d,y-19,44-x,6.6)
        if z:return z
        if abs(y-19)<1.1 and 33<x<=40:return m[4 if v%3 else 1]
    if i==2 and kite(u,v+6,.86)<4.2:return gem(d,u,v+6,3.3) or m[3]
    if i<3 and sp>2:
        c=r-(29+7.3*sin(t*pi))
        # Articulated links with bright upper edge, dark lower edge.
        a=t*7 if i!=1 else t*6
        ulink=abs(a%1-.5)*5.5
        ring=abs(c)+max(0,ulink-1.6)*1.3
        if ring<2.1:
            if ring<.75:return p[0]
            return m[4 if c<-.8 else 3 if ulink>1.8 else 2]
        if ring<2.9:return m[0]
    if sp<2:return p[0]
    if edge<1.6:return p[5]
    if r>48 and 1.7<abs(u)-7<4.2 and edge<6 and i!=1:return None
    buttress=abs((t*4+.6)%1-.5)*2
    gate=39+int(buttress*5)
    if r>gate and buttress<.72:
        if r-gate<2.0:return p[5]
        return p[1 if r<53 else 2]
    return p[clamp(2+int(r>16)+int(r>45)-int(buttress>.64)-int((r+.23*u)%7<1))]


def plumage(w,d):
    i,r,t,edge,sp,u,v,x,y=w
    p,m=d.wing,d.metal
    if sp<=2:return m[4 if sp>1 else 2]
    if i==1 and r<26:
        if star(u,v-20,6):return lit((255,244,183),196)
        if abs(hypot(u,v-20)-6)<1:return m[3]
    # Three nested tiers of barbs. Tip separations follow the vane cuts.
    layers=((43,5,20),(26,4,19),(10,3,14))
    for origin,n,run in layers:
        z=(t*n+i*.075+(.12 if origin<43 else 0)+.0027*(r-origin))%1
        scale=abs(z-.5)*2
        if r<origin-4*scale:continue
        point=(r-origin)/run
        if edge<4.8 and scale>.91 and r>45:return None
        if edge<1.25:return m[4]
        if origin==43 and (edge<3.6 or point>.92-.19*scale):return m[3 if z<.33 else 4]
        if point<.06:return p[1]
        if point<.16:return p[3]
        if scale>.9:return p[2]
        if scale<.13:return p[3 if r<34 else 4]
        if z<.5:return p[6 if point>.34 else 5]
        return p[4 if (int(r+z*6)%5)>0 else 5]
    return p[3 if x%4 else 4]


def astral(w,d):
    i,r,t,edge,sp,u,v,x,y=w
    p,e=d.wing,d.gem
    if i==1:
        a,b=y-16,38-x
        ring=hypot(a,b)
        if ring<11.7:
            if ring>10:return lit(e[4 if ring>11 else 2],232)
            if kite(a,b,.43)<3.15:return lit(e[4 if a==0 else 2 if a<0 else 3],219)
            return p[0]
        if ring<13.2:return e[1]
        if min(abs(a),abs(b))<1 and ring<16:return lit(e[2],165)
    if i!=1:
        a,b=u+2,v-3
        if abs(a)+abs(b)<6.5:
            if abs(a)+abs(b)>4:return p[4]
            if star(a,b,4):return lit(e[4],202)
    if sp>3 and r>44:
        for xx,yy,n in ((-11+i,-9,5),(7,-11+i,5),(0,-15,3)):
            dist=abs(u-xx)**.62+abs(v-yy)**.62
            if dist<n**.62:return None
            if dist<(n+2)**.62:return lit(e[2],138)
    if edge<1.44:return lit(e[3],167)
    if edge<3.7:return p[4]
    if sp<2:return p[1]
    if hashp(x,y,i)%121==9:return lit(e[4],215)
    for sx,sy in ((-8,-2),(0,14),(12,-4),(-4,-9)):
        if star(u-sx,v-sy,1.8) and i!=1:return lit(e[3],202)
    step=round(4*sin(.29*u)+2*cos(.6*v))
    return p[clamp(1+int(r>28+step)+int(r>50+step)+int((r-step)%12<2))]


def regalia(w,d):
    i,r,t,edge,sp,u,v,x,y=w
    p,m=d.wing,d.metal
    if i==1:
        # Black Crown, five gold points with an ember in the centre.
        a,b=abs(u),v
        if a<13 and -11<=b<=7:
            high=-10+2*min(a,abs(6-a)+1,abs(12-a)+2)
            if b==high or b==high-1:return m[4]
            if b>high:
                if kite(a,b-1,.78)<3.1:return lit(d.gem[3],196)
                if b==5 or b==7:return m[4]
                return m[1 if a%6==3 else 3] if b!=6 else m[0]
            if star(a,b+9,1.4):return lit(d.gem[3],183)
    if i in (0,2):
        if abs(u)<1.2 and -8<=v<12:return m[2 if v%3 else 4]
        z=gem(d,u,v,6)
        if z:return z
    if edge<2.3:return m[3 if edge>1 else 4]
    if edge<4.4:return m[0]
    if sp<1.8:return d.hide[1]
    if 17<r-2*sin(t*9)<19:return m[2]
    if abs(r-51+abs(u)*.21)<1:return m[3]
    return p[clamp(2+int(t*8)%2+int(r>25)-int((r+u)%8<2))]


ARTISTS={'fire':ember,'ice':glacier,'water':breaker,'forest':canopy,'ghost':spirit,
         'nether':linked,'aether':plumage,'end':astral,'crown_mother':regalia}


@lru_cache(maxsize=4)
def vane(k,box):
    # Quantising a torn or feathered outline to the block grid can leave a
    # free-floating tip. Grow the printable grid from the leading spar.
    i=PANELS.index(box.name)
    w,_,depth=box.size
    cells={}
    for x in range(w):
        for z in range(depth):
            pos=wing_cell(k,i,x+.5,z+.5)
            if pos is None:continue
            color=ARTISTS[k](pos,MATERIALS[k])
            if color is not None:cells[x,z]=color
    stack=[(w//2,0)]
    visible={}
    while stack:
        x,z=stack.pop()
        if (x,z) not in cells:continue
        visible[x,z]=cells.pop((x,z))
        stack.extend(((x+1,z),(x-1,z),(x,z+1),(x,z-1)))
    assert len(visible)>800 and len(cells)<=12,(k,box.name,len(cells))
    return visible


def web(k,d,box,face,x,z):
    if box.name=='arm_membrane':
        a=28-x
        border=14+.3*a-2.8*sin(a*.33)
        if z>border or a>=27.5:return NONE,NONE
        # The small web under the forearm picks up the breed's root material.
        if k=='forest':color=d.wing[5 if int(a+z)%8==0 else 2+int(z*.32)%3]
        elif k in ('aether','crown_mother'):color=d.metal[3] if border-z<2 or abs(a-z)<1 else d.wing[4 if k=='aether' else 2]
        elif k=='ghost' and spiral(a-11,z-8,6)<.95:color=d.gem[3]
        elif k=='fire' and abs(sin(a*.43+z*.39))<.16:color=lit(d.gem[2],171)
        elif k=='end' and abs(kite(a-12,z-7)-5)<.8:color=lit(d.gem[2],177)
        else:color=d.wing[clamp(2+int(z>7)+int((a-z)%7<1)-int(z<2))]
    else:
        color=vane(k,box).get((int(x),int(z)))
        if color is None:return NONE,NONE
    c,glow=unpack(color)
    # Retain separate samples for both faces. Lighting on the underside is
    # intentionally cooler and darker, while holes match down to the texel.
    under=face=='up'
    if k=='ghost':
        return NONE,(*tint(c,.93 if under else 1),250 if c in d.gem else 253)
    if k=='ice':
        alpha=(138,149,157,166,178,188,203)[d.wing.index(c)]
        return NONE,(*tint(c,.91 if under else 1),alpha)
    return (*tint(c,.88 if under else 1),255),((*c,glow) if glow else NONE)

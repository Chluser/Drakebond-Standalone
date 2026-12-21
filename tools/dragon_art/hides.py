"""Anatomical material functions in unwrapped block coordinates."""
from pigments import *


@lru_cache(maxsize=16384)
def basalt(a,b):
    # Uneven basalt plates. Thin incandescent gaps branch where three meet.
    cells=[]
    for i in range(a//9-1,a//9+2):
        for j in range(b//7-1,b//7+2):
            h=hashp(i,j,567)
            x=a-(9*i+1+h%7)
            y=b-(7*j+1+(h>>5)%5)
            cells.append((x*x+1.25*y*y,x,y,h))
    cells.sort()
    q,u,v,n=cells[0]
    return (sqrt(cells[1][0])-sqrt(q),sqrt(cells[2][0])-sqrt(q),u,v,n)


def volcanic(d,a,b):
    p=d.hide
    gap,branch,u,v,h=basalt(a+11,b+7)
    heat=sin((a+b)*.23)+sin((a-2*b)*.13)
    if gap<.84:
        if branch<1.6 and heat>-.75:return lit(d.gem[3],240)
        if heat>.13:return lit(d.gem[2 if heat<1.01 else 3],203)
        if heat>-.44:return lit(d.gem[1],123)
        return p[0]
    if gap<2 and heat>.25:return d.belly[1 if heat<1 else 2]
    s=2+(h%4==0)
    if gap<2.8 and v<0:s+=1
    if v>=1 and u>=0:s-=1
    if v==0 and u==2 and h%3==0:s+=1
    return p[s]


def frost(d,a,b):
    # Canted planes catch two different directions of light.
    row=(b+a//4)//8
    u=(a+row*7)%13
    v=(b+a//4)%8
    if u==v or u+v==12:return d.hide[6 if v<5 else 4]
    if u==v+1 or u+v==11:return d.hide[2 if row%3==0 else 3]
    if v==0:return d.hide[5]
    return d.hide[4 if u<v else 2 if u>12-v else 5 if v<3 else 3]


def water(d,a,b):
    row=b//5
    u=(a+3*(row%2))%7
    depth=(b%5)-[0,1,1,2,1,1,0][u]
    return d.hide[1 if depth==-2 else 4 if depth==-1 else 3 if depth==0 else 2 if depth>1 else 3]


def frond(d,a,b):
    # Offset, overlapping lanceolate leaves; one bold midrib per leaf.
    row=b//6
    u=(a+4*(row%2))%9
    v=b%6
    base=2+int(hashp((a+4*(row%2))//9,row,314)%3==1)
    if u<2 and v<2:return d.hide[1]
    if abs(v-2)>[1,2,3,3,3,2,2,1,0][u]:return d.hide[1]
    if v==3-u//4:return d.hide[5 if u<6 else 4]
    if v==0 or u==2 and v<3:base+=1
    if v>3 and u>3:base-=1
    return d.hide[base]


def wraith(d,a,b):
    v=(b+round(1.7*sin(a*.34)))%7
    return d.hide[3 if v in (1,2) else 1 if v==6 else 2]


def ribplate(d,a,b):
    offset=(a-b//2)//9
    u=(a-b//2)%9
    if u==0:return d.hide[0]
    if u==1:return d.hide[4 if b%10>1 else 5]
    if u==2:return d.hide[3]
    if u>=7:return d.hide[1]
    return d.hide[2+(offset%3==1)]


def plume(d,a,b):
    v=(b+a//4)%8
    u=(a+((b+a//4)//8)*5)%11
    if abs(v-4)>[2,3,4,4,4,4,4,3,3,2,1][u]:return d.hide[1]
    if v==4:return d.hide[3]
    return d.hide[5+(v<3) if v<4 else 3+(u<8)]


def amethyst(d,a,b):
    v=(b-a//3)%10
    u=(a+((b-a//3)//10)*4)%13
    if v==0 or u==0:return d.hide[0]
    if u==1 or (v==1 and u<6):return d.hide[4 if v<=2 else 3]
    if v==8 and u<7:return d.hide[1]
    return d.hide[2 if u<7 else 1]


def imperial(d,a,b):
    u=(a+4*(b//7%2))%9
    v=b%7
    edge=v+abs(u-4)*.53
    return d.hide[1 if edge>=7 else 4 if edge>5.9 else 2 if u<4 else 3]


BASE={'fire':volcanic, 'ice':frost, 'forest':frond, 'water':water,
      'aether':plume, 'ghost':wraith, 'nether':ribplate, 'end':amethyst,
      'crown_mother':imperial}


def bark(d,a,b):
    w=(a+round(sin((b+a)*.42)))%7
    return d.horn[1 if w in (0,1) else 3 if w==2 else 2]


def flank(k,d,s,y):
    # Side strip is 64 x 24. Scales read at close range; larger markings
    # are anchored between the two forelegs and the hip.
    p,q,e,h,m=d.hide,d.belly,d.gem,d.horn,d.metal
    if k=='fire':
        ridge=5+round(2*sin(s*.27))
        if y<ridge and (s+2*y)%13<2:return p[4 if y>1 else 5]
        if y>=17+round(sin(s*.41)) and (s+y//3)%11 in (2,3):return q[2]
    elif k=='forest':
        stem=10+round(3*sin(s*.185))
        for cx,cy in [(9,7),(27,12),(44,6),(55,12)]:
            bloom=flower(s-cx,y-cy)
            if bloom:return bloom
        if y==stem+1:return h[1]
        if y==stem:return h[3]
        if (s+y)%13==0 and abs(stem-y)<4:return h[2]
    elif k=='ghost':
        # Spectral ribs arc back from the luminous spine to a dark chest.
        line=4+round(1.5*sin(s*.18))
        if y==line:return lit(e[3],165)
        if y<line:return p[2 if y else 4]
        if s<52:
            row=(s+1)//8
            u=(s+1-int((y-6)**2*.038))%8
            end=17-abs(row-3)
            if y<end:
                if u in (1,2):return q[3 if u==1 else 2]
                if u==3:return p[4]
                if u==0 and y<line+5:return lit(e[2],155)
                if u==5:return p[0]
                return p[1]
        if s>=52:
            z=gem(d,s-57,y-11,4)
            if z:return z
    elif k=='ice':
        for cx,cy in ((10,10),(34,9),(54,14)):
            u,v=s-cx,y-cy
            if abs(u)<=5 and abs(v)<=5:
                if star(u,v,5) or abs(u)==abs(v)<4:return lit(p[6],163) if abs(v)+abs(u)<3 else p[6]
                if abs(u)+abs(v)<5:return p[2]
    elif k=='water':
        high=6+round(2.4*sin(s*.22))
        low=14+round(2*sin(s*.19))
        if y<high:return p[1 if y>1 else 2]
        if y==high:return p[4]
        if y==low:return p[5]
        if y>low:return p[4 if (s+y)%5 else 5]
        if s%8==4 and y==high+3:return lit(e[4],242)
        if abs(s%8-4)+abs(y-high-3)<=1:return lit(e[2],188)
        if s%8==0 and y==high+2:return lit(e[2],164)
    elif k=='nether':
        for cx in (9,34,54):
            z=gem(d,s-cx,y-10,4)
            if z:return z
        dy=y-9-round(3*abs(sin((s-9)*pi/24)))
        if dy in (-2,2):return p[0]
        if dy in (-1,0,1):return m[3 if (s+dy)%4==2 else 1+int(dy<1)]
        if y<6 and (s+y//2)%10==4:return e[1]
    elif k=='end':
        for cx,cy,r in ((12,7,3),(25,12,2),(39,10,6),(55,7,3)):
            dist=kite(s-cx,y-cy)
            if dist==r:return lit(e[3],213)
            if dist==r+1:return p[4]
            if dist<r:return lit(e[2],231) if dist==0 else p[0]
        if (s+3*y)%17==1 and abs(y-10)<6:return p[5]
    elif k=='aether':
        if s<19:
            dy=abs(y-9)
            if abs(dy+abs(s-8)-7)<1:return m[3]
            if star(s-8,y-9,6):return lit(m[4],174)
        edge=15-(s+3)%14//4
        if y==edge:return h[4]
        if y==edge+1:return h[2]
    else:
        row=5+int(abs(sin((s-4)*pi/17))*6)
        if y==row:return m[4]
        if y==row+1:return m[2]
        for x in (4,21,38,55):
            z=gem(d,s-x,y-7,4)
            if z:return z
        if (s%17==12 and 12<=y<=15):return lit(e[2],152)
    return BASE[k](d,s,y)


def belly(k,d,s,t,step):
    # Each throat has its own rhythm, continued onto the underside of
    # the segmented neck and tail. Low-contrast seams keep them readable in motion.
    b=d.belly
    if k=='fire':
        u=(s+abs(t)//3)%step
        return b[1 if u<=1 else 3 if u==2 and t<8 else 2]
    if k=='ice':
        u=(s+t//2)%step
        return b[4 if u==0 else 2 if u<2 else 3]
    if k=='forest':
        if step==5:return b[2 if (s+t)%5 else 1]
        return b[1 if (s+t)%8<2 else 3 if t<=6 else 2]
    if k=='water':
        return b[3 if t<7 else 2 if int(s-t)%7>1 else 3]
    if k=='ghost':
        return b[2] if (s+t//2)%step in (0,1) else d.hide[1]
    if k=='nether':
        return b[1 if s%step>1 else 2 if abs(t)>2 else 0]
    if k=='end':
        if t<5 and (s+2*t)%step==0:return b[2]
        return b[1] if (s+t)%step==1 else b[0]
    if k=='aether':
        u=(s-t//3)%step
        return b[2 if u==0 else 4 if t<6 else 3]
    return b[3 if s%step==0 else 1 if s%step<3 else 2]


def torso(k,d,box,face,x,y,z):
    w,h,depth=box.size
    part=box.material
    p,b,e,r,m=d.hide,d.belly,d.gem,d.horn,d.metal
    s=depth-1-z if part=='tail' else z
    across=abs(2*x-w+1)//2
    if face in ('north','south'):
        if y>h*.64:return belly(k,d,y,across,5)
        return BASE[k](d,x,y)
    if face=='up':return belly(k,d,s,across,7 if part=='body' else 5)
    if face=='down':
        if part=='body':
            if across<2:
                if k in ('ghost','end') and across==0 and s%6<3:return lit(e[2],151)
                return r[2 if s%7 in (0,1,2) else 1]
            if across==2:return p[0]
            if k=='forest' and across>6 and s%17<5:
                bloom=flower(across-8,s%17-2)
                if bloom:return bloom
        else:
            if across==0:return (r[3] if k in ('nether','aether','crown_mother') else p[4]) if s%5 else p[0]
            if across==1:return p[1]
            if part=='tail' and s==8:return e[1] if k in ('fire','end') else p[5]
        return BASE[k](d,s,across)
    if part=='body':
        line=17+round(1.45*sin(s*.205))
        if y>=line:
            return b[0] if y==line else belly(k,d,s,y-line+5,7)
        return flank(k,d,s,y)
    # Neck and tail repeat on articulated joints. Keep lines continuous at
    # either end and save the very bright accents for one small run per joint.
    if y>=7:return belly(k,d,s,y-4,5)
    if y==6:return b[2] if k in ('ice','aether','water') else b[0]
    if y<=1:return p[3 if y else 4] if s<7 else p[2]
    if k=='fire':
        if abs(y-3-(s//4)%2)==0 and 1<s<7:return lit(e[2 if s>2 else 3],173)
        return p[1 if s in (2,8) else 3 if y==2 else 2]
    if k=='ghost':
        if s in (3,4) and y>=3:return b[3 if s==3 else 2]
        if y==2:return lit(e[2],164)
        return p[1] if s<=6 else p[2]
    if k=='water':
        if s in (2,7) and y==3:return lit(e[3],219)
        if y==4:return p[5]
        return p[2] if y<4 else p[4]
    if k=='forest':
        if y==3+(s//4)%2:return r[3]
        return frond(d,s,y)
    if k=='end':
        a=abs(y-4)+abs(s-4)
        if a==2:return p[5]
        if a==0:return lit(e[2],209)
        return p[1 if s>=6 else 2]
    if k=='ice':
        if s==y+1:return p[6]
        if s+y==9:return p[1]
        return frost(d,s,y)
    if k=='nether':
        if s-y==2:return r[2] if part=='neck' else p[5]
        if s-y==1:return p[0]
        return p[2 if y>3 else 3]
    if k=='crown_mother':
        if y==3 or s in (3,4) and y>=4:return m[3 if s%5 else 4]
        return p[1+(s%4>0)]
    if s==5-abs(y-4):return m[3]
    return plume(d,s,y)

def faceplate(k,d,box,face,x,y,z):
    p,b,e,r,m=d.hide,d.belly,d.gem,d.horn,d.metal
    w,h,depth=box.size
    off=abs(x-w*.5+.5)
    side=face in ('west','east')
    top=face=='down'
    if box.material=='head':
        if side:return cheek(k,d,z,y)
        if face=='south':return BASE[k](d,x,y)
        if face=='up':return belly(k,d,z,round(off),5)
        v=z if top else y
        # The curved bridge continues over the forehead onto the crown.
        chevron=(v+round(off))%7
        if k=='fire':
            if top and 2<z<14 and abs(off-round(1.7+sin(v*.58)))<.7:return lit(e[2],190)
            if chevron==0:return p[1]
            return p[3 if chevron==1 else 2]
        if k=='forest':
            if top:
                crown=flower(off-.5,z-5)
                if crown:return crown
            if round(off+.5)+v==7:return r[3]
            return frond(d,v,x)
        if k=='ghost':
            if abs(off-.5-abs(v-6)*.54)<.66 and v<10:return lit(e[3],199)
            if off<3 and not top:return p[4 if v>3 else 3]
            return wraith(d,x,v)
        if k=='water':
            if top and off<2 and 3<=v<12:return p[4 if v%4 else 6]
            if off>4 and 3<=v<=6:return p[4 if v==5 else 2]
            return p[3 if (v+int(off))%5==1 else 2]
        if k in ('end','crown_mother','aether'):
            if top:
                z=gem(d,off-.5,v-6,4)
                if z:return z
            if chevron in (1,2) and (k=='aether' or off<5):return m[3] if k!='end' else p[4]
            return BASE[k](d,x,v)
        if k=='nether':
            if top and v>3 and abs(off-(v-3)*.65)<1:return p[5]
            if not top and off<2:return p[1]
            return ribplate(d,x,v)
        if abs(off+v-7)<1:return p[6]
        return frost(d,x,v)
    if box.material=='nostril':
        if face=='north':return lit(e[2],169) if y==1 and k in ('fire','nether','ghost') else p[0]
        if top:return p[4 if z<2 else 3]
        return p[1 if z<3 else 2]
    muzzle=box.material=='muzzle'
    if face in ('down','up'):
        if not muzzle and top:return (58,21,36) if off<4 and z<13 else p[0]
        if not top:return belly(k,d,z,round(off),5)
        ridge=int(off)+z//2
        if k=='ghost' and off<1 and 2<z<12:return lit(e[2],135)
        if k in ('aether','crown_mother','nether') and int(off)==(z//3)%4:return r[3]
        if k=='water' and off<=1:return p[4+(z%4==0)]
        if z==0:return p[1]
        if off>4:return p[1 if k!='ice' else 3]
        if k=='forest':return frond(d,x,z)
        if k=='ice':return frost(d,x,z)
        return p[(3 if k!='aether' else 5) if ridge%5 else 2]
    # Teeth are part of the lip rather than a repeating stripe on the chin.
    if face=='north':
        if muzzle:
            if k=='ghost' and off<2 and y<=2:return p[0]
            if k=='aether' and off<3 and y<3:return p[5]
            if k=='water' and y==2:return p[4]
            if k=='ice' and y<=1:return p[5]
            if y>=3:return p[0] if off<4 or y==4 else b[1]
            if off>3 and y<2:return p[1]
            if y==1 and 2<off<4:return p[0]
            return p[3 if y<2 else 2]
        if y==0:return r[4] if 2<off<4 else p[0]
        return b[1 if y==3 else 3]
    if muzzle:
        if y==4:return p[0]
        if y==3 and z in (2,3,7,10):return p[0]
        if k=='ghost' and y==1 and 5<z<12:return lit(e[2],190)
        if k=='nether' and z in (4,8) and y in (1,2):return p[5]
        if k=='fire' and z in (2,3) and y==0:return lit(e[1],113)
        if k=='water' and (z+y)%5==0:return p[5]
        if k=='forest' and y==3:return b[2]
        if k=='end' and z==8-y:return p[5]
        if k=='ice':return p[5 if (z+y)%5 else 3]
        if k in ('aether','crown_mother') and y==3:return r[3]
        return p[(5 if k=='aether' else 3) if y==0 or (z+y)%6==3 else 2]
    teeth={'fire':(2,3,7,11),'ice':(1,4,5,9),'water':(3,8,11),'forest':(2,3,6,9),
           'ghost':(1,3,5,7,9,11),'nether':(1,2,6,7,10),'aether':(2,3,9),
           'end':(2,5,8,11),'crown_mother':(2,3,7,8,11)}[k]
    if z in teeth and (y==0 or y==1 and (z==teeth[0] or z+1 in teeth)):
        return r[4] if k in ('ice','ghost','end','water','aether') else IVORY_TIP
    if y==0:return p[0]
    if k=='ghost' and z>=4 and y==2:return b[4]
    return b[1 if y==3 or z%5==0 else 3 if y==1 else 2]


IVORY_TIP=(255,231,173)


def crest(k,d,box,face,x,y,z):
    p,r,m,e=d.hide,d.horn,d.metal,d.gem
    band=box.material.removeprefix('fire_')
    if band=='brow':
        if k=='forest' and z in (1,2) and y<2:return (244,206,93)
        if k=='forest':return p[4 if y<2 else 2] if z<5 else r[2]
        if k=='nether':return p[5 if y==0 else 2] if z<=4 else r[3]
        if k in ('aether','crown_mother'):return m[4 if y==0 else 2 if y==1 else 1]
        if k=='ghost' and y==1:return lit(e[3],173)
        if k=='water':return p[6 if y==1 else 4 if y==0 else 1]
        if k=='ice':return p[6 if y==0 or z<3 else 4]
        if k=='end':return r[3] if y==0 else p[2]
        return p[4 if y==0 else 2 if y==1 else 1]
    if band=='horn':
        if k=='ghost' and y<2:return lit(e[3],188)
        if k=='water':return p[5 if y<2 else 4 if y<4 else 2]
        if k=='forest':return p[5 if z<4 else 3] if y<3 else r[2]
        if k=='fire':return lit(e[2],128) if y==0 else r[2] if y==1 else p[2]
        if k=='end':return r[4 if y==0 else 3 if y<2 else 1]
        return r[min(4,max(0,4-y+int(z%5==1)))]
    # Tip of the four-section horn. The ring cadence and the direction
    # of the bright edge are tied to the material of each breed.
    s={'socket':0,'shaft':5,'blade':11,'point':15}[band]+z
    top=face in ('down','north')
    if k=='forest':
        return r[1 if s in (2,3,9,13) else 4 if s>14 else 3 if top else 2]
    if k=='ice':
        return r[4 if top or s>=15 else 3 if s%7>2 else 1 if y else 2]
    if k=='ghost':
        return lit(e[3 if s>14 else 2],210) if s>=11 else p[4 if top else 1+(s%4!=0)]
    if k=='end':
        if s%6==1:return p[1]
        if s>13 and top:return lit(r[4],151)
        return r[4 if top else 2+(s%5<2)]
    if k=='water':
        return r[4 if s>14 else 3 if top else 2 if s%4 else 1]
    if k=='nether':
        if s<=3:return p[1+(s%2)]
        if s in (4,5):return m[3 if s==4 else 1]
        return r[4 if top or s>=14 else 1 if s in (8,12) else 3]
    if k=='crown_mother':
        return lit(e[3],184) if s==7 else m[4 if top or s>=15 else 1 if s in (2,9,14) else 3]
    if k=='aether':
        if s<4:return p[6 if top else 4]
        return m[1 if s%5==0 else 4 if top or y==0 else 3]
    return r[1 if s in (2,7,11,15) else 4 if top and s>4 else 3 if s>=6 else 2]


def leg(k,d,box,face,x,y,z):
    p,q,r,m,e=d.hide,d.belly,d.horn,d.metal,d.gem
    w,h,depth=box.size
    s=z if face in ('east','west') else x
    band=box.material.removeprefix('fire_')
    if band in ('nail','tip'):
        if k=='nether':return r[4 if z==0 else 3 if y==0 else 2]
        if k=='fire':return p[5] if z==2 else (246,204,141)
        if k=='ghost':return lit(e[3],165) if band=='tip' else q[3]
        return r[4 if z==0 or band=='tip' else 3 if y==0 else 2]
    if band.endswith('pad') or band in ('foot','digit'):
        if face=='up':return p[1]
        if band=='digit' and z==0:return r[2]
        if k=='forest':return bark(d,x,z)
        if k=='ghost':return q[2] if x%3!=2 else p[1]
        if k=='ice':return frost(d,x,z)
        if k=='water':return p[4 if x%3 else 2]
        if k=='nether':
            if band=='foot' and z in (2,3) and y==0:return p[4]
            return p[0 if y>1 else 1 if x%3 else 2]
        if k in ('aether','crown_mother'):
            if z==2 and band!='digit':return m[3]
            if k=='aether':return p[3 if y>1 else 5 if x%3 else 4]
            return p[1 if y>1 else 3 if x%3 else 2]
        if k=='end' and z<3 and x%3==0:return p[4]
        return p[1 if y>1 else 3 if z%3 else 2]
    if band=='leg':
        is_thigh='thigh' in box.name
        centre=abs(2*s-w+1)//2
        if face in ('down','up'):return BASE[k](d,x,z)
        if is_thigh:
            if k in ('nether','crown_mother') and 4<=y<=13:
                z=gem(d,centre,y-9,3)
                if z:return z
            if k=='water' and y==6+centre:return lit(p[5],141)
            if k=='forest':
                bloom=flower(centre,y-10)
                if bloom and face in ('west','east'):return bloom
            if k=='ghost':
                if y==6+centre:return lit(e[2],173)
                return q[2 if centre else 3] if centre<2 and 6<y<h-2 else p[1+(y%5>2)]
            if k=='aether' and y in (12-centre,13-centre):return m[3]
            if k=='end' and kite(centre,y-10)==3:return lit(e[2],175)
            return BASE[k](d,s,y)
        if k=='forest':
            if y in (h-6,h-5,h-2):return p[5 if y==h-6 else 3]
            return bark(d,s,y)
        if k=='ghost':
            if centre==2 and y in (h-5,h-4):return lit(e[2],140)
            return q[3 if y>2 else 2] if centre<1.6 else p[1]
        if k=='ice':return p[5] if y==h-4 else frost(d,s,y)
        if k=='water':
            if y in (h-6,h-3):return p[5]
            return p[1] if y>h/2 else water(d,s,y)
        if k=='fire':
            if y==h-5 or (s==2 and y>h-6):return lit(e[2],178)
            return p[1 if y>h-5 else 2+(y%4==0)]
        if y>=h-6:
            if k=='end':return p[4 if y==h-4-centre else 1]
            if y in (h-2,h-6):return m[3] if k!='nether' else p[4]
            if centre==0 and y==h-4:return lit(e[2],180)
            return p[0 if k!='aether' else 4]
        return BASE[k](d,s,y)
    raise ValueError(band)


def wing_spar(k,d,box,face,x,y,z):
    p,m,h,e=d.hide,d.metal,d.horn,d.gem
    w=box.size[0]
    t=w-1-x
    top=face=='down' or y==0
    if w<70:
        # Keep the knuckles chunky. Each joint gets a separate construction
        # and a highlight, not painted rings repeated across the whole wing.
        band=y if face in ('north','south') else z
        edge=(band==0 if face!='down' else z==0)
        joint=min(x,t)<4
        if k=='forest':
            if 5<t<15 and abs((t+band)%10-5)<3:return p[4 if edge else 2]
            return bark(d,band,t) if not edge else h[3]
        if k=='ghost':
            if (t+band//2)%19 in (2,3) and not joint:return lit(e[2],142)
            return p[4 if edge else 3 if joint else 1+(band<3)]
        if k=='ice':return h[4 if edge or (t+band*2)%12<2 else 3 if top else 1+int(band<2)]
        if k=='water':
            if edge and t%5<2:return p[5]
            return p[4 if edge else 3 if joint or band==2 else 2]
        if k=='aether':
            if joint or (t+band)%17<3:return m[4 if edge else 3 if top else 2]
            return p[6 if edge else 4 if top else 2]
        if k=='nether':
            if joint:return h[3 if edge else 2 if top else 1]
            return p[1 if t%11==1 else 4 if edge else 3 if top else 2]
        if k=='end':
            return p[5 if (t+band)%16==3 else 4 if edge else 2 if top else 1]
        if k=='crown_mother':
            if joint or (t+band)%19 in (1,2,3):return m[4 if edge else 2]
            return p[4 if edge else 2]
        if (t+band//2)%16==5:return lit(e[2],170)
        return p[4 if edge else 1 if joint else 2 if t%8>1 else 3]
    if k=='forest':return bark(d,y+z,t) if not top else h[3 if t%6 else 2]
    if k=='ghost':
        if top and t%16 in (2,3,4):return lit(e[2],160)
        return p[4 if top else 1 if t%9==0 else 2]
    if k=='ice':return h[4 if top and t%11<8 else 2+(t%6>1)]
    if k=='water':
        if t%11==4 and top:return p[5]
        return p[3 if top else 1 if t%6 else 2]
    if k=='aether':return m[4 if top and t%9!=0 else 2 if t%9<2 else 3] if top else p[3]
    if k=='nether':
        if t%16 in (2,3,4):return m[2 if t%16==3 else 1]
        if t>58:return h[3] if t>62 else h[1]
        return p[3 if top else 1 if t%6 else 2]
    if k=='end':return p[5 if t%12 in (1,2) else 3 if top else 1]
    if k=='crown_mother':return m[3] if t%10<3 else p[3 if top else 1]
    if t%17==2:return lit(e[2],127)
    return p[1 if t%8 in (0,1) else 3 if top else 2]


def surface(k,d,box,face,x,y,z):
    mat=box.material
    w,h,depth=box.size
    # Clamp the shared edge and convert the face centre to an integer texel.
    x,y,z=min(w-1,int(x)),min(h-1,int(y)),min(depth-1,int(z))
    if mat in ('neck','tail','body'):c=torso(k,d,box,face,x,y,z)
    elif mat in ('head','muzzle','jaw','nostril'):c=faceplate(k,d,box,face,x,y,z)
    elif mat in ('horn','fire_socket','fire_shaft','fire_blade','fire_point','fire_brow'):c=crest(k,d,box,face,x,y,z)
    elif mat=='bone':c=wing_spar(k,d,box,face,x,y,z)
    else:c=leg(k,d,box,face,x,y,z)
    color,light=unpack(c)
    shade={'up':.82,'down':1.04,'north':1.0,'south':.94,'east':1.,'west':1.}[face]
    return (*tint(color,shade),255),((*color,light) if light else NONE)

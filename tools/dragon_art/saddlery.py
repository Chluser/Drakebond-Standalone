"""Saddle blankets, girths and buckles fitted to the 24 x 64 back."""
from pigments import *
from wing_patterns import spiral


def blanket(k,d,u,v):
    # Centred on the saddle. The stitched border is one texture pixel wide.
    r=abs(u)
    t=abs(v)
    p,m,h,e=d.hide,d.metal,d.horn,d.gem
    if r==7 or t==12:return m[0]
    if r==6 or t==11:return m[3] if (v+u)%5 else m[4]
    if k=='fire':
        if t==r or t+r==10:return e[2]
        return d.wing[2 if r<=2 else 1]
    if k=='ice':
        if star(u,v,5) or abs(u)==t<5:return m[4]
        return p[2 if (u+v)%6 else 4]
    if k=='ghost':
        if spiral(u,v,5)<.76:return e[2]
        return m[1 if r<4 else 0]
    if k=='water':
        if abs(v-3*sin(u*.51))<.8 or abs(v-3*sin(u*.51)-5)<.8:return p[5]
        return p[2 if t>3 else 1]
    if k=='forest':
        c=flower(u,v)
        if c:return unpack(c)[0]
        if v==0 or abs(u)==abs(v)-2:return p[4]
        return p[2 if t<=7 else 1]
    if k=='nether':
        if t+r==5 or t+r==8:return m[3]
        if t+r<3:return p[5]
        return p[1]
    if k=='aether':
        if t==r+2 or r==0:return m[4]
        return p[2 if abs(v)>6 else 3]
    if r+t==5:return e[2]
    return p[1 if (u-v)%8 else 4]


def saddle(k,d,box,face,x,y,z):
    if box.name!='body' or k=='crown_mother':return NONE
    s=int(z)
    rx=int(abs(x-12))
    m=d.metal
    if face=='down' and 8<=s<=33 and rx<=7:
        return (*blanket(k,d,int(x-12),int(z-21)),255)
    if face not in ('down','up','east','west'):return NONE
    j=int(y)
    if face in ('east','west'):
        # Two narrow under-belly straps, each with a small enamel buckle.
        for anchor in (11,30):
            rx=abs(s-anchor)
            if j<4 and rx<4-j//2:return (*m[3 if j==0 else 1],255)
            if rx<=2 and 6<=j<=11:
                if rx==2 or j in (6,11):return (*m[4 if j==6 or s<anchor else 2],255)
                if rx==0 and j in (8,9):return (*d.gem[2],255)
                return (*m[0],255)
    if 10<=s<=12 or 29<=s<=31:
        return (*m[1 if s in (11,30) else 0],255)
    return NONE

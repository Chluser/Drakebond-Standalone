from PIL import Image,ImageDraw
from pathlib import Path as P
import random,math
base=P(__file__).parent/'src/main/resources/assets/drakebond/textures'
for part in ['entity','block']:(base/part).mkdir(exist_ok=True,parents=True)
rng=random.Random(67)
skin=Image.new('RGBA',(256,256));light=Image.new('RGBA',skin.size)
a=ImageDraw.Draw(skin);g=ImageDraw.Draw(light)
def shade(col,v):return tuple(max(0,min(255,c+int(v))) for c in col)
def tile(x,y,w,h,col,pattern='scales'):
 for j in range(h):
  for i in range(w):
   u=x+i;v=y+j
   if pattern=='scales':
    row=j//4
    dx=(i+3*(row%2))%6
    dy=(j-(1 if dx in (2,3) else 0))%4
    b=[10,1,-2,-10][dy]-(7 if dx==0 else 0)+3*math.sin(v*.54+u*.36)+rng.randint(-3,3)
   elif pattern=='plate':b=10*math.cos(j*.46)+(-14 if j%6==0 else 0)+rng.randrange(6)
   elif pattern=='sail':b=-j*.52+5*math.sin(i*.27+j*.24)+rng.randrange(5)
   else:b=6*math.cos(i*.83+j*.16)+rng.randint(-5,5)
   skin.putpixel((u,v),shade(col,b))
tile(0,0,256,256,(38,32,61))
tile(114,0,72,65,(88,62,121),'plate')
tile(191,0,38,31,(221,197,158),'horn')
tile(191,32,54,18,(102,51,153),'horn')
tile(201,51,51,20,(105,21,59),'horn')
tile(230,0,22,10,(149,58,224),'horn')
a.rectangle((230,0,250,10),'#a653ef');g.rectangle((230,0,250,10),'#6b18af')
for x in [232,237,239,244]:
 a.rectangle((x,6,x+1,7),'#fff3ff');g.rectangle((x,6,x+1,7),'#ffcaff')
for x in [233,242]:
 a.line((x,6,x,7),'#311449');g.line((x,6,x,7),'#23062b')
for i in range(2):
 a.rectangle((232+6*i,5,234+6*i,5),'#331448')
for x in range(194,242,5):
 a.line((x,34,x+2,43),'#bb7fee',2)
 g.line((x,34,x+2,43),'#632aa3')
for i in [3,4,10,11,17,18,24,25,31]:
 a.line((34,18+i,53,18+i),'#54436c')
for i in range(5):
 for side in (-1,1):
  x=44+side*(4+i);y=20+6*i
  a.polygon([(x,y),(x+side*2,y+2),(x,y+4)],'#7954a0')
  g.point((x,y+2),'#683994')
# saddle leather with gilt piping
tile(0,160,130,39,(95,39,40),'plate')
for y in [163,165,181,182,189,193]:a.line((0,y,129,y),'#e3ac5f',1)
for x in [4,22,30,48,73,90,111]:
 a.line((x,160,x,184),'#d59948',2)
 a.rectangle((x,171,x+1,174),'#f9ea9c')
# Wing panels, top and underside. The turning vanes form a star field.
def membrane(x,y,w,h,tip):
 for alt in range(2):
  u=x+h+w*alt
  for i in range(w):
   edge=round(h-1-(.24 if tip else .06)*h*math.sin(i*math.pi/w))
   for j in range(h):
    if j>edge:
     skin.putpixel((u+i,y+j),(0,0,0,0));continue
    q=j/max(1,edge);z=i/w
    v=7*math.sin(z*12+q*4)+3*math.sin(z*44-q*3)+rng.randint(-3,4)
    c=(int(46+70*q),int(29+20*q),int(85+83*q))
    if j in (edge,edge-1):c=(188,117,231) if j==edge-1 else (47,25,75)
    if i<2 or i>w-2:c=(46,32,70)
    if j>5 and j<edge-2 and rng.random()<.014:
     c=(205,151,247);g.point((u+i,y+j),'#9356c9')
    skin.putpixel((u+i,y+j),shade(c,v))
membrane(0,202,24,28,False)
membrane(60,200,26,30,False)
for length in [35,39,43]:membrane(129,125,19,length,True)
skin.save(base/'entity/nocturne.png');light.save(base/'entity/starlight.png')
for stage in range(4):
 egg=Image.new('RGBA',(16,16));h=ImageDraw.Draw(egg)
 for y in range(16):
  for x in range(16):
   v=[0,12,4,-5][(y+int((x+2*(y//4))%4==0))%4]+rng.randint(-3,3)
   h.point((x,y),shade((41,29,61),v))
 for x in [3,11]:
  h.polygon([(x,4),(x+2,7),(x,11),(x-2,7)],'#7441a6')
  h.line((x,6,x,8),'#fbdbff')
 for n in range(stage):
  x=[7,14,1][n];y=n*4
  h.line([(x,y),(x-2,y+3),(x+1,y+5),(x-1,y+7)],'#f6afff',1)
 egg.save(base/f'block/egg{stage}.png')

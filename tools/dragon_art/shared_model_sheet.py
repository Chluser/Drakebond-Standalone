"""Comparable fixed-pose views of all eight atlas sets on the one approved mesh."""
from fire_pilot_preview import *
from PIL import Image,ImageDraw
NAMES=[('fire','Огненный'),('ghost','Призрачный'),('aether','Эфирный'),('end','Края'),
       ('forest','Лесной'),('ice','Ледяной'),('nether','Незерский'),('water','Водный')]
def run(out):
    w=580;h=263;off=36;gap=18;w2=w*2+2*off+gap
    paper=Image.new('RGB',(w2,4*(h+65)+178),'#101820'); d=ImageDraw.Draw(paper)
    d.text((off,17),'D R A K E B O N D   /   2 . 0',font=font(17),fill='#e8a973')
    d.text((off,44),'Восемь пород, одна модель',font=font(47,True),fill='#f5f0e5')
    d.text((off,107),'3D-рендер • одинаковые ракурс, поза и свет',font=font(23),fill='#afc0c6')
    for i,(tag,label) in enumerate(NAMES):
        x=off+(i%2)*(w+gap);y=157+(i//2)*(h+65)
        im=image_view((w,h),(-.74,-.45,-1),'glide',breed=tag,padding=.91)
        paper.paste(im,(x,y));d.text((x+1,y+h+7),label,font=font(24,True),fill='#e5ded2')
        d.text((x+w-90,y+h+12),tag.upper(),font=font(14),fill='#acaaa5')
    paper.save(out,optimize=True)
if __name__=='__main__':
    import sys
    run(Path(sys.argv[1]))

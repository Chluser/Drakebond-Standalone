package ru.drakebond;

import net.minecraft.world.phys.Vec3;

import static ru.drakebond.Art.*;
import static ru.drakebond.ElementMesh.radial;

/** Motion accents for the existing silhouettes. Everything is transient: frost
 * fissures, embers and splinters are geometry, never destructive block updates. */
final class SpellMotion {
    private static final double TAU=Math.PI*2;
    private static final Vec3 UP=new Vec3(0,1,0);
    private SpellMotion(){}

    private static double ease(double u){
        u=Math.min(1,Math.max(0,u));
        return u*u*(3-2*u);
    }
    private static double noise(int n){
        int hash=(n^0x93d1)*0x45d9f3b;
        hash=(hash^hash>>>16)*0x45d9f3b;
        return ((hash^hash>>>16)&65535)/65535.;
    }
    private static boolean cold(int i){return i==FROST || i>=LANCE&&i<=ZERO;}
    private static boolean wet(int i){return i>=JET&&i<=DEPTHS;}
    private static boolean green(int i){return i==GRACE||i>=ROOTS&&i<=TREE;}

    static void windup(ElementMesh m,int id,Vec3 center,Vec3 dir,double time,int opacity){
        int wind=ElementRules.windup(id);
        double draw=ease(time/wind);
        double snap=ease((time-wind)/7);
        double reach=(1-draw)*2.1+.35+snap*1.65;
        int a=(int)(opacity*(1-snap)*.86);
        Vec3 normal=dir.lengthSqr()<.01 ? UP : dir.normalize();
        Vec3 side=normal.cross(Math.abs(normal.y)>.9?ElementMesh.EAST:UP).normalize();
        Vec3 top=normal.cross(side);
        Vec3 origin=center.add(normal.scale(.26+draw*2.35+snap*.7));
        for(int i=0;i<6;i++){
            double angle=TAU*i/6+time*.12+draw*1.18;
            Vec3 offset=side.scale(Math.cos(angle)).add(top.scale(Math.sin(angle)));
            Vec3 pt=origin.add(offset.scale(reach));
            Vec3 back=pt.subtract(normal.scale(.38+(1-draw)*.4));
            m.glow(back,pt,.052,TINT[id],a);
            m.crystal(pt,pt.add(offset.scale(.28)),.065,0xfffcf4db,a);
        }
    }

    /** Moving broken seams leading away from a cold impact. */
    static void frost(ElementMesh m,Vec3 base,double radius,double u,int a) {
        for(int i=0;i<8;i++){
            double angle=TAU*i/8+noise(i)*.27;
            Vec3 prev=base;
            for(int j=1;j<=6;j++){
                double v=Math.min(1,Math.max(0,u*10-(j-1)));
                if(v==0)break;
                double jitter=(noise(i*32+j)-.5)*.23;
                Vec3 dest=base.add(radial(angle+jitter,radius*j/6.));
                Vec3 end=prev.lerp(dest,v);
                m.glow(prev,end,.094-j*.009,0xff79d8ff,a);
                if((j==3||j==5)&&v>.7){
                    Vec3 spur=end.add(radial(angle+(i%2==0?.74:-.74),radius*.15));
                    m.line(end,spur,.045,0xffbeeaff,a);
                    double rise=ease((u-.24)/.28)*(1-ease((u-.68)/.31));
                    Vec3 spike=end.add(radial(angle,.49)).add(0,rise*(.63+noise(i+9)*1.12),0);
                    m.crystal(end,spike,.125*rise,0xff62b8fa,a);
                }
                prev=end;
            }
        }
    }
    static void burst(ElementMesh m,int id,Vec3 c,double radius,double u,int opacity) {
        int a=(int)(opacity*(1-ease((u-.44)/.56)));
        if(a<=0)return;
        boolean snow=cold(id), water=wet(id), leaf=green(id);
        double size=Math.min(6.6,Math.max(1.35,radius));
        if(snow)frost(m,c,size*1.15,u,a);
        int n=snow?21:15;
        for(int k=0;k<n;k++){
            double rnd=noise(k+343*id),angle=k*2.4+rnd*.37;
            double fly=1-Math.pow(1-u,2.1);
            double distance=.42+size*(.35+.65*rnd)*fly;
            double y=u*(1-u)*(1.2+noise(k+77)*7.4);
            Vec3 pos=c.add(radial(angle,distance)).add(0,y,0);
            Vec3 axis=radial(angle+u*5,.26).add(0,.35*Math.sin(angle+u*10),0);
            if(id==ARC) {
                Vec3 orbit=c.add(radial(angle+u*1.77,distance)).add(0,Math.sin(angle+u*3)*u*2,0);
                m.glow(orbit,orbit.add(axis),.085,0xffac6cff,a);
                m.crystal(orbit,orbit.subtract(axis),.11,0xffe6c6ff,a);
            }else if(leaf){
                Vec3 side=radial(angle+Math.PI*.5,.135);
                m.quad(pos.subtract(axis),pos.add(side),pos.add(axis),pos.subtract(side),
                        k%3==0?0xfffce77a:0xff69c84a,a);
                m.line(pos.subtract(axis),pos.add(axis),.021,0xffdaf769,a);
            }else if(water){
                Vec3 splash=radial(angle,.18).add(0,(.5-u)*.74,0);
                m.glow(pos.subtract(splash),pos,.05,k%2==0?0xff2aafff:0xffbcfff6,a);
            }else if(!snow&&k%3==0){
                m.rock(pos,.117*(1-u*.58), (float)(angle+7*u),0xff8a4023,a);
            }else {
                m.crystal(pos.subtract(axis),pos.add(axis),snow?.104:.076,snow?0xff95edff:0xffff8c26,a);
                m.line(pos,pos.add(axis),.038,0xfffff5e5,a);
            }
        }
    }

    static void eddies(ElementMesh m,int id,Vec3 c,double r,double t,int alpha){
        if(r<.1)return;
        for(int j=0;j<5;j++){
            double p=(t*.021+noise(j))%1;
            double theta=j*2.4+t*.074+p*1.33;
            double h=1-Math.abs(2*p-1);
            int a=(int)(alpha*h);
            if(id==BLIZZARD){
                Vec3 mid=c.add(radial(theta,r*(.5+noise(j+11)*.4))).add(0,4.6*(1-p)+.12,0);
                Vec3 tip=mid.add(radial(theta+1.35,.96)).add(0,-.58,0);
                m.glow(mid,tip,.05,0xffdfffff,a);
                m.crystal(mid,mid.add(0,.45,0),.09,0xffc2eaff,a);
            }else if(id==VORTEX){
                Vec3 mid=c.add(radial(-theta,r*(1-p))).add(0,.36+1.25*(1-p),0);
                m.crystal(mid,mid.add(radial(-theta-1.6,.47)).add(0,.22,0),.145,0xffc2fbff,a);
            }else if(id==SPORES || id==TREE){
                Vec3 pos=c.add(radial(theta*.56,r*(.31+.47*noise(j*4)))).add(0,p*2.56,0);
                m.crystal(pos,pos.add(0,.28,0),.098,0xfffbdf76,a);
                m.arc(pos,.27,.046,TINT[id],a,theta,3.8,.26,.23);
            }else if(id==MANTLE){
                m.arc(c.add(0,-.98,0),1.87,.11,0xffffab38,a,theta,2.25,.25,2.7*h);
            }
        }
    }

    static void bind(ElementMesh m,int id,Vec3 c,double height,double r,double t,double u,int alpha){
        if(id==PRISON){
            if(t<13)frost(m,c.add(0,.07,0),r*2.6,t/13,alpha);
            for(int i=0;i<5;i++){
                double a=i*TAU/5+t*.05;
                double y=(t*.04+i*.2)%1;
                Vec3 p=c.add(radial(a,r*1.15)).add(0,.15+y*height,0);
                m.glow(p,p.add(0,.24,0),.054,0xffadffff,(int)(alpha*Math.sin(Math.PI*y)));
            }
        }else if(id==ROOTS){
            double growth=ease(t/8);
            for(int i=0;i<6;i++){
                double a=i*TAU/6;
                Vec3 mid=c.add(radial(a,r*1.21)).add(0,height*.46*growth,0);
                Vec3 tip=mid.add(radial(a+.7,.35+.08*Math.sin(t*.23+i))).add(0,.42*growth,0);
                m.crystal(mid,tip,.145*growth,0xff5eb13d,alpha);
            }
        }else if(id==DEPTHS){
            double squeeze=Math.pow(Math.max(0,Math.cos((t-5)*TAU/12)),3);
            double size=Math.max(.56,height*.59)*(1.18-.27*u-.12*squeeze);
            m.ring(c.add(0,height*.52,0),size,.045+squeeze*.087,0xffb7fff8,(int)(alpha*(.2+.65*squeeze)));
        }
    }
}

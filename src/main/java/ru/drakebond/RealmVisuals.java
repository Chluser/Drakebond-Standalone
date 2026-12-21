package ru.drakebond;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import static ru.drakebond.ElementMesh.*;
import static ru.drakebond.Art.*;
import static ru.drakebond.RealmFx.*;

/** The server sends a start, a relative vector and a lifetime. All secondary motion
 * is client-side, with a simpler silhouette at distance or on minimal particles. */
final class RealmVisuals {
    private RealmVisuals(){}
    private static double ease(double u){u=Math.min(1,Math.max(0,u));return u*u*(3-2*u);}
    private static double random(int n){
        int x=(n^0x41e5)*0x45d9f3b;
        x=(x^x>>>16)*0x45d9f3b;
        return ((x^x>>>16)&65535)/65535.;
    }
    static void particles(ElementVisuals.Effect f,Vec3 at,int t){
        if(Minecraft.getInstance().options.particles().get()==ParticleStatus.MINIMAL)return;
        var dust=f.dust;
        int id=f.id;
        switch(f.kind){
            case NOVA,SHARD -> {
                if(t!=0)return;
                for(int j=0;j<(f.kind==NOVA?17:5);j++){
                    var particle=j%3!=0?dust:id==RIFT||id==BASTION?ParticleTypes.FLAME:id>=BLINK?ParticleTypes.REVERSE_PORTAL:
                            id>=BOLT||id==ROAR?ParticleTypes.CLOUD:ParticleTypes.SOUL_FIRE_FLAME;
                    f.mote(particle,at.add(f.disk(.5,.12)),f.disk(.26,.26*f.rand()));
                }
            }
            case MARK -> {
                if(t%3==0)f.mote(id==WITHER?ParticleTypes.SOUL_FIRE_FLAME:dust,
                        at.add(f.disk(.7,f.rand()*1.7)),new Vec3(0,.034,0));
            }
            case SURGE -> {
                if(t<10)for(int j=0;j<3;j++)f.mote(j==0?ParticleTypes.LARGE_SMOKE:ParticleTypes.FLAME,
                        at.add(f.disk(1,.1)),f.disk(.1,.13+.27*f.rand()));
            }
            case GATE -> {
                Vec3 rim=at.add(0,f.p.vec().z,0).add(radial(t*.32,f.p.vec().x*.57));
                f.mote(ParticleTypes.DRIPPING_LAVA,rim,Vec3.ZERO);
                f.mote(ParticleTypes.SMOKE,rim,Vec3.ZERO);
            }
            case DROP -> {
                double u=Math.min(1,t/9.);
                Vec3 p=at.add(f.p.vec().scale(u*u));
                f.mote(ParticleTypes.LARGE_SMOKE,p,f.disk(.03,.07));
                f.mote(ParticleTypes.FLAME,p,f.disk(.2,.07));
            }
            case FIELD -> {
                double r=f.p.vec().x;
                if(id==TEMPEST){
                    for(int i=0;i<4;i++)f.mote(ParticleTypes.RAIN,at.add(f.disk(3.2,5.75)),new Vec3(.06,-.4,0));
                }else if(id==MIASMA){
                    for(int i=0;i<6;i++)f.mote(i%2==0?ParticleTypes.DRAGON_BREATH:dust,
                            at.add(f.disk(r,.12+f.rand())),f.disk(.02,.025));
                }else if(id==COLLAPSE){
                    Vec3 diff=f.disk(r*.87,f.rand()*4-2);
                    f.mote(dust,at.add(diff),diff.scale(-.14));
                }else if(t%2==0){
                    f.mote(dust,at.add(f.disk(Math.min(3,r),f.rand()-.46)),new Vec3(0,.045,0));
                }
            }
            case STREAK -> f.mote(id==MIASMA?ParticleTypes.DRAGON_BREATH:ParticleTypes.CLOUD,
                    at.add(f.disk(.44,0)),f.p.vec().scale(.12));
        }
    }

    static void draw(ElementMesh m,ElementVisuals.Effect f,Vec3 at,Vec3 v,double t,double u,int alpha){
        int id=f.id,color=f.color;
        boolean detail=at.distanceToSqr(m.eye())<40*40&&Minecraft.getInstance().options.particles().get()!=ParticleStatus.MINIMAL;
        double size=ElementRules.radius(id,f.rank,false);
        switch(f.kind){
            case THREAD -> {
                if(id==BOLT||id==TEMPEST)lightning(m,at,v,t,(int)(alpha*(1-u)),detail);
                else tether(m,at,v,id,t,u,alpha);
            }
            case FIELD -> zone(m,f,at,v.x,t,u,alpha,detail);
            case MARK -> sigil(m,f,at,t,u,alpha);
            case SURGE -> fissure(m,at,v.x,u,alpha,detail);
            case GATE -> portal(m,at.add(0,v.z,0),v.x,t,u,alpha,detail);
            case DROP -> {
                double k=Math.min(1,t/9.);
                Vec3 p=at.add(v.scale(k*k));
                m.rock(p,.48,(float)(t*.27),0xff441619,alpha);
                Vec3 tail=v.normalize().scale(-1.3);
                for(int i=0;i<5;i++){
                    Vec3 a=p.add(radial(i*TAU/5+t*.3,.4));
                    m.crystal(a.add(0,-.34,0),a.add(tail),.22,0xffff6007,alpha);
                }
                m.ring(at.add(v).add(0,.03,0),.55+1.32*(1-k),.08,0xffff7125,alpha);
            }
            case STREAK -> {
                Vec3 pos=at.add(v.scale(Math.min(1,t)));
                int a=(int)(alpha*(1-u));
                if(id==BLADE){
                    Vec3 forward=v.normalize(),side=forward.cross(Math.abs(forward.y)>.94?EAST:UP).normalize();
                    Vec3 prev=null;
                    for(int j=0;j<=18;j++){
                        double x=j/9.-1,reach=1-x*x;
                        Vec3 pt=pos.add(side.scale(x*size)).add(forward.scale(-x*x*size*.61));
                        if(prev!=null){
                            m.glow(prev,pt,.052+reach*.22,0xffd5fbff,a);
                            m.quad(prev,pt,pt.subtract(forward.scale(.9*reach)),prev.subtract(forward.scale(.9*reach)),0xff62ccff,a/3);
                        }
                        prev=pt;
                    }
                }else if(id==MIASMA){
                    m.glow(at,pos,.45,color,a);
                    if(u<.34)m.orb(pos,.46,color,alpha/2,t);
                    for(int j=0;j<4;j++)m.crystal(pos.add(radial(j*1.57+t*.33,.42)),at,.11,0xff531582,a);
                }else m.glow(at,pos,.16,color,a);
            }
            case RING -> {
                Vec3 axis=v.normalize();
                if(axis.lengthSqr()<.1)return;
                Vec3 side=axis.cross(Math.abs(axis.y)>.95?EAST:UP).normalize();
                int a=(int)(alpha*(1-u));
                ellipse(m,at,side,axis.cross(side),1.06+ease(u)*2.1,1.14+ease(u)*1.71,.105,color,a,0,TAU);
                if(detail)for(int j=0;j<6;j++){
                    double th=j*TAU/6;
                    Vec3 tip=at.add(side.scale(Math.cos(th)*1.86)).add(axis.cross(side).scale(Math.sin(th)*1.86));
                    m.glow(tip.subtract(axis.scale(1.7)),tip,.07,0xffe6faff,a);
                }
            }
            case NOVA,SHARD -> blast(m,f,at,f.kind==NOVA?v.x:1.04,t,u,alpha,detail);
        }
    }
    private static void ellipse(ElementMesh m,Vec3 center,Vec3 right,Vec3 up,double w,double h,
                                double width,int color,int alpha,double start,double arc) {
        Vec3 prev=null;
        int count=(int)Math.min(54,Math.max(12,(w*3+13)*Math.abs(arc)/TAU));
        for(int i=0;i<=count;i++){
            double a=start+i*arc/count;
            Vec3 p=center.add(right.scale(Math.cos(a)*w)).add(up.scale(Math.sin(a)*h));
            if(prev!=null)m.line(prev,p,width,color,alpha);
            prev=p;
        }
    }

    private static void lightning(ElementMesh m,Vec3 c,Vec3 v,double t,int alpha,boolean detail){
        int steps=Math.min(48,(int)(6+v.length()*1.45));
        int seed=(int)(t*1.24)*73+(int)(c.x*51);
        Vec3 a=c;
        for(int j=1;j<=steps;j++){
            double u=j/(double)steps;
            double radius=Math.sin(u*Math.PI)*Math.min(.79,v.length()*.057);
            Vec3 noise=new Vec3(random(seed+j)-.5,random(seed+j+13)-.5,random(seed+j+35)-.5).scale(radius);
            Vec3 b=c.add(v.scale(u)).add(noise);
            m.glow(a,b,.205,0xff5d8fff,alpha);
            m.line(a,b,.087,0xfffaffff,alpha);
            if(detail && j%5==1 && j<steps-2){
                Vec3 spur=b.add(noise.scale(2.8)).add(v.scale(.034));
                m.glow(b,spur,.08,0xffb3efff,alpha);
                m.line(spur,spur.add(v.scale(.046)),.042,0xfff6f7ff,alpha);
            }
            a=b;
        }
    }
    private static void tether(ElementMesh m,Vec3 at,Vec3 v,int id,double t,double u,int alpha){
        int a=(int)(alpha*(1-u));
        Vec3 ray=v.normalize();
        Vec3 side=ray.cross(Math.abs(ray.y)>.93?EAST:UP).normalize(),up=ray.cross(side);
        for(int k=0;k<2;k++){
            Vec3 prev=at;
            for(int j=1;j<=20;j++){
                double q=j*.05,theta=q*14+k*Math.PI-t*.74;
                double r=Math.sin(q*Math.PI)*(.16+.48*u);
                Vec3 p=at.add(v.scale(q)).add(side.scale(r*Math.cos(theta))).add(up.scale(r*Math.sin(theta)));
                m.glow(prev,p,k==0?.096:.047,k==0?TINT[id]:0xffefdeff,a);
                prev=p;
            }
        }
        m.crystal(at.add(v.scale(u-.055)),at.add(v.scale(u+.055)),.19,TINT[id],a);
    }

    private static void sigil(ElementMesh m,ElementVisuals.Effect f,Vec3 at,double t,double u,int alpha){
        int id=f.id;
        double h=f.anchor==null?1.9:f.anchor.getBbHeight();
        double r=f.anchor==null?.64:Math.max(.5,f.anchor.getBbWidth()*.65);
        Vec3 chest=at.add(0,h*.55,0),top=at.add(0,h+.64,0);
        Vec3 side=top.subtract(m.eye()).cross(UP).normalize();
        if(id==CHAINS){
            Vec3 peg=f.p.pos().add(0,.1,0);
            m.ring(peg,f.p.vec().z,.066,0xfff47427,alpha*2/3);
            for(int j=0;j<3;j++){
                Vec3 end=peg.add(radial(j*TAU/3,f.p.vec().z));
                m.rock(end,.22,.52f,0xff42313c,alpha);
                Vec3 path=chest.subtract(end);
                Vec3 line=path.normalize(),across=line.cross(Math.abs(line.y)>.92?EAST:UP).normalize();
                int n=(int)Math.min(28,Math.max(4,path.length()*3));
                for(int k=0;k<n;k++){
                    double a=(k+.5)/n;
                    Vec3 anchor=end.lerp(chest,a).add(0,-.17*Math.sin(a*Math.PI),0);
                    Vec3 along=line.scale(path.length()*.58/n);
                    Vec3 turn=(k%2==0?across:line.cross(across)).scale(.088);
                    Vec3 p=anchor.subtract(along),q=anchor.add(along);
                    m.line(p,anchor.add(turn),.069,0xff652828,alpha);m.line(anchor.add(turn),q,.069,0xffff9824,alpha);
                    m.line(p,anchor.subtract(turn),.057,0xffffb951,alpha);m.line(anchor.subtract(turn),q,.065,0xff872921,alpha);
                }
            }
        }else if(id==SEAL){
            Vec3 peg=f.p.pos().add(0,.09,0);
            m.ring(peg,1.18,.071,f.color,alpha);
            for(int j=0;j<6;j++){
                double a=t*.048+j*TAU/6;
                Vec3 tip=peg.add(radial(a,1.18));
                m.line(tip,peg.add(radial(a+TAU/3,1.18)),.046,0xffd697ff,alpha);
                m.crystal(tip,tip.add(0,.45,0),.13,f.color,alpha);
            }
            if(chest.distanceToSqr(peg)>4)m.glow(peg,chest,.062,f.color,alpha/2);
            ellipse(m,top,side,UP,.49,.49,.075,0xfff8efff,alpha,Math.PI*.5,TAU*(1-u));
            for(int j=-1;j<=1;j+=2){
                Vec3 a=top.add(side.scale(j*.2)).add(0,.23,0);
                m.line(a,top.scale(2).subtract(a),.084,f.color,alpha);
            }
        }else if(id==DREAD){
            for(int j=-1;j<=1;j+=2){
                Vec3 eye=top.add(side.scale(.27*j)).add(0,.12*Math.sin(t*.15),0);
                m.glow(eye,eye.add(side.scale(.29*j)).add(0,.17,0),.163,0xffc089ff,alpha);
                m.crystal(eye,eye.add(0,-.27,0),.05,0xff4c167c,alpha);
            }
        }else if(id==ECHO){
            for(int j=0;j<3;j++){
                double pulse=(t*.031+j/3.)%1;
                ellipse(m,top,side,UP,.19+.42*pulse,.12+.53*pulse,.05,0xffecbcff,(int)(alpha*(1-pulse)),0,TAU);
            }
            m.crystal(top.add(0,-.28,0),top.add(0,.28,0),.14,f.color,alpha);
            m.arc(chest,r,.047,f.color,alpha,t*.17,TAU*(1-u),.15,.42);
        }else if(id==GRAVITY){
            for(int k=0;k<3;k++){
                double fwd=(k/3.+t*.047)%1;
                m.ring(at.add(0,h*fwd,0),r*(1.22-fwd*.33),.04,f.color,(int)(alpha*(1-fwd)));
            }
        }else if(id==WITHER){
            m.arc(chest,r,.11,0xff130f21,alpha,t*.21,4.2,0,.46);
            m.arc(chest,r,.06,0xff55dddd,alpha,-t*.21,3.8,0,-.47);
        }
    }

    private static void portal(ElementMesh m,Vec3 c,double size,double t,double u,int a,boolean detail){
        double r=size*.59*ease(u*10)*(1-ease((u-.86)*7));
        if(r<.05)return;
        for(int j=0;j<20;j++){
            double theta=j*TAU/20+t*.017;
            Vec3 p=c.add(radial(theta,r)),q=c.add(radial(theta+TAU/20,r));
            m.quad(c.add(0,.3,0),p,q,c.add(0,.3,0),j%3==0?0xff681007:0xff360719,a);
            m.glow(p,q,.28,j%2==0?0xffff941b:0xffff3816,a);
            if(j%2==0){
                Vec3 stone=c.add(radial(theta,r*1.12)).add(0,.19*Math.sin(t*.16+j),0);
                m.rock(stone,.28,(float)theta,0xff382331,a);
                m.crystal(stone,stone.add(0,-.61,0),.13,0xffff7118,a);
            }
        }
        m.ring(c.add(0,-.07,0),r*.9,.048,0xffffda8f,a);
        if(detail)for(int j=0;j<5;j++){
            double th=j*TAU/5-t*.09;
            m.arc(c.add(0,-.12,0),r*.88,.118,0xffcc280c,a,th,-2.14,-.94,-.46);
        }
    }
    private static void fissure(ElementMesh m,Vec3 at,double r,double u,int a,boolean detail){
        double heat=1-ease((u-.52)*2.1);
        double h=3.12*ease(u*6)*(1-ease((u-.2)*2.6));
        for(int j=0;j<(detail?7:4);j++){
            double th=j*2.39;
            Vec3 tip=at.add(radial(th,r*(.53+.47*random(j+37))*ease(u*6)));
            Vec3 mid=at.lerp(tip,.53).add(radial(th+1.57,.23));
            m.glow(at,mid,.135,0xffff5108,(int)(a*heat));m.glow(mid,tip,.11,0xffff9527,(int)(a*heat));
            if(h>.05){
                Vec3 base=at.add(radial(th,.33));
                m.crystal(base,base.add(radial(th,.45)).add(0,h*(.6+random(j)*.67),0),
                        .29, j%2==0?0xffffb718:0xffc52c08,a);
                m.rock(mid.add(0,h*.75,0),.17,(float)(th+u*5),0xff632021,a);
            }
        }
    }

    private static void zone(ElementMesh m,ElementVisuals.Effect f,Vec3 c,double r,double t,double u,int a,boolean detail){
        int id=f.id;
        int n=detail?13:6;
        if(id==COLLAPSE){
            double core=.18+ease(u*5)*(.87+u*.44)*(1-ease((u-.92)*14));
            m.orb(c,core,0xff0a0317,252,t);
            Vec3 tilted=new Vec3(0,.37,.93);
            for(int j=0;j<4;j++){
                double th=t*.15+j*TAU/4;
                ellipse(m,c,EAST,tilted,core*1.41,core*1.49,.18,0xffda73ff,a,th,1.43);
                ellipse(m,c,EAST,tilted,core*1.57,core*1.62,.056,0xfffff1f8,a,th+.31,1.26);
                ellipse(m,c,tilted,EAST,core*2.35,core*2.15,.048,0xff902df4,a,th,.91);
            }
            for(int j=0;j<n;j++){
                double k=(random(83+j)+t*.027)%1;
                double theta=j*2.39+k*3.93;
                Vec3 p=c.add(radial(theta,(1-k)*r*.9+core*.52)).add(0,(random(j+78)-.5)*4*(1-k),0);
                if(detail && j%2==0)m.billow(p,.14,.12,.17,0xff271040,0xffad6de2,0xff4a2167,a);
                m.glow(p,p.lerp(c,.13).add(radial(theta+1.6,.6*(1-k))),.074,0xffb166ff,a);
            }
            m.ring(c.add(0,-1.43,0),r,.053,f.color,a/2);
        }else if(id==TEMPEST){
            Vec3 high=c.add(0,6.5,0);
            var player=Minecraft.getInstance().player;
            if(player!=null&&f.caster!=null&&player.getVehicle()==f.caster)a=(int)(a*.39);
            boolean flash=t%20<3;
            m.billow(high,1.96,.68,1.96,0xff354365,0xffa4b8db,0xff516284,a*4/5);
            for(int j=0;j<n;j++){
                double theta=j*2.4+t*.014;
                Vec3 p=high.add(radial(theta,1.36+random(j)*1.62)).add(0,.31*Math.sin(theta+t*.064),0);
                double s=.78+random(j+30)*.51;
                m.billow(p,s,.47*s,s*.88,flash?0xff96c2ed:0xff354366,0xff91a5d0,0xff556692,a*4/5);
                m.billow(p.add(0,.59,0),s*.76,s*.43,s*.73,0xff6a83ab,0xffc7e4ff,0xff8199c4,a*3/4);
                if(j%3==0)m.arc(high.add(0,-.93,0),1.48+j*.12,.08,0xff89daff,a,theta*2.5,2.4,.15,.19);
            }
            if(t%20<4)lightning(m,high.add(-2,-1.06,0),new Vec3(4,0,.4),t,a,false);
        }else if(id==MIASMA){
            for(int j=0;j<n;j++){
                double k=(t*.023+random(j+12))%1;
                double th=j*2.4+.064*t;
                Vec3 p=c.add(radial(th,r*(.2+.65*random(j)))).add(0,k*1.24,0);
                double width=.49+.47*k;
                m.billow(p,width,width*.48,width*.81,0xff9322cb,0xfff766ed,0xff5d1d94,(int)(67*Math.sin(k*Math.PI)));
                if(j%3==0)m.arc(p,width,.043,0xffff78ec,a/2,th,2.8,-.4,.61);
            }
            m.arc(c.add(0,.1,0),r,.07,0xffdf6aff,a,t*.047,TAU*(1-u),0,0);
        }else if(id==GRAVITY){
            double rise=ease(u*1.48);
            m.ring(c,r,.08,0xffae9fff,a);
            for(int j=0;j<6;j++){
                double theta=j*TAU/6+t*.052;
                m.arc(c,r*(1-u*.21),.08,f.color,a,theta,1.67,-.23,3.8*rise);
                Vec3 tip=c.add(radial(theta,r*.74)).add(0,1.25+rise*2.22,0);
                m.crystal(tip.add(0,-.42,0),tip.add(0,.49,0),.18,0xffc7bcff,a);
            }
        }else{
            int count=id==VEIL?5:3;
            for(int j=0;j<count;j++){
                double angle=t*.094+TAU*j/count;
                double y=Math.sin(t*.16+j)*.58;
                Vec3 mid=c.add(0,y-.48,0);
                m.arc(mid,r,.06,f.color,a,angle,2.03,-.21,1.19);
                Vec3 tip=mid.add(radial(angle,r));
                if(id==BASTION)m.rock(tip,.14,(float)angle,0xffe9974f,a);
                else m.crystal(tip,tip.add(radial(angle+1.4,.36)).add(0,.25,0),.095,f.color,a);
            }
        }
    }
    private static void blast(ElementMesh m,ElementVisuals.Effect f,Vec3 p,double size,double t,double u,int a,boolean detail){
        int color=f.color;
        double spread=1-Math.pow(1-u,3);
        double r=size*(.08+.92*spread);
        int alpha=(int)(a*(1-u));
        m.ring(p,r,.09+.085*(1-u),color,alpha);
        if(f.id==ROAR||f.id==DREAD||f.id==DIVE||f.id==COLLAPSE||f.id==BASTION){
            m.ring(p.add(0,.46*(1-u),0),r*.82,.067,0xffffefff,alpha);
            for(int i=0;i<5;i++)m.arc(p,r,.17,color,alpha/2,t*.19+i*1.26,1.15,-.13,.97);
        }
        if(!detail)return;
        for(int j=0;j<(f.kind==NOVA?18:7);j++){
            double theta=j*2.4+random(j)*.19;
            double distance=r*(.44+.56*random(j+17));
            Vec3 off=radial(theta,distance).add(0,4*u*(1-u)*(.26+random(j+8)*2.19),0);
            Vec3 pos=p.add(off),tail=pos.subtract(off.normalize().scale(.48));
            if((f.id==BASTION||f.id==RIFT)&&j%2==0)m.rock(pos,.17*(1-u),(float)(theta+t*.24),0xff642818,alpha);
            else if(f.id==ARMY||f.id==DOUBLE||f.id==DREAD||f.id==ECHO)
                m.crystal(pos,pos.add(radial(theta+1.48,.24)).add(0,.51,0),.104,color,alpha);
            else m.glow(tail,pos,.088,color,alpha);
        }
    }
}

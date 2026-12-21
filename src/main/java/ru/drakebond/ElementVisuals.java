package ru.drakebond;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;

import static ru.drakebond.Art.*;
import static ru.drakebond.Elements.*;

/** Client-only timeline. The server sends cast parameters once; motion, ribbons and
 * the particle budget are evaluated locally and never run on a dedicated server. */
@Mod.EventBusSubscriber(modid=Drakebond.ID,value=Dist.CLIENT)
public final class ElementVisuals {
    private static final List<Effect> active=new ArrayList<>();
    private static final double TAU=Math.PI*2;
    private static final Vec3 UP=new Vec3(0,1,0);
    private ElementVisuals(){}

    static void clear(){active.clear();}
    static int chill(Entity target){
        for(int i=active.size()-1;i>=0;i--){
            var f=active.get(i);
            if(f.kind!=BIND||f.anchor!=target)continue;
            if(f.id==PRISON)return 100;
            if(f.id==FROST)return (int)f.p.vec().y;
        }
        return 0;
    }
    static void accept(ClientLevel w,Sigils.Flash packet){
        int kind=packet.type(), id=packet.spell();
        if(kind==RealmFx.END){
            active.removeIf(f->f.id==id && f.p.dragon()==packet.dragon() &&
                    (f.kind==RealmFx.FIELD || f.kind==RealmFx.MARK || f.kind==RealmFx.GATE));
            return;
        }
        if(kind==CAST)active.removeIf(f->f.id==id && f.p.dragon()==packet.dragon()
                && (f.kind==FIELD||f.kind==TRAIL_NODE||f.kind==FALL||f.kind==CAST));
        if(kind==BREAK || kind==THAW || kind==BIND)active.removeIf(f->
                kind==BREAK ? f.id==id && f.kind==FIELD && f.p.dragon()==packet.dragon()
                        : f.kind==BIND && (int)f.p.vec().x==(int)packet.vec().x
                          && (kind==THAW || f.id==id || (id==PRISON && f.id==FROST) || id==CLEANSE));
        if(kind==FIELD && (id==DOME||id==MANTLE))
            active.removeIf(f->f.kind==FIELD && f.id==id && f.p.dragon()==packet.dragon());
        if(active.size()>=128)active.remove(0);
        active.add(new Effect(w,packet));
    }
    static void tick(ClientLevel w){
        for(int i=active.size()-1;i>=0;i--){
            Effect f=active.get(i);
            if(f.level!=w || f.age>=f.life || !f.tick())active.remove(i);
        }
    }

    static final class Effect {
        final ClientLevel level;
        final Sigils.Flash p;
        final int id,kind,rank,life,color;
        final Entity anchor,caster;
        final DustParticleOptions dust;
        int age;
        Effect(ClientLevel w,Sigils.Flash p){
            level=w;this.p=p;id=p.spell();kind=p.type();rank=p.rank();color=TINT[id];
            dust=Aura.dust(color,id==BLIZZARD?.82f:1.04f);
            life=switch(kind) {
                case RealmFx.FIELD,RealmFx.GATE,RealmFx.MARK -> Math.max(1,(int)p.vec().y);
                case RealmFx.DROP -> 10;
                case RealmFx.SHARD -> 9;
                case RealmFx.SURGE -> 31;
                case RealmFx.THREAD -> id==BOLT||id==TEMPEST?6:9;
                case RealmFx.STREAK -> id==BLADE?4:6;
                case RealmFx.RING -> 12;
                case FIELD -> (int)p.vec().y;
                case TRAIL_NODE -> ElementRules.duration(id,rank);
                case BIND -> id==FROST?160:(int)p.vec().y;
                case CAST -> ElementRules.windup(id)+10;
                case FALL -> (int)p.vec().z;
                case LINE -> id==WAVE?5:4;
                case HIT -> 10;
                case SIPHON -> 10;
                case SPROUT -> 74;
                default -> 16;
            };
            boolean mobile=kind==CAST||kind==SIPHON||kind==FIELD&&(id==MANTLE||id==THORNS||id==DOME||id==SHELL)
                    ||kind==RealmFx.FIELD&&(id==VEIL||id==BASTION||id==TEMPEST||id==BLINK);
            caster=w.getEntity(p.dragon());
            anchor=kind==BIND||kind==RealmFx.MARK?w.getEntity((int)p.vec().x):mobile?caster:null;
        }
        Vec3 origin(float pt){
            if(anchor==null)return p.pos();
            Vec3 at=anchor.getPosition(pt);
            return kind==BIND || kind==RealmFx.MARK ? at : at.add(0,anchor.getBbHeight()*.5,0);
        }
        void mote(ParticleOptions type,Vec3 pos,Vec3 speed){
            level.addParticle(type,pos.x,pos.y,pos.z,speed.x,speed.y,speed.z);
        }
        double rand(){return level.random.nextDouble();}
        Vec3 disk(double radius,double y){
            double angle=rand()*TAU,r=Math.sqrt(rand())*radius;
            return new Vec3(Math.sin(angle)*r,y,Math.cos(angle)*r);
        }
        boolean tick(){
            if(anchor!=null&&!anchor.isAlive())return false;
            if((kind==FIELD||kind==TRAIL_NODE||kind==FALL||kind==RealmFx.GATE||kind==RealmFx.FIELD||
                    kind==RealmFx.MARK) && caster!=null && !caster.isAlive())return false;
            Vec3 at=origin(1);
            int t=age++;
            Entity camera=Minecraft.getInstance().getCameraEntity();
            if(camera==null||camera.position().distanceToSqr(at)>64*64)return true;
            if(kind>=RealmFx.FIELD){
                RealmVisuals.particles(this,at,t);
                return true;
            }
            if(kind==SPROUT){
                for(int j=0;j<3;j++){
                    double angle=t*.17+j*TAU/3,radius=1.2+Math.min(3,Math.max(0,(t-26)*.085));
                    Vec3 pt=at.add(radial(angle,radius)).add(0,Math.min(8.7,.124*t),0);
                    mote(j==0?ParticleTypes.HAPPY_VILLAGER:dust,pt,new Vec3(0,.044,0));
                }
                return true;
            }
            if(kind==BIND&&id==PRISON&&life-t==3) {
                for(int j=0;j<18;j++)mote(ParticleTypes.SNOWFLAKE,at.add(disk(.5,rand()*2.2)),disk(.19,.16));
            }
            if(kind==BURST||kind==HIT||kind==BREAK||kind==THAW){
                if(t==0)for(int j=0;j<(kind==HIT?10:34);j++){
                    Vec3 velocity=disk(kind==HIT?.15:.37,rand()*.32);
                    mote(j%3==0?spark():dust,at.add(disk(.4,.1)),velocity);
                }
                return true;
            }
            if(kind==FIELD){
                double radius=p.vec().x;
                if(id==BLIZZARD)for(int j=0;j<12;j++){
                    Vec3 v=disk(radius,.2+rand()*4.6);
                    mote(j%5==1?ParticleTypes.CLOUD:ParticleTypes.SNOWFLAKE,at.add(v),new Vec3(v.z*.11,-.19,-v.x*.11));
                }
                if(id==SPORES)for(int j=0;j<5;j++)
                    mote(j==1?ParticleTypes.SPORE_BLOSSOM_AIR:dust,at.add(disk(radius,rand()*2.2)),new Vec3(0,.035,0));
                if(id==VORTEX||id==MANTLE||id==DOME)for(int j=0;j<4;j++){
                    Vec3 v=disk(radius,rand()*1.7);
                    mote(id==MANTLE?ParticleTypes.FLAME:id==DOME?dust:j%2==0?ParticleTypes.SPLASH:ParticleTypes.BUBBLE_POP,
                            at.add(v),new Vec3(-v.x*.06,.09,-v.z*.06));
                }
                if(id==MANTLE)for(int j=0;j<5;j++){
                    Vec3 v=radial(t*.093+j*TAU/5,1.94);
                    mote(ParticleTypes.FLAME,at.add(v).add(0,-.8,0),new Vec3(v.z*.095,.14,-v.x*.095));
                }
            }else if(kind==TRAIL_NODE && t%2==0){
                for(int j=0;j<2;j++)mote(ParticleTypes.FLAME,at.add(disk(.71,.07)).add(p.vec().scale(rand())),new Vec3(0,.09,0));
                if(rand()>.63)mote(ParticleTypes.SMOKE,at.add(disk(.4,.16)),new Vec3(0,.05,0));
            }else if(kind==FALL){
                double h=p.vec().y*(1-Math.pow(t/(double)life,2));
                for(int j=0;j<5;j++)mote(j==0?ParticleTypes.LARGE_SMOKE:ParticleTypes.FLAME,
                        at.add(disk(.45,h+rand())),new Vec3(.03,.1,.04));
            }else if(kind==BIND&&t%(id==FROST?9:2)==0){
                if(id==CLEANSE) for(int j=0;j<6;j++){
                    mote(ParticleTypes.FALLING_WATER,at.add(disk(1.33,2+rand()*1.7)),new Vec3(0,-.2,0));
                }
                mote(id==GRACE||id==CLEANSE?ParticleTypes.HEART:spark(),
                        at.add(disk(Math.max(.4,p.vec().z*.75),rand()*1.75)),new Vec3(0,.09,0));
            }else if(kind==CAST){
                for(int j=0;j<4;j++){
                    Vec3 v=disk(1.7,rand()*2.5-1.1);
                    mote(j==0?spark():dust,at.add(v),v.scale(-.09));
                }
            }else if(kind==LINE){
                for(int j=0;j<4;j++)mote(spark(),at.add(disk(.22,.2)),p.vec().scale(.12));
            }
            return true;
        }

        ParticleOptions spark(){
            return switch(id){
                case FIRE,FANG,MANTLE,TRAIL,PHOENIX,METEOR -> ParticleTypes.FLAME;
                case FROST,LANCE,PRISON,BLIZZARD,SHELL,ZERO -> ParticleTypes.SNOWFLAKE;
                case JET,VORTEX,WAVE,DEPTHS,DOME -> ParticleTypes.SPLASH;
                case ROOTS,GUARDS,TREE,THORNS,GRACE -> ParticleTypes.HAPPY_VILLAGER;
                case SPORES -> ParticleTypes.SPORE_BLOSSOM_AIR;
                default -> ParticleTypes.END_ROD;
            };
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||active.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        Vec3 eye=e.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        // Double-sided position/colour quads keep the warning rings legible over
        // both daylight grass and a dark cave, even viewed from below in flight.
        var type=RenderType.debugQuads();
        var mesh=new ElementMesh(buffers.getBuffer(type),e.getPoseStack().last().pose(),eye);
        float pt=e.getPartialTick();
        for(Effect f:active) {
            if(f.level==mc.level && f.origin(pt).distanceToSqr(eye)<10000)
                draw(mesh,f,pt);
        }
        buffers.endBatch(type);
    }
    private static Vec3 radial(double theta,double radius){return ElementMesh.radial(theta,radius);}
    private static void draw(ElementMesh m,Effect f,float pt){
        float t=Math.max(0,f.age-1+pt),x=Math.min(1,t/f.life);
        int color=f.color;
        Vec3 c=f.origin(pt),data=f.p.vec();
        int a=(int)(220*Math.min(1,Math.min(t+1,(f.life-t)*.65)));
        double r=data.x;
        if(f.kind>=RealmFx.FIELD){
            RealmVisuals.draw(m,f,c,data,t,x,a);
            return;
        }
        if(m.eye().distanceToSqr(c)<42*42 && Minecraft.getInstance().options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL){
            switch(f.kind) {
                case CAST -> SpellMotion.windup(m,f.id,c,data,t,a);
                case FIELD -> SpellMotion.eddies(m,f.id,c,r,t,a);
                case BURST, BREAK, THAW, HIT -> {
                    if(f.kind!=HIT||f.id!=DOME){
                        double size=f.kind==HIT?1.26:f.kind==BURST?Math.max(1.7,r):3.1;
                        Vec3 base=(f.id==ZERO||f.id==SHELL)?c.add(0,-1.23,0):f.kind==THAW?c.add(0,-.8,0):c;
                        SpellMotion.burst(m,f.id,base,size,x,a);
                    }
                }
                case BIND -> SpellMotion.bind(m,f.id,c,f.anchor==null?1.8:f.anchor.getBbHeight(),Math.max(.56,data.z*.72+.2),t,x,a);
            }
        }
        switch(f.kind){
            case SPROUT -> {
                for(int j=0;j<3;j++){
                    double angle=t*.17+j*TAU/3,height=Math.min(8.7,.124*t);
                    double radius=1.2+Math.min(3,Math.max(0,(t-26)*.085));
                    Vec3 head=c.add(radial(angle,radius)).add(0,height,0);
                    m.crystal(head,head.add(0,.43,0),.126,0xffffda68,a);
                    m.arc(c.add(0,height,0),radius,.052,j==0?0xffffdc6d:0xff9fe45c,a/2,angle,-1.95,-.22,-1.7);
                }
            }
            case CAST -> {
                float release=DragonStrike.ease(t/ElementRules.windup(f.id));
                for(int k=0;k<3;k++){
                    double angle=t*.18+TAU*k/3;
                    Vec3 center=c.add(0,-1.03+release*.55,0);
                    m.arc(center,2.38-release*.83,.067,color,a,angle,1.39,-.17,1.3);
                    Vec3 light=center.add(radial(angle,2.38-release*.83));
                    m.crystal(light,light.add(0,.5,0),.125,color,a);
                }
            }
            case FIELD -> area(m,f,c,r,t,x,a);
            case BIND -> bind(m,f,c,t,x,a);
            case FALL -> {
                double h=data.y*(1-x*x);
                Vec3 hot=c.add(0,h,0);
                m.ring(c,r,.086,0xffff6d1d,a);
                m.ring(c.add(0,.025,0),r*(1-x),.075,0xffffe798,a);
                for(int j=0;j<6;j++){
                    double angle=TAU*j/6+t*.026;
                    Vec3 point=c.add(radial(angle,r*.8));
                    m.glow(point,c.add(radial(angle-.09,r)),.09,0xffff7024,a);
                    m.glow(point,c.add(radial(angle+.09,r)),.09,0xffff7024,a);
                }
                m.rock(hot,.53,t*.14f,0xff431d22,a);
                for(int j=0;j<6;j++){
                    Vec3 v=radial(j*TAU/6+t*.14,.55).add(0,.38*Math.sin(t*.09+j),0);
                    Vec3 ember=hot.add(v);
                    m.rock(ember,.235,t*.14f+j,0xff79281c,a);
                    m.glow(ember,ember.add(v.scale(.4)),.15,0xffff980c,a);
                }
                for(int j=0;j<7;j++){
                    Vec3 low=hot.add(radial(t*.2+j,.47));
                    m.glow(low,low.add(0,1.7+x*3,0),.25,0xffff7523,a);
                }
            }
            case LINE -> {
                if(f.id==WAVE)wave(m,f,c,data,t,a);
                else if(f.id==LANCE){
                    Vec3 tip=c.add(data.scale(.3+pt));
                    m.glow(c,tip,.24,0xff81eaff,a);
                    m.crystal(c.subtract(data.scale(.23)),tip,.27,0xff75bfff,a);
                    Vec3 side=data.normalize().cross(UP).normalize().scale(.19);
                    for(int sign:new int[]{-1,1})
                        m.glow(c.add(side.scale(sign)),tip,.045,0xffc7feff,a);
                }else m.glow(c,c.add(data),.38,color,a);
            }
            case TRAIL_NODE -> {
                if(data.lengthSqr()>0&&data.lengthSqr()<20){
                    m.glow(c,c.add(data),.22,0xffff6109,(int)(a*(1-x)));
                    for(int j=1;j<=4;j++){
                        Vec3 foot=c.add(data.scale(j*.2));
                        Vec3 tip=foot.add(.09,(.66+.42*Math.cos(t*.32+j*2))*(1-x*.68),0);
                        m.crystal(foot,tip,.174,0xffff6906,(int)(a*(1-x)));
                    }
                }
                for(int j=0;j<3;j++){
                    Vec3 b=c.add(radial(j*2.1,.38));
                    m.crystal(b,b.add(.13,.41+.33*Math.sin(j+t*.49),0),.14,0xffff5d0d,(int)(a*(1-x)));
                }
            }
            case SIPHON -> {
                Vec3 from=f.p.pos();
                Vec3 delta=c.subtract(from);
                for(int j=0;j<10;j++){
                    double u=j*.1;
                    Vec3 p=from.add(delta.scale(u)).add(0,Math.sin(u*Math.PI)*1.9,0);
                    Vec3 q=from.add(delta.scale(u+.1)).add(0,Math.sin((u+.1)*Math.PI)*1.9,0);
                    m.glow(p,q,Math.abs(u-x)<.18?.28:.055,0xffff9a43,a);
                }
            }
            case HIT,BURST,BREAK,THAW -> {
                double burst=f.kind==HIT?1.15:f.kind==THAW?2:f.id==ZERO||f.id==PHOENIX||f.id==CLEANSE?Art.range(f.id,f.rank):
                        Math.max(1.35,Math.min(7,data.x));
                m.ring(c,burst*(1-(1-x)*(1-x)),.13*(1-x),color,a);
                int count=f.kind==HIT?7:16;
                for(int j=0;j<count;j++){
                    Vec3 v=radial(j*2.4,burst*.68).add(0,.7+(j%4)*.36,0);
                    Vec3 away=c.add(v.scale(x));
                    m.crystal(away,away.add(v.normalize().scale(.73*(1-x))),.12*(1-x),color,a);
                }
                if(f.id==PHOENIX)phoenix(m,c,t,x,a);
            }
        }
    }

    private static void area(ElementMesh m,Effect f,Vec3 c,double r,float t,float x,int a){
        int color=f.color;
        double pulse=.5+.5*Math.sin(t*.19),grow=Math.min(1,.17+t*.09);
        r*=grow;
        switch(f.id) {
            case MANTLE -> {
                m.ring(c.add(0,-1,0),r,.044,color,a/3);
                for(int k=0;k<6;k++){
                    double angle=t*.096+k*Math.PI/3;
                    Vec3 base=c.add(radial(angle,1.94)).add(0,-1,0);
                    m.crystal(base,base.add(radial(angle+.98,.85)).add(0,1.43+.75*Math.sin(t*.3+k),0),.33,0xffff5e0c,a);
                    m.arc(c.add(0,-.87,0),2.3,.1,color,a,angle,.97,.13,.95);
                }
            }
            case BLIZZARD -> {
                m.ring(c,r,.07,color,a/2);
                for(int k=0;k<6;k++){
                    double theta=TAU*k/6+t*.014;
                    Vec3 stem=radial(theta,r*.52);
                    m.line(c,c.add(stem),.047,color,a/2);
                    for(int sign:new int[]{-1,1})
                        m.line(c.add(stem.scale(.65)),c.add(stem.scale(.65)).add(radial(theta+sign*.82,r*.14)),.055,color,a/2);
                    m.arc(c.add(0,k*.46+.2,0),r*.94,.056+k*.009,color,a/2,theta+t*.075,1.65,-.22,.84);
                    Vec3 shard=c.add(radial(theta,r*.91)).add(0,.08,0);
                    m.crystal(shard,shard.add(0,1.23+pulse*.44,0),.24,color,a/2);
                }
            }
            case VORTEX -> {
                for(int k=0;k<4;k++){
                    double offset=t*.082+k*1.57;
                    for(int j=0;j<21;j++){
                        double theta=offset-j*.22;
                        double distance=r*(.14+j*.039);
                        Vec3 start=c.add(radial(theta,distance)).add(0,.27+1.1*j/21.,0);
                        Vec3 end=c.add(radial(theta-.22,distance+r*.039)).add(0,.27+1.1*(j+1)/21.,0);
                        m.quad(start,end,end.add(0,-.62,0),start.add(0,-.62,0),0xff1687ce,a/3);
                        m.line(start,end,.043,0xff7cfff7,a/2);
                    }
                }
                for(int k=0;k<5;k++){
                    double theta=TAU*k/5-t*.117;
                    m.arc(c.add(0,.08,0),r*.12,.16,color,a*3/4,theta,4.52,7,1.45);
                    m.arc(c.add(0,.11,0),r*.11,.07,0xff95fff8,a,theta+.2,4.53,7,1.5);
                }
                m.ring(c.add(0,.08,0),r,.055,0xff44f1ff,a/2);
            }
            case DOME -> {
                m.orb(c,r,0xff338aff,12,t);
                for(int j=0;j<6;j++) {
                    double y=Math.sin(t*.039+j*1.04)*.84;
                    m.arc(c.add(0,y*r,0),r*Math.sqrt(1-y*y),.07,0xff93fff4,a/2,t*.06+j,1.35,0,0);
                }
            }
            case SPORES -> {
                m.ring(c.add(0,.07,0),r,.065,color,a/2);
                for(int j=0;j<13;j++){
                    double angle=j*2.4+t*.027;
                    Vec3 at=c.add(radial(angle,r*(.22+.16*(j%5)))).add(0,1.28+.61*Math.sin(j+t*.09),0);
                    m.crystal(at.add(0,-.21,0),at.add(0,.29,0),.16,0xffbdec4c,a/2);
                    m.arc(at,.36,.04,0xffbe80ff,a/2,-angle,3.8,.26,.23);
                }
            }
            case TREE -> {
                m.ring(c.add(0,.05,0),r,.065,color,a/2);
                for(int j=0;j<6;j++)m.arc(c.add(0,.07,0),r*.27,.078,0xffffd260,a*2/3,j*TAU/6,1.6,2.65,.18);
            }
        }
    }

    private static void bind(ElementMesh m,Effect f,Vec3 c,float t,float x,int a) {
        double height=f.anchor!=null?f.anchor.getBbHeight():1.8;
        double r=Math.max(.56,f.p.vec().z*.72+.2);
        double grow=Math.min(1,.15*t);
        switch(f.id) {
            case FROST -> {
                for(int k=0;k<5;k++) {
                    Vec3 at=c.add(radial(t*.087+k*TAU/5,r)).add(0,height*.75,0);
                    m.crystal(at,at.add(0,.27,0),.082,0xff9adfff,k*20<f.p.vec().y?a:25);
                }
            }
            case PRISON -> {
                grow*=Math.min(1,(f.life-t)*.18);
                for(int k=0;k<7;k++){
                    double angle=k*TAU/7;
                    Vec3 foot=c.add(radial(angle,r*.72));
                    double phase=DragonStrike.ease((Math.max(0,t-(k%4)))/6f);
                    Vec3 point=c.add(radial(angle,r*.92)).add(0,grow*phase*(height+.17+.51*(k%3)),0);
                    m.crystal(foot,point,r*.52,0xff478ff4,a/3);
                    m.line(foot,point,.055,0xffb3f4ff,a*2/3);
                }
                m.ring(c.add(0,.08,0),r*1.35,.087,0xffadffff,a);
                m.ring(c.add(0,height*.82*grow,0),r*1.18,.042,0xff86dfff,a);
            }
            case DEPTHS -> {
                double size=1.36*Math.max(height*.5,r)*(1.08-.27*x)*grow;
                Vec3 mid=c.add(0,height*.5,0);
                m.orb(mid,size,0xff4b99ff,35,t);
                for(int k=0;k<4;k++) {
                    double y=Math.sin(t*.14+k*1.57)*.8;
                    m.arc(mid.add(0,y*size,0),size*Math.sqrt(1-y*y),.07,0xff9fefff,a,t*.34+k,2.38,0,0);
                }
            }
            case ROOTS -> {
                for(int k=0;k<5;k++){
                    Vec3 last=c.add(radial(k*1.256,r*1.92));
                    for(int j=1;j<=9;j++){
                        double angle=k*1.256+j*.44;
                        Vec3 v=c.add(radial(angle,r*(1.55-j*.11))).add(0,height*.085*j*grow,0);
                        m.line(last,v,.188,0xff895222,a);
                        m.line(last,v,.065,0xff92ae2c,a*2/3);
                        if(j%3==0)m.crystal(v,v.add(radial(angle,.33)).add(0,.29,0),.103,0xffb7e440,a);
                        last=v;
                    }
                }
            }
            case CLEANSE, GRACE -> {
                for(int k=0;k<3;k++)m.arc(c.add(0,x*height,0),r,.074,f.color,a,k*2.094+t*.2,1.63,-.17,.44);
            }
        }
    }

    private static void wave(ElementMesh m,Effect f,Vec3 c,Vec3 step,float t,int a) {
        Vec3 heading=step.normalize();
        Vec3 side=heading.cross(UP);
        int half=f.rank==3?6:4;
        Vec3 mid=c.add(step.scale(Math.min(2,t)));
        for(int j=-half*2;j<=half*2;j++){
            double x=j*.5,u=x/half;
            double h=(2.18+.28*Math.sin(j*1.52+t*.4))*(1-.45*u*u);
            Vec3 b=mid.add(side.scale(x)).subtract(heading.scale(u*u*.46));
            Vec3 shoulder=b.add(0,h*.84,0).subtract(heading.scale(.36));
            Vec3 lip=shoulder.add(heading.scale(.51)).add(0,.31,0);
            Vec3 drop=lip.add(heading.scale(.35)).add(0,-.35,0);
            m.line(b,shoulder,.52,0xff197bcf,a/2);
            m.line(shoulder,lip,.53,0xff41cdff,a/2);
            m.line(lip,drop,.3,0xffbffffc,a*2/3);
            m.crystal(lip,lip.add(.03,.31,.06),.122,0xffddfeff,a);
        }
    }

    private static void phoenix(ElementMesh m,Vec3 center,float t,float progress,int a) {
        Vec3 heart=center.add(0,1.4+progress*4,0);
        Vec3 across=UP.cross(heart.subtract(m.eye())).normalize();
        m.crystal(heart.add(0,-1.7,0),heart.add(0,1,0),.6,0xffff9823,a);
        for(int side:new int[]{-1,1})for(int k=1;k<=8;k++) {
            double u=k/8.;
            Vec3 root=heart.add(across.scale(side*u*2.15)).add(0,u*.5,0);
            Vec3 tip=heart.add(across.scale(side*(2*u+.6)*(1+progress)))
                    .add(0,Math.sin(t*.22)*u*2.3+u*1.4-.92,0);
            m.crystal(root,tip,.185,k%2==0?0xffff691f:0xffffcf52,a);
            m.line(root,tip,.068,0xffffedb9,a);
        }
    }
}

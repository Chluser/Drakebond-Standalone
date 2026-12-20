package ru.drakebond;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid=Drakebond.ID,value=Dist.CLIENT)
public final class Rift {
    private static final List<Rift> active=new ArrayList<>();
    private static final double TAU=2*Math.PI;
    private static final int AQUA=0x5ffadb, LILAC=0xb580ff, GOLD=0xffdb87, WHITE=0xfafff7;
    private final ClientLevel world;
    private final Vec3 center,right;
    private final double size;
    private int age;
    private boolean arrival;

    private Rift(ClientLevel world,Sigils.Flash msg){
        this.world=world;center=msg.pos();size=msg.vec().length();
        Vec3 n=msg.vec().normalize();
        right=new Vec3(n.z,0,-n.x);
    }
    static void event(ClientLevel level,Sigils.Flash f){
        if(f.type()==4){
            if(active.size()<12)active.add(new Rift(level,f));
        }else{
            for(var gate:active)if(gate.world==level && gate.center.distanceToSqr(f.pos())<.01){
                gate.arrival=true;
                gate.age=Math.max(36,gate.age);
            }
            for(int i=0;i<80;i++){
                double a=i*TAU/80;
                var dir=f.vec().normalize().scale(.09+.2*level.random.nextDouble());
                level.addParticle(ParticleTypes.END_ROD,f.pos().x,f.pos().y,f.pos().z,
                        dir.x+.2*Math.cos(a),.24*Math.sin(a),dir.z+.2*Math.cos(a));
            }
        }
    }
    static void tick(ClientLevel level){
        active.removeIf(a->a.world!=level||!a.advance());
    }
    static void clear(){active.clear();}
    private Vec3 at(double a,double r){
        return center.add(right.scale(Math.cos(a)*r)).add(0,1.12*Math.sin(a)*r,0);
    }
    private double expansion(double age){
        double t=Math.min(1,Math.min(age/21.,(60-age)/20.));
        return size*t*t*(3-2*t);
    }
    private boolean advance(){
        if(++age>=60)return false;
        if(age==7||age==17||age==27||age==40)
            world.playLocalSound(center.x,center.y,center.z,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.NEUTRAL,
                    1.8f,.59f+age*.026f,false);
        for(int i=0;i<8;i++){
            double a=age*.205+i*TAU/8, r=expansion(age);
            Vec3 p=at(a,r);
            world.addParticle(i%3==0?ParticleTypes.END_ROD:ParticleTypes.REVERSE_PORTAL,
                    p.x,p.y,p.z,.016*Math.sin(a),.012*Math.cos(a),.008);
            var spark=at(-a,r*(.82+.37*world.random.nextDouble()));
            world.addParticle(Aura.dust(i%2==0?AQUA:LILAC,1.1f),spark.x,spark.y,spark.z,0,.01,0);
        }
        return true;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(active.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.lightning();
        var vertices=buffers.getBuffer(type);
        var pose=e.getPoseStack();
        for(Rift gate:active)if(gate.world==mc.level){
            Vec3 p=gate.center.subtract(e.getCamera().getPosition());
            pose.pushPose();
            pose.translate(p.x,p.y,p.z);
            gate.draw(vertices,pose.last().pose(),gate.age+e.getPartialTick());
            pose.popPose();
        }
        buffers.endBatch(type);
    }
    private void vertex(VertexConsumer out,Matrix4f mat,double u,double v,int rgb,int a){
        out.vertex(mat,(float)(right.x*u),(float)(1.12*v),(float)(right.z*u))
            .color((rgb>>16)&255,(rgb>>8)&255,rgb&255,a).endVertex();
    }
    private void arc(VertexConsumer out,Matrix4f mat,double angle,double sweep,double radius,double thick,int color,int alpha){
        double end=angle+sweep;
        double ca=Math.cos(angle),sa=Math.sin(angle),cb=Math.cos(end),sb=Math.sin(end);
        vertex(out,mat,ca*radius,sa*radius,color,alpha);
        vertex(out,mat,ca*(radius+thick),sa*(radius+thick),color,alpha);
        vertex(out,mat,cb*(radius+thick),sb*(radius+thick),color,alpha);
        vertex(out,mat,cb*radius,sb*radius,color,alpha);
        vertex(out,mat,ca*radius,sa*radius,color,alpha);
        vertex(out,mat,cb*radius,sb*radius,color,alpha);
        vertex(out,mat,cb*(radius+thick),sb*(radius+thick),color,alpha);
        vertex(out,mat,ca*(radius+thick),sa*(radius+thick),color,alpha);
    }
    private void draw(VertexConsumer out, Matrix4f mat,double time){
        double radius=expansion(time);
        if(radius<=.01)return;
        double da=TAU/96;
        for(int i=0;i<96;i++){
            double a=i*da;
            int glint=(int)(125+95*Math.sin(5*a-time*.23));
            if(!arrival)arc(out,mat,a,da,0,.96*radius,0x5221ae,78);
            arc(out,mat,a,da,.86*radius,.26*radius,LILAC,60);
            arc(out,mat,a,da,.955*radius,.062*radius,AQUA,210);
            arc(out,mat,a,da,.97*radius,.025*radius,WHITE,glint);
            if(i%16<11)arc(out,mat,a+time*.037,da,1.13*radius,.025*radius,GOLD,212);
            if(i%24<17)arc(out,mat,a-time*.059,da,.81*radius,.028*radius,LILAC,190);
            if(!arrival && i%32<19){
                double r=.10+.69*(i%32)/19.;
                arc(out,mat,a+.12*time,da,r*radius,.061*radius,0x9d87ff,126);
            }
        }
        for(int i=0;i<8;i++){
            double a=i*TAU/8+time*.037;
            double x=Math.cos(a)*radius*1.14,y=Math.sin(a)*radius*1.14;
            double s=radius*(i%2==0?.095:.055);
            vertex(out,mat,x-s,y,GOLD,255);vertex(out,mat,x,y-s*1.4,WHITE,255);
            vertex(out,mat,x+s,y,GOLD,255);vertex(out,mat,x,y+s*1.4,WHITE,255);
            vertex(out,mat,x-s,y,GOLD,255);vertex(out,mat,x,y+s*1.4,WHITE,255);
            vertex(out,mat,x+s,y,GOLD,255);vertex(out,mat,x,y-s*1.4,WHITE,255);
        }
    }
}

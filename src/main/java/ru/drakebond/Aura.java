package ru.drakebond;

import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.*;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.*;
import static net.minecraft.sounds.SoundEvents.*;
import static net.minecraft.core.particles.ParticleTypes.*;
import static ru.drakebond.Art.*;

final class Aura {
    private static final List<Aura> effects=new ArrayList<>();
    private static final Random random=new Random();
    private static final double TAU=Math.PI*2;
    private static final ParticleOptions[] spark={FLAME,WITCH,END_ROD,SMALL_FLAME,SNOWFLAKE,HAPPY_VILLAGER,WAX_ON};
    private static final SoundEvent[] voices={FIRECHARGE_USE,ILLUSIONER_CAST_SPELL,ENDER_DRAGON_GROWL,BLAZE_SHOOT,GLASS_BREAK,BEACON_POWER_SELECT,CHEST_OPEN};
    private final Sigils.Flash f;
    private final ClientLevel world;
    private final int i,m;
    private final DustParticleOptions color,light;
    private int age;
    private Vec3 anchor;
    private Aura(ClientLevel world,Sigils.Flash f){
        this.world=world;this.f=f;i=f.spell();m=multiplier(f.rank());anchor=f.pos();
        color=dust(TINT[i],1.28f);light=dust(i==GRACE?0xffef99:i==FROST?0xe0ffff:0xffe6c6,.82f);
    }
    static DustParticleOptions dust(int rgb,float scale){
        return new DustParticleOptions(new Vector3f((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f),scale);
    }
    static void accept(Sigils.Flash f){
        var level=Minecraft.getInstance().level;
        if(level==null||f.spell()<0||f.spell()>=COUNT)return;
        if(f.type()==4||f.type()==5){Rift.event(level,f);return;}
        if(f.type()>=10){ElementVisuals.accept(level,f);return;}
        var a=new Aura(level,f);
        if(f.type()==CrownBossSpells.DIVE_WARNING){a.diveWarning(f.vec().x);return;}
        if(f.type()==2){a.trail();return;}
        if(f.type()==6){a.eject();return;}
        if(f.type()==3){
            a.sound(f.spell()==ARC?AMETHYST_BLOCK_RESONATE:FIRE_EXTINGUISH,.85f,.72f);
            a.burst(f.pos(),32,.36);a.ring(f.pos(),1.15,27,a.color,.08);return;
        }
        if(effects.size()<40)effects.add(a);
    }
    static void tick(ClientLevel w){
        Rift.tick(w);
        ElementVisuals.tick(w);
        for(int j=effects.size()-1;j>=0;j--){
            var a=effects.get(j);
            if(a.world!=w||!a.step())effects.remove(j);
        }
    }
    static void clear(){effects.clear();Rift.clear();ElementVisuals.clear();}
    private void sound(SoundEvent se,float volume,float pitch){
        world.playLocalSound(anchor.x,anchor.y,anchor.z,se,SoundSource.NEUTRAL,volume,pitch,false);
    }
    private void dot(ParticleOptions kind,Vec3 p,double vx,double vy,double vz){
        world.addParticle(kind,p.x,p.y,p.z,vx,vy,vz);
    }
    private void burst(Vec3 center,int count,double velocity){
        for(int j=0;j<count;j++){
            double u=TAU*random.nextDouble(),y=random.nextDouble()*2-1;
            double radius=Math.sqrt(1-y*y),speed=(.35+.65*random.nextDouble())*velocity;
            dot(j%4==0?END_ROD:j%2==0?color:i>=N?light:spark[i],center,Math.cos(u)*speed*radius,speed*y,Math.sin(u)*speed*radius);
        }
    }
    private void ring(Vec3 mid,double radius,int count,ParticleOptions type,double drift){
        for(int j=0;j<count;j++){
            double a=TAU*j/count+age*.061;
            double x=Math.cos(a),z=Math.sin(a);
            dot(type,mid.add(x*radius,0,z*radius),x*drift,.006,z*drift);
        }
    }
    private void eject() {
        if(world.getEntity(f.dragon()) instanceof ru.drakebond.worldgen.boss.CrownMotherEntity mother
                && mother.rig()!=null) anchor=mother.rig().mouth();
        Vec3 dir=f.vec().normalize();
        Vec3 side=dir.cross(Math.abs(dir.y)>.94?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=dir.cross(side);
        for(int j=0;j<24;j++){
            double angle=TAU*j/24.;
            Vec3 radial=side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 p=anchor.add(radial.scale(.32));
            Vec3 v=radial.scale(.14).add(dir.scale(.28));
            world.addParticle(j%3==0?light:color,true,p.x,p.y,p.z,v.x,v.y,v.z);
            if(j%2==0)dot(i>=N?light:spark[i],p,v.x,v.y,v.z);
        }
        dot(FLASH,anchor,0,0,0);
    }
    private void diveWarning(double progress) {
        Vec3 center=anchor.add(0,.12,0);
        double radius=CrownBossSpells.SLAM_RADIUS;
        // Fixed danger boundary and three inward-pointing chevrons that close like a countdown.
        for(int j=0;j<42;j++){
            double a=TAU*j/42+progress*.18;
            Vec3 p=center.add(Math.cos(a)*radius,0,Math.sin(a)*radius);
            world.addParticle(j%7==0?FLAME:color,true,p.x,p.y,p.z,0,.012,0);
        }
        for(int j=0;j<3;j++){
            double a=TAU*j/3+progress*.72;
            Vec3 radial=new Vec3(Math.cos(a),0,Math.sin(a));
            Vec3 side=new Vec3(-radial.z,0,radial.x);
            Vec3 tip=center.add(radial.scale((1-progress)*(radius-.9)));
            for(int k=-3;k<=3;k++){
                Vec3 p=tip.add(side.scale(k*.16)).add(radial.scale(Math.abs(k)*.17));
                world.addParticle(k==0?END_ROD:light,true,p.x,p.y,p.z,0,.015,0);
            }
        }
    }

    private boolean step(){
        int t=age++;
        if(f.type()==CrownBossSpells.DIVE_IMPACT){
            double radius=CrownBossSpells.SLAM_RADIUS*(1-Math.pow(1-(t+1)/10.,2));
            Vec3 low=anchor.add(0,.22,0);
            if(t==0)burst(low,32,.39);
            ring(low,radius,32,t%2==0?color:SMALL_FLAME,.10);
            if(t%2==0)ring(low.add(0,.16,0),radius*.88,20,CLOUD,.13);
            if(t==4)sound(ENDER_DRAGON_FLAP,1.6f,.87f);
            return t<9;
        }
        if(f.type()==0)return ritual(t);
        if(f.type()==7){
            boolean blast=i==BLAST;
            double radius=(blast?4.5:7.3)*(1-Math.pow(1-(t+1)/9.,2));
            if(t==0 && blast)burst(anchor,28,.32);
            Vec3 center=blast?anchor:anchor.add(0,-1.2,0);
            ring(center,radius,32,blast?SMALL_FLAME:CLOUD,.035);
            if(t%2==0)ring(center.add(0,.15,0),radius*.94,24,blast?color:light,.06);
            return t<8;
        }
        if(t==0){
            sound(i==JET?DOLPHIN_SPLASH:voices[i],i==ROAR?.84f:.67f,i==ARC?1.39f:i==ROAR?.86f:1.04f);
            if(i==GRACE)sound(ALLAY_ITEM_GIVEN,.74f,1.15f);
            if(i==FROST)sound(FIRE_EXTINGUISH,.52f,1.37f);
            if(i==BLAST||i==ARC)burst(anchor,13,.13);
        }
        if(i==FIRE||i==FROST||i==JET){
            if(t==4)sound(i==FIRE?FIRECHARGE_USE:i==JET?PLAYER_SPLASH:AMETHYST_BLOCK_CHIME,.53f,i==FIRE?.7f:1.57f);
            return t<5;
        }
        if(i!=ROAR&&i!=GRACE)return false;
        int ticks=16+6*m;
        if(t==3)sound(i==ROAR?WARDEN_SONIC_BOOM:AMETHYST_BLOCK_CHIME,.43f,i==ROAR?.85f:1.6f);
        double radius=range(i,f.rank())*(t+1.)/ticks;
        Vec3 base=anchor.add(0,-1.1,0);
        ring(base,radius,Math.min(74,16+(int)(4*radius)),color,.045);
        if(t%3==0)ring(base.add(0,.35,0),radius*.94,22,i==GRACE?HAPPY_VILLAGER:CLOUD,.035);
        if(t%5==1)ring(anchor,radius*.7,15,i==GRACE?HEART:CRIT,.08);
        return t+1<ticks;
    }
    private void flourish(Vec3 at){
        var effect=new net.minecraft.nbt.CompoundTag();
        effect.putByte("Type",(byte)(f.rank()==3?2:0));
        effect.putIntArray("Colors",new int[]{TINT[i]&0xffffff,0xffdb8b,0xfff5df});
        effect.putIntArray("FadeColors",new int[]{TINT[i]&0xffffff,0xf4fcff});
        effect.putBoolean("Trail",f.rank()>1);
        effect.putBoolean("Flicker",true);
        var list=new net.minecraft.nbt.ListTag();list.add(effect);
        var data=new net.minecraft.nbt.CompoundTag();data.put("Explosions",list);
        world.createFireworks(at.x,at.y,at.z,0,0,0,data);
    }
    private boolean ritual(int t){
        var dragon=world.getEntity(f.dragon());
        if(dragon!=null)anchor=dragon.position();
        double h=dragon==null?2.4:Math.max(1.45,dragon.getBbHeight());
        double radius=1.55+.25*f.rank();
        Vec3 middle=anchor.add(0,h*.62,0);
        if(t==0){sound(BEACON_ACTIVATE,.72f,1.22f);sound(ENCHANTMENT_TABLE_USE,.6f,.68f);}
        if(t<64){
            if(t%12==0)sound(AMETHYST_BLOCK_CHIME,.8f,(float)(.65*Math.pow(2,t/52.)));
            if(t==40)sound(RESPAWN_ANCHOR_CHARGE,.46f,1.3f);
            if(t%5==0)ring(anchor.add(0,.12,0),radius,32,light,0);
            if(t%8==0){
                for(int j=0;j<6;j++){
                    double a=j*TAU/6+t*.026,b=a+TAU/3;
                    for(int step=0;step<6;step++){
                        double k=step/6.;
                        dot(color,anchor.add(radius*((1-k)*Math.cos(a)+k*Math.cos(b)),.21,radius*((1-k)*Math.sin(a)+k*Math.sin(b))),0,0,0);
                    }
                }
            }
            for(int j=0;j<3;j++){
                double a=t*.185+TAU*j/3,y=(t/63.)*(h+1),r=radius*(1-.65*Math.pow(t/63.,4));
                Vec3 p=anchor.add(r*Math.cos(a),y,r*Math.sin(a));
                dot(color,p,0,.015,0);dot(i>=N?light:spark[i],p,0,.035,0);
                if(t%3==0)dot(END_ROD,p,0,.025,0);
                double k=a-t*.4;
                dot(color,anchor.add(r*Math.cos(k),.2+h*(1-t/64.),r*Math.sin(k)),0,0,0);
            }
        }
        if(t==64){
            if(i==CARGO)sound(CHEST_OPEN,.8f,1.14f);
            sound(TOTEM_USE,.45f,1.24f);sound(PLAYER_LEVELUP,.78f,1.25f);
            burst(middle,45,.41);flourish(anchor.add(0,h+.5,0));
            for(int j=0;j<34;j++)dot(END_ROD,anchor.add(.2*Math.cos(j),j*.16,.2*Math.sin(j)),0,.12,0);
        }
        if(t>64&&t<84)ring(anchor.add(0,.3,0),radius+(t-64)*.18,26,color,.03);
        if(t==78)sound(FIREWORK_ROCKET_TWINKLE,.46f,1.43f);
        if(t>64){
            double a=t*.4;
            for(int j=0;j<3;j++){
                double k=a+j*TAU/3;
                dot(j==0?light:color,anchor.add(radius*Math.cos(k),.2+(1-(t-65)/35.)*(h+1),radius*Math.sin(k)),0,.02,0);
            }
        }
        return t<99;
    }
    private void trail(){
        Vec3 delta=f.vec();
        if(delta.lengthSqr()<.0001)return;
        Vec3 dir=delta.normalize();
        Vec3 side=dir.cross(Math.abs(dir.y)>.93?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=dir.cross(side);
        if(i==ARC||i==BLAST){
            Vec3 mid=anchor.add(delta);
            dot(i==ARC?END_ROD:FLAME,mid,0,0,0);
            for(int j=0;j<10;j++){
                double a=j*TAU/10+world.getGameTime()*.5;
                Vec3 offset=side.scale(Math.cos(a)).add(up.scale(Math.sin(a))).scale(.2*Math.sqrt(m));
                dot(j%3==0?light:color,mid.add(offset),0,0,0);
                if(j%2==0)dot(j%4==0?color:spark[i],anchor.add(delta.scale(j/10.)).add(offset.scale(.6)),0,.004,0);
            }
            if(i==BLAST)dot(SMOKE,anchor,0,.02,0);
            return;
        }
        int count=14+(int)(delta.length()*3.5);
        for(int j=1;j<=count;j++){
            double frac=j/(double)count,spread=.14+1.55*m*frac;
            double a=TAU*random.nextDouble(),r=random.nextDouble()*spread;
            Vec3 p=anchor.add(delta.scale(frac)).add(side.scale(r*Math.cos(a))).add(up.scale(r*Math.sin(a)));
            ParticleOptions kind=j%4==0?color:i==FIRE?FLAME:j%3==0?END_ROD:SNOWFLAKE;
            dot(kind,p,dir.x*.12,dir.y*.12,dir.z*.12);
            if(j%2==0)dot(i==FIRE?SMALL_FLAME:light,anchor.add(delta.scale(frac)),dir.x*.06,dir.y*.06,dir.z*.06);
        }
    }
}

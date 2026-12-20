package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.event.ForgeEventFactory;
import java.util.*;
import static ru.drakebond.Art.*;
import static ru.drakebond.Sigils.*;

final class SpellEngine {
    // All simulation, payment and cooldowns belong to the logical server.
    private final Map<ServerLevel,List<Cast>> active=new IdentityHashMap<>();
    static SpellEngine instance;
    SpellEngine(){instance=this;}
    @SubscribeEvent public void start(ServerStartingEvent e){Art.load();active.clear();}
    @SubscribeEvent public void stop(ServerStoppedEvent e){active.clear();}
    @SubscribeEvent public void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)active.remove(l);}
    static boolean allowed(EndDrake d,LivingEntity v){return Targeting.allowed(d,v,config.hurtOtherPlayers,config.friendlyFire);}
    static void say(ServerPlayer p,String key,Object... args){p.displayClientMessage(Component.translatable(key,args),true);}
    static void manual(ServerPlayer p,EndDrake d,int which){
        var a=get(d);int i=slot(a,which);
        if(i<0){say(p,"drakebond.cast.assign");return;}
        int rank=Sigils.ranks(a)[i];
        if(rank<2){say(p,"drakebond.cast.rank");return;}
        long now=d.level().getGameTime();
        int delay=Math.max(lock(a,now),left(a,CD[i],now));
        if(delay>0){say(p,"drakebond.cast.cooldown",(delay+19)/20);return;}
        LivingEntity victim=i==ARC?Targeting.pick(d,p,rank,config.hurtOtherPlayers,config.friendlyFire):null;
        if(i==ARC&&victim==null){say(p,"drakebond.cast.target");return;}
        var dir=i==ARC?victim.getBoundingBox().getCenter().subtract(d.getEyePosition()).normalize()
            :i==GRACE||i==ROAR?Vec3.ZERO:Targeting.aim(d,p,range(i,rank));
        cast(d,i,rank,dir,victim,true);
    }
    static boolean allies(EndDrake d,LivingEntity x){
        return x.isAlive() && !x.isSpectator() && !(x instanceof ArmorStand) &&
                (x==d || x instanceof Player || x instanceof TamableAnimal a && a.isTame() ||
                !(x instanceof Enemy) && (!(x instanceof Mob m)||m.getTarget()==null||m.getTarget() instanceof Enemy));
    }
    static boolean needsHeal(EndDrake d,int range){
        if(d.getHealth()<=d.getMaxHealth()*.72)return true;
        var owner=d.getOwner();
        return owner!=null&&owner.distanceToSqr(d)<=range*range && owner.getHealth()<owner.getMaxHealth()*.7;
    }
    @SubscribeEvent public void tick(LivingEvent.LivingTickEvent e){
        if(!(e.getEntity() instanceof EndDrake d)||d.tickCount%5!=0||!Drakebond.pet(d)||config==null)return;
        if(d.getControllingPassenger() instanceof ServerPlayer p){
            if(d.tickCount%10==0)sendBar(d,p);return;
        }
        if(!config.autoCast||d.tickCount%10!=0||d.isVehicle()||d.isOrderedToSit()||d.isInSittingPose()||d.isNoAi()||d.combat.windingUp())return;
        var foe=d.getTarget();
        if(foe==null||!foe.isAlive()||!allowed(d,foe))return;
        var a=get(d);long now=d.level().getGameTime();
        if(lock(a,now)>0)return;
        int[] ranks=Sigils.ranks(a);
        boolean los=Targeting.visible(d,foe,null);
        for(int pass=0;pass<2;pass++)for(int s=0;s<2;s++){
            int i=slot(a,s);
            if(i<0||ranks[i]==0||left(a,CD[i],now)>0)continue;
            int rank=ranks[i];
            if((pass==0)!=(i==GRACE))continue;
            if(i==GRACE){
                if(!needsHeal(d,range(i,rank)))continue;
                cast(d,i,rank,Vec3.ZERO,null,false);return;
            }
            if(!los)continue;
            double distance=d.getEyePosition().distanceTo(foe.getBoundingBox().getCenter());
            if(distance>range(i,rank))continue;
            if(i==BLAST && distance<blastRadius(rank)+1)continue;
            if(i==ROAR&&foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&foe.hasEffect(MobEffects.WEAKNESS))continue;
            if(i==FIRE&&foe.fireImmune())continue;
            var dir=foe.getBoundingBox().getCenter().subtract(d.getEyePosition()).normalize();
            d.getLookControl().setLookAt(foe,45,45);
            cast(d,i,rank,dir,foe,false);return;
        }
    }
    private static void cast(EndDrake d,int i,int rank,Vec3 dir,LivingEntity target,boolean manual){
        var a=get(d);var l=(ServerLevel)d.level();long now=l.getGameTime();
        a.putLong(CD[i],now+20L*specs[i].seconds());
        a.putLong("GlobalUntil",now+24);
        if(i!=GRACE)Drakebond.data(d).putLong("RestAt",now+200);
        Vec3 origin=d.getEyePosition();
        fx(d,i,rank,1,origin,dir);
        if(i==ROAR||i==GRACE){pulse(d,i,rank);return;}
        var list=instance.active.computeIfAbsent(l,key->new ArrayList<>());
        list.add(new Cast(d,i,rank,origin,dir,target,manual));
    }
    static void effect(LivingEntity x,MobEffect type,int seconds,int power,EndDrake source){
        x.addEffect(new MobEffectInstance(type,seconds*20,power-1,false,true,true),source);
    }
    static void pulse(EndDrake d,int i,int rank){
        int radius=range(i,rank),m=multiplier(rank);
        for(var x:d.level().getEntitiesOfClass(LivingEntity.class,d.getBoundingBox().inflate(radius))){
            if(d.distanceToSqr(x)>radius*radius)continue;
            if(i==GRACE){
                if(allies(d,x))effect(x,MobEffects.REGENERATION,10*m,2*m,d);
            }else if(allowed(d,x)){
                effect(x,MobEffects.MOVEMENT_SLOWDOWN,20*m,4*m,d);
                effect(x,MobEffects.WEAKNESS,20*m,m,d);
            }
        }
    }
    @SubscribeEvent public void step(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END || !(e.level instanceof ServerLevel level))return;
        List<Cast> list=active.get(level);
        if(list==null || list.isEmpty())return;
        for(int j=list.size()-1;j>=0;j--)if(!list.get(j).step(level))list.remove(j);
    }
    // TNT-style terrain damage and Forge hooks, with our own area damage curve.
    private record Burst(EndDrake dragon,DamageSource source,Vec3 pos,int rank){}
    private final ThreadLocal<Burst> blast=new ThreadLocal<>();
    private void detonate(ServerLevel l,EndDrake d,Vec3 pos,int rank,boolean manual){
        DamageSource damage=l.damageSources().explosion(d,d);
        boolean terrain=config.breakBlocks&&(manual||config.autoBreakBlocks)&&ForgeEventFactory.getMobGriefingEvent(l,d);
        blast.set(new Burst(d,damage,pos,rank));
        try{
            l.explode(d,damage,null,pos.x,pos.y,pos.z,blastRadius(rank)*.5f,false,
                terrain?Level.ExplosionInteraction.TNT:Level.ExplosionInteraction.NONE);
        }finally{blast.remove();}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void explode(ExplosionEvent.Detonate e){
        var b=blast.get();
        if(b==null||e.getExplosion().getDamageSource()!=b.source)return;
        var victims=new ArrayList<>(e.getAffectedEntities());
        e.getAffectedEntities().clear();
        double radius=blastRadius(b.rank);
        for(var entity:victims)if(entity instanceof LivingEntity x && allowed(b.dragon,x)){
            double dist=x.getBoundingBox().getCenter().distanceTo(b.pos);
            if(dist>radius)continue;
            float amount=(float)(damage(BLAST,b.rank)*(1-.55*dist/radius)*Explosion.getSeenPercent(b.pos,x));
            if(amount>0)x.hurt(b.source,amount);
        }
        fx(b.dragon,BLAST,b.rank,3,b.pos,Vec3.ZERO);
    }

    private static final class Cast {
        final EndDrake d;
        final LivingEntity target;
        final int i,r,m;
        final boolean manual;
        final Vec3 forward;
        final UUID owner;
        final Set<Integer> hit=new HashSet<>();
        Vec3 pos;
        double travelled;
        int age;
        Cast(EndDrake d,int id,int rank,Vec3 origin,Vec3 dir,LivingEntity target,boolean manual){
            this.d=d;this.i=id;r=rank;m=multiplier(r);pos=origin;forward=dir;this.target=target;this.manual=manual;owner=d.getOwnerUUID();
        }
        boolean step(ServerLevel l){
            if(!d.isAlive()||d.level()!=l||!d.isTame()||!Objects.equals(owner,d.getOwnerUUID())||++age>100)return false;
            if(i==FIRE||i==FROST)return breathe(l);
            Vec3 dir=forward;
            if(i==ARC){
                if(target==null||target.level()!=l||target.isInvisible()||!allowed(d,target))return false;
                dir=target.getBoundingBox().getCenter().subtract(pos).normalize();
            }
            double distance=Math.min(speed(i,r),range(i,r)-travelled);
            Vec3 next=pos.add(dir.scale(distance));
            if(!l.getChunkSource().hasChunk(((int)Math.floor(next.x))>>4,((int)Math.floor(next.z))>>4))return false;
            HitResult wall=Targeting.clip(d,pos,next);
            Vec3 end=wall.getLocation();
            LivingEntity victim=null;
            List<LivingEntity> candidates=i==ARC?List.of(target):l.getEntitiesOfClass(LivingEntity.class,new AABB(pos,end).inflate(.6));
            for(var x:candidates)if(allowed(d,x)){
                var box=x.getBoundingBox().inflate(.24*m);
                var contact=box.contains(pos)?Optional.of(pos):box.clip(pos,end);
                if(contact.isPresent()){victim=x;end=contact.get();}
            }
            fx(d,i,r,2,pos,end.subtract(pos));
            travelled+=distance;
            pos=end;
            if(victim!=null||wall.getType()!=HitResult.Type.MISS){
                if(i==BLAST)instance.detonate(l,d,end.subtract(dir.scale(.06)),r,manual);
                else{
                    if(victim!=null){
                        victim.hurt(l.damageSources().indirectMagic(d,d),damage(i,r));
                        effect(victim,MobEffects.WEAKNESS,120*m,m,d);
                        effect(victim,MobEffects.POISON,20*m,m,d);
                    }
                    fx(d,i,r,3,end,Vec3.ZERO);
                }
                return false;
            }
            return travelled<range(i,r);
        }
        boolean breathe(ServerLevel l){
            double reach=range(i,r)*Math.min(1,age/5.);
            Vec3 from=d.getEyePosition(),to=Targeting.clip(d,from,from.add(forward.scale(reach))).getLocation();
            var length=from.distanceTo(to);
            if(age%2==1||age==8)fx(d,i,r,2,from,to.subtract(from));
            for(var x:l.getEntitiesOfClass(LivingEntity.class,new AABB(from,to).inflate(width(r)+.5))){
                if(hit.contains(x.getId())||!allowed(d,x))continue;
                var box=x.getBoundingBox();
                double along=box.getCenter().subtract(from).dot(forward);
                double clamped=Math.max(0,Math.min(length,along));
                Vec3 probe=from.add(forward.scale(clamped));
                double spread=.38*m+1.42*m*clamped/range(i,r);
                if(along<-.1||box.distanceToSqr(probe)>spread*spread||along>length+x.getBbWidth()*.5)continue;
                if(!Targeting.clear(d,from,box.getCenter()))continue;
                hit.add(x.getId());
                x.hurt(l.damageSources().mobAttack(d),damage(i,r));
                if(i==FIRE)x.setSecondsOnFire(5*m);
                else{
                    effect(x,MobEffects.MOVEMENT_SLOWDOWN,8*m,3*m,d);
                    if(x.canFreeze())x.setTicksFrozen(x.getTicksRequiredToFreeze()+160*m);
                }
            }
            return age<8;
        }
    }
}

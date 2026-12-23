package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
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
    static void resetBreath(EndDrake d){
        var casts=instance.active.get(d.level());
        if(casts!=null && casts.removeIf(c->c.d==d && c.breath!=null))d.breathe(0,Vec3.ZERO,0);
    }
    @SubscribeEvent public void start(ServerStartingEvent e){Art.load();active.clear();}
    @SubscribeEvent public void stop(ServerStoppedEvent e){active.clear();}
    @SubscribeEvent public void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)active.remove(l);}
    static boolean allowed(EndDrake d,LivingEntity v){return Targeting.allowed(d,v,config.hurtOtherPlayers,config.friendlyFire);}
    static boolean channel(int id){return id==FIRE||id==FROST||id==JET||id==WITHER||id==LEECH;}
    static void say(ServerPlayer p,String key,Object... args){p.displayClientMessage(Component.translatable(key,args),true);}
    static void manual(ServerPlayer p,EndDrake d,int which,int marked){
        var a=get(d);int page=slot(a,which);
        if(page<0){say(p,"drakebond.cast.assign");return;}
        int i=School.of(d).spell(page);
        int rank=Sigils.ranks(a)[page];
        if(rank<2){say(p,"drakebond.cast.rank");return;}
        long now=d.level().getGameTime();
        int delay=Math.max(lock(a,now),left(a,CD[i],now));
        if(delay>0){say(p,"drakebond.cast.cooldown",(delay+19)/20);return;}
        LivingEntity victim=Targeting.pick(d,p,i,rank,config.hurtOtherPlayers,config.friendlyFire);
        if(Targeting.locks(i) && (victim==null || victim.getId()!=marked)){
            say(p,"drakebond.cast.target");return;
        }
        var dir=victim!=null?EndCombat.center(victim).subtract(d.getEyePosition()).normalize()
            :i==BLAST||i==LANCE||i==BLADE||i==MIASMA?Targeting.aim(d,p,range(i,rank)):p.getViewVector(1);
        cast(d,i,rank,dir,victim,true);
    }
    static boolean allies(EndDrake d,LivingEntity x){
        if(d.wild!=null)return x==d;
        return x.isAlive() && !x.isSpectator() && !(x instanceof ArmorStand) &&
                (x==d || x instanceof Player || x instanceof TamableAnimal a && a.isTame() ||
                !(x instanceof Enemy) && (!(x instanceof Mob m)||m.getTarget()==null||m.getTarget() instanceof Enemy));
    }
    static boolean needsHeal(EndDrake d,int range){
        if(d.getHealth()<=d.getMaxHealth()*.72)return true;
        if(School.of(d)==School.GROVE && Elements.friends(d,d.getBoundingBox().getCenter(),range)
                .stream().anyMatch(x->x.getHealth()<x.getMaxHealth()*.72))return true;
        var owner=d.getOwner();
        return owner!=null&&owner.distanceToSqr(d)<=range*range && owner.getHealth()<owner.getMaxHealth()*.7;
    }
    @SubscribeEvent public void tick(LivingEvent.LivingTickEvent e){
        if(!(e.getEntity() instanceof EndDrake d)||d.tickCount%5!=0||!Drakebond.caster(d)||config==null)return;
        if(d.getControllingPassenger() instanceof ServerPlayer p){
            if(d.tickCount%10==0)sendBar(d,p);return;
        }
        if(!config.autoCast||d.tickCount%10!=0||d.isVehicle()||d.isOrderedToSit()||d.isInSittingPose()||d.veiled()||d.rushing()
                ||d.isNoAi()||d.combat.windingUp()||d.strikeFrame(0).type()!=null)return;
        var foe=d.getTarget();
        if(foe==null||!foe.isAlive()||!allowed(d,foe))return;
        var a=get(d);long now=d.level().getGameTime();
        if(lock(a,now)>0)return;
        int[] ranks=Sigils.ranks(a);
        boolean los=Targeting.visible(d,foe,null);
        var school=School.of(d);
        for(int pass=0;pass<2;pass++)for(int s=0;s<Sigils.SLOTS;s++){
            int page=slot(a,s);
            if(page<0||ranks[page]==0)continue;
            int i=school.spell(page),rank=ranks[page];
            if(left(a,CD[i],now)>0)continue;
            if((pass==0)!=(i==GRACE||i==CLEANSE||i==PHOENIX||i==ZERO||i==VEIL||
                    (i==SHELL||i==BASTION||i==LEECH)&&d.getHealthFraction()<.55f))continue;
            if(i==GRACE){
                if(!needsHeal(d,range(i,rank)))continue;
                cast(d,i,rank,Vec3.ZERO,null,false);return;
            }
            if(!los && !Elements.self(i))continue;
            double distance=d.getEyePosition().distanceTo(EndCombat.center(foe));
            if(distance>range(i,rank)&&!Elements.self(i))continue;
            if(i>=N && !Elements.wants(d,foe,i,rank,distance))continue;
            if(i==BLAST && distance<blastRadius(rank)+1)continue;
            if(i==ROAR&&foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&foe.hasEffect(MobEffects.WEAKNESS))continue;
            if(i==FIRE&&foe.fireImmune()&&!(foe instanceof EnderDragon))continue;
            var dir=EndCombat.center(foe).subtract(d.getEyePosition()).normalize();
            d.getLookControl().setLookAt(foe,45,45);
            if(cast(d,i,rank,dir,foe,false))return;
        }
    }
    private static boolean cast(EndDrake d,int i,int rank,Vec3 dir,LivingEntity target,boolean manual){
        var a=get(d);var l=(ServerLevel)d.level();long now=l.getGameTime();
        boolean breath=channel(i);
        if(i>=N && !breath && !Elements.begin(d,i,rank,dir,target,manual))return false;
        if(i!=VEIL)Otherworld.breakVeil(d);
        if(!breath)a.putLong(CD[i],now+20L*spec(d,i).seconds());
        a.putLong("GlobalUntil",now+(breath?BreathPose.END+BreathPose.RECOVERY:24));
        if(i!=GRACE)Drakebond.data(d).putLong("RestAt",now+200);
        if(i>=N && !breath)return true;
        Vec3 origin=d.getEyePosition();
        if(i==GRACE&&School.of(d)==School.GROVE)Elements.bless(d,rank);
        else if(!breath){
            d.perform(i);
            ElementSounds.cast(d,i,origin);
            fx(d,i,rank,Elements.CAST,d.position(),dir);
        }
        if(!breath)fx(d,i,rank,1,origin,dir);
        if(i==ROAR||i==GRACE){pulse(d,i,rank);return true;}
        var list=instance.active.computeIfAbsent(l,key->new ArrayList<>());
        list.add(new Cast(d,i,rank,origin,dir,target,manual));
        return true;
    }
    static void effect(LivingEntity x,MobEffect type,int seconds,int power,EndDrake source){
        x.addEffect(new MobEffectInstance(type,seconds*20,power-1,false,true,true),source);
    }
    static void pulse(EndDrake d,int i,int rank){
        int radius=range(i,rank),m=multiplier(rank);
        boolean gale=i==ROAR&&School.of(d)==School.AETHER;
        if(gale)Otherworld.reflect(d,rank);
        if(i==GRACE)Elements.repelEnemies(d,d.getBoundingBox().getCenter(),radius);
        for(var x:d.level().getEntitiesOfClass(LivingEntity.class,d.getBoundingBox().inflate(radius))){
            if(d.distanceToSqr(x)>radius*radius)continue;
            if(i==GRACE){
                if(School.of(d)==School.GROVE){
                    if(Elements.friend(d,x))effect(x,MobEffects.REGENERATION,8*m,m,d);
                }else if(allies(d,x))effect(x,MobEffects.REGENERATION,10*m,2*m,d);
            }else if(allowed(d,x)){
                Elements.hit(d,x,d.position(),IMPACT);
                if(gale)Elements.impulse(x,x.position().subtract(d.position()).normalize().scale(m==1?1.15:1.75).add(0,.35,0),2);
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
        boolean terrain=d.wild==null && config.breakBlocks&&(manual||config.autoBreakBlocks)&&ForgeEventFactory.getMobGriefingEvent(l,d);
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
        var victims=new LinkedHashSet<Entity>();
        for(var entity:e.getAffectedEntities())victims.add(EndCombat.parent(entity));
        e.getAffectedEntities().clear();
        double radius=blastRadius(b.rank);
        for(var entity:victims)if(entity instanceof LivingEntity x && allowed(b.dragon,x)){
            Entity part=EndCombat.nearest(x,b.pos);
            double dist=part==x ? x.getBoundingBox().getCenter().distanceTo(b.pos)
                    : Math.sqrt(EndCombat.bounds(part).distanceToSqr(b.pos));
            if(dist>radius)continue;
            float amount=(float)(damage(BLAST,b.rank)*(1-.55*dist/radius)*Explosion.getSeenPercent(b.pos,EndCombat.detached(part)?x:part));
            if(amount>0)EndCombat.hurt(part,b.source,amount);
        }
        fx(b.dragon,BLAST,b.rank,3,b.pos,Vec3.ZERO);
        fx(b.dragon,BLAST,b.rank,Elements.BURST,b.pos,new Vec3(radius,0,0));
    }

    private static final class Cast {
        final EndDrake d;
        final LivingEntity target;
        final int i,r,m;
        final boolean manual;
        final Vec3 forward;
        final UUID owner;
        final BreathCast breath;
        Vec3 pos;
        double travelled;
        int age;
        Cast(EndDrake d,int id,int rank,Vec3 origin,Vec3 dir,LivingEntity target,boolean manual){
            this.d=d;this.i=id;r=rank;m=multiplier(r);pos=origin;forward=dir;this.target=target;this.manual=manual;owner=d.getOwnerUUID();
            breath=channel(id)?new BreathCast(d,id,rank,target,manual):null;
        }
        boolean step(ServerLevel l){
            if(!Drakebond.caster(d)||d.level()!=l||!Objects.equals(owner,d.getOwnerUUID())||++age>100) {
                if(breath!=null)breath.finish();
                return false;
            }
            if(breath!=null)return breath.step(l,age);
            Vec3 dir=forward;
            if(i==ARC){
                if(target==null||target.level()!=l||target.isInvisible()||!allowed(d,target))return false;
                dir=EndCombat.center(target).subtract(pos).normalize();
            }
            double distance=Math.min(speed(i,r),range(i,r)-travelled);
            Vec3 next=pos.add(dir.scale(distance));
            if(!l.getChunkSource().hasChunk(((int)Math.floor(next.x))>>4,((int)Math.floor(next.z))>>4))return false;
            if(i==BLAST){
                var hit=Targeting.trace(d,pos,next,r,config.hurtOtherPlayers,config.friendlyFire);
                fx(d,i,r,2,pos,hit.point().subtract(pos));
                pos=hit.point();
                travelled+=distance;
                if(!hit.hit())return travelled<range(i,r);
                instance.detonate(l,d,pos.subtract(dir.scale(.06)),r,manual);
                return false;
            }
            HitResult wall=Targeting.clip(d,pos,next);
            var contact=EndCombat.clip(target,pos,wall.getLocation(),.24*m);
            Vec3 end=contact==null?wall.getLocation():contact.point();
            fx(d,i,r,2,pos,end.subtract(pos));
            travelled+=distance;
            pos=end;
            if(contact!=null||wall.getType()!=HitResult.Type.MISS){
                if(contact!=null){
                    if(target instanceof EnderDragon){
                        EndCombat.hurt(contact.part(),EndCombat.source(d,EndCombat.ARCANE),damage(i,r));
                    }else{
                        target.hurt(l.damageSources().indirectMagic(d,d),damage(i,r));
                        effect(target,MobEffects.WEAKNESS,120*m,m,d);
                        effect(target,MobEffects.POISON,20*m,m,d);
                    }
                }
                fx(d,i,r,3,end,Vec3.ZERO);
                fx(d,i,r,Elements.BURST,end,new Vec3(2.4,0,0));
                if(!d.isSilent())ElementSounds.play(l,"arcane_hit",end,.84f,1);
                return false;
            }
            return travelled<range(i,r);
        }
    }
}

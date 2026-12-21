package ru.drakebond;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static ru.drakebond.Art.*;
import static ru.drakebond.BreathPose.*;

/** Server-authoritative tracking. Only this damage type can repeat within normal hurt immunity. */
final class BreathCast {
    private static final ResourceKey<DamageType> SOURCE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"breath"));
    private static final int PERIOD = 5;
    private final Map<Integer,Integer> nextPulse = new HashMap<>();
    private final EndDrake dragon;
    private final LivingEntity target;
    private final int skill, rank;
    private final ServerPlayer rider;
    private Vec3 offset;
    private boolean released;

    BreathCast(EndDrake dragon, int skill, int rank, LivingEntity target, boolean manual) {
        this.dragon = dragon;
        this.target = target;
        this.skill = skill;
        this.rank = rank;
        rider = manual ? (ServerPlayer)dragon.getControllingPassenger() : null;
        // LivingTickEvent precedes the goal selector. Reserve the head immediately so
        // an autonomous bite cannot start on the very same tick as an inhale.
        offset = EndCombat.center(target).subtract(dragon.position());
        dragon.breathe(state(0),offset,0);
        Sigils.fx(dragon,skill,rank,Elements.CAST,dragon.position(),offset.normalize());
    }

    private int state(int age) {return BreathPose.state(age,rank,skill==FROST)
            |(skill==JET?2048:skill==LEECH?4096:skill==WITHER?8192:0);}

    private boolean track(ServerLevel world) {
        return target != null && target.level() == world && SpellEngine.allowed(dragon,target)
                && Targeting.visible(dragon,target,rider)
                && dragon.getEyePosition().distanceTo(EndCombat.center(target)) <= range(skill,rank);
    }

    void finish() {
        dragon.breathe(0,Vec3.ZERO,0);
        if (!released) {
            Sigils.get(dragon).remove("GlobalUntil");
            if (rider != null && rider.getVehicle() == dragon) {
                SpellEngine.say(rider,"drakebond.cast.target");
                Sigils.sendBar(dragon,rider);
            }
        }
    }

    boolean step(ServerLevel world, int age) {
        if (age >= END + RECOVERY || dragon.isOrderedToSit() ||
                (rider == null ? dragon.isVehicle() : dragon.getControllingPassenger() != rider)) {
            finish();
            return false;
        }
        if (age <= END && track(world)) {
            offset = EndCombat.center(target).subtract(dragon.position());
        } else if (!released || skill==LEECH && age<=END) {
            finish();
            return false;
        }

        int state = state(age);
        if (age <= WINDUP || age > END) {
            dragon.breathe(state,offset,0);
            return true;
        }
        var rig = new BreathPose(dragon.position(),dragon.getYRot(),dragon.bank(1),dragon.getScale(),offset,state,0,0);
        Vec3 mouth = rig.mouth;
        if (!Targeting.clear(dragon,dragon.getEyePosition(),mouth)) {
            finish();
            return false;
        }
        if (!released) {
            if (!Targeting.clear(dragon,mouth,EndCombat.center(target))) {
                finish();
                return false;
            }
            released = true;
            Sigils.get(dragon).putLong(Sigils.CD[skill],world.getGameTime()+20L*spec(dragon,skill).seconds());
            ElementSounds.cast(dragon,skill,mouth);
            Sigils.fx(dragon,skill,rank,1,mouth,rig.direction);
            if (rider != null) Sigils.sendBar(dragon,rider);
        }
        int tick = age - WINDUP;
        if(skill==LEECH){
            Vec3 point=EndCombat.center(target);
            if(!Targeting.clear(dragon,mouth,point)){
                finish();
                return false;
            }
            dragon.breathe(state,offset,(float)mouth.distanceTo(point));
            if((tick-1)%PERIOD==0){
                float before=target.getHealth();
                if(EndCombat.hurt(EndCombat.nearest(target,mouth),EndCombat.source(dragon,SOURCE),
                        damage(skill,rank)*(float)PERIOD/DURATION)){
                    float taken=Math.max(0,before-target.getHealth());
                    if(taken>0)dragon.heal(taken*(rank==3?.65f:.5f));
                    Sigils.fx(dragon,skill,rank,RealmFx.THREAD,point,mouth.subtract(point));
                }
            }
            return true;
        }
        double reach = range(skill,rank) * Math.min(1, tick / 4.);
        Vec3 end = Targeting.clip(dragon,mouth,mouth.add(rig.direction.scale(reach))).getLocation();
        double length = mouth.distanceTo(end);
        dragon.breathe(state,offset,(float)length);
        if (length < .01) return true;
        for (var v : world.getEntitiesOfClass(LivingEntity.class,new AABB(mouth,end).inflate(rig.radius(length)+4))) {
            if (!SpellEngine.allowed(dragon,v)) continue;
            Entity contact = contact(v,rig,length);
            if (contact == null) continue;
            if (!(v instanceof EnderDragon)) applyStatus(v,rig,tick>=nextPulse.getOrDefault(v.getId(),0));
            if (tick >= nextPulse.getOrDefault(v.getId(),0)) {
                nextPulse.put(v.getId(),tick+PERIOD);
                var source = new DamageSource(world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(SOURCE),dragon);
                EndCombat.hurt(contact,source,damage(skill,rank) * (float)PERIOD / DURATION);
            }
        }
        return true;
    }

    private Entity contact(LivingEntity victim, BreathPose rig, double length) {
        if (victim instanceof EnderDragon boss) {
            if(boss.isNoAi() && EndCombat.detached(EndCombat.focus(boss))){
                var body=EndCombat.focus(boss);
                return inCone(body,rig,length)?body:null;
            }
            // Head first. Even if several parts overlap, one boss takes one pulse.
            for (var part : boss.getSubEntities()) if (inCone(part,rig,length)) return part;
            return null;
        }
        return inCone(victim,rig,length) ? victim : null;
    }

    private boolean inCone(Entity part, BreathPose rig, double length) {
        var box = EndCombat.bounds(part);
        double along = box.getCenter().subtract(rig.mouth).dot(rig.direction);
        if (along < -part.getBbWidth()*.5 || along > length + part.getBbWidth()*.5) return false;
        double distance = Math.max(0,Math.min(length,along));
        Vec3 probe = rig.mouth.add(rig.direction.scale(distance));
        double spread = rig.radius(distance);
        return box.distanceToSqr(probe) <= spread*spread && Targeting.clear(dragon,rig.mouth,box.getCenter());
    }

    private void applyStatus(LivingEntity v,BreathPose rig,boolean pulse) {
        int m = multiplier(rank);
        if (skill == JET) {
            v.clearFire();
            double near=1-Math.min(1,rig.mouth.distanceTo(v.position())/range(skill,rank));
            double force=(.08+.22*near)*(rank==3?1.32:1)*(dragon.isInWater()?1.25:1);
            Elements.impulse(v,rig.direction.scale(force).add(0,.035,0),1.25);
        }
        else if (skill == FIRE) v.setSecondsOnFire(5*m);
        else if (skill == WITHER) {
            if(pulse) {
                SpellEngine.effect(v,MobEffects.WITHER,4*m,m,dragon);
                Otherworld.denyHealing(dragon,v,rank);
            }
        }
        else {
            if (v.isOnFire()) v.clearFire();
            SpellEngine.effect(v,MobEffects.MOVEMENT_SLOWDOWN,8*m,3*m,dragon);
            if (School.of(dragon)==School.RIME) {
                if (pulse) Elements.chill(dragon,v,rank==3?25:20,rank);
            } else if (v.canFreeze()) v.setTicksFrozen(Math.max(v.getTicksFrozen(),v.getTicksRequiredToFreeze()+160*m));
        }
    }
}

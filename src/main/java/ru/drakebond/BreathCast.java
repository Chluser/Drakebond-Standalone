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
        offset = target.getBoundingBox().getCenter().subtract(dragon.position());
        dragon.breathe(BreathPose.state(0,rank,skill==FROST),offset,0);
    }

    private boolean track(ServerLevel world) {
        return target != null && target.level() == world && SpellEngine.allowed(dragon,target)
                && Targeting.visible(dragon,target,rider)
                && dragon.getEyePosition().distanceTo(target.getBoundingBox().getCenter()) <= range(skill,rank);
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
            offset = target.getBoundingBox().getCenter().subtract(dragon.position());
        } else if (!released) {
            finish();
            return false;
        }

        int state = BreathPose.state(age,rank,skill==FROST);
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
            if (!Targeting.clear(dragon,mouth,target.getBoundingBox().getCenter())) {
                finish();
                return false;
            }
            released = true;
            Sigils.get(dragon).putLong(Sigils.CD[skill],world.getGameTime()+20L*specs[skill].seconds());
            Sigils.fx(dragon,skill,rank,1,mouth,rig.direction);
            if (rider != null) Sigils.sendBar(dragon,rider);
        }
        int tick = age - WINDUP;
        double reach = range(skill,rank) * Math.min(1, tick / 4.);
        Vec3 end = Targeting.clip(dragon,mouth,mouth.add(rig.direction.scale(reach))).getLocation();
        double length = mouth.distanceTo(end);
        dragon.breathe(state,offset,(float)length);
        if (length < .01) return true;
        for (var v : world.getEntitiesOfClass(LivingEntity.class,new AABB(mouth,end).inflate(width(rank)+.5))) {
            if (!SpellEngine.allowed(dragon,v)) continue;
            var box = v.getBoundingBox();
            double along = box.getCenter().subtract(mouth).dot(rig.direction);
            if (along < -v.getBbWidth()*.5 || along > length + v.getBbWidth()*.5) continue;
            double distance = Math.max(0,Math.min(length,along));
            Vec3 probe = mouth.add(rig.direction.scale(distance));
            double spread = rig.radius(distance);
            if (box.distanceToSqr(probe) > spread*spread || !Targeting.clear(dragon,mouth,box.getCenter())) continue;

            int m = multiplier(rank);
            if (skill == FIRE) v.setSecondsOnFire(5*m);
            else {
                if (v.isOnFire()) v.clearFire();
                SpellEngine.effect(v,MobEffects.MOVEMENT_SLOWDOWN,8*m,3*m,dragon);
                if (v.canFreeze()) v.setTicksFrozen(Math.max(v.getTicksFrozen(),v.getTicksRequiredToFreeze()+160*m));
            }
            if (tick >= nextPulse.getOrDefault(v.getId(),0)) {
                nextPulse.put(v.getId(),tick+PERIOD);
                var source = new DamageSource(world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(SOURCE),dragon);
                v.hurt(source,damage(skill,rank) * (float)PERIOD / DURATION);
            }
        }
        return true;
    }
}

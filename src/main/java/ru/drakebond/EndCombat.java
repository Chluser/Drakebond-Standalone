package ru.drakebond;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

/** Keep the boss as the order/lock identity, but resolve hits on its actual moving parts.
 * The 16 x 8 parent box is only a broad phase and has large empty corners. */
final class EndCombat {
    static final ResourceKey<DamageType> MELEE = type("companion_melee");
    static final ResourceKey<DamageType> ARCANE = type("companion_arcane");

    private EndCombat() {}

    private static ResourceKey<DamageType> type(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Drakebond.ID,path));
    }

    static DamageSource source(EndDrake pet, ResourceKey<DamageType> type) {
        var holder = pet.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type);
        return new DamageSource(holder,pet,pet);
    }

    static Entity parent(Entity e) {
        return e instanceof EnderDragonPart part ? part.parentMob : e;
    }

    static boolean dying(Entity e) {
        return e instanceof EnderDragon boss && (boss.isDeadOrDying() ||
                boss.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING);
    }

    static Entity nearest(Entity target, Vec3 point) {
        if (!(target instanceof EnderDragon boss)) return target;
        if (boss.isNoAi()) {
            Entity body=focus(boss);
            if (detached(body))return body;
        }
        EnderDragonPart best = boss.head;
        double distance = best.getBoundingBox().distanceToSqr(point);
        for (var part : boss.getSubEntities()) {
            double gap = part.getBoundingBox().distanceToSqr(point);
            if (gap < distance) {
                best = part;
                distance = gap;
            }
        }
        return best;
    }

    // Aim for the stable torso during long pursuits. A rotating head or tail can move
    // many blocks per tick and should only absorb a projectile that actually crosses it.
    static Entity focus(Entity target) {
        if (target instanceof EnderDragon boss)
            for (var part : boss.getSubEntities()) if ("body".equals(part.name)) return part;
        return target;
    }

    // With NoAI the parent can spawn correctly while its parts never leave (0,0,0).
    // Resolve only the orphan torso at the parent's feet. Keep the actual part for
    // vanilla damage attribution and leave an animated boss's geometry untouched.
    static boolean detached(Entity part) {
        return part instanceof EnderDragonPart p && "body".equals(p.name) && p.parentMob.isNoAi()
                && p.distanceToSqr(p.parentMob)>9;
    }
    static Vec3 position(Entity part){
        return detached(part)?((EnderDragonPart)part).parentMob.position():part.position();
    }
    static AABB bounds(Entity part){
        return detached(part)?part.getBoundingBox().move(position(part).subtract(part.position())):part.getBoundingBox();
    }
    static Vec3 center(Entity target) {
        return bounds(focus(target)).getCenter();
    }

    record Hit(Entity part, Vec3 point) {}
    static Hit clip(Entity target, Vec3 start, Vec3 end, double margin) {
        if (!(target instanceof EnderDragon boss)) return clipBox(target,start,end,margin);
        if (boss.isNoAi()){
            Entity body=focus(boss);
            if(detached(body))return clipBox(body,start,end,margin);
        }
        Hit best = null;
        for (var part : boss.getSubEntities()) {
            var hit = clipBox(part,start,end,margin);
            if (hit != null && (best == null || start.distanceToSqr(hit.point) < start.distanceToSqr(best.point)))
                best = hit;
        }
        return best;
    }

    private static Hit clipBox(Entity part, Vec3 start, Vec3 end, double margin) {
        var box = bounds(part).inflate(margin);
        if (box.contains(start)) return new Hit(part,start);
        var contact = box.clip(start,end);
        return contact.isPresent() ? new Hit(part,contact.get()) : null;
    }

    static boolean hurt(Entity part, DamageSource source, float amount) {
        if (!(part instanceof EnderDragonPart hit)) return part.hurt(source, amount);
        EnderDragon boss = hit.parentMob;
        if (dying(boss)) return false;
        float before = boss.getHealth();
        // Vanilla can return true even if it ignored the source or hurt immunity blocked it.
        // Leave the actual damage, part multiplier, death flight and portal to the boss.
        hit.hurt(source,amount);
        return boss.getHealth() < before || dying(boss);
    }
}

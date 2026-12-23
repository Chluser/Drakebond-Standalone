package ru.drakebond;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import static ru.drakebond.DragonStrike.*;

/** One server-side attack sequence per companion, shared by owner defence and staff orders. */
final class CompanionCombat {
    private final EndDrake d;
    private Entity opponent;
    private Entity duelPart;
    private DragonStrike strike;
    private int nextAttack, nextPath, frontIndex;
    private long impact;
    private boolean rear, ramFirst;

    CompanionCombat(EndDrake dragon) { d = dragon; }

    static final class Defend extends Goal {
        private final EndDrake d;
        Defend(EndDrake dragon) {
            d = dragon;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            LivingEntity target = d.getTarget();
            return d.combat.ready(target) && d.canAttack(target) && SpellEngine.allowed(d, target);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() { if (canUse()) d.combat.pursue(d.getTarget()); }
        @Override public void stop() { d.combat.stop(); }
    }

    boolean ready(Entity v) {
        return v != null && v != d && !v.getUUID().equals(d.getOwnerUUID()) && v.level() == d.level()
            && v.isAlive() && !EndCombat.dying(v) && !v.isSpectator() && !v.isInvulnerable() && !v.isPassengerOfSameVehicle(d)
            && d.isAlive() && (d.isTame() || d.wild!=null && v==d.getTarget()) && !d.isHatchling() && !d.isNoAi()
            && !d.isVehicle() && !d.isPassenger() && !d.isOrderedToSit() && !d.isInSittingPose();
    }

    void stop() {
        if (strike != null) d.showStrike(null);
        strike = null;
        opponent = null;
        duelPart = null;
        rear = false;
        nextPath = 0;
        d.getNavigation().stop();
    }

    boolean windingUp() { return strike != null; }

    void pursue(Entity target) {
        if (d.veiled() || d.rushing()) {
            if (strike!=null)stop();
            d.getNavigation().stop();
            return;
        }
        long now = d.level().getGameTime();
        if (opponent != target || (strike != null && now > impact)) {
            stop();
            opponent = target;
        }
        Entity focus = target;
        if (target instanceof EnderDragon boss) {
            // Close on the torso at range. Near the boss, measure from the exposed
            // surface instead of parking inside its moving wing sweep.
            Vec3 chest = d.position().add(0,1.5*d.getScale(),0);
            if (duelPart == null || d.distanceToSqr(boss) > 18*18) duelPart = EndCombat.focus(boss);
            else if (strike == null) {
                var near = EndCombat.nearest(boss,chest);
                if (Math.sqrt(EndCombat.bounds(near).distanceToSqr(chest)) + .85
                        < Math.sqrt(EndCombat.bounds(duelPart).distanceToSqr(chest))) duelPart = near;
            }
            focus = duelPart;
        }
        Vec3 delta = EndCombat.position(focus).subtract(d.position());
        double gap = delta.horizontalDistance();
        float size = d.getScale();
        Vec3 forward = Vec3.directionFromRotation(0, d.getYRot());
        Vec3 dir = gap < .01 ? forward : delta.multiply(1, 0, 1).scale(1 / gap);
        // Measure the reach to the near edge of a large enemy, not through its torso.
        double edge = Math.max(0, gap - focus.getBbWidth() * .5);
        double height = delta.y + Math.min(focus.getBbHeight() * .5, 2 * size);
        double bearing = dir.dot(forward);
        if (strike == null) {
            rear = gap > .1 && edge <= (rear ? 7.3 : 6.7) * size && Math.abs(height) < 3.8 * size
                    && (rear ? bearing < -.87 : TAIL.aligned(bearing));
        }
        Vec3 aim = rear ? dir.reverse() : dir;
        float yaw = (float)Math.toDegrees(Math.atan2(-aim.x, aim.z));
        // A committed strike can track a sidestep but cannot spin around mid-swing.
        float facing = Mth.approachDegrees(d.getYRot(), yaw, strike == null ? 13 : target instanceof EnderDragon ? 7 : 3);
        d.setYRot(facing);
        d.setYBodyRot(facing);
        forward = Vec3.directionFromRotation(0, facing);
        if (rear) {
            Vec3 ahead = d.getEyePosition().add(forward.scale(6));
            d.getLookControl().setLookAt(ahead.x, ahead.y, ahead.z, 25, 16);
        } else if(EndCombat.detached(focus)){
            Vec3 body=EndCombat.bounds(focus).getCenter();
            d.getLookControl().setLookAt(body.x,body.y,body.z,32,24);
        } else d.getLookControl().setLookAt(focus, 32, 24);

        double dot = dir.dot(forward);
        double reach = rear ? 6.9 : 5.65;
        boolean visible = edge < 12 && clear(focus, rear);
        boolean high = height > 3.6 * size || delta.y < -2.2 * size;
        boolean looking = rear || BITE.aligned(dir.dot(Vec3.directionFromRotation(0, d.getYHeadRot())));
        if (strike == null && !d.breathing() && !d.elementPose(0).active() && d.tickCount >= nextAttack && visible && !high && gap > .1
                && edge >= 2.45 * size && edge <= reach * size
                && looking && (rear ? TAIL : BITE).aligned(dot)) {
            strike = rear ? TAIL : chooseFront(focus, delta.y);
            impact = now + strike.windup;
            nextAttack = d.tickCount + strike.interval;
            d.showStrike(strike);
            CompanionEffects.windup(d, strike, forward);
        }

        long left = impact - now;
        if (strike != null && left == 3) CompanionEffects.swing(d, strike, forward);
        if (strike != null && left <= 0) {
            DragonStrike released = strike;
            strike = null;
            boolean airSlam = released == POUNCE && (!d.onGround() || Math.abs(delta.y) > 1.5 * size);
            double max = released == POUNCE ? 3.95 : reach + .35;
            if (!airSlam && visible && looking && !high && edge <= max * size && gap > .1 && released.aligned(dot)) {
                Vec3 root = d.position().add(0, (rear ? 1.7 : 2.1)*size, 0);
                var hit = EndCombat.clip(target,root,EndCombat.bounds(focus).getCenter(),0);
                Entity part = hit == null ? focus : hit.part();
                Vec3 contact = hit == null ? EndCombat.bounds(focus).getCenter() : hit.point();
                if (d.doHurtTarget(part)) {
                    if (part instanceof LivingEntity living && living.isAlive())
                        living.knockback(released.push, -dir.x, -dir.z);
                    CompanionEffects.impact(d, released, contact, dir);
                }
            }
        }

        double wanted = (rear ? 5.4 : target instanceof EnderDragon ? 5.35 : 5.05) * size;
        if (strike == POUNCE && left <= 5 && left > 0) wanted = 2.9 * size;
        if (strike == RAM && left <= 3 && left > 0) wanted = 4.35 * size;
        double error = edge - wanted;
        if (gap < .01) error = -wanted;
        if (Math.abs(error) < .24 * size) error = 0;
        if (strike == null && left <= 0 && left > -5 && d.tickCount < nextAttack) error = 0;
        steer(target, dir, error, delta.y, high, visible, gap, left);
    }

    private boolean clear(Entity target, boolean behind) {
        Vec3 root = d.position().add(0, (behind ? 1.7 : 2.1) * d.getScale(), 0);
        return Targeting.clear(d, root, EndCombat.bounds(target).getCenter());
    }

    // Stationary and no-AI targets can be resting on the ground without setting onGround.
    private boolean supported(Entity target) {
        return target.onGround() || d.level().getBlockCollisions(target,
                target.getBoundingBox().deflate(.01).move(0, -.16, 0)).iterator().hasNext();
    }

    private DragonStrike chooseFront(Entity target, double dy) {
        // A short shuffled combo guarantees variety even in a single longer fight.
        if (d.isFlying() || !d.onGround() || !supported(target) || Math.abs(dy) > d.getScale())
            return (frontIndex++ & 1) == 0 ? BITE : RAM;
        int index = frontIndex++ % 3;
        if (index == 0) {
            ramFirst = d.getRandom().nextBoolean();
            return BITE;
        }
        return (index == 1) == ramFirst ? RAM : POUNCE;
    }

    private void steer(Entity target, Vec3 dir, double error, double dy, boolean high, boolean visible, double gap, long left) {
        boolean airborne = d.isFlying();
        boolean launch = !airborne && d.canFly() && (high || gap > 12) && !d.isInWater();
        if (launch && d.level().noCollision(d, d.getBoundingBox().move(0, .7, 0))) {
            d.getNavigation().stop();
            d.setFlying(true);
            d.setDeltaMovement(0, .52, 0);
            d.hasImpulse = true;
            return;
        }

        if (airborne) {
            boolean duel = target instanceof EnderDragon;
            double cruise = Mth.clamp((gap - (duel ? 12 : 6)) * .28, 0, 4);
            double lift = Mth.clamp((dy + cruise) * .32, -.58, .54);
            if (gap < 7 && dy < .25 && supported(target)) lift = Math.min(-.12, lift);
            double speed = Mth.clamp(d.getAttributeValue(Attributes.FLYING_SPEED) * 2.1, .40, .9);
            Vec3 step = dir.scale(Mth.clamp(error * .27, -.38, speed)).add(0, lift, 0);
            if (duel) {
                // Match the moving torso rather than chasing its previous position.
                // Limit the closing speed and retain the same standoff and turn checks.
                Vec3 lead = target.getDeltaMovement();
                if (lead.lengthSqr()>2.25) lead=lead.normalize().scale(1.5);
                step = step.add(lead);
                double cap = Math.min(1.65, speed*1.95);
                if (step.lengthSqr()>cap*cap) step=step.normalize().scale(cap);
            }
            if (d.horizontalCollision && error > .2) {
                if (!d.level().noCollision(d, d.getBoundingBox().move(0,.65,0))) {
                    path(target);
                    return;
                }
                step = new Vec3(0, .48, 0);
            }
            d.getNavigation().stop();
            d.fallDistance = 0;
            d.setDeltaMovement(step);
            return;
        }

        if ((!visible || gap > 8 || high) && strike == null) {
            path(target);
            return;
        }
        boolean lunge = strike == POUNCE && left <= 5;
        double speed = lunge ? .50 : .31;
        double advance = Mth.clamp(error * (lunge ? .52 : .28), -.25, speed);
        Vec3 step = dir.scale(advance);
        if (advance != 0 && d.onGround() && !safeStep(step)) {
            if (advance > 0 && strike == null) {
                path(target);
                return;
            }
            // Back against a wall or a cliff: sidestep without turning the jaws away.
            Vec3 side = new Vec3(dir.z, 0, -dir.x).scale(.22);
            step = advance >= 0 ? Vec3.ZERO : safeStep(side) ? side
                    : safeStep(side.reverse()) ? side.reverse() : Vec3.ZERO;
        }
        d.getNavigation().stop();
        d.setDeltaMovement(step.x, d.getDeltaMovement().y, step.z);
    }

    private boolean safeStep(Vec3 step) {
        var next = d.getBoundingBox().move(step.scale(2));
        return d.level().noCollision(d, next)
                && d.level().getBlockCollisions(d, next.move(0, -1.1, 0)).iterator().hasNext()
                && !d.level().containsAnyLiquid(next.move(0, -.2, 0));
    }

    private void path(Entity target) {
        if (d.tickCount < nextPath) return;
        nextPath = d.tickCount + 7;
        d.getNavigation().moveTo(target, 1.15);
    }
}

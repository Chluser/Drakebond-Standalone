package ru.drakebond;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ru.drakebond.worldgen.boss.CrownMotherEntity;

/** The Crown's adaptations of the six active dragon sigils. No owner, costs, or block effects. */
public final class CrownBossSpells {
    private CrownBossSpells() {}

    public enum Skill {
        BLAST(Art.BLAST), ARC(Art.ARC), ROAR(Art.ROAR),
        FIRE(Art.FIRE), FROST(Art.FROST), GRACE(Art.GRACE);

        private final int art;
        Skill(int art) { this.art = art; }
    }

    /** The caller supplies the visible windup and commits aim once the warning begins. */
    public static void warn(CrownMotherEntity boss, Skill skill, Vec3 origin, Vec3 direction) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.activeEncounter()) return;
        Vec3 forward = direction.normalize();
        // Reuse the sigil's own sound/color; use small, clipped aiming tracers rather
        // than a premature full-size impact. No warning ever touches a target.
        Sigils.fx(boss, skill.art, 1, 1, origin, forward);
        if (skill == Skill.GRACE || skill == Skill.ROAR) return;
        double range = skill == Skill.FIRE ? 13 : skill == Skill.FROST ? 12 : 17;
        Vec3 tip = clip(level, boss, origin, origin.add(forward.scale(range))).getLocation();
        var spark = switch (skill) {
            case BLAST -> ParticleTypes.FLAME;
            case ARC -> ParticleTypes.END_ROD;
            case FIRE -> ParticleTypes.SMALL_FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.CRIT;
        };
        Vec3 delta = tip.subtract(origin);
        for (int i = 1; i < 10; i++) {
            Vec3 p = origin.add(delta.scale(i / 10.0));
            level.sendParticles(spark, p.x, p.y, p.z, 1, .055, .055, .055, 0);
        }
    }

    /** Release the selected ability; continue ticking the returned effect on the logical server. */
    public static Active release(CrownMotherEntity boss, Skill skill, Vec3 origin, Vec3 direction,
                                 ServerPlayer chosenTarget) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.activeEncounter()) return null;
        if (skill == Skill.GRACE) {
            boss.heal(10);
            Sigils.fx(boss, skill.art, 1, 1, boss.position().add(0, 1.1, 0), Vec3.ZERO);
            return null;
        }
        if (skill == Skill.ROAR) {
            Vec3 center = boss.position().add(0, 1.1, 0);
            for (ServerPlayer p : level.players()) {
                if (!boss.validVictim(p) || p.position().distanceToSqr(center) > 100 || !clear(level, boss, center, p)) continue;
                effect(p, MobEffects.MOVEMENT_SLOWDOWN, 65, 1, boss);
                effect(p, MobEffects.WEAKNESS, 75, 0, boss);
            }
            Sigils.fx(boss, skill.art, 1, 1, center, Vec3.ZERO);
            return null;
        }
        if (direction.lengthSqr() < 1E-8) return null;
        level.playSound(null, boss.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.62f, 1.4f);
        return new Active(skill, origin, direction.normalize(), chosenTarget);
    }

    private static HitResult clip(ServerLevel level, CrownMotherEntity boss, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
    }

    private static boolean clear(ServerLevel level, CrownMotherEntity boss, Vec3 from, ServerPlayer player) {
        return clip(level, boss, from, player.getEyePosition()).getType() == HitResult.Type.MISS
            || clip(level, boss, from, player.getBoundingBox().getCenter()).getType() == HitResult.Type.MISS;
    }

    private static void effect(ServerPlayer player, MobEffect effect, int duration, int amplifier, CrownMotherEntity boss) {
        player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, true, true), boss);
    }

    public static final class Active {
        private final Skill skill;
        private final Vec3 origin;
        private final Vec3 forward;
        private final ServerPlayer target;
        private final Set<Integer> hitByBreath = new HashSet<>();
        private Vec3 pos;
        private Vec3 heading;
        private double traveled;
        private int age;

        private Active(Skill skill, Vec3 origin, Vec3 forward, ServerPlayer target) {
            this.skill = skill;
            this.origin = origin;
            this.forward = forward;
            this.target = target;
            this.pos = origin;
            this.heading = forward;
        }

        /** True only while this cast should remain queued; never touches unloaded chunks intentionally. */
        public boolean tick(CrownMotherEntity boss) {
            if (!(boss.level() instanceof ServerLevel level) || !boss.isAlive() || !boss.activeEncounter()) return false;
            age++;
            return skill == Skill.FIRE || skill == Skill.FROST ? breathe(level, boss) : fly(level, boss);
        }

        private boolean fly(ServerLevel level, CrownMotherEntity boss) {
            boolean blast = skill == Skill.BLAST;
            double range = blast ? 35 : 29;
            double step = Math.min(range - traveled, blast ? 1.18 : .90);
            if (step < 1e-5 || age > 44) return false;
            if (!blast && target != null && target.level() == level && boss.validVictim(target)
                    && clear(level, boss, pos, target)) {
                Vec3 toward = target.getBoundingBox().getCenter().subtract(pos).normalize();
                Vec3 turn = heading.scale(.91).add(toward.scale(.09));
                if (turn.lengthSqr() > 1e-6) heading = turn.normalize();
            }
            Vec3 next = pos.add(heading.scale(step));
            BlockPos block = BlockPos.containing(next);
            if (!level.getChunkSource().hasChunk(block.getX() >> 4, block.getZ() >> 4)) return false;
            HitResult wall = clip(level, boss, pos, next);
            Vec3 end = wall.getLocation();
            double closest = pos.distanceToSqr(end) + 1e-8;
            ServerPlayer direct = null;
            for (ServerPlayer p : level.players()) {
                if (!boss.validVictim(p)) continue;
                AABB box = p.getBoundingBox().inflate(blast ? .26 : .18);
                if (box.contains(pos)) {
                    direct = p;
                    end = pos;
                    break;
                }
                var cross = box.clip(pos, end);
                if (cross.isPresent() && pos.distanceToSqr(cross.get()) < closest) {
                    direct = p;
                    end = cross.get();
                    closest = pos.distanceToSqr(end);
                }
            }
            Sigils.fx(boss, skill.art, 1, 2, pos, end.subtract(pos));
            traveled += step;
            pos = end;
            if (direct == null && wall.getType() == HitResult.Type.MISS && traveled < range) return true;
            if (blast) {
                // Visual impact and an entity-only damage pulse. Offset away from the contacted face
                // for visibility rays, so players on the opposite side of the wall remain protected.
                Vec3 center = end.subtract(heading.scale(.06));
                for (ServerPlayer p : level.players()) {
                    if (!boss.validVictim(p)) continue;
                    double radius = 3.8;
                    double distance = p.getBoundingBox().getCenter().distanceTo(center);
                    if (distance > radius || !clear(level, boss, center, p)) continue;
                    p.hurt(level.damageSources().mobAttack(boss), (float) (11 * (1 - .63 * distance / radius)));
                }
            } else if (direct != null && clear(level, boss, end.subtract(heading.scale(.07)), direct)) {
                if (direct.hurt(level.damageSources().indirectMagic(boss, boss), 7)) {
                    effect(direct, MobEffects.POISON, 55, 0, boss);
                    effect(direct, MobEffects.WEAKNESS, 75, 0, boss);
                }
            }
            Sigils.fx(boss, skill.art, 1, 3, end, Vec3.ZERO);
            return false;
        }

        private boolean breathe(ServerLevel level, CrownMotherEntity boss) {
            boolean fire = skill == Skill.FIRE;
            int duration = fire ? 10 : 14;
            double range = fire ? 13 : 11.5;
            // Fire is a stationary expanding cone. Ice sweeps left to right with a
            // deliberately narrow band so stepping across the earlier section is safe.
            Vec3 ray = fire ? forward : forward.yRot((float) Math.toRadians(-24 + 48.0 * (age - 1) / (duration - 1)));
            double growth = fire ? Math.min(1, age / 4.0) : 1;
            Vec3 end = clip(level, boss, origin, origin.add(ray.scale(range * growth))).getLocation();
            double length = origin.distanceTo(end);
            if ((age & 1) == 1 || age == duration) Sigils.fx(boss, skill.art, 1, 2, origin, end.subtract(origin));
            for (ServerPlayer p : level.players()) {
                if (!boss.validVictim(p) || hitByBreath.contains(p.getId())) continue;
                AABB box = p.getBoundingBox();
                double along = box.getCenter().subtract(origin).dot(ray);
                if (along < .12 || along > length + .3) continue;
                double spread = fire ? .43 + 1.68 * along / range : .55 + .75 * along / range;
                if (box.distanceToSqr(origin.add(ray.scale(Math.min(length, along)))) > spread * spread
                        || !clear(level, boss, origin, p)) continue;
                hitByBreath.add(p.getId());
                if (p.hurt(level.damageSources().mobAttack(boss), fire ? 8 : 7)) {
                    if (fire) p.setSecondsOnFire(2);
                    else {
                        effect(p, MobEffects.MOVEMENT_SLOWDOWN, 70, 1, boss);
                        if (p.canFreeze()) p.setTicksFrozen(Math.max(p.getTicksFrozen(), 70));
                    }
                }
            }
            return age < duration;
        }
    }
}

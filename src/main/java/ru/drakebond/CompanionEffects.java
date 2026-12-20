package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Positional cues for anticipation, the rush of air and a confirmed hit. */
final class CompanionEffects {
    private CompanionEffects() {}

    private static void sound(EndDrake d, Vec3 point, SoundEvent sound, float volume, float pitch) {
        if (d.isSilent()) return;
        d.level().playSound(null, point.x, point.y, point.z, sound, SoundSource.NEUTRAL,
                volume * d.getScale(), pitch * d.getVoicePitch() * (.96f + .08f * d.getRandom().nextFloat()));
    }

    private static Vec3 origin(EndDrake d, Vec3 forward, double offset) {
        return d.position().add(forward.scale(offset * d.getScale())).add(0, 1.8 * d.getScale(), 0);
    }

    static void windup(EndDrake d, DragonStrike action, Vec3 forward) {
        switch (action) {
            case BITE -> sound(d, origin(d, forward, 3.8), SoundEvents.WOLF_GROWL, .62f, .64f);
            case RAM -> sound(d, origin(d, forward, 3.1), SoundEvents.HOGLIN_ATTACK, .73f, .73f);
            case POUNCE -> sound(d, origin(d, forward, 0), SoundEvents.ENDER_DRAGON_FLAP, 1.1f, 1.16f);
            case TAIL -> sound(d, origin(d, forward, -3), SoundEvents.TRIDENT_THROW, .6f, .58f);
        }
    }

    static void swing(EndDrake d, DragonStrike action, Vec3 forward) {
        switch (action) {
            case BITE -> sound(d, origin(d, forward, 4), SoundEvents.EVOKER_FANGS_ATTACK, .65f, .78f);
            case RAM -> sound(d, origin(d, forward, 3), SoundEvents.IRON_GOLEM_ATTACK, .88f, .69f);
            case POUNCE -> sound(d, origin(d, forward, 1), SoundEvents.PLAYER_ATTACK_SWEEP, .82f, .55f);
            case TAIL -> sound(d, origin(d, forward, -5), SoundEvents.PLAYER_ATTACK_SWEEP, 1.15f, .71f);
        }
    }

    static void impact(EndDrake d, DragonStrike action, Vec3 p, Vec3 dir) {
        ServerLevel level = (ServerLevel)d.level();
        switch (action) {
            case BITE -> {
                sound(d, p, SoundEvents.PHANTOM_BITE, 1, .80f);
                level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 12, .23, .28, .23, .14);
            }
            case RAM -> {
                sound(d, p, SoundEvents.GOAT_RAM_IMPACT, 1.12f, .66f);
                level.sendParticles(ParticleTypes.POOF, p.x, p.y, p.z, 9, .28, .27, .28, .11);
                level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 13, .34, .27, .34, .22);
            }
            case POUNCE -> {
                sound(d, p, SoundEvents.RAVAGER_STEP, 1.3f, .61f);
                sound(d, p, SoundEvents.PLAYER_ATTACK_STRONG, .9f, .59f);
                Vec3 middle = d.position().add(dir.scale(2.4 * d.getScale()));
                for (int side : new int[]{-1, 1}) {
                    Vec3 paw = middle.add(-dir.z * .68 * side * d.getScale(), .09, dir.x * .68 * side * d.getScale());
                    var state = level.getBlockState(BlockPos.containing(paw.add(0, -.2, 0)));
                    if (!state.isAir() && state.getFluidState().isEmpty()) {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                                paw.x, paw.y, paw.z, 24, .42, .11, .42, .21);
                        level.sendParticles(ParticleTypes.CLOUD, paw.x, paw.y, paw.z, 8, .37, .1, .37, .08);
                    }
                }
            }
            case TAIL -> {
                sound(d, p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.17f, .62f);
                sound(d, p, SoundEvents.GOAT_RAM_IMPACT, .72f, 1.18f);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 12, .40, .20, .40, .17);
            }
        }
    }
}

package ru.drakebond;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.BlockHitResult;
import ru.drakebond.worldgen.boss.CrownPose;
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
        BLAST(Art.BLAST,24,112), ARC(Art.ARC,21,116), ROAR(Art.ROAR,22,146),
        FIRE(Art.FIRE,20,90), FROST(Art.FROST,22,98), GRACE(Art.GRACE,34,540),
        BITE(-1,12,55), BUFFET(-1,9,30);

        private final int art;
        public final int windup, cooldown;
        Skill(int art,int windup,int cooldown) {
            this.art=art;
            this.windup=windup;
            this.cooldown=cooldown;
        }
        public boolean ranged() { return this==BLAST || this==ARC || this==FIRE || this==FROST; }
    }

    private static void sound(CrownMotherEntity boss, Vec3 point, SoundEvent voice, float volume, float pitch) {
        boss.level().playSound(null,point.x,point.y,point.z,voice,SoundSource.HOSTILE,volume,pitch);
    }

    public static void warn(CrownMotherEntity boss,Skill skill,Vec3 mouth) {
        var voice=switch(skill) {
            case BITE -> SoundEvents.RAVAGER_ATTACK;
            case BUFFET -> SoundEvents.ENDER_DRAGON_FLAP;
            case BLAST -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
            case ARC -> SoundEvents.EVOKER_PREPARE_ATTACK;
            case FIRE -> SoundEvents.BLAZE_AMBIENT;
            case FROST -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case GRACE -> SoundEvents.BEACON_ACTIVATE;
            case ROAR -> SoundEvents.ENDER_DRAGON_GROWL;
        };
        sound(boss,mouth,voice,2.4f,skill==Skill.FROST?1.34f:.83f);
    }

    public static Active release(CrownMotherEntity boss,Skill skill,CrownPose rig,ServerPlayer target) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.activeEncounter()) return null;
        Vec3 mouth=rig.mouth(), center=boss.position().add(0,1.1,0);
        if (skill==Skill.BITE || skill==Skill.BUFFET) {
            melee(level,boss,rig,skill==Skill.BITE);
            return null;
        }
        if (skill==Skill.GRACE || skill==Skill.ROAR) {
            if (skill==Skill.GRACE) boss.heal(10);
            else for (ServerPlayer p:level.players()) {
                if (!boss.validVictim(p) || p.position().distanceToSqr(center)>100 || !clear(level,boss,center,p)) continue;
                effect(p,MobEffects.MOVEMENT_SLOWDOWN,65,1,boss);
                effect(p,MobEffects.WEAKNESS,75,0,boss);
            }
            Sigils.fx(boss,skill.art,1,1,center,Vec3.ZERO);
            return null;
        }

        Vec3 point=target.getBoundingBox().getCenter();
        Vec3 direction=point.subtract(mouth).normalize();
        var voice=switch(skill) {
            case ARC -> SoundEvents.EVOKER_CAST_SPELL;
            case FIRE -> SoundEvents.BLAZE_SHOOT;
            case FROST -> SoundEvents.GLASS_BREAK;
            default -> SoundEvents.ENDER_DRAGON_SHOOT;
        };
        sound(boss,mouth,voice,2.55f,skill==Skill.ARC?1.32f:.84f);
        sound(boss,mouth,skill==Skill.FROST ? SoundEvents.POWDER_SNOW_BREAK : SoundEvents.FIRECHARGE_USE,1.65f,.67f);
        Sigils.fx(boss,skill.art,1,6,mouth,direction);
        return new Active(skill,mouth,point,target);
    }

    private static void melee(ServerLevel level,CrownMotherEntity boss,CrownPose rig,boolean bite) {
        Vec3 from=bite ? rig.world(rig.neck[5].point()) : boss.position().add(0,1.45,0);
        Vec3 mouth=rig.mouth();
        Vec3 end=mouth.add(mouth.subtract(from).normalize().scale(.72));
        if (bite) {
            sound(boss,mouth,SoundEvents.PHANTOM_BITE,1.65f,.68f);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK,mouth.x,mouth.y,mouth.z,1,0,0,0,0);
        } else {
            sound(boss,from,SoundEvents.ENDER_DRAGON_FLAP,2.1f,.68f);
            sound(boss,from,SoundEvents.PLAYER_ATTACK_SWEEP,1.6f,.63f);
            Sigils.fx(boss,Art.ROAR,1,7,from,Vec3.ZERO);
        }
        for (ServerPlayer p:level.players()) {
            if (!boss.validVictim(p) || !clear(level,boss,from,p)) continue;
            if (bite) {
                AABB box=p.getBoundingBox().inflate(.87,.75,.87);
                if (!box.contains(from) && box.clip(from,end).isEmpty()) continue;
            } else if (p.getBoundingBox().distanceToSqr(from)>7.3*7.3) continue;
            if (p.hurt(level.damageSources().mobAttack(boss),bite?(float)boss.getAttributeValue(Attributes.ATTACK_DAMAGE):7)) {
                shove(p,boss.position(),bite?.70:1.55);
                level.sendParticles(ParticleTypes.CRIT,p.getX(),p.getY()+1,p.getZ(),9,.32,.28,.32,.14);
            }
        }
    }

    private static void shove(ServerPlayer p,Vec3 from,double strength) {
        p.knockback(strength,from.x-p.getX(),from.z-p.getZ());
        p.hurtMarked=true;
    }

    static final int DIVE_WARNING=8, DIVE_IMPACT=9;
    static final double SLAM_RADIUS=4.25;

    public static void warnDive(CrownMotherEntity boss,Vec3 mark,int age,int duration) {
        if (age==1) {
            sound(boss,boss.position(),SoundEvents.ENDER_DRAGON_GROWL,2.7f,.63f);
            sound(boss,mark,SoundEvents.BEACON_ACTIVATE,1.3f,1.7f);
        }
        if (age==1 || age==11 || age==18 || age==23)
            sound(boss,mark,SoundEvents.AMETHYST_BLOCK_CHIME,1.5f,.68f+.045f*age);
        if (age%2==1) Sigils.fx(boss,Art.BLAST,1,DIVE_WARNING,mark,new Vec3(age/(double)duration,0,0));
    }

    public static void launchDive(CrownMotherEntity boss) {
        sound(boss,boss.position(),SoundEvents.ENDER_DRAGON_FLAP,2.7f,.67f);
        sound(boss,boss.position(),SoundEvents.FIRECHARGE_USE,2.3f,.56f);
    }

    public static void trailDive(CrownMotherEntity boss,boolean descending) {
        ServerLevel level=(ServerLevel)boss.level();
        for (int side : new int[]{-1,1}) {
            Vec3 edge=boss.rig().wing(side,68);
            level.sendParticles(descending?ParticleTypes.FLAME:ParticleTypes.CLOUD,
                    edge.x,edge.y,edge.z,4,.16,.12,.16,.035);
            level.sendParticles(ParticleTypes.END_ROD,edge.x,edge.y,edge.z,1,.05,.05,.05,.02);
        }
    }

    public static void slam(ServerLevel level,CrownMotherEntity boss,Vec3 mark,Vec3 direction) {
        Vec3 center=mark.add(0,.65,0);
        if (clip(level,boss,boss.position().add(0,1.5,0),center).getType()!=HitResult.Type.MISS) return;
        sound(boss,center,SoundEvents.GENERIC_EXPLODE,2.4f,.64f);
        sound(boss,center,SoundEvents.RAVAGER_ATTACK,1.75f,.78f);
        level.sendParticles(ParticleTypes.EXPLOSION,center.x,center.y,center.z,3,.6,.18,.6,.03);
        Sigils.fx(boss,Art.BLAST,1,DIVE_IMPACT,mark,direction);
        for (ServerPlayer player:level.players()) {
            if (!boss.validVictim(player) || !clear(level,boss,center,player)) continue;
            Vec3 delta=player.position().subtract(mark);
            if (Math.abs(delta.y)>2.7 || delta.horizontalDistance()>SLAM_RADIUS) continue;
            double power=1-delta.horizontalDistance()/SLAM_RADIUS;
            if (player.hurt(level.damageSources().mobAttack(boss),(float)(6+7*power))) {
                shove(player,mark.subtract(direction.scale(.7)),.72+.65*power);
            }
        }
    }

    private static BlockHitResult clip(ServerLevel level, CrownMotherEntity boss, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
    }

    private static boolean clear(ServerLevel level, CrownMotherEntity boss, Vec3 from, ServerPlayer player) {
        return clip(level, boss, from, player.getEyePosition()).getType() == HitResult.Type.MISS
            || clip(level, boss, from, player.getBoundingBox().getCenter()).getType() == HitResult.Type.MISS;
    }

    private static void effect(ServerPlayer player, MobEffect effect, int duration, int amplifier, CrownMotherEntity boss) {
        player.addEffect(new MobEffectInstance(effect, duration, amplifier, false, true, true), boss);
    }

    private static final ResourceKey<DamageType> ARC_DAMAGE=ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("drakebond","crown_magic"));

    // An arena-safe explosion. The outward face normal prevents a block impact from
    // starting its visibility tests on the wrong side of the contacted surface.
    private static void explode(ServerLevel level,CrownMotherEntity boss,Vec3 center) {
        double radius=4.5;
        sound(boss,center,SoundEvents.GENERIC_EXPLODE,2.6f,.87f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,center.x,center.y,center.z,1,0,0,0,0);
        Sigils.fx(boss,Art.BLAST,1,7,center,Vec3.ZERO);
        for (ServerPlayer p:level.players()) {
            if (!boss.validVictim(p)) continue;
            double distance=Math.sqrt(p.getBoundingBox().distanceToSqr(center));
            if (distance>radius || !clear(level,boss,center,p)) continue;
            float damage=(float)(11*(1-.65*distance/radius));
            if (p.hurt(level.damageSources().explosion(boss,boss),damage))
                shove(p,center,.95-.6*distance/radius);
        }
    }

    public static final class Active {
        private final Skill skill;
        private final Vec3 aimPoint;
        private final ServerPlayer target;
        private final Set<Integer> hitByBreath=new HashSet<>();
        private Vec3 pos;
        private final Vec3 direction;
        private double traveled;
        private int age;

        private Active(Skill skill,Vec3 origin,Vec3 point,ServerPlayer target) {
            this.skill=skill;
            aimPoint=point;
            this.target=target;
            pos=origin;
            direction=point.subtract(origin).normalize();
        }

        public boolean tick(CrownMotherEntity boss) {
            if (!(boss.level() instanceof ServerLevel level) || !boss.activeEncounter()) return false;
            age++;
            return skill==Skill.FIRE || skill==Skill.FROST ? breathe(level,boss) : fly(level,boss);
        }

        private boolean fly(ServerLevel level,CrownMotherEntity boss) {
            boolean blast=skill==Skill.BLAST;
            if (!blast && (!boss.validVictim(target) || age>96)) return false;
            // Seek the live centre every tick and clamp the last step. The arc can
            // neither orbit a player at point-blank range nor transfer to a bystander.
            // Fuse at the locked point if the player sidesteps. A shallow missed shot
            // should not travel another ten blocks behind them before hitting the floor.
            double remaining=blast ? aimPoint.distanceTo(pos) : 0;
            Vec3 delta=blast ? direction.scale(Math.min(1.3,remaining))
                    : target.getBoundingBox().getCenter().subtract(pos);
            if (!blast && delta.length()>1.12) delta=delta.normalize().scale(1.12);
            Vec3 next=pos.add(delta);
            if (!level.hasChunkAt(BlockPos.containing(next))) return false;
            BlockHitResult wall=clip(level,boss,pos,next);
            Vec3 end=wall.getLocation();
            ServerPlayer direct=null;
            for (ServerPlayer p:level.players()) {
                if ((!blast && p!=target) || !boss.validVictim(p)) continue;
                AABB box=p.getBoundingBox().inflate(blast?.32:.20);
                if (box.contains(pos)) {
                    direct=p;
                    end=pos;
                    break;
                }
                var cross=box.clip(pos,end);
                if (cross.isPresent()) {
                    direct=p;
                    end=cross.get();
                }
            }
            Sigils.fx(boss,skill.art,1,2,pos,end.subtract(pos));
            traveled+=delta.length();
            pos=end;
            boolean blocked=direct==null && wall.getType()!=HitResult.Type.MISS;
            if (direct==null && !blocked && (!blast || remaining>1.3 && traveled<42)) return true;
            if (blocked) pos=pos.add(Vec3.atLowerCornerOf(wall.getDirection().getNormal()).scale(.10));
            if (blast) {
                explode(level,boss,pos);
            } else {
                if (direct!=null && clear(level,boss,pos,direct)) {
                    DamageSource magic=new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                            .getHolderOrThrow(ARC_DAMAGE),boss,boss);
                    if (direct.hurt(magic,7)) {
                        effect(direct,MobEffects.POISON,55,0,boss);
                        effect(direct,MobEffects.WEAKNESS,75,0,boss);
                    }
                }
                Sigils.fx(boss,skill.art,1,3,pos,Vec3.ZERO);
            }
            return false;
        }

        private boolean breathe(ServerLevel level, CrownMotherEntity boss) {
            boolean fire = skill == Skill.FIRE;
            int duration = fire ? 10 : 14;
            double range = fire ? 13 : 11.5;
            Vec3 origin=boss.rig().mouth();
            if (clip(level,boss,boss.rig().world(boss.rig().head.point()),origin).getType()!=HitResult.Type.MISS)
                return false;
            Vec3 ray=aimPoint.subtract(origin).normalize();
            if (!fire) ray=ray.yRot(-CrownPose.frostYaw(age));
            double growth = fire ? Math.min(1, age / 4.0) : 1;
            Vec3 end = clip(level, boss, origin, origin.add(ray.scale(range * growth))).getLocation();
            double length = origin.distanceTo(end);
            if ((age & 1) == 1 || age == duration) Sigils.fx(boss, skill.art, 1, 2, origin, end.subtract(origin));
            for (ServerPlayer p : level.players()) {
                if (!boss.validVictim(p) || hitByBreath.contains(p.getId())) continue;
                AABB box = p.getBoundingBox();
                double along = box.getCenter().subtract(origin).dot(ray);
                if (along < -.35 || along > length + .3) continue;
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

package ru.drakebond.worldgen.boss.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import ru.drakebond.CrownBossSpells.Skill;
import ru.drakebond.worldgen.boss.CrownMotherEntity;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.drakebond.worldgen.boss.CrownBossRegistry;

@Mod.EventBusSubscriber(modid="drakebond", bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class CrownBossClient {
    private CrownBossClient() {}

    private static final DustParticleOptions EMBER=new DustParticleOptions(new Vector3f(1,.32f,.06f),1.35f);
    private static final DustParticleOptions RUNE=new DustParticleOptions(new Vector3f(.72f,.28f,1),1.3f);
    private static final DustParticleOptions RIME=new DustParticleOptions(new Vector3f(.25f,.82f,1),1.2f);

    /** Only the attack clock and pose travel over the network. The charge follows the jaw locally. */
    public static void charge(CrownMotherEntity mother) {
        Skill skill=mother.action();
        if (skill==null) return;
        var level=mother.level();
        var pose=mother.pose(1);
        Vec3 mouth=pose.mouth();
        float t=1-mother.untilImpact()/skill.windup;
        if (skill==Skill.BUFFET) {
            for (int side : new int[]{-1,1}) {
                Vec3 wing=pose.wing(side,48);
                level.addParticle(ParticleTypes.CLOUD,wing.x,wing.y,wing.z,0,-.08,0);
            }
            return;
        }
        if (!skill.ranged()) {
            var particle=skill==Skill.GRACE ? ParticleTypes.HAPPY_VILLAGER :
                    skill==Skill.BITE ? ParticleTypes.CRIT : ParticleTypes.END_ROD;
            level.addParticle(particle,mouth.x,mouth.y,mouth.z,0,.045,0);
            return;
        }
        Vec3 dir=mouth.subtract(pose.world(pose.head.point())).normalize();
        Vec3 right=dir.cross(Math.abs(dir.y)>.96?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=right.cross(dir);
        var tint=skill==Skill.ARC?RUNE:skill==Skill.FROST?RIME:EMBER;
        var core=switch(skill) {
            case ARC -> ParticleTypes.END_ROD;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case FIRE -> ParticleTypes.FLAME;
            default -> ParticleTypes.LAVA;
        };
        // Three inward spirals and a bright core. Ice rotates in the opposite direction.
        for (int i=0;i<3;i++) {
            double a=2*Math.PI*(i/3.0+t*(skill==Skill.FROST?-1.35:1.35));
            Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 point=mouth.add(radial.scale(1.05-.85*t)).add(dir.scale(.40*t));
            Vec3 velocity=radial.scale(-.09);
            level.addParticle(tint,true,point.x,point.y,point.z,velocity.x,velocity.y,velocity.z);
        }
        if (skill!=Skill.BLAST || mother.tickCount%4==0)
            level.addParticle(core,true,mouth.x,mouth.y,mouth.z,dir.x*.08,dir.y*.08,dir.z*.08);
        if (t>.65) {
            Vec3 tip=mouth.add(dir.scale(.38));
            level.addParticle(ParticleTypes.END_ROD,true,tip.x,tip.y,tip.z,0,.01,0);
        }
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CrownBossRegistry.MOTHER.get(), CrownMotherRenderer::new);
    }
}

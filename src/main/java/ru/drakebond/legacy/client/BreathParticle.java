package ru.drakebond.legacy.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import ru.drakebond.BreathPose;
import ru.drakebond.EndDrake;

/** A short-lived stream in the moving mouth's frame. All motes, including older ones,
 * inherit the whole dragon displacement without vanilla particle drag or a network trail. */
final class BreathParticle extends TextureSheetParticle {
    private final EndDrake dragon;
    private final float seed, angle, radius, size;
    private final boolean core;

    static void emit(EndDrake dragon, BreathPose pose) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getCameraEntity() == null || mc.getCameraEntity().distanceToSqr(dragon)>96*96) return;
        if (!(mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES) instanceof TextureAtlas atlas)) return;
        int count = switch (mc.options.particles().get()) {
            case ALL -> 260;
            case DECREASED -> 164;
            case MINIMAL -> 84;
        };
        if (pose.rank == 3) count += count / 2;
        for (int i=0; i<count; i++)
            mc.particleEngine.add(new BreathParticle(mc.level, dragon, pose, atlas, i, count));
    }

    private BreathParticle(ClientLevel level, EndDrake dragon, BreathPose pose, TextureAtlas atlas, int i, int count) {
        super(level, pose.mouth.x, pose.mouth.y, pose.mouth.z);
        this.dragon = dragon;
        hasPhysics = false;
        lifetime = BreathPose.DURATION + 3;
        core = i % 3 == 0;
        seed = (i + random.nextFloat()) / count;
        angle = random.nextFloat() * Mth.TWO_PI;
        radius = core ? random.nextFloat() * .23f : (float)Math.sqrt(random.nextFloat());
        size = (.09f + random.nextFloat() * .12f) * (pose.rank == 3 ? 1.33f : 1);
        String sprite = pose.leech ? (core ? "glitter_6" : "generic_6") : pose.wither ? (core?"soul_fire_flame":"generic_5") :
                pose.water ? (core ? "generic_6" : "bubble") :
                pose.frost ? (i%4 == 0 ? "glitter_6" : "generic_6") : (core ? "generic_5" : "flame");
        setSprite(atlas.getSprite(ResourceLocation.fromNamespaceAndPath("minecraft",sprite)));
        if (pose.leech) setColor(core?.86f:.21f, core?1:.92f, core?.98f:.84f);
        else if (pose.wither) setColor(core?.6f:.11f, core?1:.095f, core?.98f:.17f);
        else if (pose.water) setColor(core ? .25f : .64f, core ? .69f : .94f, 1);
        else if (pose.frost) setColor(core ? .86f : .23f + .38f * radius, core ? 1 : .82f, 1);
        else setColor(1, core ? .89f : .54f + .37f * radius, core ? .45f : .24f);
    }

    @Override public void tick() {
        var pose = dragon.breathPose(1);
        if (!dragon.isAlive() || pose == null || pose.reach <= .01 || ++age > lifetime) remove();
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float pt) {
        BreathPose pose = dragon.breathPose(pt);
        if (pose == null || pose.reach <= .01) return;
        float t = age + pt;
        float fraction = (seed + t * (core ? .157f : .119f)) % 1;
        if(pose.leech)fraction=1-fraction;
        double along = pose.reach * fraction;
        float phase = angle + t * .16f + fraction * 4;
        double spread = pose.radius(along) * radius * Math.min(1, .2 + along * .57);
        Vec3 ray = pose.direction;
        Vec3 side = ray.cross(Math.abs(ray.y) > .975 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 point = pose.mouth.add(ray.scale(along)).add(side.scale(spread * Mth.cos(phase)))
                .add(ray.cross(side).scale(spread * Mth.sin(phase)));
        x = xo = point.x;
        y = yo = point.y;
        z = zo = point.z;
        alpha = (core ? .95f : .82f) * Mth.clamp((1 - fraction) * 9, 0, 1);
        quadSize = size * (.64f + .96f * fraction);
        if(pose.wither&&!core)quadSize*=1.8f;
        if(pose.leech)quadSize*=.73f;
        super.render(buffer, camera, pt);
    }

    @Override public boolean shouldCull() { return false; }
    @Override protected int getLightColor(float pt) { return 0xf000f0; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
}

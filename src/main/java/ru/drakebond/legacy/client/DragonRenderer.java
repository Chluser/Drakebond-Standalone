package ru.drakebond.legacy.client;

import ru.drakebond.legacy.DragonMountsLegacy;
import ru.drakebond.EndDrake;
import ru.drakebond.legacy.dragon.TameableDragon;
import ru.drakebond.legacy.dragon.breed.DragonBreed;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public class DragonRenderer extends MobRenderer<TameableDragon, DragonModel>
{
    public static final ModelLayerLocation MODEL_LOCATION = new ModelLayerLocation(DragonMountsLegacy.id("dragon"), "main");
    private static final ResourceLocation[] DEFAULT_TEXTURES = computeTextureCacheFor(DragonBreed.BuiltIn.END.location());
    private static final ResourceLocation DISSOLVE_TEXTURE = DragonMountsLegacy.id("textures/entity/dragon/dissolve.png");
    private static final int LAYER_BODY = 0;
    private static final int LAYER_GLOW = 1;
    private static final int LAYER_SADDLE = 2;
    private static final ResourceLocation GHOST_GLOW = computeTextureCacheFor(DragonBreed.BuiltIn.GHOST.location())[LAYER_GLOW];

    private final Map<ResourceLocation, ResourceLocation[]> textureCache = new HashMap<>(8);

    public DragonRenderer(EntityRendererProvider.Context modelBakery)
    {
        super(modelBakery, new DragonModel(modelBakery.bakeLayer(MODEL_LOCATION)), 2);

        addLayer(GLOW_LAYER);
        addLayer(SADDLE_LAYER);
        addLayer(new ru.drakebond.WardLayer(this,modelBakery.getBlockRenderDispatcher()));
        addLayer(DEATH_LAYER);
    }

    @Override
    public void render(TameableDragon dragon,float yaw,float pt,PoseStack pose,MultiBufferSource out,int light)
    {
        if(dragon instanceof EndDrake d && d.veiled()) {
            var skin=getTextureLocation(dragon);
            var glow=getGlowTexture(dragon);
            var tack=getTextureForLayer(dragon.getBreed(),LAYER_SADDLE);
            out=ru.drakebond.SpectralRenderer.fade(out,skin,.39f,glow,tack);
        }
        super.render(dragon,yaw,pt,pose,out,light);
    }

    @Override
    public boolean shouldRender(TameableDragon dragon, Frustum pCamera, double pCamX, double pCamY, double pCamZ)
    {
        return dragon.getBreed() != null && super.shouldRender(dragon, pCamera, pCamX, pCamY, pCamZ);
    }

    // During death, do not use the standard rendering and let the death layer handle it. Hacky, but better than mixins.
    @Nullable
    @Override
    protected RenderType getRenderType(TameableDragon entity, boolean visible, boolean invisToClient, boolean glowing)
    {
        return entity.deathTime > 0? null : super.getRenderType(entity, visible, invisToClient, glowing);
    }

    @Override
    public ResourceLocation getTextureLocation(TameableDragon dragon)
    {
        return getTextureForLayer(dragon.getBreed(), LAYER_BODY);
    }

    /** Client-only subclass hook; ordinary dragons retain their existing breed glow. */
    protected ResourceLocation getGlowTexture(TameableDragon dragon)
    {
        return getTextureForLayer(dragon.getBreed(), LAYER_GLOW);
    }

    @SuppressWarnings("ConstantConditions")
    public ResourceLocation getTextureForLayer(@Nullable DragonBreed breed, int layer)
    {
        if (breed == null) return DEFAULT_TEXTURES[layer];

        // we need to compute texture locations now rather than earlier due to the fact that breeds don't exist then.
        return textureCache.computeIfAbsent(breed.id(Minecraft.getInstance().level.registryAccess()), DragonRenderer::computeTextureCacheFor)[layer];
    }

    @Override
    protected void setupRotations(TameableDragon dragon, PoseStack ps, float age, float yaw, float partials)
    {
        super.setupRotations(dragon, ps, age, yaw, partials);
        var animator = dragon.getAnimator();
        var scale = dragon.getScale();
        ps.scale(scale, scale, scale);
        ps.translate(animator.getModelOffsetX(), animator.getModelOffsetY(), animator.getModelOffsetZ());
        if (dragon instanceof EndDrake pet) {
            var pose = pet.strikeFrame(partials);
            if (pose.rear() > 0 || pose.slam() > 0) {
                // Rear around the hip joint, keeping the hind paws planted.
                ps.translate(0, .6885, 2.875);
                ps.mulPose(Axis.XP.rotation(DragonAnimator.rearAngle(pose)));
                ps.translate(0, -.6885, -2.875);
            }
        }
        ps.translate(0, 1.5, 0.5); // change rotation point
        ps.mulPose(Axis.XP.rotationDegrees(animator.getModelPitch(partials))); // rotate near the saddle so we can support the player
        if (dragon instanceof EndDrake pet) ps.mulPose(Axis.ZP.rotation(-pet.bank(partials)));
        ps.translate(0, -1.5, -0.5); // restore rotation point
    }

    // dragons dissolve during death, not flip.
    @Override
    protected float getFlipDegrees(TameableDragon pLivingEntity)
    {
        return 0;
    }

    private static ResourceLocation[] computeTextureCacheFor(ResourceLocation breedId)
    {
        final String[] TEXTURES = {"body", "glow", "saddle"}; // 0, 1, 2

        ResourceLocation[] cache = new ResourceLocation[TEXTURES.length];
        for (int i = 0; i < TEXTURES.length; i++)
            cache[i] = ResourceLocation.fromNamespaceAndPath(breedId.getNamespace(), "textures/entity/dragon/" + breedId.getPath() + "/" + TEXTURES[i] + ".png");
        return cache;
    }

    public final RenderLayer<TameableDragon, DragonModel> GLOW_LAYER = new RenderLayer<>(this)
    {
        @Override
        public void render(PoseStack pMatrixStack, MultiBufferSource buffer, int pPackedLight, TameableDragon dragon, float pLimbSwing, float pLimbSwingAmount, float pPartialTicks, float pAgeInTicks, float pNetHeadYaw, float pHeadPitch)
        {
            if (dragon.deathTime == 0)
            {
                var texture = getGlowTexture(dragon);
                boolean spirit=dragon instanceof EndDrake d && d.veiled();
                if (!spirit && GHOST_GLOW.equals(texture))
                {
                    // Ghost's membrane exists in glow.png, not body.png. Cutout writes Z only
                    // for painted texels, leaving the colour/blending of the usual pass intact.
                    model.renderWings(pMatrixStack, buffer.getBuffer(CustomRenderTypes.GHOST_WING_DEPTH),
                            pPackedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                }
                var type = spirit ? RenderType.entityTranslucent(texture) : CustomRenderTypes.glow(texture);
                model.renderToBuffer(pMatrixStack, buffer.getBuffer(type), pPackedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
       }
    };
    public final RenderLayer<TameableDragon, DragonModel> SADDLE_LAYER = new RenderLayer<>(this)
    {
        @Override
        public void render(PoseStack ps, MultiBufferSource buffer, int light, TameableDragon dragon, float pLimbSwing, float pLimbSwingAmount, float pPartialTicks, float pAgeInTicks, float pNetHeadYaw, float pHeadPitch)
        {
            if (dragon.isSaddled())
                renderColoredCutoutModel(model, getTextureForLayer(dragon.getBreed(), LAYER_SADDLE), ps, buffer, light, dragon, 1f, 1f, 1f);
        }
    };
    public final RenderLayer<TameableDragon, DragonModel> DEATH_LAYER = new RenderLayer<>(this)
    {
        @Override
        public void render(PoseStack ps, MultiBufferSource buffer, int light, TameableDragon dragon, float limbSwing, float limbSwingAmount, float partials, float age, float yaw, float pitch)
        {
            if (dragon.deathTime > 0)
            {
                var delta = dragon.deathTime / (float) dragon.getMaxDeathTime();
                var mask = CustomRenderTypes.DISSOLVE.apply(getTextureLocation(dragon));
                model.renderToBuffer(ps, buffer.getBuffer(mask), light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, delta);
                model.renderToBuffer(ps, buffer.getBuffer(RenderType.entityDecal(getTextureLocation(dragon))), light, OverlayTexture.pack(0, true), 1f, 1f, 1f, 1f);
            }
        }
    };

    private static class CustomRenderTypes extends RenderType
    {
        // The burn-away pass must respect each breed's cutouts, including the
        // membranes carried on the glow layer. External breeds keep the fallback.
        private static final Function<ResourceLocation, RenderType> DISSOLVE = Util.memoize(body -> {
            String path = body.getPath();
            if (path.endsWith("/body.png")) {
                var mask = ResourceLocation.fromNamespaceAndPath(body.getNamespace(),
                        path.substring(0, path.length() - "body.png".length()) + "dissolve.png");
                if (Minecraft.getInstance().getResourceManager().getResource(mask).isPresent())
                    return RenderType.dragonExplosionAlpha(mask);
            }
            return RenderType.dragonExplosionAlpha(DISSOLVE_TEXTURE);
        });
        private static final RenderType GHOST_WING_DEPTH = create("drakebond_ghost_wing_depth", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 256, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_CUTOUT_SHADER)
                        .setTextureState(new TextureStateShard(GHOST_GLOW, false, false))
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(DEPTH_WRITE)
                        .createCompositeState(false));
        private static final Function<ResourceLocation, RenderType> GLOW_FUNC = Util.memoize(texture -> create("eyes", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true, CompositeState.builder()
                .setShaderState(RENDERTYPE_EYES_SHADER)
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false)));

        private static RenderType glow(ResourceLocation texture)
        {
            return GLOW_FUNC.apply(texture);
        }

        @SuppressWarnings("DataFlowIssue")
        private CustomRenderTypes()
        {
            // dummy
            super(null, null, null, 0, false, true, null, null);
        }
    }
}

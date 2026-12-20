package ru.drakebond.worldgen.boss.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import ru.drakebond.legacy.DragonMountsLegacy;
import ru.drakebond.legacy.client.DragonRenderer;
import ru.drakebond.legacy.dragon.TameableDragon;

/** Same baked model and animator as a Drakebond dragon; only the atlas is different. */
public final class CrownMotherRenderer extends DragonRenderer {
    private static final ResourceLocation BODY = DragonMountsLegacy.id("textures/entity/dragon/crown_mother/body.png");
    private static final ResourceLocation GLOW = DragonMountsLegacy.id("textures/entity/dragon/crown_mother/glow.png");

    public CrownMotherRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius *= 1.5f;
    }

    @Override public ResourceLocation getTextureLocation(TameableDragon dragon) { return BODY; }
    @Override protected ResourceLocation getGlowTexture(TameableDragon dragon) { return GLOW; }
}

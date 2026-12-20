package ru.drakebond.worldgen.boss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ru.drakebond.worldgen.boss.CrownMotherEntity;
import ru.drakebond.worldgen.boss.CrownPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import ru.drakebond.legacy.DragonMountsLegacy;
import ru.drakebond.legacy.client.DragonRenderer;
import ru.drakebond.legacy.dragon.TameableDragon;

/** Apply the same bank and pitch as the server's multipart rig. */
public final class CrownMotherRenderer extends DragonRenderer {
    private static final ResourceLocation BODY = DragonMountsLegacy.id("textures/entity/dragon/crown_mother/body.png");
    private static final ResourceLocation GLOW = DragonMountsLegacy.id("textures/entity/dragon/crown_mother/glow.png");

    public CrownMotherRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius *= 1.5f;
    }

    @Override protected void setupRotations(TameableDragon dragon,PoseStack ps,float age,float yaw,float pt) {
        super.setupRotations(dragon,ps,age,yaw,pt);
        CrownMotherEntity mother=(CrownMotherEntity)dragon;
        // Undo the inherited offset to pivot about the chest. Renderer local +Z points backwards.
        double dy=CrownPose.PIVOT/CrownPose.SCALE-dragon.getAnimator().getModelOffsetY();
        ps.translate(0,dy,1.5);
        ps.mulPose(Axis.XP.rotation(mother.incline(pt)));
        ps.mulPose(Axis.ZP.rotation(-mother.bank(pt)));
        ps.translate(0,-dy,-1.5);
    }

    @Override public ResourceLocation getTextureLocation(TameableDragon dragon) { return BODY; }
    @Override protected ResourceLocation getGlowTexture(TameableDragon dragon) { return GLOW; }
}

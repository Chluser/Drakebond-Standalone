package ru.drakebond.realm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Use the live, paletted sprites from the client atlas. Keep vanilla poses, trims and glint. */
final class BismuthArmorRenderer implements IClientItemExtensions {
    static final BismuthArmorRenderer INSTANCE=new BismuthArmorRenderer();
    private static final ResourceLocation OUTER=layer(1), INNER=layer(2);

    private static ResourceLocation layer(int index){
        return ResourceLocation.fromNamespaceAndPath("minecraft","models/armor/iron_layer_"+index+"_drakebond_bismuth");
    }

    @Override public Model getGenericArmorModel(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> original){
        var sprite=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(slot==EquipmentSlot.LEGS?INNER:OUTER);
        return new Model(RenderType::armorCutoutNoCull) {
            private boolean base=true;
            @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,
                                                 float red,float green,float blue,float alpha){
                // The armor layer calls the model first for the base, then for any trim or foil.
                var target=base?sprite.wrap(out):out;
                base=false;
                original.renderToBuffer(pose,target,light,overlay,red,green,blue,alpha);
            }
        };
    }
}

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
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Use the live, paletted sprites from the client atlas. Keep vanilla poses, trims and glint. */
final class MetalArmorRenderer implements IClientItemExtensions {
    static final MetalArmorRenderer INSTANCE=new MetalArmorRenderer();
    private static final ResourceLocation[] BISMUTH={layer("bismuth",1),layer("bismuth",2)};
    private static final ResourceLocation[] DRACONITE={layer("draconite",1),layer("draconite",2)};
    private static final ResourceLocation[] ADAMANT={layer("adamant",1),layer("adamant",2)};
    private static final ResourceLocation[] TUNGSTEN={layer("tungsten",1),layer("tungsten",2)};

    private static ResourceLocation layer(String name,int index){
        return ResourceLocation.fromNamespaceAndPath("minecraft","models/armor/iron_layer_"+index+"_drakebond_"+name);
    }

    @Override public Model getGenericArmorModel(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> original){
        var material=((ArmorItem)stack.getItem()).getMaterial();
        var layers=material==MetalGear.DRACONITE?DRACONITE:
                material==MetalGear.ADAMANT?ADAMANT:material==MetalGear.TUNGSTEN?TUNGSTEN:BISMUTH;
        var sprite=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(layers[slot==EquipmentSlot.LEGS?1:0]);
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

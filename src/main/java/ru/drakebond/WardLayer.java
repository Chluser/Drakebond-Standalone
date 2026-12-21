package ru.drakebond;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import ru.drakebond.legacy.client.DragonModel;
import ru.drakebond.legacy.client.DragonRenderer;
import ru.drakebond.legacy.dragon.TameableDragon;

/** Each plate uses the renderer's model-space pose so the saddle, shell, bank and
 * the rise onto the hind legs stay together. Coordinates here are in mesh pixels. */
public final class WardLayer extends RenderLayer<TameableDragon,DragonModel> {
    private final BlockRenderDispatcher blocks;
    public WardLayer(DragonRenderer parent,BlockRenderDispatcher blocks){
        super(parent);
        this.blocks=blocks;
    }
    @Override public void render(PoseStack pose,MultiBufferSource out,int light,TameableDragon dragon,
                                 float walk,float speed,float pt,float age,float yaw,float pitch){
        if(!(dragon instanceof EndDrake pet)||pet.armor()==0||!pet.isAlive()||pet.isInvisible())return;
        boolean ice=pet.armor()==Art.SHELL;
        boolean black=pet.armor()==Art.BASTION;
        Block plate=black?Blocks.NETHERITE_BLOCK:ice?Blocks.BLUE_ICE:Blocks.SPRUCE_LOG;
        Block edge=black?Blocks.GILDED_BLACKSTONE:ice?Blocks.PACKED_ICE:Blocks.MOSS_BLOCK;
        Block rune=black?Blocks.SHROOMLIGHT:ice?Blocks.SEA_LANTERN:Blocks.VERDANT_FROGLIGHT;
        Block barb=black?Blocks.POLISHED_BASALT:ice?Blocks.PACKED_ICE:Blocks.STRIPPED_OAK_LOG;
        pose.pushPose();
        pose.scale(.0625f,.0625f,.0625f);
        for(int side:new int[]{-1,1}){
            for(int j=0;j<7;j++){
                float arch=Mth.sin(j*Mth.PI/6);
                float y=12.1f-1.6f*arch;
                float z=-2.4f+j*8.15f;
                float depth=13.7f+1.6f*arch;
                pose.pushPose();
                pose.translate(side*depth,y,z);
                pose.mulPose(Axis.XP.rotationDegrees(19));
                piece(pose,out,light,plate,0,1.3,0,5,12+arch*3,8.15);
                piece(pose,out,light,edge,side*.6,-4.8,0,5.1,2.1,8.2);
                piece(pose,out,light,edge,side*.65,7,0,4.6,2.8,6.1);
                piece(pose,out,light,plate,side*.42,9.1,0,3.8,2.4,4.5);
                piece(pose,out,0xf000f0,rune,side*2.6,3,-.08,1.13,2.4,2.4);
                pose.popPose();
                if(j>1)piece(pose,out,light,edge,side*8.8,4.1,z,8.9,3.6,8.3);
                pose.pushPose();
                pose.translate(side*(depth+.55),y-3.1,z);
                pose.mulPose(Axis.ZP.rotationDegrees(side*(ice?27:43)));
                pose.mulPose(Axis.XP.rotationDegrees(ice?-29:-43));
                float h=black?3+(j%2)*1.5f:ice?5+(j%3)*1.5f:9+(j%2)*2.5f;
                piece(pose,out,light,plate,0,-1.2,0,4.6,4.7,4.7);
                piece(pose,out,light,barb,0,-h*.5,0,3.15,h,3.15);
                piece(pose,out,ice||black?0xf000f0:light,ice||black?rune:Blocks.BONE_BLOCK,0,-h-.85,0,1.65,2.5,1.65);
                pose.popPose();
            }
        }
        pose.popPose();
    }
    private void piece(PoseStack p,MultiBufferSource out,int light,Block block,double x,double y,double z,
                       double dx,double dy,double dz){
        p.pushPose();
        p.translate(x-dx/2,y-dy/2,z-dz/2);p.scale((float)dx,(float)dy,(float)dz);
        blocks.renderSingleBlock(block.defaultBlockState(),p,out,light,OverlayTexture.NO_OVERLAY);
        p.popPose();
    }
}

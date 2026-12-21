package ru.drakebond;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Articulated woodland sentinels. Their
 * surfaces sample the active block atlas so they also respect texture packs. */
final class GroveRenderer extends EntityRenderer<GroveEntity> {
    private final BlockRenderDispatcher dispatcher;
    GroveRenderer(EntityRendererProvider.Context context){
        super(context);
        dispatcher=context.getBlockRenderDispatcher();
        shadowRadius=.52f;
    }
    @Override public ResourceLocation getTextureLocation(GroveEntity entity){return TextureAtlas.LOCATION_BLOCKS;}
    @Override public void render(GroveEntity entity,float yaw,float pt,PoseStack ps,MultiBufferSource out,int light){
        ps.pushPose();
        ps.translate(0,.01,0);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        float t=entity.tickCount+pt;
        float gone=1-DragonStrike.ease((entity.deathTime+pt)/20f);
        float size=DragonStrike.ease(t/9)*gone;
        if(size>.001f){
            ps.scale(size,size,size);
            Model model=new Model(ps,out,light,t);
            model.guard(entity,pt);
        }
        ps.popPose();
        super.render(entity,yaw,pt,ps,out,light);
    }

    private final class Model {
        final PoseStack p;
        final MultiBufferSource out;
        final int light;
        final float t;
        Model(PoseStack pose,MultiBufferSource out,int light,float tick){p=pose;this.out=out;this.light=light;t=tick;}
        void cube(Block block,double x,double y,double z,double w,double h,double d){
            if(w<=0||h<=0||d<=0)return;
            p.pushPose();
            p.translate(x-w/2,y-h/2,z-d/2);
            p.scale((float)w,(float)h,(float)d);
            int glow=block==Blocks.OCHRE_FROGLIGHT||block==Blocks.SHROOMLIGHT||block==Blocks.VERDANT_FROGLIGHT ? 0xf000f0 : light;
            dispatcher.renderSingleBlock(block.defaultBlockState(),p,out,glow,OverlayTexture.NO_OVERLAY);
            p.popPose();
        }
        void guard(GroveEntity entity,float pt){
            float walk=entity.walkAnimation.position(pt);
            float amount=Math.min(1,entity.walkAnimation.speed(pt)*2.1f);
            float swing=Mth.sin(entity.strike(pt)*Mth.PI);
            float bob=.024f*Mth.sin(t*.16f)+.065f*amount*Math.abs(Mth.sin(walk));
            p.translate(0,bob,0);
            for(int side:new int[]{-1,1}){
                p.pushPose();
                p.translate(side*.2,.57,0);
                p.mulPose(Axis.XP.rotation(side*.63f*amount*Mth.sin(walk)));
                cube(Blocks.OAK_LOG,0,-.2,0,.24,.46,.24);
                cube(Blocks.DARK_OAK_LOG,0,-.465,.055,.32,.21,.42);
                cube(Blocks.MOSS_BLOCK,0,-.36,.1,.325,.075,.29);
                p.popPose();
            }
            p.translate(0,.54,0);
            p.mulPose(Axis.XP.rotation(.18f*swing));
            cube(Blocks.OAK_LOG,0,.25,0,.54,.61,.41);
            cube(Blocks.STRIPPED_SPRUCE_LOG,0,.32,.18,.36,.33,.13);
            cube(Blocks.VERDANT_FROGLIGHT,0,.32,.26,.12,.17,.05);
            for(int side:new int[]{-1,1}){
                p.pushPose();
                p.translate(side*.37,.47,0);
                p.mulPose(Axis.ZP.rotation(side*(.15f+.05f*Mth.sin(t*.18f))));
                p.mulPose(Axis.XP.rotation(-swing*1.94f-side*.56f*amount*Mth.sin(walk)));
                cube(Blocks.OAK_LOG,0,-.23,0,.23,.55,.215);
                cube(Blocks.DARK_OAK_LOG,0,-.49,.045,.29,.26,.31);
                cube(Blocks.MOSS_BLOCK,0,.02,0,.32,.20,.32);
                cube(Blocks.AZALEA_LEAVES,side*.08,.14,-.04,.28,.16,.28);
                p.popPose();
            }
            p.translate(0,.76,0);
            p.mulPose(Axis.YP.rotationDegrees(Mth.clamp(entity.getYRot()-entity.getYHeadRot(),-50,50)));
            p.mulPose(Axis.XP.rotationDegrees(Mth.clamp(entity.getXRot(),-20,20)));
            cube(Blocks.STRIPPED_OAK_LOG,0,0,0,.59,.49,.5);
            cube(Blocks.DARK_OAK_LOG,0,0,.25,.51,.22,.043);
            for(int s:new int[]{-1,1}){
                cube(Blocks.OCHRE_FROGLIGHT,s*.129,.005,.284,.078,.099,.042);
                cube(Blocks.OAK_LOG,s*.247,.079,.26,.125,.095,.102);
                cube(Blocks.DARK_OAK_LOG,s*.25,.308,-.093,.082,.32,.088);
                cube(Blocks.OAK_LOG,s*.327,.395,-.093,.19,.075,.09);
                cube(Blocks.FLOWERING_AZALEA_LEAVES,s*.39,.48,-.093,.17,.15,.15);
            }
            cube(Blocks.OAK_LOG,0,-.143,.238,.14,.08,.105);
            cube(Blocks.MOSS_BLOCK,0,.216,-.02,.64,.128,.52);
            cube(Blocks.AZALEA_LEAVES,-.08,.315,-.042,.407,.162,.384);
        }
    }
}

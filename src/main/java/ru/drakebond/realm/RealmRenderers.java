package ru.drakebond.realm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.drakebond.Drakebond;

/** Client-only geometry. Nothing from this class is loaded by the dedicated server. */
public final class RealmRenderers {
    private static final ResourceLocation GLASS=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/block/crystal_facets.png");
    private static final int[] TINT={0xa24bff,0xd18aff,0x842fe8,0x6a2bca,0xbc66ff,0xeeacff,0xb14fff,0x8c35f0};
    private static final float[] HEIGHT={-1,-.77f,-.64f,.64f,.77f,1};
    private static final float[] WIDTH={0,.75f,1,1,.75f,0};
    private static final float[] V={1,.92f,.85f,.15f,.08f,0};
    private RealmRenderers(){}

    public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(DragonRealm.SURFACE.get(),context->RealmRenderers::portal);
        e.registerBlockEntityRenderer(DragonRealm.PRISM.get(),context->RealmRenderers::crystal);
    }

    private static void portal(DragonPortal.Surface tile,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        // Native End portal material and face heights, without the dragon fight's block entity.
        var out=buffers.getBuffer(RenderType.endPortal());
        Matrix4f m=pose.last().pose();
        out.vertex(m,0,.75f,0).endVertex();out.vertex(m,0,.75f,1).endVertex();
        out.vertex(m,1,.75f,1).endVertex();out.vertex(m,1,.75f,0).endVertex();
        out.vertex(m,0,.375f,0).endVertex();out.vertex(m,1,.375f,0).endVertex();
        out.vertex(m,1,.375f,1).endVertex();out.vertex(m,0,.375f,1).endVertex();
    }

    private static void crystal(DragonCrystal.Prism tile,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        if(tile.getLevel()==null)return;
        float time=(tile.getLevel().getGameTime()%36000)+partial;
        float charge=tile.charge(partial);
        var pos=tile.getBlockPos();
        float phase=Math.floorMod(pos.getX()*31+pos.getZ()*13,57)*.11f;
        float y=1.14f+Mth.sin(time*.084f+phase)*.055f+charge*.19f;
        float angle=time*.023f+phase+charge*charge*3.1f;
        pose.pushPose();
        pose.translate(.5,0,.5);
        Matrix4f m=pose.last().pose();
        // Full light with depth writes keeps the star field behind the front facets
        // even when a neighbouring chunk draws its portal later in the frame.
        var glass=buffers.getBuffer(RenderType.entityTranslucent(GLASS));
        prism(glass,m,angle+.38f,y,.074f,.69f,true);
        prism(glass,m,angle,y,.22f,.82f,false);

        var sparks=buffers.getBuffer(RenderType.lightning());
        var cam=Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f right=cam.getLeftVector(),up=cam.getUpVector();
        for(int i=1;i<=5;i++){
            fleck(sparks,m,right,up,0,.235f,0,i*.063f,0xc033ff,28-i*4);
            fleck(sparks,m,right,up,0,y,0,i*.083f,0x8b2fff,12-i*2);
        }
        // Two moving strands of discrete square sparks, with gaps between the brightest ones.
        for(int arm=0;arm<2;arm++){
            for(int i=0;i<41;i++){
                float h=((i+time*.32f)%41)/41f;
                float a=h*7.9f-time*.095f+phase+arm*Mth.PI;
                float r=.36f+.19f*Mth.sin(h*Mth.PI);
                float x=r*Mth.cos(a),z=r*Mth.sin(a);
                float py=.22f+h*(1.93f+charge*.22f);
                float pulse=.5f+.5f*Mth.sin(h*50+time*.15f);
                float side=.007f+.019f*pulse;
                int alpha=(int)((65+170*pulse)*Mth.sin(h*Mth.PI)*(arm==0?1:.65f));
                fleck(sparks,m,right,up,x,py,z,side*1.95f,0xb530ff,alpha/6);
                fleck(sparks,m,right,up,x,py,z,side,arm==0?0xe467ff:0x9d58ff,alpha);
            }
        }
        if(charge>0 && tile.toward!=null){
            float dx=tile.toward.getStepX(),dz=tile.toward.getStepZ();
            for(int i=0;i<65;i++){
                float u=i/64f;
                if(u>charge*2.7f)break;
                float reach=u*3;
                float wave=Mth.sin(u*Mth.PI);
                float lift=y+.78f*wave+(.16f-y)*u;
                float twist=.19f*wave*Mth.sin(u*11-time*.44f);
                float x=dx*reach+dz*twist,z=dz*reach-dx*twist;
                fleck(sparks,m,right,up,x,lift,z,.085f,0x9835ff,70);
                fleck(sparks,m,right,up,x,lift,z,.029f+charge*.016f,0xefa9ff,218);
            }
        }
        pose.popPose();
    }

    private static void prism(VertexConsumer out,Matrix4f m,float angle,float cy,float radius,float height,boolean core){
        for(int i=0;i<8;i++){
            float a=angle+i*Mth.PI/4,b=a+Mth.PI/4;
            float ax=Mth.cos(a)*radius,az=Mth.sin(a)*radius,bx=Mth.cos(b)*radius,bz=Mth.sin(b)*radius;
            int color=core ? ((i&1)==0?0xeaa4ff:0x9d37fd) : TINT[i];
            for(int k=0;k<HEIGHT.length-1;k++){
                float y0=cy+HEIGHT[k]*height, y1=cy+HEIGHT[k+1]*height;
                float r0=WIDTH[k], r1=WIDTH[k+1];
                int alpha=core?136:k==2?112:158;
                int tint=!core && k==3 ? 0xf3cbff : color;
                float u0=(i&1)*.5f,u1=u0+.5f;
                vertex(out,m,ax*r0,y0,az*r0,u0,V[k],tint,alpha);
                vertex(out,m,ax*r1,y1,az*r1,u0,V[k+1],tint,alpha);
                vertex(out,m,bx*r1,y1,bz*r1,u1,V[k+1],tint,alpha);
                vertex(out,m,bx*r0,y0,bz*r0,u1,V[k],tint,alpha);
            }
        }
    }

    private static void vertex(VertexConsumer out,Matrix4f m,float x,float y,float z,float u,float v,int tint,int alpha){
        out.vertex(m,x,y,z).color(tint>>16&255,tint>>8&255,tint&255,alpha).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
    }

    private static void fleck(VertexConsumer out,Matrix4f m,Vector3f left,Vector3f up,float x,float y,float z,
                              float s,int rgb,int a){
        if(a<=0)return;
        for(int i=0;i<4;i++){
            float u=(i==0||i==3?s:-s),v=(i<2?-s:s);
            out.vertex(m,x+left.x*u+up.x*v,y+left.y*u+up.y*v,z+left.z*u+up.z*v)
                    .color(rgb>>16&255,rgb>>8&255,rgb&255,a).endVertex();
        }
    }
}

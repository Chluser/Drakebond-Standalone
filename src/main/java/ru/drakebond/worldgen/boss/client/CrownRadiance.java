package ru.drakebond.worldgen.boss.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Additive shards, drawn in world space with a soft camera-facing core. */
final class CrownRadiance extends RenderType {
    private static final RenderType LIGHT = create("drakebond_crown_radiance",DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,32768,false,false,CompositeState.builder()
                    .setShaderState(RENDERTYPE_LIGHTNING_SHADER).setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private CrownRadiance() {
        super("",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});
    }

    private static float smooth(float x) {
        x=Mth.clamp(x,0,1);
        return x*x*(3-2*x);
    }

    static void render(PoseStack stack, MultiBufferSource buffer, Quaternionf camera,float progress) {
        float p=Mth.clamp(progress,0,1);
        float start=smooth(p*8), peak=smooth((p-.76f)/.22f);
        float pulse=.93f+.07f*Mth.sin(p*45);
        var out=buffer.getBuffer(LIGHT);
        stack.pushPose();
        stack.translate(0,3,0);
        // Keep the directions stable frame to frame. New rays grow from the centre.
        for(int i=0;i<56;i++) {
            float strength=smooth((p-.014f*i+.08f)*6)*start;
            if(strength<=0) break;
            float beat=.83f+.17f*Mth.sin(p*24+i*1.79f);
            float length=(6+14*p+7*peak)*strength*beat*(.75f+(i%7)*.075f);
            float radius=length*(.038f+.011f*(i%6));
            stack.pushPose();
            stack.mulPose(Axis.YP.rotation(i*2.399963f+p*(i%2==0?1.6f:-1.35f)));
            stack.mulPose(Axis.XP.rotation((float)Math.acos(1-2*((i*19%56)+.5)/56)+.19f*Mth.sin(i+5*p)));
            stack.mulPose(Axis.YP.rotation(p*4+i));
            Matrix4f m=stack.last().pose();
            int tint=switch(i%4) {
                case 0 -> 0xff7629;
                case 1 -> 0xc077ff;
                case 2 -> 0xffbc47;
                default -> 0xff528f;
            };
            float alpha=strength*(.52f+.08f*peak)*pulse;
            ray(out,m,length,radius,tint,alpha);
            ray(out,m,length*.90f,radius*.23f,0xffedb2,.76f*alpha);
            stack.popPose();
        }
        stack.mulPose(camera);
        Matrix4f m=stack.last().pose();
        float size=(1.8f+2.7f*p+2.8f*peak)*pulse;
        glow(out,m,size*1.8f,0xce4bff,.31f*start);
        glow(out,m,size,0xff853c,.49f*start);
        glow(out,m,size*.57f,0xffe6a3,.89f*start);
        glow(out,m,size*.28f,0xfffcf4,start);
        stack.popPose();
    }

    private static void ray(VertexConsumer out,Matrix4f m,float length,float width,int tint,float intensity) {
        int alpha=(int)(132*intensity);
        for(int k=0;k<3;k++) {
            float a=k*Mth.TWO_PI/3, b=(k+1)*Mth.TWO_PI/3;
            vertex(out,m,0,0,0,tint,alpha);
            vertex(out,m,width*Mth.cos(a),length,width*Mth.sin(a),tint,0);
            vertex(out,m,width*Mth.cos(b),length,width*Mth.sin(b),tint,0);
            vertex(out,m,0,0,0,tint,alpha);
        }
    }

    private static void glow(VertexConsumer out,Matrix4f m,float radius,int color,float intensity) {
        for(int k=0;k<48;k++) {
            float a=k*Mth.TWO_PI/48,b=(k+1)*Mth.TWO_PI/48;
            int alpha=(int)(255*intensity);
            vertex(out,m,0,0,0,color,alpha);
            vertex(out,m,radius*Mth.cos(a),radius*Mth.sin(a),0,color,0);
            vertex(out,m,radius*Mth.cos(b),radius*Mth.sin(b),0,color,0);
            vertex(out,m,0,0,0,color,alpha);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f m,float x,float y,float z,int color,int alpha) {
        out.vertex(m,x,y,z).color(color>>16&255,color>>8&255,color&255,alpha).endVertex();
    }
}

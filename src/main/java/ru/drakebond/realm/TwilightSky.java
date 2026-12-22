package ru.drakebond.realm;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Random;

/** A sky dome local to Dragon's End. The sun stays low while the curtains drift. */
public final class TwilightSky extends DimensionSpecialEffects {
    private static final float[] ALT={-1.571f,-.58f,-.18f,0,.08f,.18f,.31f,.50f,.76f,1.08f,1.571f};
    private static final int[] NIGHT={0x312239,0x5f4b73,0x88709a,0xac8fb8,0x9677ac,0x715695,0x493274,0x30235d,0x201944,0x141331,0x0e0e29};
    private static final int[] GLOW={0x342444,0x67507e,0xb17e9a,0xe7989b,0xffc096,0xffca91,0xe98090,0x6e3c7f,0x422573,0x271c47,0x0d102c};
    private static final float SUN=.115f;
    private static final float TURN=Mth.PI*2;
    private final Star[] stars=new Star[920];

    private record Star(float az,float el,float size,int alpha){}
    public TwilightSky(){
        super(Float.NaN,false,SkyType.NORMAL,false,false);
        var random=new Random(478123L);
        for(int i=0;i<stars.length;i++){
            float el=(float)Math.asin(random.nextDouble()*.96+.04);
            stars[i]=new Star(random.nextFloat()*TURN,el,.00065f+random.nextFloat()*.00155f,
                    (int)((55+random.nextFloat()*173)*Mth.clamp((el-.18f)*2.1f,0,1)));
        }
    }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color,float daylight){
        return new Vec3(.68,.53,.70);
    }
    public static void haze(ViewportEvent.RenderFog e){
        if(e.getMode()!=FogRenderer.FogMode.FOG_TERRAIN || e.getType()!=FogType.NONE ||
                e.getCamera().getEntity().level().dimension()!=DragonRealm.KEY || e.getFarPlaneDistance()<54)return;
        // A longer falloff gives distant teeth depth instead of a hard wall at the chunk boundary.
        float far=e.getFarPlaneDistance();
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(),far*.22f));
        e.setFarPlaneDistance(far*.965f);
        e.setCanceled(true);
    }

    @Override public boolean isFoggyAt(int x,int z){return false;}
    @Override public float[] getSunriseColor(float day,float partial){return null;}

    @Override public boolean renderSky(ClientLevel level,int ticks,float partial,PoseStack pose,Camera eye,
                                       Matrix4f projection,boolean foggy,Runnable setupFog){
        setupFog.run();
        if(foggy || eye.getFluidInCamera()!=FogType.NONE)return true;
        var m=pose.last().pose();
        float[] fog=RenderSystem.getShaderFogColor();
        int mist=(int)(fog[0]*255)<<16 | (int)(fog[1]*255)<<8 | (int)(fog[2]*255);
        float t=(level.getGameTime()%144000+partial)*TURN/144000;
        float oldNear=RenderSystem.getShaderFogStart(),oldFar=RenderSystem.getShaderFogEnd();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try{
            RenderSystem.setShaderFogStart(512);RenderSystem.setShaderFogEnd(1024);
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            var b=Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for(int i=0;i<72;i++){
                float a=i*TURN/72, c=(i+1)*TURN/72;
                for(int k=0;k<ALT.length-1;k++){
                    sky(b,m,a,k,mist);sky(b,m,c,k,mist);sky(b,m,c,k+1,mist);sky(b,m,a,k+1,mist);
                }
            }
            for(Star star:stars)if(star.alpha>0){
                float half=star.size, width=half/Mth.cos(star.el);
                int alpha=(int)(star.alpha*(.87f+.13f*Mth.sin(t*1120+star.az*183)));
                rect(b,m,star.az,star.el,width,half,0xffedff,alpha);
            }
            for(int i=12;i>0;i--)rect(b,m,SUN,.292f,.043f+i*.007f,.041f+i*.007f,0xffdf96,9);
            rect(b,m,SUN,.292f,.043f,.041f,0xfff6d1,255);
            for(int n=0;n<2;n++){
                for(int i=0;i<360;i++){
                    float a=TURN*i/360,c=TURN*(i+1)/360;
                    float h=hem(a,t,n),k=hem(c,t,n);
                    float v=intensity(a,t,n),w=intensity(c,t,n);
                    strip(b,m,a,c,h,k,-.068f,-.015f,0x7d3ffa,0x9644ff,0,73,v,w);
                    strip(b,m,a,c,h,k,-.015f,0,0x9644ff,0xd878ff,73,170,v,w);
                    strip(b,m,a,c,h,k,0,.045f,0xd878ff,0xab46ff,170,136,v,w);
                    strip(b,m,a,c,h,k,.045f,.17f,0xab46ff,0x843dff,136,54,v,w);
                    strip(b,m,a,c,h,k,.17f,.37f,0x843dff,0x522adc,54,0,v,w);
                }
            }
            BufferUploader.drawWithShader(b.end());
        }finally{
            RenderSystem.setShaderFogStart(oldNear);RenderSystem.setShaderFogEnd(oldFar);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
        }
        return true;
    }

    private static float hem(float a,float t,int n){
        return .51f+n*.215f+.106f*Mth.sin(3*a+9*t+3.45f+n)+.069f*Mth.sin(6*a+19*t+n*.4f)
                +.022f*Mth.sin(15*a-41*t)+.010f*Mth.sin(22*a+t*31);
    }
    private static float intensity(float a,float t,int n){
        float shape=.71f+.29f*Mth.cos(2*a-14*t+.46f+n);
        return (n==0?1:.48f)*shape*(.77f+.21f*Mth.cos(a*117+t*70)+.16f*Mth.sin(a*43-t*53));
    }

    private static void strip(BufferBuilder b,Matrix4f m,float a,float c,float h,float k,float low,float high,
                              int lowColor,int highColor,int bottom,int top,float v,float w){
        vertex(b,m,a,h+low,lowColor,(int)(bottom*v));vertex(b,m,c,k+low,lowColor,(int)(bottom*w));
        vertex(b,m,c,k+high,highColor,(int)(top*w));vertex(b,m,a,h+high,highColor,(int)(top*v));
    }
    private static void rect(BufferBuilder b,Matrix4f m,float x,float y,float u,float v,int color,int alpha){
        vertex(b,m,x-u,y-v,color,alpha);vertex(b,m,x+u,y-v,color,alpha);
        vertex(b,m,x+u,y+v,color,alpha);vertex(b,m,x-u,y+v,color,alpha);
    }
    private static void sky(BufferBuilder b,Matrix4f m,float a,int k,int mist){
        float c=Math.max(0,Mth.cos(a-SUN));
        c=c*c*c;
        int n=NIGHT[k],g=GLOW[k];
        int rgb=(int)Mth.lerp(c,n>>16,g>>16)<<16 | (int)Mth.lerp(c,n>>8&255,g>>8&255)<<8 |
                (int)Mth.lerp(c,n&255,g&255);
        // At flight altitude the view extends below the last rendered chunk.
        // Match that lower hemisphere to the actual terrain fog in this frame.
        if(k<3)rgb=mist;
        if(k==3)rgb=((rgb & 0xfefefe) >> 1) + ((mist & 0xfefefe) >> 1);
        vertex(b,m,a,ALT[k],rgb,255);
    }
    private static void vertex(BufferBuilder b,Matrix4f m,float a,float h,int color,int alpha){
        float r=Mth.cos(h)*70;
        b.vertex(m,r*Mth.sin(a),Mth.sin(h)*70,r*Mth.cos(a)).color(color>>16&255,color>>8&255,color&255,alpha).endVertex();
    }
}

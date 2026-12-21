package ru.drakebond;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Slime;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.drakebond.legacy.DMLRegistry;
import ru.drakebond.legacy.dragon.breed.BreedRegistry;

/** A lightweight visual puppet per summon. It never joins a level or ticks vanilla AI. */
@Mod.EventBusSubscriber(modid=Drakebond.ID,value=Dist.CLIENT)
public final class SpectralRenderer extends EntityRenderer<Revenant> {
    private static boolean drawingRider;
    SpectralRenderer(EntityRendererProvider.Context context){super(context);}

    public static MultiBufferSource fade(MultiBufferSource out,ResourceLocation skin,float opacity,ResourceLocation... layers){
        return type->{
            var dest=type;
            if(type==RenderType.entityCutout(skin)||type==RenderType.entityCutoutNoCull(skin)
                    ||type==RenderType.entitySolid(skin)||type==RenderType.entityTranslucent(skin))dest=RenderType.entityTranslucent(skin);
            for(var layer:layers)if(type==RenderType.entityCutoutNoCull(layer)||type==RenderType.entityCutout(layer))
                dest=RenderType.entityTranslucent(layer);
            return new VertexConsumerWrapper(out.getBuffer(dest)){
                @Override public VertexConsumer color(int r,int g,int b,int a){
                    return super.color((int)(r*.59f),Math.min(255,(int)(g*.86f+33)),Math.min(255,b+41),(int)(a*opacity));
                }
            };
        };
    }

    @SubscribeEvent public static void hide(RenderPlayerEvent.Pre e){
        if(drawingRider||!(e.getEntity() instanceof AbstractClientPlayer p)||!(p.getVehicle() instanceof EndDrake d)
                ||!d.veiled()||d.getControllingPassenger()!=p)return;
        drawingRider=true;
        try{
            e.setCanceled(true);
            var view=fade(e.getMultiBufferSource(),e.getRenderer().getTextureLocation(p),.41f);
            e.getRenderer().render(p,p.getYRot(),e.getPartialTick(),e.getPoseStack(),view,e.getPackedLight());
        }finally{drawingRider=false;}
    }

    private LivingEntity puppet(Revenant x){
        if(x.model==null){
            if(x.art()==Art.DOUBLE){
                var pet=DMLRegistry.DRAGON.get().create(x.level());
                if(pet!=null){
                    pet.setBreed(BreedRegistry.get("drakebond:ghost",x.level().registryAccess()));
                    pet.setFlying(true);pet.veil(true);pet.setSilent(true);
                    x.model=pet;
                }
            }else if(x.shape().create(x.level()) instanceof Mob mob){
                if(mob instanceof Slime slime)slime.setSize(2,true);
                mob.setSilent(true);x.model=mob;
            }
        }
        return x.model;
    }
    @Override public ResourceLocation getTextureLocation(Revenant x){
        var m=puppet(x);
        return m==null?ResourceLocation.fromNamespaceAndPath("minecraft","textures/entity/zombie/zombie.png")
                :entityRenderDispatcher.getRenderer(m).getTextureLocation(m);
    }
    @Override public void render(Revenant x,float yaw,float pt,PoseStack p,MultiBufferSource out,int light){
        var body=puppet(x);
        if(body==null)return;
        if(x.frame!=x.tickCount){
            body.tickCount=x.tickCount;
            body.moveTo(x.getX(),x.getY(),x.getZ(),x.getYRot(),x.getXRot());
            body.xo=x.xo;body.yo=x.yo;body.zo=x.zo;
            body.yBodyRot=x.yBodyRot;body.yBodyRotO=x.yBodyRotO;
            body.yHeadRot=x.yHeadRot;body.yHeadRotO=x.yHeadRotO;
            body.setDeltaMovement(x.getDeltaMovement());
            body.walkAnimation.update(Math.min(1,(float)x.getDeltaMovement().length()*3),.52f);
            body.hurtTime=x.hurtTime;
            if(body instanceof EndDrake d){d.getAnimator().setOpenJaw(x.swing>0);d.getAnimator().tick();}
            x.frame=x.tickCount;
        }
        float age=x.tickCount+pt;
        float attack=Mth.sin(Mth.PI*Mth.clamp((x.swing-pt)/10f,0,1));
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees(-yaw));p.translate(0,0,attack*.47);
        p.mulPose(Axis.XP.rotationDegrees(attack*14));p.mulPose(Axis.YP.rotationDegrees(yaw));
        if(x.art()==Art.DOUBLE)p.scale(.79f,.79f,.79f);
        if(x.art()==Art.ARMY){
            p.translate(0,.09+.07*Mth.sin(age*.17f),0);
            out=fade(out,getTextureLocation(x),.55f+.065f*Mth.sin(age*.23f));
        }
        if(x.art()==Art.RIFT){
            float squash=x.onGround()?.88f:1.04f+.065f*Mth.sin(age*.42f);
            p.scale(1/squash,squash,1/squash);
        }
        entityRenderDispatcher.getRenderer(body).render(body,yaw,pt,p,out,0xf000f0);
        p.popPose();
    }
}

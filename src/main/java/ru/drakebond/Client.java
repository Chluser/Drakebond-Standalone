package ru.drakebond;

import static ru.drakebond.L10n.tr;

import net.minecraft.client.*;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.*;

@Mod.EventBusSubscriber(modid=Drakebond.ID,value=Dist.CLIENT)
public final class Client {
    @SubscribeEvent public static void cragFog(net.minecraftforge.client.event.ViewportEvent.RenderFog e){
        ru.drakebond.realm.TwilightSky.haze(e);
    }
    static final KeyMapping KEY=new KeyMapping("key.drakebond.open",GLFW.GLFW_KEY_G,"category.drakebond");
    static final KeyMapping RESET=new KeyMapping("key.drakebond.reset_equipped",GLFW.GLFW_KEY_R,"category.drakebond");
    static UUID pending;
    private static net.minecraft.world.phys.Vec3 cragView;
    private static int refreshCrags;
    private static int wait;
    private static boolean hinted;
    private Client(){}
    @Mod.EventBusSubscriber(modid=Drakebond.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        @SubscribeEvent public static void skies(net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent e){
            e.register(ru.drakebond.realm.DragonRealm.KEY.location(),new ru.drakebond.realm.TwilightSky());
        }
        @SubscribeEvent public static void renderers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers e){
            e.registerEntityRenderer(GroveEntity.GUARD.get(),GroveRenderer::new);
            e.registerEntityRenderer(Revenant.TYPE.get(),SpectralRenderer::new);
            ru.drakebond.realm.RealmRenderers.register(e);
            e.registerEntityRenderer(CrownLocator.SIGNAL.get(),
                    context->new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context,1.7f,true));
        }
        @SubscribeEvent public static void screens(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e){
            e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(CargoMenu.TYPE.get(),CargoScreen::new));
        }
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){
            e.register(KEY);e.register(RESET);AbilityKeys.register(e);
        }
    }
    @SubscribeEvent public static void reset(ClientPlayerNetworkEvent.LoggingOut e){
        ru.drakebond.legacy.client.MountCameraManager.release();
        cragView=null;
        refreshCrags=0;
        hinted=false;pending=null;wait=0;
    }
    static void message(String text){
        var p=Minecraft.getInstance().player;
        if(p!=null)p.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GOLD),true);
    }
    static boolean available(Minecraft mc){
        return mc.hasSingleplayerServer() || mc.getConnection()!=null && Net.CH.isRemotePresent(mc.getConnection().getConnection());
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||mc.level==null)return;
        if(p.containerMenu instanceof net.minecraft.world.inventory.AbstractFurnaceMenu furnace)
            ru.drakebond.realm.BloodFuelGauge.update(furnace);
        if(mc.level.dimension()==ru.drakebond.realm.DragonRealm.KEY){
            // After a warp the visibility graph can predate the newly arrived
            // vertical sections. Re-evaluate visibility once the meshes settle.
            if(cragView==null || cragView.distanceToSqr(p.position())>32*32)refreshCrags=70;
            cragView=p.position();
            if(refreshCrags>0 && (--refreshCrags==40 || refreshCrags==0))mc.levelRenderer.needsUpdate();
        }else cragView=null;
        if(wait>0 && --wait==0 && pending!=null){ pending=null;message(tr("drakebond.error.timeout")); }
        if(mc.screen!=null)return;
        while(RESET.consumeClick()){
            if(!p.isCreative() || p.isSpectator() || !available(mc))continue;
            EndDrake target=null;
            if(p.getVehicle() instanceof EndDrake d && d.isTamedFor(p))target=d;
            else if(mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof EndDrake d && d.isTamedFor(p))target=d;
            if(target==null){message(tr("drakebond.reset.aim"));continue;}
            resetEquipped(target.getUUID());
        }
        if(!hinted && p.tickCount>30 && p.tickCount%10==0 && (p.getVehicle() instanceof EndDrake ride && ride.isTamedFor(p)
                || mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof EndDrake d && d.isTamedFor(p))
                && available(mc)){
            message(tr("drakebond.hint.open", KEY.getTranslatedKeyMessage().getString()));
            hinted=true;
        }
        while(KEY.consumeClick()){
            if(pending!=null||p.isSpectator())continue;
            if(!available(mc)){message(tr("drakebond.error.unavailable"));continue;}
            EndDrake target;
            if(p.getVehicle() instanceof EndDrake d)target=d;
            else if(mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof EndDrake d)target=d;
            else target=mc.level.getEntitiesOfClass(EndDrake.class,p.getBoundingBox().inflate(10),
                    x->x.isAlive() && x.isTamedFor(p) && x.distanceToSqr(p)<=100)
                    .stream().min(Comparator.comparingDouble(x->x.distanceToSqr(p))).orElse(null);
            if(target==null){message(tr("drakebond.error.nearby"));continue;}
            if(!target.isTamedFor(p)){message(tr("drakebond.error.owner"));continue;}
            open(target.getUUID());
        }
    }
    static void resetEquipped(UUID id){
        Net.CH.sendToServer(new Sigils.Action(id,Sigils.RESET,0,0,0));
    }
    static void open(UUID id){
        pending=id;wait=100;
        Net.CH.sendToServer(new Net.Request(id,Net.OPEN,0,null));
    }
    static void receive(Net.View view){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        if(view.action()==Net.OPEN){
            if(!view.id().equals(pending))return;
            pending=null;
            if(mc.screen!=null)return;
            if(view.result()!=Net.OK){message(tr("drakebond.error.away"));return;}
            for(var entity:mc.level.entitiesForRendering())if(entity instanceof EndDrake d && view.id().equals(d.getUUID())){
                mc.setScreen(new BondScreen(d,view));return;
            }
            message(tr("drakebond.error.closer"));
        } else if(mc.screen instanceof BondScreen screen && view.id().equals(screen.v.id()))screen.update(view);
    }
}

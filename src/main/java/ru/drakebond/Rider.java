package ru.drakebond;

import static ru.drakebond.L10n.tr;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.joml.*;
import java.lang.Math;
import static ru.drakebond.Art.*;

@Mod.EventBusSubscriber(modid=Drakebond.ID,value=Dist.CLIENT)
public final class Rider {
    static final ResourceLocation ICONS=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/gui/arts.png");
    private static final ResourceLocation CARGO_ICON=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/gui/cargo.png");
    private static final ResourceLocation REALMS=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/gui/realms.png");
    private static final ResourceLocation ELEMENTS=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/gui/elements.png");
    private static Sigils.Bar current;
    private static int elapsed;
    private static LivingEntity marked, secondary;
    private static Targeting.Impact impact;
    private static int impactColor;
    static Orders.State orders;
    private static Entity preview;
    private static double fov;
    private static java.util.UUID staffId(Minecraft mc){
        var id=GateStaff.linked(Orders.held(mc.player));
        return id!=null?id:orders==null?null:orders.dragon();
    }
    private static Entity pickStaff(Minecraft mc){
        var p=mc.player;var eye=p.getEyePosition();var look=p.getViewVector(1);
        var id=staffId(mc);
        Entity choice=null;
        double best=Double.POSITIVE_INFINITY;
        for(var e:mc.level.entitiesForRendering()){
            if(!Orders.candidate(p,e,id))continue;
            Vec3 delta=e.getBoundingBox().getCenter().subtract(eye);
            double distance=delta.length();
            if(distance<.01)continue;
            double dot=delta.dot(look)/distance;
            if(dot<.985&&distance>8*(e.getBbWidth()+e.getBbHeight()+.25))continue;
            if(dot<0)continue;
            boolean direct=e.getBoundingBox().inflate(.12).clip(eye,eye.add(look.scale(distance+e.getBbHeight()+e.getBbWidth()))).isPresent();
            if(!direct&&dot<.985)continue;
            double score=direct?-1+distance*.000001:1-dot;
            if(score<best&&Orders.sight(p,e)){choice=e;best=score;}
        }
        return choice;
    }
    private static boolean lmb,rmb;
    static void book(Sigils.Book book){
        if(Minecraft.getInstance().screen instanceof BondScreen menu&&menu.v.id().equals(book.id()))menu.abilities(book);
    }
    static void bar(Sigils.Bar state){current=state;elapsed=0;}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e){
        current=null;marked=null;secondary=null;impact=null;preview=null;orders=null;lmb=rmb=false;Aura.clear();
    }
    static EndDrake riding(Minecraft mc){
        return mc.player!=null&&mc.player.getVehicle() instanceof EndDrake d && d.isTamedFor(mc.player)
            && current!=null && current.id()==d.getId() && elapsed<60 ? d:null;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        marked=secondary=null;
        impact=null;
        if(mc.level==null||mc.player==null){current=null;return;}
        if(!mc.isPaused()){Aura.tick(mc.level); if(elapsed<100)elapsed++;}
        if(!mc.options.keyAttack.isDown())lmb=false;
        if(!mc.options.keyUse.isDown())rmb=false;
        var d=riding(mc);
        preview=null;
        boolean staff=!Orders.held(mc.player).isEmpty();
        if(staff&&mc.screen==null)preview=pickStaff(mc);
        if(d==null||mc.screen!=null)return;
        for (int s=staff?1:0; s<2; s++) {
            int i=s==0?current.first():current.second(), rank=s==0?current.r1():current.r2();
            if (rank<2) continue;
            if (i==BLAST) {
                impactColor=0xffffb343;
                var start=d.getEyePosition();
                var dir=Targeting.aim(d,mc.player,range(i,rank));
                impact=Targeting.trace(d,start,start.add(dir.scale(range(i,rank))),rank,current.pvp(),current.friends());
            } else if ((Targeting.area(i)||i==LANCE||i==BLADE||i==MIASMA)&&impact==null) {
                impactColor=TINT[i];
                impact=Targeting.location(d,mc.player,i,rank,current.pvp(),current.friends());
            } else if (Targeting.locks(i)) {
                var v=Targeting.pick(d,mc.player,i,rank,current.pvp(),current.friends());
                if(s==0)marked=v;else secondary=v;
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered e){
        if(!e.isAttack()&&!e.isUseItem())return;
        var mc=Minecraft.getInstance();var d=riding(mc);
        if(mc.player==null||mc.level==null||mc.screen!=null||mc.player.isSpectator())return;
        if(e.isAttack()&&!Orders.held(mc.player).isEmpty()){
            e.setCanceled(true);e.setSwingHand(false);
            if(lmb||!Client.available(mc))return;
            lmb=true;
            var target=pickStaff(mc);boolean clear=mc.player.isShiftKeyDown();
            if(clear||target!=null)Net.CH.sendToServer(new Orders.Toggle(clear?-1:target.getId(),clear));
            return;
        }
        if(d==null)return;
        boolean one=e.isAttack();int i=one?current.first():current.second();
        if(i<0 || (one?current.r1():current.r2())<2)return;
        e.setCanceled(true);e.setSwingHand(false);
        if(e.getHand()!=InteractionHand.MAIN_HAND || (one?lmb:rmb))return;
        if(one)lmb=true;else rmb=true;
        var target=one?marked:secondary;
        Net.CH.sendToServer(Sigils.Action.cast(d.getUUID(),one?0:1,target==null?-1:target.getId()));
    }
    @SubscribeEvent public static void camera(ViewportEvent.ComputeFov e){
        if(e.usedConfiguredFov())fov=e.getFOV();
    }
    static void icon(GuiGraphics g,int i,int x,int y,int size){
        if(i<0||i>=COUNT)return;
        RenderSystem.enableBlend();
        if(i==CARGO)g.blit(CARGO_ICON,x,y,size,size,0f,0f,24,24,24,24);
        else if(i>=LEECH)g.blit(REALMS,x,y,size,size,(i-LEECH)%7*24f,(i-LEECH)/7*24f,24,24,168,72);
        else if(i>=N)g.blit(ELEMENTS,x,y,size,size,(i-N)%7*24f,(i-N)/7*24f,24,24,168,72);
        else g.blit(ICONS,x,y,size,size,i*24f,0f,24,24,144,24);
        RenderSystem.disableBlend();
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();var d=riding(mc);
        if(mc.player==null||mc.level==null||mc.options.hideGui||mc.screen!=null)return;
        var g=event.getGuiGraphics();
        if(!Orders.held(mc.player).isEmpty()){
            var id=staffId(mc);
            boolean valid=orders!=null&&orders.dragon().equals(id);
            if(valid&&!orders.marks().isEmpty()){
                for(var v:mc.level.entitiesForRendering())if(v.isAlive()&&!v.isInvisibleTo(mc.player)&&orders.marks().contains(v.getUUID()))
                    marker(mc,v,g,true);
            }
            if(preview!=null&&preview.isAlive()&&(!valid||!orders.marks().contains(preview.getUUID())))marker(mc,preview,g,false);
        }
        if(d==null)return;
        if(impact!=null)reticle(mc,g,impact);
        if(marked!=null)marker(mc,marked,g,false);
        if(secondary!=null&&secondary!=marked&&secondary!=preview)marker(mc,secondary,g,false);
        int y=Math.max(8,g.guiHeight()-124);
        DragonTheme theme=DragonTheme.of(School.of(d));
        if(mc.player.isCreative() && (current.first()>=0 || current.second()>=0)) {
            String tip=tr("drakebond.reset.hint",Client.RESET.getTranslatedKeyMessage().getString());
            g.fill(5,y+48,13+mc.font.width(tip),y+61,0xaf07101e);
            g.drawString(mc.font,tip,9,y+51,theme.light,false);
        }
        for(int s=0;s<2;s++){
            int idx=s==0?current.first():current.second();if(idx<0||idx>=COUNT)continue;
            int rank=s==0?current.r1():current.r2();
            int left=Math.max(0,(s==0?current.left1():current.left2())-elapsed);
            int color=left>0||rank==1?0xffafb8ca:TINT[idx];
            int x=5,yy=y+s*24;
            String name=tr(TITLE[idx]);
            String key=s==0?tr("drakebond.key.primary"):tr("drakebond.key.secondary");
            String detail=rank==1?tr("drakebond.key.need_rank"):left>0?(left+19)/20+tr("drakebond.unit.seconds"):ROMAN[rank];
            String status=key+" · "+detail;
            int w=Math.max(86,Math.max(mc.font.width(name),mc.font.width(status))+28);
            g.fill(x,yy,x+w,yy+22,0xd507101e);
            g.fill(x,yy,x+2,yy+22,left>0||rank==1?color:theme.accent);
            icon(g,idx,x+4,yy+2,18);
            g.drawString(mc.font,name,x+24,yy+2,color,false);
            g.drawString(mc.font,status,x+24,yy+12,0xffedf5ff,false);
        }
    }
    private static void reticle(Minecraft mc,GuiGraphics g,Targeting.Impact aim) {
        var camera=mc.gameRenderer.getMainCamera();
        Vec3 delta=aim.point().subtract(camera.getPosition());
        var local=new Vector3f((float)delta.x,(float)delta.y,(float)delta.z)
                .rotate(new Quaternionf(camera.rotation()).conjugate());
        if(local.z<=.05f)return;
        double scale=g.guiHeight()*.5/(Math.tan(Math.toRadians(fov>1?fov:mc.options.fov().get())*.5)*local.z);
        int x=(int)Math.round(g.guiWidth()*.5-local.x*scale);
        int y=(int)Math.round(g.guiHeight()*.5-local.y*scale);
        int c=aim.hit()?impactColor:0xffd4bd9b;
        // Hollow diamond leaves the crosshair and the actual contact point readable.
        for(int dx=-8;dx<=8;dx++){
            int dy=8-Math.abs(dx);
            if(!aim.hit() && Math.abs(dx)%4>=2)continue;
            g.fill(x+dx-1,y-dy-1,x+dx+2,y-dy+2,0xb5351a0a);
            g.fill(x+dx-1,y+dy-1,x+dx+2,y+dy+2,0xb5351a0a);
        }
        for(int dx=-8;dx<=8;dx++){
            int dy=8-Math.abs(dx);
            if(!aim.hit() && Math.abs(dx)%4>=2)continue;
            g.fill(x+dx,y-dy,x+dx+1,y-dy+1,c);
            g.fill(x+dx,y+dy,x+dx+1,y+dy+1,c);
        }
        if(aim.hit())g.fill(x-1,y-1,x+2,y+2,0xffffedaa);
    }
    private static void marker(Minecraft mc,Entity marked,GuiGraphics g,boolean red){
        var cam=mc.gameRenderer.getMainCamera();
        Vec3 mid=marked.getBoundingBox().getCenter();

        Vec3 delta=mid.subtract(cam.getPosition());
        var local=new Vector3f((float)delta.x,(float)delta.y,(float)delta.z).rotate(new Quaternionf(cam.rotation()).conjugate());
        if(local.z<=.05&&!red)return;
        int w=g.guiWidth(),h=g.guiHeight();
        double focal=h*.5/Math.tan(Math.toRadians(fov>1?fov:mc.options.fov().get())*.5);
        double scale=focal/Math.max(.05,Math.abs(local.z));
        int x=(int)Math.round(w*.5-local.x*scale),y=(int)Math.round(h*.5-local.y*scale);
        if(local.z<=.05||x<0||x>w||y<0||y>h){
            if(red){
                double vx=-local.x,vy=-local.y;
                if(local.z<=.05&&Math.abs(vx)+Math.abs(vy)<.05)vy=1;
                double ratio=Math.min((w*.5-10)/Math.max(.001,Math.abs(vx)),(h*.5-10)/Math.max(.001,Math.abs(vy)));
                int px=(int)(w*.5+vx*ratio),py=(int)(h*.5+vy*ratio);
                for(int j=-4;j<=4;j++)g.fill(px-4+Math.abs(j),py+j,px+5-Math.abs(j),py+j,0xfffc454b);
                g.fill(px-1,py-1,px+2,py+2,0xffffdad4);
            }
            return;
        }
        int dx=Math.max(8,Math.min(w/4,(int)(marked.getBbWidth()*.6*scale+4)));
        int dy=Math.max(9,Math.min(h/3,(int)(marked.getBbHeight()*.55*scale+3)));
        int c=red?0xffff424c:mc.player.tickCount%18<9?0xffedbaff:0xffc595ff;
        for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}){
            int xx=x+a*dx,yy=y+b*dy;
            g.fill(xx,yy,xx-5*a,yy-2*b,c);
            g.fill(xx,yy,xx-2*a,yy-5*b,c);
        }
        String text=mc.font.plainSubstrByWidth(marked.getName().getString(),Math.min(w/2,125));
        if (!red && Rider.marked!=null && secondary!=null && Rider.marked!=secondary)
            text=tr(marked==Rider.marked?"drakebond.key.primary":"drakebond.key.secondary")+" · "+text;
        int tx=Math.max(3,Math.min(w-mc.font.width(text)-3,x-mc.font.width(text)/2));
        int ty=Math.max(3,y-dy-12);
        g.fill(tx-2,ty-1,tx+mc.font.width(text)+2,ty+9,red?0xd4440d19:0xc527163d);
        g.drawString(mc.font,text,tx,ty,red?0xffffbdbb:0xffffdaff,false);
        int cold=ElementVisuals.chill(marked);
        if(cold>0&&!red){
            int y0=ty>=10?ty-7:y+dy+4;
            int left=Math.max(2,Math.min(w-43,x-20));
            g.fill(left-1,y0-1,left+41,y0+5,0xe90b1835);
            for(int j=0;j<5;j++){
                int begin=left+j*8, filled=Math.max(0,Math.min(7,(cold-j*20)*7/20));
                g.fill(begin,y0,begin+7,y0+4,0xff264374);
                if(filled>0)g.fill(begin,y0,begin+filled,y0+4,cold==100?0xffe6ffff:0xff60d9ff);
            }
        }
    }
}

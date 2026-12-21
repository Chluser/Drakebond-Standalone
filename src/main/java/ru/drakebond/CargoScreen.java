package ru.drakebond;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static ru.drakebond.L10n.tr;

/** One continuous grid, including all 108 slots at rank III. */
final class CargoScreen extends AbstractContainerScreen<CargoMenu> {
    private static final int LIGHT=0xffecf4ff, LINE=0xff384b63;
    private final DragonTheme theme;
    private float scale=1;
    CargoScreen(CargoMenu menu,Inventory inventory,Component name){
        super(menu,inventory,name);
        // Use the same UUID as the server-owned inventory, even if several
        // identically named companions are standing together.
        var player=inventory.player;
        var pets=player.level().getEntitiesOfClass(EndDrake.class,player.getBoundingBox().inflate(16),
                d->d.getUUID().equals(menu.dragonId));
        theme=pets.isEmpty()?DragonTheme.CLASSIC:DragonTheme.of(School.of(pets.get(0)));
        imageWidth=menu.columns*18+20;
        imageHeight=menu.playerY+84;
    }

    @Override protected void init(){
        super.init();
        scale=Math.min(1f,Math.min((height-4f)/imageHeight,(width-4f)/imageWidth));
    }

    private double ux(double x){return (x-width*.5)/scale+width*.5;}
    private double uy(double y){return (y-height*.5)/scale+height*.5;}
    private boolean back(double x,double y){
        return x>=leftPos+7 && x<leftPos+26 && y>=topPos+6 && y<topPos+25;
    }
    private void returnToBond(){
        var id=menu.dragonId;
        onClose();
        if(minecraft.player!=null && minecraft.getConnection()!=null)Client.open(id);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0 && back(ux(x),uy(y))){returnToBond();return true;}
        return super.mouseClicked(ux(x),uy(y),button);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        return super.mouseReleased(ux(x),uy(y),button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        return super.mouseDragged(ux(x),uy(y),button,dx/scale,dy/scale);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Client.KEY.matches(key,scan)){returnToBond();return true;}
        return super.keyPressed(key,scan,mods);
    }

    @Override public void render(GuiGraphics g,int x,int y,float dt){
        g.fillGradient(0,0,width,height,0xab060c1c,0xcf080c15);
        int mx=(int)Math.floor(ux(x)),my=(int)Math.floor(uy(y));
        g.pose().pushPose();
        if(scale<1){
            g.pose().translate(width*.5,height*.5,0);
            g.pose().scale(scale,scale,1);
            g.pose().translate(-width*.5,-height*.5,0);
        }
        super.render(g,mx,my,dt);
        g.pose().popPose();
        if(back(mx,my))g.renderTooltip(font,Component.translatable("drakebond.cargo.back"),x,y);
        else renderTooltip(g,x,y);
    }

    @Override protected void renderBg(GuiGraphics g,float dt,int mouseX,int mouseY){
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        int w=imageWidth,h=imageHeight;
        g.fill(-2,1,w+2,h+3,0x99050912);
        g.fill(0,0,w,h,theme.frame);
        g.fill(1,1,w-1,h-1,0xff101b2b);
        g.fillGradient(2,2,w-2,28,0xff243652,0xff172638);
        g.fill(2,28,w-2,29,theme.divider);
        boolean over=back(mouseX,mouseY);
        g.fill(7,6,26,25,over?theme.light:0xff506881);
        g.fill(8,7,25,24,over?theme.selected:0xff162236);
        for(int i=-4;i<=4;i++)g.fill(12+Math.abs(i),15+i,14+Math.abs(i),16+i,over?theme.light:LIGHT);
        g.fill(13,15,21,16,over?theme.light:LIGHT);
        int lineY=menu.playerY-10;
        g.fill(10,lineY,w-10,lineY+1,LINE);
        g.fill(10,lineY-5,16+font.width(playerInventoryTitle),lineY+5,0xff101b2b);
        for(int i=0;i<menu.slots.size();i++){
            var slot=menu.getSlot(i);
            int x=slot.x,y=slot.y;
            boolean hotbar=i>=menu.capacity+27;
            g.fill(x-1,y-1,x+17,y+17,hotbar?theme.equipped:LINE);
            g.fill(x,y,x+16,y+16,i<menu.capacity?0xff17273b:hotbar?theme.detail:0xff1e2d41);
            g.fill(x,y,x+16,y+1,0x48000000);
        }
        g.pose().popPose();
    }

    @Override protected void renderLabels(GuiGraphics g,int x,int y){
        int used=0;
        for(int i=0;i<menu.capacity;i++)if(menu.getSlot(i).hasItem())used++;
        String count=used+" / "+menu.capacity;
        String name=title.getString();
        int max=imageWidth-99;
        if(font.width(name)>max)name=font.plainSubstrByWidth(name,max-8)+"…";
        g.drawString(font,name,31,6,LIGHT,false);
        g.drawString(font,tr("drakebond.ability.cargo")+" "+Art.ROMAN[menu.rank],31,17,theme.light,false);
        g.drawString(font,count,imageWidth-10-font.width(count),9,used==menu.capacity?theme.light:theme.accent,false);
        g.fill(imageWidth-62,20,imageWidth-10,23,0xff0a1525);
        if(used>0)g.fill(imageWidth-62,20,imageWidth-62+Math.max(1,52*used/menu.capacity),23,used==menu.capacity?theme.light:theme.accent);
        g.drawString(font,playerInventoryTitle,10,menu.playerY-14,0xffbccde1,false);
    }
}

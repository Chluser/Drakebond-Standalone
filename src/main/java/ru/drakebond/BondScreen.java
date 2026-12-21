package ru.drakebond;

import static ru.drakebond.L10n.tr;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import static ru.drakebond.Lexicon.*;

public final class BondScreen extends Screen {
    private static ResourceLocation gui(String name){
        return ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/gui/"+name+".png");
    }
    private static final ResourceLocation SKY=gui("sky"), CREST=gui("crest"), ICONS=gui("skills");
    private static final int W=432,H=240;
    private static final int WHITE=0xfff1f3f6, GREY=0xffb5c5d8,
        DIM=0xff8699b0, LINE=0xff34465d, PANEL=0xff172335, DARK=0xff0d1523, INK=0xff09101c;
    private static final String[] TABS={"drakebond.tab.skills","drakebond.tab.talents","drakebond.tab.journal","drakebond.tab.presets","drakebond.tab.abilities"};
    private record Area(int x,int y,int w,int h,boolean enabled,Runnable press) {
        boolean inside(int x1,int y1){return x1>=x && x1<x+w && y1>=y && y1<y+h;}
    }
    private final List<Area> areas=new ArrayList<>();
    private final EndDrake dragon;
    private DragonTheme theme;
    Net.View v;
    private int[] draft;
    private int tab,skill,talent,ticks,banner,waiting;
    private boolean confirm,failed;
    private float scale;
    private int ox,oy,mx,my;
    private String notice="", tipText;
    private int tipColor;
    private GuiGraphics g;
    BondScreen(EndDrake dragon,Net.View view) {
        super(Component.translatable("drakebond.menu.title",dragon.getName()));
        v=view;this.dragon=dragon;draft=v.build().clone();
        theme=DragonTheme.of(School.of(dragon));
        for(int i=0;i<3;i++)if(v.level()>=Rules.GATES[i] && draft[6+i]==0){talent=i*2;break;}
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        BreedBanner.prepare(minecraft.getTextureManager());
        int extra=cargoRank()>0?30:0;
        scale=Math.min((width-6f)/(W+extra),(height-6f)/H);
        scale=scale>=2?2:scale>=1.55f?1.5f:Math.min(1,scale);
        ox=Math.round(Math.min((width-W*scale)/2,width-(W+extra+2)*scale));oy=Math.round((height-H*scale)/2);
        areas.clear();
    }
    private void info(String s){notice=s;banner=65;}
    @Override public void tick(){
        ticks++;
        if(banner>0)--banner;
        if(requestTime>0&&--requestTime==0){pendingBuy=-1;info(tr("drakebond.msg.server"));}
        if(waiting>0 && --waiting==0)info(tr("drakebond.msg.retry"));
        if(ticks%30==0 && requestTime==0 && waiting==0 && minecraft.getConnection()!=null)
            Net.CH.sendToServer(new Net.Request(v.id(),Net.SYNC,v.revision(),null));
    }
    void update(Net.View view){
        if(view.result()==Net.AWAY){
            failed=true; minecraft.setScreen(null);Client.message(tr("drakebond.msg.range"));return;
        }
        if(view.revision()<v.revision())return;
        if(view.action()==Net.SAVE){
            waiting=0;
            switch(view.result()){
                case Net.OK -> {draft=view.build().clone();info(tr("drakebond.msg.saved"));sound(1.35f);}
                case Net.BUSY ->info(tr("drakebond.msg.combat"));
                case Net.STALE -> {draft=view.build().clone();info(tr("drakebond.msg.refresh"));}
                default ->info(tr("drakebond.msg.points"));
            }
        } else if(view.revision()!=v.revision())draft=view.build().clone();
        v=view;
    }
    private void sound(float pitch){
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(),pitch,.32f));
    }
    private int free(){return v.level()-Rules.spent(draft);}
    private boolean dirty(){return !Arrays.equals(draft,v.build());}
    private void save(){
        if(!dirty()||waiting>0||v.combat()>0||!Rules.valid(draft,v.level()))return;
        waiting=100;
        Net.CH.sendToServer(new Net.Request(v.id(),Net.SAVE,v.revision(),draft.clone()));
    }
    private void add(int amount){
        if(waiting>0||draft[skill]+amount<0||draft[skill]+amount>10||amount>free())return;
        draft[skill]+=amount;banner=0;
    }
    private void choose(){
        int tier=talent/2;
        if(v.level()<Rules.GATES[tier] || waiting>0)return;
        draft[tier+6]=draft[tier+6]==talent%2+1?0:talent%2+1;
        banner=0;
    }
    private void changeTab(int t){tab=t;banner=0;}
    @Override public void onClose(){
        if(binding>=0){binding=-1;areas.clear();return;}
        if(paying||help||reading){paying=help=reading=false;areas.clear();return;}
        if(!failed && (waiting>0 || requestTime>0)){info(tr("drakebond.msg.wait"));return;}
        if(confirm){confirm=false;areas.clear();return;}
        if(dirty()&&!failed){confirm=true;areas.clear();return;}
        super.onClose();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(binding>=0){
            if(key==GLFW.GLFW_KEY_ESCAPE)onClose();
            else setBinding(binding,InputConstants.getKey(key,scan));
            return true;
        }
        if(key==GLFW.GLFW_KEY_ESCAPE || Client.KEY.matches(key,scan)){onClose();return true;}
        if(modal())return true;
        if(tab==4 && Client.RESET.matches(key,scan) && minecraft.player!=null && minecraft.player.isCreative()){
            if(requestTime==0)Client.resetEquipped(v.id());
            return true;
        }
        if(key==GLFW.GLFW_KEY_TAB){changeTab((tab+(hasShiftDown()?4:1))%5);return true;}
        if(tab==4){
            if(key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_UP)art=(art+(key==GLFW.GLFW_KEY_UP?Art.N-1:1))%Art.N;
            return true;
        }
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){save();return true;}
        if(tab<2){
            int dir=switch(key){
                case GLFW.GLFW_KEY_RIGHT -> 1;case GLFW.GLFW_KEY_LEFT->-1;
                case GLFW.GLFW_KEY_DOWN->2;case GLFW.GLFW_KEY_UP->-2;default->0;};
            if(dir!=0){if(tab==0)skill=(skill+dir+6)%6;else talent=(talent+dir+6)%6;return true;}
            if(key==GLFW.GLFW_KEY_EQUAL||key==GLFW.GLFW_KEY_KP_ADD||key==GLFW.GLFW_KEY_SPACE){
                if(tab==0)add(1);else choose();return true;
            }
            if(tab==0&&(key==GLFW.GLFW_KEY_MINUS||key==GLFW.GLFW_KEY_KP_SUBTRACT)){add(-1);return true;}
        }
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(binding>=0){
            if(button>=0)setBinding(binding,InputConstants.Type.MOUSE.getOrCreate(button));
            return true;
        }
        int a=(int)Math.floor((x-ox)/scale), b=(int)Math.floor((y-oy)/scale);
        if(button==GLFW.GLFW_MOUSE_BUTTON_RIGHT&&tab==4&&!modal()&&art!=Art.CARGO&&book!=null){
            for(int s=0;s<Sigils.SLOTS;s++)if(keycap(s,a,b)){
                setBinding(s,InputConstants.UNKNOWN);
                return true;
            }
        }
        if(button!=0)return false;
        for(Area box:areas)if(box.enabled && box.inside(a,b)){
            sound(1.05f);box.press.run();return true;
        }
        return true;
    }
    private boolean area(int x,int y,int w,int h,boolean enabled,Runnable fn){
        Area a=new Area(x,y,w,h,enabled,fn);areas.add(a);
        return enabled && a.inside(mx,my) && !modal();
    }
    private void fill(int x,int y,int w,int h,int c){if(w>0 && h>0)g.fill(x,y,x+w,y+h,c);}
    private void panel(int x,int y,int w,int h,int outline,int c){
        fill(x+1,y,w-2,h,outline);fill(x,y+1,w,h-2,outline);
        fill(x+1,y+1,w-2,h-2,c);
    }
    private void diamond(int x,int y,int color){
        for(int n=-2;n<=2;n++)fill(x-2+Math.abs(n),y+n,5-2*Math.abs(n),1,color);
    }
    private void text(String s,int x,int y,int c){g.drawString(font,s,x,y,c,false);}
    private void right(String s,int end,int y,int c){text(s,end-font.width(s),y,c);}
    private void center(String s,int x,int y,int c){text(s,x-font.width(s)/2,y,c);}
    private void head(String s,int x,int y,int max,int c,float size){
        float factor=Math.min(size,(float)max/Math.max(1,font.width(s)));
        if(factor<.85f){
            if(hover(x,y,max,13))hint(s,WHITE);
            s=font.plainSubstrByWidth(s,max-font.width("…"))+"…";factor=1;
        }
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(factor,factor,1);
        text(s,0,0,c);g.pose().popPose();
    }
    private boolean hover(int x,int y,int w,int h){
        return !modal() && mx>=x && mx<x+w && my>=y && my<y+h;
    }
    private void hint(String s,int c){tipText=s;tipColor=c;}
    private void drawHint(){
        if(tipText==null||confirm)return;
        int pad=6;
        int w=Math.min(W-24,font.width(tipText)+2*pad);
        var lines=font.split(Component.literal(tipText),Math.max(1,w-2*pad));
        int count=Math.min(8,lines.size());
        int h=9+11*count;
        int x=Math.max(6,Math.min(W-w-6,mx-w/2));
        int y=my>h+14?my-h-10:my+13;
        g.pose().pushPose();g.pose().translate(0,0,180);
        panel(x,y,w,h,0xff65809a,0xff0a1424);
        for(int i=0;i<count;i++)g.drawString(font,lines.get(i),x+pad,y+6+i*11,tipColor,false);
        g.pose().popPose();
    }
    private void para(String s,int x,int y,int w,int limit,int color){
        List<FormattedCharSequence> lines=font.split(Component.literal(s),w);
        float fit=1;
        while(lines.size()>limit && fit>.74f){
            fit-=.04f;lines=font.split(Component.literal(s),(int)(w/fit));
        }
        fit=Math.min(fit,(float)limit/lines.size());
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(fit,fit,1);
        for(int i=0;i<lines.size();i++)g.drawString(font,lines.get(i),0,i*11,color,false);
        g.pose().popPose();
    }
    private void button(String label,int x,int y,int w,int h,int kind,boolean active,Runnable fn){
        boolean over=area(x,y,w,h,active,fn) || modal() && active && mx>=x&&mx<x+w&&my>=y&&my<y+h;
        int rim=!active?0xff29384c:kind==1?theme.buttonRim:kind==2?0xff8d554d:over?theme.light:0xff465a73;
        int c=!active?0xff182232:kind==1?over?theme.buttonHover:theme.button:kind==2?over?0xff713539:0xff402731:over?theme.selected:0xff223149;
        panel(x,y,w,h,rim,c);
        if(active)fill(x+1,y+h-2,w-2,1,kind==1?theme.buttonShade:0x66000000);
        center(label,x+w/2,y+(h-8)/2,!active?DIM:kind==1?0xff112632:kind==2?0xffffb3a5:over?theme.light:WHITE);
    }
    private void icon(int i,int x,int y,boolean muted){
        RenderSystem.enableBlend();
        if(muted)g.setColor(.57f,.61f,.72f,.8f);
        g.blit(ICONS,x,y,24*i,0,24,24,288,24);
        if(muted)g.setColor(1,1,1,1);
        RenderSystem.disableBlend();
    }
    private void header(){
        // The text keeps its original star field. Only a classic breed uses the
        // old mountain and dragon silhouette behind the right side.
        if(theme==DragonTheme.CLASSIC)g.blit(SKY,0,0,W,62,0f,0f,864,124,864,124);
        else g.blit(SKY,0,0,W-BreedBanner.WIDTH+BreedBanner.FADE,62,0f,0f,279,124,864,124);
        RenderSystem.enableBlend();
        BreedBanner.draw(g,theme,W);
        // Keep the existing metalwork and the highlights of its gold source texture.
        int rim=theme.light;
        g.setColor((rim>>16&255)/255f,(rim>>8&255)/215f,(rim&255)/140f,1);
        g.blit(CREST,8,7,0,0,48,48,48,48);
        g.setColor(1,1,1,1);
        RenderSystem.disableBlend();
        int lv=v.level();
        String n=""+lv;
        head(n,32-Math.round(font.width(n)*.75f),25,25,theme.light,1.5f);
        String title=dragon.getName().getString();
        if(tab==4&&dragon.hasCustomName()&&book!=null&&book.school()!=School.CLASSIC){
            String breed=tr("drakebond.breed."+book.school().key);
            String full=title+" · "+breed;
            if(!title.equalsIgnoreCase(breed)&&font.width(full)<=166)title=full;
        }
        head(title,63,9,166,WHITE,1.3f);
        text(tr("drakebond.menu.level",rank(lv),lv),63,26,theme.light);
        int start=Rules.threshold(lv), next=Rules.threshold(lv+1);
        fill(62,40,143,7,INK);
        fill(63,41,141,5,0xff293949);
        int xp=lv==50?141:v.xp()==start?0:Math.min(140,Math.max(1,Math.round(141f*(v.xp()-start)/(next-start))));
        fill(63,41,xp,5,theme.progress);fill(63,41,xp,2,theme.accent);
        text(lv==50?tr("drakebond.menu.max"):(v.xp()-start)+" / "+(next-start)+tr("drakebond.menu.xp"),63,50,0xffc7dce6);
        for(int i=0;i<4;i++){
            int xx=269+i*12,yy=8+(int)(6*Math.sin(i*12+ticks*.045));
            int a=(int)(135+93*Math.sin(ticks*.088+i*2));fill(xx,yy,1,1,a<<24|(theme.light&0xffffff));
        }
        button("×",W-24,6,18,17,0,true,this::onClose);
        fill(0,61,W,1,theme.divider);
        fill(0,62,W,21,0xff121e30);
        fill(0,82,W,1,LINE);
        for(int i=0;i<TABS.length;i++){
            final int t=i;
            int x=8+i*65,tw=i==4?82:63;
            boolean hot=area(x,62,tw,21,true,()->changeTab(t));
            if(tab==i||hot)fill(x,62,tw,20,tab==i?theme.selected:theme.hover);
            if(tab==i)fill(x,81,tw,2,theme.light);
            center(tr(TABS[i]),x+tw/2,68,tab==i?theme.light:hot?WHITE:GREY);
            if(i==1 && Rules.choices(draft,lv))diamond(x+58,71,theme.accent);
        }
        String available=points(free());
        diamond(W-18-font.width(available),72,theme.accent);
        if(hover(354,62,76,20))hint(tr("drakebond.menu.points"),theme.accent);
        right(available,W-12,68,free()>0?theme.accent:GREY);
    }
    private void card(int i){
        boolean special=tab==1;
        int x=9+i%2*119,y=89+i/2*40, index=i+(special?6:0);
        boolean selected=(special?talent:skill)==i;
        boolean locked=special && v.level()<Rules.GATES[i/2];
        boolean taken=special && draft[6+i/2]==i%2+1;
        int accent=TINT[index];
        boolean hover=area(x,y,115,36,true,()->{if(special)talent=i;else skill=i;});
        panel(x,y,115,36,selected?theme.light:hover?theme.buttonRim:taken?theme.accent:LINE,
            selected?theme.selected:hover?theme.hover:locked?0xff111c2c:PANEL);
        if(selected||taken)fill(x+1,y+2,2,32,selected?theme.light:theme.accent);
        icon(index,x+6,y+6,locked);
        String name=tr(NAMES[index]);
        head(name,x+34,y+7,77,locked?DIM:selected?theme.light:WHITE,1);
        if(special){
            String label=taken?tr("drakebond.talent.selected"):locked?tr("drakebond.talent.gate")+Rules.GATES[i/2]:tr("drakebond.talent.open");
            text(label,x+34,y+21,taken?theme.accent:locked?DIM:GREY);
            if(taken)diamond(x+103,y+24,theme.accent);
        }else{
            int r=draft[i];
            for(int j=0;j<10;j++){
                boolean gain=j<r&&j>=v.build()[i], back=j>=r&&j<v.build()[i];
                int x0=x+34+j*6;
                fill(x0,y+22,5,5,back?0xffba8767:j<r?accent:0xff405168);
                if(back)fill(x0+1,y+23,3,3,0xff25374a);
                if(gain)fill(x0,y+22,5,2,WHITE);
            }
            right(""+r,x+109,y+21,r==0?DIM:accent);
        }
    }
    private void details(){
        boolean special=tab==1;
        int i=special?6+talent:skill;
        int x=249,y=89,w=174;
        panel(x,y,w,116,LINE,PANEL);
        fill(x+1,y+1,w-2,23,0xff1d2c40);
        text(tr(NAMES[i]),x+9,y+8,TINT[i]);
        right(special?tr("drakebond.level")+Rules.GATES[talent/2]:tr("drakebond.rank")+draft[i]+"/10",x+w-8,y+8,GREY);
        para(tr(DESC[i]),x+9,y+30,w-18,5,0xffd2dce8);
        if(!special){
            boolean enabled=waiting==0;
            button("−",x+8,y+88,23,20,0,draft[i]>0 && enabled,()->add(-1));
            String val=tr(SUMMARY[i])+" "+value(i,draft);
            if(draft[i]!=v.build()[i]){
                String compare=value(i,v.build())+" → "+value(i,draft);
                val=font.width(compare)<=107?compare:value(i,draft);
            }
            if(font.width(val)>105)val=value(i,draft);
            center(val,x+w/2,y+94,draft[i]==0?GREY:TINT[i]);
            button("+",x+w-31,y+88,23,20,1,draft[i]<10 && free()>0 && enabled,()->add(1));
        }else{
            int j=talent/2;
            boolean locked=v.level()<Rules.GATES[j],chosen=draft[6+j]==talent%2+1;
            String label=locked?tr("drakebond.unlock")+Rules.GATES[j]:chosen?tr("drakebond.talent.remove"):draft[6+j]==0?tr("drakebond.talent.choose"):tr("drakebond.talent.swap");
            button(label,x+8,y+88,w-16,20,chosen?0:1,!locked && waiting==0,this::choose);
        }
    }
    private void stat(int x,int y,int w,String label,String val,int c){
        int available=w-font.width(label)-6;
        text(label,x,y,GREY);
        if(font.width(val)<=available){right(val,x+w,y,c);return;}
        head(val,x+w-available,y,available,c,1);
    }
    private void journal(){
        panel(9,89,189,116,LINE,PANEL);
        text(tr("drakebond.journal.current"),18,97,theme.light);right(tr("drakebond.journal.growth")+v.growth()+"%",189,97,DIM);
        fill(18,110,171,1,LINE);
        stat(18,115,171,tr("drakebond.journal.health"),num(v.hp())+" / "+num(v.max()),TINT[2]);
        stat(18,127,171,tr("drakebond.journal.armor"),num(v.attack())+" / "+num(v.armor()),TINT[0]);
        stat(18,139,171,tr("drakebond.journal.flight"),value(3,v.build()),theme.accent);
        stat(18,151,171,tr("drakebond.journal.chance"),value(5,v.build()),theme.light);
        fill(18,163,171,1,LINE);
        stat(18,168,171,tr("drakebond.journal.kills"),""+v.kills(),WHITE);
        stat(18,180,171,tr("drakebond.journal.assists"),""+v.assists(),WHITE);
        stat(18,192,171,tr("drakebond.journal.distance"),v.metres()<1000?v.metres()+tr("drakebond.unit.blocks"):num(v.metres()/1000.)+tr("drakebond.unit.km"),WHITE);
        if(hover(14,190,180,13))hint(v.metres()+tr("drakebond.journal.horizontal"),theme.accent);
        panel(203,89,220,116,LINE,PANEL);
        text(tr("drakebond.journal.gain"),212,97,theme.light);right(v.xp()+tr("drakebond.journal.total"),414,97,DIM);
        fill(212,110,202,1,LINE);
        para(tr("drakebond.journal.hunt"),212,116,203,3,WHITE);
        para(tr("drakebond.journal.share"),212,150,203,3,GREY);
        text(tr("drakebond.journal.travel"),212,190,theme.accent);
    }
    private static final String[] ROLES={"drakebond.role.hunter","drakebond.role.guardian","drakebond.role.traveler"};
    private static final String[] PATH_INFO={"drakebond.role_info.hunter","drakebond.role_info.guardian","drakebond.role_info.traveler"};
    private static final int[] SYMBOL={0,1,3};
    private void glyph(int id,int cx,int y,int size,String name){
        if(hover(cx-10,y-1,20,size+2))hint(name,TINT[id]);
        RenderSystem.enableBlend();
        g.blit(ICONS,cx-size/2,y,size,size,id*24f,0f,24,24,288,24);
        RenderSystem.disableBlend();
    }
    private void presets(){
        for(int i=0;i<3;i++){
            int x=9+i*140;
            int[] r=Rules.preset(i,v.level());
            int tint=TINT[SYMBOL[i]];
            boolean active=Arrays.equals(draft,r);
            panel(x,89,134,116,active?theme.accent:LINE,PANEL);
            fill(x+1,90,132,22,0xff1d2c40);
            glyph(SYMBOL[i],x+16,91,18,tr(ROLES[i]));
            text(tr(ROLES[i]),x+32,97,tint);
            para(tr(PATH_INFO[i]),x+8,116,118,2,GREY);
            for(int j=0;j<6;j++){
                int a=x+16+20*j;
                if(hover(a-9,137,19,23))hint(tr(NAMES[j])+" · "+tr(SUMMARY[j])+" "+value(j,r),TINT[j]);
                glyph(j,a,137,14,tr(NAMES[j])+" · "+tr(SUMMARY[j])+" "+value(j,r));
                center(""+r[j],a,152,r[j]>0?TINT[j]:DIM);
            }
            fill(x+8,162,118,1,LINE);
            text(tr("drakebond.presets.choices"),x+8,168,GREY);
            for(int j=0;j<3;j++){
                int a=x+74+20*j;
                if(r[6+j]==0){
                    center(""+Rules.GATES[j],a,168,DIM);
                    if(hover(a-9,164,18,16))hint(tr("drakebond.presets.gate")+Rules.GATES[j],theme.light);
                }else{
                    int id=5+2*j+r[6+j];
                    glyph(id,a,164,16,tr(NAMES[id])+" · "+tr("drakebond.level")+Rules.GATES[j]);
                }
            }
            button(active?(dirty()?tr("drakebond.presets.pending"):tr("drakebond.presets.current")):tr("drakebond.presets.try"),x+8,182,118,18,0,!active&&waiting==0,()->{
                draft=r;tab=0;info(tr("drakebond.presets.preview"));
            });
        }
    }
    private void footer(){
        fill(0,211,W,1,LINE);fill(0,212,W,28,0xff111c2c);
        String tip=tab==1?tr("drakebond.hint.talents"):tab==2?tr("drakebond.hint.level"):tab==3?tr("drakebond.hint.icons"):tr("drakebond.hint.skill");
        if(dirty())tip=tr("drakebond.hint.unsaved");
        if(banner>0)tip=notice;
        if(v.combat()>0)tip=tr("drakebond.hint.lock")+v.combat()+tr("drakebond.unit.short");
        text(tip,11,222,banner>0?theme.accent:dirty()||v.combat()>0?theme.light:GREY);
        button(tr("drakebond.button.reset"),167,216,77,20,0,waiting==0&&!Arrays.equals(draft,new int[9]),()->{draft=new int[9];info(tr("drakebond.msg.reset"));});
        button(tr("drakebond.button.undo"),249,216,77,20,0,waiting==0&&dirty(),()->{draft=v.build().clone();info(tr("drakebond.msg.undone"));});
        button(waiting>0?tr("drakebond.button.pending"):tr("drakebond.button.apply"),331,216,92,20,1,waiting==0&&dirty()&&v.combat()==0,this::save);
    }
    private Sigils.Book book;
    private int art,bookAt,requestTime;
    private boolean paying,help,reading;
    private int binding=-1;
    private int spell(int page){return book.school().spell(page);}
    private boolean specialized(){return book.school()!=School.CLASSIC && art!=Art.CARGO;}
    private String summary(int rank) {
        int id=spell(art);
        return specialized()?tr("drakebond.element."+Art.KEYS[id]+(rank==3?".master":".base"))
                :Art.desc(id,rank,book.blocks());
    }
    private int pendingBuy=-1;
    private static final String[] STAGES={"drakebond.stage.auto","drakebond.stage.mounted","drakebond.stage.double"};
    private static final String[] HELP={
        "drakebond.help.auto",
        "drakebond.help.mounted",
        "drakebond.help.double"
    };
    void abilities(Sigils.Book b){
        if(book!=null && b.revision()<book.revision())return;
        theme=DragonTheme.of(b.school());
        if(!b.notice().isEmpty()){
            requestTime=0;
            if(pendingBuy>=0 && b.pages()[art].rank()>pendingBuy && b.notice().equals("drakebond.status.learned")){
                minecraft.setScreen(null);
                if(art==Art.CARGO)Client.message(tr("drakebond.cargo.learned",Rules.cargoSize(b.pages()[art].rank()),Client.KEY.getTranslatedKeyMessage().getString()));
                else Client.message(tr("drakebond.hint.equip",tr(Art.TITLE[b.school().spell(art)]),Art.ROMAN[b.pages()[art].rank()],Client.KEY.getTranslatedKeyMessage().getString()));
                return;
            }
            pendingBuy=-1;
            info(tr(b.notice()));
        }
        if(book!=null && book.revision()!=b.revision())paying=false;
        if(book!=null && book.school()!=b.school())reading=false;
        int previous=cargoRank();
        book=b;bookAt=ticks;
        if(cargoRank()!=previous)init();
    }
    private void act(int op,int param){
        if(book==null||requestTime>0)return;
        requestTime=80;pendingBuy=op==Sigils.BUY?param:-1;
        paying=false;banner=0;areas.clear();
        Net.CH.sendToServer(new Sigils.Action(v.id(),op,art,param,book.revision()));
    }
    private int cargoRank(){return book==null?0:book.pages()[Art.CARGO].rank();}
    private boolean cargoAvailable(){return cargoRank()>0 && waiting==0 && requestTime==0 && !dirty();}
    private void openCargo(){
        if(!cargoAvailable())return;
        Net.CH.sendToServer(new Sigils.Action(v.id(),Sigils.OPEN_CARGO,Art.CARGO,0,book.revision()));
    }
    private void chestTab(){
        int rank=cargoRank();
        if(rank==0 || modal())return;
        int x=W+2,y=88;
        boolean hot=area(x,y,27,32,cargoAvailable(),this::openCargo);
        panel(x,y,27,32,hot?theme.accent:theme.frame,hot?theme.selected:DARK);
        fill(x+1,y+1,25,1,hot?theme.accent:theme.light);
        Rider.icon(g,Art.CARGO,x+4,y+4,20);
        for(int j=0;j<3;j++)fill(x+5+j*6,y+25,5,2,j<rank?theme.light:LINE);
        if(hover(x,y,27,32))hint(dirty()?tr("drakebond.ability.save_first"):
            tr("drakebond.cargo.hint",dragon.getName(),Rules.cargoSize(rank)),theme.light);
    }
    private String cargoHelp(int j){
        int n=j+1;
        return tr("drakebond.cargo.rank",Art.ROMAN[n],Rules.cargoRows(n),Rules.cargoColumns(n),Rules.cargoSize(n));
    }
    private void cargoPanel(int rank){
        if(rank==0){
            panel(171,193,253,26,LINE,PANEL);
            Rider.icon(g,Art.CARGO,176,196,20);
            head(tr("drakebond.cargo.first"),199,202,218,GREY,1);
        }else{
            panel(171,193,253,26,theme.equipped,theme.detail);
            Rider.icon(g,Art.CARGO,175,196,20);
            head(tr("drakebond.cargo.slots",Rules.cargoSize(rank)),198,202,105,theme.accent,1);
            button(tr("drakebond.cargo.open"),306,196,114,20,1,cargoAvailable(),this::openCargo);
        }
    }
    private void magicList(){
        if(book==null){center(tr("drakebond.ability.loading"),216,157,GREY);return;}
        for(int i=0;i<Art.N;i++){
            int y=87+21*i+i/2;
            int id=i;
            var page=book.pages()[i];
            int rank=page.rank();boolean chosen=i==art;
            boolean hot=area(8,y,158,20,true,()->{art=id;banner=0;});
            boolean available=v.level()>=page.level() && rank<3;
            int equippedSlot=book.assigned(i);
            boolean equipped=equippedSlot>=0;
            panel(8,y,158,20,chosen?theme.light:hot?theme.buttonRim:equipped?theme.equipped:LINE,
                chosen?theme.selected:hot?theme.hover:PANEL);
            Rider.icon(g,spell(i),12,y+1,18);
            head(tr(Art.TITLE[spell(i)]),35,y+2,123,chosen?theme.light:rank>0||available?WHITE:GREY,1);
            for(int j=0;j<3;j++)fill(35+j*10,y+13,8,3,j<rank?Art.TINT[spell(i)]:0xff45576e);
            if(rank>0)text(Art.ROMAN[rank],70,y+10,Art.TINT[spell(i)]);
            if(equipped){
                String key=AbilityKeys.label(equippedSlot);
                int w=Math.min(62,font.width(key));
                head(key,160-w,y+10,w,theme.accent,1);
            }
            else if(rank==0)right(tr("drakebond.level")+page.level(),160,y+10,available && page.enough()?theme.accent:DIM);
            else if(available)right(tr("drakebond.rank")+Art.ROMAN[rank+1],160,y+10,GREY);
        }
        var a=book.pages()[art];int rank=a.rank(),stage=Math.max(1,rank);
        boolean cargo=art==Art.CARGO;
        int color=Art.TINT[spell(art)];
        panel(171,87,253,103,LINE,PANEL);
        fill(172,88,251,20,0xff21314a);
        head(tr(Art.FULL[spell(art)]),179,94,153,color,1);
        int remaining=Math.max(0,a.cd()-(ticks-bookAt));
        if(cargo)right(tr("drakebond.cargo.passive"),415,94,theme.accent);
        else right((remaining>0?tr("drakebond.time.remaining")+((remaining+19)/20):tr("drakebond.time.cd")+a.seconds())+tr("drakebond.unit.short"),415,94,remaining>0?theme.light:GREY);
        if(specialized()){
            boolean hot=area(172,109,251,34,true,()->{reading=true;areas.clear();});
            if(hot)hint(tr("drakebond.element.read"),theme.accent);
            panel(400,119,16,15,hot?theme.light:color,INK);
            center("i",408,123,hot?theme.light:color);
        }
        para(summary(stage),179,112,specialized()?216:237,3,WHITE);
        for(int j=0;j<3;j++){
            int bx=178+j*80;
            boolean hover=hover(bx,144,76,13);
            int c=j<rank?color:j==rank?theme.light:DIM;
            fill(bx,144,76,13,hover?theme.selected:0xff101b2c);
            if(specialized())head(Art.ROMAN[j+1]+"  "+tr("drakebond.level")+a.gates()[j],bx+5,147,67,c,1);
            else center(cargo?Art.ROMAN[j+1]+"   "+Rules.cargoRows(j+1)+" × "+Rules.cargoColumns(j+1):tr(STAGES[j]),bx+38,147,c);
            if(hover){
                String msg=cargo?cargoHelp(j):specialized()?tr("drakebond.element.rank"+(j+1)):tr(HELP[j]);
                if(!cargo&&j==2)msg+=" "+summary(3);
                if(!cargo&&j==0&&!book.auto())msg=tr("drakebond.auto.disabled");
                hint(msg,WHITE);
            }
        }
        if(rank<3){
            var recipe=a.recipe();
            for(int j=0;j<recipe.length;j++){
                var c=recipe[j];int bx=178+j*48;
                if(hover(bx,161,47,24))hint(tr("drakebond.hint.cost",costName(c),c.stock(),c.count()),WHITE);
                g.renderItem(c.icon().getDefaultInstance(),bx,165);
                head(c.stock()+"/"+c.count(),bx+17,169,30,c.stock()>=c.count()?0xff77ead6:0xffff938a,1);
            }
            int time=Math.max(0,book.ritual()-(ticks-bookAt));
            String label=v.level()<a.level()?tr("drakebond.talent.gate")+a.level():requestTime>0?tr("drakebond.ability.wait"):time>0?tr("drakebond.ability.ritual")+((time+19)/20)+tr("drakebond.unit.short"):
                v.combat()>0?tr("drakebond.ability.fight"):dirty()?tr("drakebond.ability.draft"):!a.enough()?tr("drakebond.ability.missing"):rank==0?tr("drakebond.ability.learn"):tr("drakebond.rank")+Art.ROMAN[rank+1];
            boolean can=eligible(a);
            button(label,325,162,91,22,1,can,()->{paying=true;areas.clear();});
            if(hover(325,162,91,22))hint(tr("drakebond.rank")+Art.ROMAN[rank+1]+tr("drakebond.ability.needs")+a.level()+". "+(cargo?cargoHelp(rank):specialized()?tr("drakebond.element.rank"+(rank+1)):tr(HELP[rank])),theme.light);
        }else{
            center(tr("drakebond.ability.max"),297,169,theme.accent);
        }
        if(cargo)cargoPanel(rank);
        else for(int s=0;s<Sigils.SLOTS;s++)abilitySlot(s);
        String note=book.broken()?tr("drakebond.ability.config"):requestTime>0?tr("drakebond.msg.wait"):banner>0?notice:dirty()?tr("drakebond.ability.save_first"):
            v.combat()>0?tr("drakebond.ability.lock")+v.combat()+tr("drakebond.unit.short"):cargo?tr("drakebond.cargo.free"):rank==0?tr("drakebond.ability.first"):tr("drakebond.ability.assign");
        head(note,173,226,194,banner>0?theme.accent:GREY,1);
        button(tr("drakebond.button.help"),370,222,54,15,0,true,()->{help=true;areas.clear();});
    }
    private boolean eligible(Sigils.Page a){
        return a.rank()<3 && v.level()>=a.level() && !dirty() && v.combat()==0 && a.enough()
            && book.ritual()<=ticks-bookAt && requestTime==0 && !book.broken();
    }
    private String costName(Sigils.Ingredient c){
        return c.key().startsWith("#")?c.key():c.icon().getDefaultInstance().getHoverName().getString();
    }
    private static final int SLOT_X=171,SLOT_Y=192,SLOT_STRIDE=85,SLOT_WIDTH=83;
    private static boolean keycap(int slot,int x,int y){
        int left=SLOT_X+slot*SLOT_STRIDE+29;
        return x>=left&&x<left+51&&y>=SLOT_Y+2&&y<SLOT_Y+15;
    }
    private void setBinding(int slot,InputConstants.Key key){
        boolean swapped=AbilityKeys.bind(minecraft,slot,key);
        binding=-1;
        areas.clear();
        info(tr(swapped?"drakebond.bind.swapped":"drakebond.bind.set",slot+1,AbilityKeys.label(slot)));
        sound(1.3f);
    }
    private void abilitySlot(int slot){
        int x=SLOT_X+slot*SLOT_STRIDE,y=SLOT_Y;
        int i=book.slots()[slot];
        boolean on=i==art;
        boolean active=book.pages()[art].rank()>0 && requestTime==0 && v.combat()==0;
        // The keycap remains usable even if the build is locked or the slot is empty.
        boolean bindHot=area(x+29,y+2,51,13,true,()->{binding=slot;areas.clear();});
        boolean hot=area(x,y,SLOT_WIDTH,28,active,()->act(Sigils.EQUIP,slot))&&!bindHot;
        panel(x,y,SLOT_WIDTH,28,hot?theme.light:on?theme.accent:LINE,hot?theme.hover:PANEL);
        if(i>=0)Rider.icon(g,spell(i),x+3,y+1,14);
        else diamond(x+10,y+8,LINE);
        text(""+(slot+1),x+20,y+4,on?theme.accent:GREY);
        panel(x+29,y+2,51,13,bindHot?theme.light:theme.equipped,bindHot?theme.selected:INK);
        String key=AbilityKeys.label(slot);
        int width=Math.min(45,font.width(key));
        head(key,x+54-width/2,y+5,width,bindHot?theme.light:theme.accent,1);
        String name=i<0?tr("drakebond.slot.empty"):tr(Art.TITLE[spell(i)]);
        if(i>=0 && font.width(name)>SLOT_WIDTH-8)name=tr("drakebond.slot_name."+Art.KEYS[spell(i)]);
        head(name,x+4,y+17,SLOT_WIDTH-8,i<0?DIM:Art.TINT[spell(i)],1);
        if(bindHot)hint(tr("drakebond.bind.hint",slot+1,key),theme.light);
        else if(hot)hint((i<0||on?"":tr(Art.FULL[spell(i)])+" · ")+(on?tr("drakebond.slot.remove"):tr("drakebond.slot.add"))
                +tr(Art.FULL[spell(art)])+tr("drakebond.slot.instant"),WHITE);
        else if(i>=0&&hover(x,y,SLOT_WIDTH,28))hint(tr(Art.FULL[spell(i)]),theme.light);
    }

    private void bindDialog(){
        int slot=binding;
        panel(61,62,310,116,theme.frame,DARK);
        fill(63,64,306,25,theme.selected);
        fill(63,88,306,1,theme.accent);
        center(tr("drakebond.bind.title",slot+1),216,72,theme.light);
        center(tr("drakebond.bind.prompt"),216,99,WHITE);
        String current=tr("drakebond.bind.current",AbilityKeys.label(slot));
        int width=Math.min(274,font.width(current));
        head(current,216-width/2,115,width,theme.accent,1);
        center(tr("drakebond.bind.scope"),216,135,GREY);
        center(tr("drakebond.bind.cancel"),216,157,theme.light);
    }
    private void magicDialog(){
        areas.clear();tipText=null;fill(0,0,W,H,0xe1070b15);
        g.pose().pushPose();g.pose().translate(0,0,350);
        if(binding>=0)bindDialog();
        else if(reading){
            int kind=spell(art), tint=Art.TINT[kind];
            var page=book.pages()[art];
            panel(36,12,360,216,theme.frame,DARK);
            fill(38,14,356,38,0xff182940);
            fill(38,51,356,1,tint);
            Rider.icon(g,kind,46,19,26);
            head(tr(Art.FULL[kind]),80,19,232,tint,1.15f);
            head(tr("drakebond.breed."+book.school().key),80,35,225,GREY,1);
            right(tr("drakebond.time.cd")+page.seconds()+tr("drakebond.unit.short"),385,27,WHITE);
            para(tr("drakebond.element."+Art.KEYS[kind]+".story"),49,60,334,5,WHITE);
            for(int j=0;j<3;j++){
                int y=119+j*26,col=j<page.rank()?theme.accent:j==page.rank()?theme.light:GREY;
                fill(47,y,338,24,j%2==0?0xff172335:0xff131e30);
                fill(47,y,2,24,col);
                head(Art.ROMAN[j+1]+"  "+tr("drakebond.level")+page.gates()[j],54,y+8,67,col,1);
                para(j==1?tr("drakebond.element.mount"):summary(j+1),125,y+2,255,2,WHITE);
            }
            button(tr("drakebond.button.got"),156,202,120,18,1,true,()->{reading=false;areas.clear();});
        }else if(help){
            panel(42,17,348,206,theme.frame,DARK);
            center(tr(art==Art.CARGO?"drakebond.ability.cargo":"drakebond.help.title"),216,30,theme.light);
            for(int j=0;j<3;j++)para(art==Art.CARGO?cargoHelp(j):specialized()?tr("drakebond.element.rank"+(j+1)):tr(HELP[j]),56,48+38*j,320,3,j==1?theme.accent:WHITE);
            para(tr(art==Art.CARGO?"drakebond.cargo.help":"drakebond.help.cost"),56,164,320,3,GREY);
            button(tr("drakebond.button.got"),156,198,120,18,1,true,()->{help=false;areas.clear();});
        }else{
            var a=book.pages()[art];
            if(a.rank()>=3){paying=false;g.pose().popPose();return;}
            int y=31;
            panel(60,y,312,177,theme.frame,DARK);
            center(tr(Art.FULL[spell(art)])+"  ·  "+Art.ROMAN[a.rank()+1],216,y+12,Art.TINT[spell(art)]);
            String benefit=art==Art.CARGO?cargoHelp(a.rank()):a.rank()==2?summary(3):specialized()?tr("drakebond.element.rank"+(a.rank()+1)):tr(HELP[a.rank()]);
            para(benefit,73,y+31,286,3,WHITE);
            int j=0;
            for(var c:a.recipe()){
                int yy=y+65+18*j++;
                g.renderItem(c.icon().getDefaultInstance(),76,yy);
                head(costName(c),98,yy+4,204,WHITE,1);
                right(c.stock()+" / "+c.count(),354,yy+4,c.stock()>=c.count()?0xff77ead6:0xffff9189);
            }
            String caution=spell(art)==Art.BLAST && book.blocks()?(book.autoBreak()&&book.auto()?tr("drakebond.warn.auto"):tr("drakebond.warn.blast")):tr("drakebond.warn.cost");
            center(caution,216,y+125,spell(art)==Art.BLAST?0xffffa37b:theme.light);
            button(tr("drakebond.button.cancel"),74,y+145,127,22,0,true,()->{paying=false;areas.clear();});
            button(tr("drakebond.button.pay"),210,y+145,148,22,1,eligible(a),()->act(Sigils.BUY,a.rank()));
        }
        g.pose().popPose();
    }
    private boolean modal(){return confirm||help||paying||reading||binding>=0;}

    private void dialog(){
        areas.clear();fill(0,0,W,H,0xca050a14);
        panel(90,76,252,88,theme.frame,DARK);
        center(tr("drakebond.exit.title"),216,89,theme.light);
        center(tr("drakebond.exit.desc"),216,108,GREY);
        button(tr("drakebond.exit.stay"),103,131,109,22,1,true,()->{confirm=false;areas.clear();});
        button(tr("drakebond.exit.leave"),220,131,109,22,2,true,()->{confirm=false;super.onClose();});
    }
    @Override public void render(GuiGraphics gg,int mouseX,int mouseY,float delta){
        g=gg;tipText=null;
        areas.clear();
        mx=(int)Math.floor((mouseX-ox)/scale);my=(int)Math.floor((mouseY-oy)/scale);
        g.fillGradient(0,0,width,height,0xab060c1c,0xcf080c15);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        fill(-2,0,W+4,H+4,0x99000000);
        panel(-3,-3,W+6,H+6,0xff111827,theme.frame);
        fill(-1,-1,W+2,H+2,DARK);header();
        if(tab==4)magicList();else{
            if(tab<2){for(int i=0;i<6;i++)card(i);details();}else if(tab==2)journal();else presets();
            footer();
        }
        chestTab();
        if(confirm)dialog();else if(modal())magicDialog();else drawHint();
        g.pose().popPose();g=null;
    }
}

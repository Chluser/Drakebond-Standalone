package ru.drakebond;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import java.util.Arrays;
import java.util.UUID;

public final class SlotCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}

    private static void packets(){
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            var slots=new Sigils.Quick[]{new Sigils.Quick(0,3,871),new Sigils.Quick(-1,0,0),new Sigils.Quick(48,2,12000)};
            new Sigils.Bar(771,slots,34,true,false).write(buf);
            var hud=Sigils.Bar.read(buf);
            check(hud.id()==771&&Arrays.equals(hud.slots(),slots)&&hud.ritual()==34&&hud.pvp()&&!hud.friends(),"bar");
            check(hud.slots()[2].usable()&&!hud.slots()[1].usable(),"rank/empty");
            check(!new Sigils.Quick(12,1,0).usable()&&!new Sigils.Quick(Art.CARGO,3,0).usable(),"rank I, cargo");
            check(!buf.isReadable(),"bar length");
            UUID id=UUID.randomUUID();
            var act=Sigils.Action.cast(id,2,1857);
            act.write(buf);
            check(act.equals(Sigils.Action.read(buf))&&!buf.isReadable(),"action");
            var pages=new Sigils.Page[Art.N];
            Arrays.fill(pages,new Sigils.Page(3,50,45,882,new Sigils.Ingredient[0],new int[]{30,40,50}));
            int[] loadout={5,-1,0};
            var book=new Sigils.Book(id,School.END,791,loadout,pages,17,false,true,false,true,"checked");
            book.write(buf);
            var view=Sigils.Book.read(buf);
            check(!buf.isReadable()&&view.id().equals(id)&&view.school()==School.END&&view.revision()==791,"book header");
            check(Arrays.equals(loadout,view.slots()) && view.assigned(0)==2 && view.assigned(2)==-1,"book positions");
            check(view.pages()[6].cd()==882&&view.pages()[6].gates()[2]==50&&view.ritual()==17&&view.broken()
                    &&view.notice().equals("checked")&&!view.auto()&&!view.blocks()&&view.autoBreak(),"book payload");
        }finally{buf.release();}
    }

    public static void main(String[] args){
        check(Sigils.SLOTS==3,"three input slots");
        int tries=0;
        for(var school:School.values()){
            for(int i=-1;i<6;i++)for(int j=-1;j<6;j++)for(int k=-1;k<6;k++){
                if(i>=0&&(i==j||i==k)||j>=0&&j==k)continue;
                CompoundTag original=new CompoundTag();
                original.putIntArray("Levels",new int[]{1,2,3,1,2,3,3});
                original.putInt("Primary",i+1);original.putInt("Secondary",j+1);
                if(k>=0)original.putInt("Tertiary",k+1);
                int[] initial={i,j,k};
                check(Arrays.equals(Sigils.loadout(original),initial),"old save has empty slot 3");
                for(int pos=0;pos<3;pos++)for(int page=0;page<6;page++){
                    var a=original.copy();
                    int[] next=initial.clone();
                    for(int t=0;t<3;t++)if(next[t]==page)next[t]=initial[pos];
                    next[pos]=initial[pos]==page?-1:page;
                    Sigils.equip(a,pos,page);
                    check(a.getInt("Revision")==1&&Arrays.equals(Sigils.loadout(a),next),"move/swap/clear");
                    check(Arrays.equals(a.getIntArray("Levels"),original.getIntArray("Levels")),"rank change");
                    a.putLong("GlobalUntil",73);a.putLong("RitualUntil",98);
                    for(int t=0;t<6;t++)a.putLong(Sigils.CD[school.spell(t)],100+t);
                    int used=Sigils.clearEquipped(a,school);
                    check(used==Arrays.stream(next).filter(v->v>=0).count(),"reset count");
                    for(int t=0;t<6;t++){
                        boolean selected=t==next[0]||t==next[1]||t==next[2];
                        check(a.contains(Sigils.CD[school.spell(t)])!=selected,"reset selected only");
                    }
                    check(a.contains("GlobalUntil")== (used==0) && a.getLong("RitualUntil")==98,"global and ritual locks");
                    tries++;
                }
                var old=original.copy();
                old.putString("School","classic");
                school.migrate(old);
                var once=old.copy();school.migrate(old);
                check(once.equals(old),"single migration");
                for(int slot=0;slot<3;slot++){
                    int before=initial[slot],after=Sigils.slot(old,slot);
                    check(before<0?after<0:after>=0&&Sigils.ranks(old)[after]==Sigils.ranks(original)[before],"rank followed slot");
                }
            }
        }
        var a=new CompoundTag();a.putIntArray("Levels",new int[]{0,2,1,2,3,3,3});
        var old=a.copy();
        for(int[] args2:new int[][]{{2,0},{1,6},{2,-1},{3,2},{-1,2},{2,255}})Sigils.equip(a,args2[0],args2[1]);
        check(a.equals(old)&&Sigils.slot(a,3)==-1&&Sigils.slot(a,-1)==-1,"invalid and locked slots");
        packets();
        System.out.println("PASS "+tries+" three-slot operations, old saves, cooldowns and server/client packets");
    }
}

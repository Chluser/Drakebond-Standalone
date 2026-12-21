package ru.drakebond;

import net.minecraft.nbt.CompoundTag;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class SchoolCheck {
    private static void check(boolean value,String what) {
        if(!value)throw new AssertionError(what);
    }
    public static void main(String[] args) {
        Set<Integer> unique=new HashSet<>();
        check(Art.COUNT==Art.KEYS.length && Art.COUNT==Art.TINT.length,"catalog coverage");
        int count=0;
        for(School school:School.values()) {
            check(School.byId(school.ordinal())==school,"wire id");
            check(school.spell(Art.CARGO)==Art.CARGO,"cargo position");
            check(school.spell(-1)==-1 && school.spell(7)==-1,"invalid page");
            for(int i=0;i<Art.CARGO;i++){
                int id=school.spell(i);
                check(school.index(id)==i,"duplicate page");
                if(school!=School.CLASSIC)check(unique.add(id),"shared combat spell");
                check(Art.range(id,1)==Art.range(id,2),"mounted strength");
                check(Art.damage(id,3)==2*Art.damage(id,2),"master damage");
                check(Sigils.CD[id]!=null && Art.FULL[id]!=null,"spell metadata");
            }
            for(int first=0;first<=6;first++)for(int second=0;second<=6;second++) {
                if(first!=0&&first==second)continue;
                for(int seed=0;seed<64;seed++){
                    CompoundTag tag=new CompoundTag();
                    int[] ranks=new int[7];
                    for(int i=0;i<7;i++)ranks[i]=((seed>>i)+3*i)%4;
                    tag.putIntArray("Levels",ranks);
                    tag.putInt("Primary",first);tag.putInt("Secondary",second);
                    tag.putLong("RestAt",302);
                    for(int i=0;i<6;i++)tag.putLong(Sigils.CD[i],200+i);
                    school.migrate(tag);
                    CompoundTag once=tag.copy();
                    school.migrate(tag);
                    check(once.equals(tag),"migration repeated");
                    int[] next=Sigils.ranks(tag);
                    check(next[6]==ranks[6]&&tag.getLong("RestAt")==302,"cargo/metadata");
                    if(first!=0)check(next[Sigils.slot(tag,0)]==ranks[first-1],"primary");
                    if(second!=0)check(next[Sigils.slot(tag,1)]==ranks[second-1],"secondary");
                    for(int k=0;k<6;k++){
                        int old=(int)tag.getLong(Sigils.CD[school.spell(k)])-200;
                        check(old>=0&&old<6&&ranks[old]==next[k],"cooldown follows purchase");
                    }
                    if(school==School.EMBER)check(next[0]==ranks[Art.FIRE],"flame");
                    if(school==School.RIME)check(next[0]==ranks[Art.FROST],"frost");
                    if(school==School.GROVE)check(next[2]==ranks[Art.GRACE],"grace");
                    Arrays.sort(ranks);Arrays.sort(next);
                    check(Arrays.equals(ranks,next),"lost rank");
                    ++count;
                }
            }
        }
        check(unique.size()==24,"number of specialized spells");
        System.out.println("PASS elemental catalog, slots, cooldowns and "+count+" migrations");
    }
}

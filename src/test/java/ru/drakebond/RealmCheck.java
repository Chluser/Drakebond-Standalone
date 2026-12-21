package ru.drakebond;

import static ru.drakebond.Art.*;
import static ru.drakebond.RealmRules.*;
import java.util.*;

public final class RealmCheck {
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
    private static void equal(double x,double expected,String why){
        ok(Math.abs(x-expected)<.001,why+": "+x+" vs "+expected);
    }
    public static void main(String[] args) {
        Set<String> timers=new HashSet<>();
        for(int i=0;i<COUNT;i++)if(i!=CARGO){
            ok(timers.add(Sigils.CD[i]),"timer alias "+KEYS[i]);
            ok(range(i,1)*2==range(i,3),"master reach");
            ok(!Targeting.area(i)||!Targeting.locks(i),"double reticle");
            ok(ElementRules.windup(i)>0&&ElementRules.duration(i,1)>0,"timing");
            ok(ElementRules.duration(i,1)<=ElementRules.duration(i,3),"duration");
        }
        for(int id:new int[]{LEECH,WITHER,CHAINS,ECHO,DIVE,BOLT,ARC,SEAL,BLINK})ok(Targeting.locks(id),"lock "+id);
        for(int id:new int[]{RIFT,COLLAPSE,GRAVITY})ok(Targeting.area(id),"field "+id);
        for(int rank=1;rank<=3;rank++){
            boolean master=rank==3;
            equal(echo(rank,0),12,"empty echo");equal(echo(rank,20),master?23:18,"echo share");
            equal(echo(rank,12000),master?72:42,"echo cap");
            equal(wave(rank,0),12,"pressure floor");equal(wave(rank,6000),master?48:30,"wave cap");
            equal(momentum(rank,100),master?42:27,"blade cap");
            equal(dive(rank,-10),damage(DIVE,rank),"dive below target");
            equal(dive(rank,100),master?64:38,"dive cap");
            equal(seal(rank,100),master?48:30,"seal cap");
            equal(collapse(rank,500),master?70:44,"collapse cap");
            equal(bolt(rank,true,true),bolt(rank,false,true),"wet and airborne");
            equal(bolt(rank,true,false),1.25*damage(BOLT,rank),"wet multiplier");
            equal(limit(ARMY,rank),master?5:3,"army");
            equal(limit(RIFT,rank),master?3:2,"cubes");
            equal(limit(BOLT,rank),master?7:4,"chains");
            for(int i:new int[]{VEIL,BASTION})ok(reduction(i,rank)<.8 && reduction(i,rank)>.3,"defence cap");
        }
        int memory=0;
        for(var school:new School[]{School.GHOST,School.NETHER,School.AETHER,School.END}) {
            for(int k=0;k<6;k++){
                var a=new net.minecraft.nbt.CompoundTag();
                int[] levels=new int[]{0,0,0,0,0,0,3};levels[k]=2;
                a.putString("School","classic");a.putIntArray("Levels",levels);a.putInt("Primary",k+1);
                a.putLong(Sigils.CD[k],406);a.putInt("Revision",81);
                school.migrate(a);school.migrate(a);
                int page=Sigils.slot(a,0);
                ok(Sigils.ranks(a)[page]==2 && Sigils.ranks(a)[6]==3,"single learned spell");
                ok(a.getLong(Sigils.CD[school.spell(page)])==406 && a.getInt("Revision")==82,"unchanged deadline");
                ok(Arrays.equals(levels,a.getCompound("BeforeSchools").getIntArray("Levels")),"snapshot");
                memory++;
            }
        }
        System.out.println("PASS "+timers.size()+" independent timers, all rank caps, "+memory+" one-purchase migrations");
    }
}

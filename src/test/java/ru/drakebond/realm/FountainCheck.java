package ru.drakebond.realm;

import net.minecraft.core.BlockPos;
import java.util.HashSet;

public final class FountainCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}

    public static void main(String[] args){
        var frame=new HashSet<>(Fountain.FRAME);
        var pool=new HashSet<>(Fountain.POOL);
        check(frame.size()==41 && Fountain.FRAME.size()==41,"41 obsidian");
        check(pool.size()==20 && Fountain.POOL.size()==20,"20 cells");
        for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++){
            int a=Math.abs(x), b=Math.abs(z);
            boolean inside=Math.max(a,b)<=2 && a+b<4;
            boolean rim=a+b==4&&Math.max(a,b)<4 || a+b==3&&Math.min(a,b)==0;
            check(frame.contains(new BlockPos(x,-1,z))==inside,"solid floor");
            check(frame.contains(new BlockPos(x,0,z))==(rim || a+b==0),"rim");
            check(pool.contains(new BlockPos(x,0,z))==(inside && a+b>0),"portal area");
        }
        for(int i=0;i<4;i++)check(frame.contains(new BlockPos(0,i,0)),"column");
        var sockets=new HashSet<BlockPos>();
        for(var direction:Fountain.SIDES){
            var p=Fountain.socket(BlockPos.ZERO,direction);
            check(p.getY()==1 && p.distSqr(BlockPos.ZERO)==10 && frame.contains(p.below()),"socket");
            check(sockets.add(p),"distinct sockets");
        }
        check(sockets.size()==4,"four crystals");
        System.out.println("PASS obsidian podium, lower disc, four cardinal sockets, 20 open cells");
    }
}

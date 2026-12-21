package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class LocatorCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}

    public static void main(String[] args){
        int recover=0;
        for(int i=0;i<4;i++)if(LocatorPath.returns(i))recover++;
        check(recover==3,"three recoveries for four equally likely results");
        check(LocatorPath.RANGE==16 && LocatorPath.HOVER>=20,"flight and hover");
        int paths=0;
        for(int x=-80;x<=80;x++)for(int z=-80;z<=80;z++){
            Vec3 from=new Vec3(-635.5,73.4,104.5);
            BlockPos gate=BlockPos.containing(from).offset(x,-6,z);
            Vec3 end=LocatorPath.end(from,gate);
            Vec3 delta=end.subtract(from);
            double distance=Math.hypot(x,z);
            check(Math.abs(delta.horizontalDistance()-Math.min(16,distance))<1e-6,"horizontal range");
            check(Math.abs(delta.x*z-delta.z*x)<1e-6 && delta.x*x+delta.z*z>=0,"points to entrance");
            if(distance<=16)check(end.equals(Vec3.atBottomCenterOf(gate).add(0,2.25,0)),"near entrance");
            check(LocatorPath.at(from,end,0).equals(from),"origin");
            double prev=0;
            for(int t=1;t<=LocatorPath.FLY;t++){
                double here=LocatorPath.at(from,end,t).subtract(from).horizontalDistance();
                check(here>=prev-1e-6 && here<=16.000001,"forward motion");
                prev=here;
            }
            check(LocatorPath.at(from,end,LocatorPath.FLY+LocatorPath.HOVER).equals(end),"steady hover");
            paths++;
        }
        System.out.println("PASS "+paths+" locator paths, range, arrival, hover and 75% recovery");
    }
}

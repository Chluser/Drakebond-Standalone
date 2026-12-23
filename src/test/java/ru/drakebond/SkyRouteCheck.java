package ru.drakebond;

import net.minecraft.world.phys.Vec3;

public final class SkyRouteCheck {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }

    public static void main(String[] args){
        Vec3 start=new Vec3(0,104,0);
        SkyRoute sky=new SkyRoute((x,z)->10);
        for(int i=0;i<360;i++){
            Vec3 end=SkyRoute.destination(start,Math.toRadians(i),80+(i%105));
            check(Math.abs(end.subtract(start).horizontalDistance()-500)<1e-8,"500-block leg");
            check(sky.next(start,end).equals(end),"open sky bearing");
        }
        Vec3 target=new Vec3(0,104,500);
        var cliff=new SkyRoute((x,z)->Math.abs(x)<20 && z>20 && z<46?241:30);
        check(Math.abs(cliff.next(start,target).x)>0,"skirt isolated cliff");
        var ridge=new SkyRoute((x,z)->z>20 && z<46?133:30);
        check(ridge.next(start,target).y>start.y,"gain height before ridge");
        var closed=new SkyRoute((x,z)->SkyRoute.CLOSED);
        check(closed.next(start,target).equals(start),"no route through unloaded terrain");
        System.out.println("PASS sky paths: 360 bearings, 500 blocks, lateral detour, climb and unloaded edge");
    }
}

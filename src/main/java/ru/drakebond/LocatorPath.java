package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class LocatorPath {
    static final int RANGE=16, FLY=32, HOVER=30;
    private LocatorPath(){}

    static boolean returns(int roll){return roll<3;}

    static Vec3 end(Vec3 from,BlockPos door){
        Vec3 above=Vec3.atBottomCenterOf(door).add(0,2.25,0);
        Vec3 ray=above.subtract(from).multiply(1,0,1);
        double distance=ray.length();
        if(distance<=RANGE)return above;
        double rise=distance<=2*RANGE ? Math.max(6,above.y-from.y) : 6;
        return from.add(ray.scale(RANGE/distance)).add(0,rise,0);
    }

    static Vec3 at(Vec3 from,Vec3 end,int age){
        if(age>=FLY)return end;
        double t=age/(double)FLY;
        double progress=1-(1-t)*(1-t);
        return from.lerp(end,progress).add(0,2*Math.sin(Math.PI*t),0);
    }
}

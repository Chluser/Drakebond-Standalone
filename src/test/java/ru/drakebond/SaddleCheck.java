package ru.drakebond;

import net.minecraft.world.phys.Vec3;

public final class SaddleCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        check(SaddleLayout.CAPACITY==3,"three seats");
        check(SaddleLayout.canBoard(0,true,false),"pilot");
        check(!SaddleLayout.canBoard(0,false,false),"no guest pilot");
        check(SaddleLayout.canBoard(1,false,true)&&SaddleLayout.canBoard(2,false,true),"guests");
        check(SaddleLayout.canBoard(2,true,false),"returning owner");
        check(!SaddleLayout.canBoard(3,false,true)&&!SaddleLayout.canBoard(3,true,false),"full");
        check(!SaddleLayout.canBoard(1,true,true)&&!SaddleLayout.canBoard(1,false,false),"reserved pilot seat");
        var motion=new SaddleLayout();
        motion.update(Vec3.ZERO,false);
        for(int i=1;i<=16;i++)motion.update(new Vec3(i,i*2,0),true);
        check(motion.pitch(1)>.46&&motion.pitch(1)<.56,"climb");
        for(int i=1;i<=16;i++)motion.update(new Vec3(16+i,32-2*i,0),true);
        check(motion.pitch(1)<-.46&&motion.pitch(1)>-.56,"dive");
        for(int i=0;i<20;i++)motion.update(Vec3.ZERO,false);
        check(Math.abs(motion.pitch(1))<.001,"level on landing");
        int count=0;
        for(float scale:new float[]{.665f,.75f,.88f,1f,1.15f}){
            check(SaddleLayout.offset(scale,0,0,0,0,0).distanceTo(new Vec3(0,0,scale))<.001,"old solo seat");
            for(int guests=1;guests<=2;guests++)for(int yaw=0;yaw<360;yaw+=5)
            for(int p=-5;p<=5;p++)for(int r=-6;r<=6;r++){
                var seats=new Vec3[guests+1];
                for(int seat=0;seat<=guests;seat++){
                    Vec3 pt=SaddleLayout.offset(scale,seat,guests,yaw,p*.11f,r*.0984f);
                    check(pt.horizontalDistance()+.3<scale+.66 && pt.y<1.46 && pt.y> -1.32,"seat clearance");
                    for(int i=0;i<seat;i++){
                        Vec3 gap=pt.subtract(seats[i]);
                        check(Math.max(Math.abs(gap.x),Math.abs(gap.z))>.60,"passenger overlap");
                    }
                    seats[seat]=pt;
                }
                ++count;
            }
        }
        System.out.println("PASS "+count+" seat arrangements, priority, occupancy, bank, dive and takeoff");
    }
}

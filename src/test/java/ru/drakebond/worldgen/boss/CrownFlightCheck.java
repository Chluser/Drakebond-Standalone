package ru.drakebond.worldgen.boss;

import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;

/** Sample the actual route table in both directions, including the loop seam. */
public final class CrownFlightCheck {
    public static void main(String[] args) {
        RandomSource random=RandomSource.create(2193118321L);
        CrownFlight previous=null;
        for (int i=0;i<200;i++) {
            var next=CrownFlight.next(previous,random);
            if (next==previous || i==0 && next==CrownFlight.PERIMETER) throw new AssertionError(next);
            previous=next;
        }
        for (CrownFlight route:CrownFlight.values()) {
            for (int direction:new int[]{-1,1}) {
                int left=0,right=0;
                for (int i=0;i<512;i++) {
                    double distance=i*route.length/512;
                    double step=direction*CrownFlight.SPEED;
                    Vec3 p=route.point(distance);
                    Vec3 a=p.subtract(route.point(distance-step)), b=route.point(distance+step).subtract(p);
                    if (p.horizontalDistance()>24 || Math.abs(p.z)>19 || p.y<9 || p.y>16)
                        throw new AssertionError(route+" outside flight volume: "+p);
                    if (b.horizontalDistance()<.63 || b.horizontalDistance()>.67 || Math.abs(b.y)>.46)
                        throw new AssertionError(route+" irregular speed: "+b);
                    double turn=a.cross(b).y;
                    if (turn>.001) left++;
                    if (turn<-.001) right++;
                }
                if (route!=CrownFlight.PERIMETER && (left<100 || right<100))
                    throw new AssertionError("Missing opposite bends in "+route);
                for (int heading=0;heading<360;heading+=45) {
                    Vec3 at=new Vec3(0,12,0);
                    float yaw=heading;
                    double cursor=route.join(at,Vec3.directionFromRotation(0,yaw),direction);
                    int crossed=0;
                    for (int tick=0;tick<280;tick++) {
                        var step=route.guide(cursor,direction,at,yaw);
                        Vec3 v=step.offset();
                        yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
                        at=at.add(v);
                        if (at.horizontalDistance()>24 || Math.abs(at.z)>19 || Math.abs(v.horizontalDistance()-.65)>.001)
                            throw new AssertionError(route+" invalid turn: "+at);
                        if (Math.abs(cursor-step.cursor())>route.length/2) crossed++;
                        cursor=step.cursor();
                    }
                    if (crossed==0) throw new AssertionError("Stuck joining "+route);
                }
            }
            System.out.printf("PASS %s: %.1f blocks per circuit%n",route,route.length);
        }
    }
}

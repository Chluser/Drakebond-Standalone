package ru.drakebond.worldgen.boss;

import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** Closed routes relative to the centre of the arena. Sample by horizontal arc
 * length so the dragon doesn't stall at the ends or race across the centre. */
enum CrownFlight {
    CROSS(20, 9.5, 0, true),
    RISING(18, 9, 29, true),
    FALLING(18, 9, -29, true),
    LONGITUDINAL(15, 11, 90, true),
    PERIMETER(20, 14, 0, false);

    static final double SPEED = .65;
    private static final int SAMPLES = 512;
    private final Vec3[] points = new Vec3[SAMPLES+1];
    private final double[] distances = new double[SAMPLES+1];
    final double length;

    CrownFlight(double width, double depth, int tilt, boolean eight) {
        for (int i=0;i<=SAMPLES;i++) {
            double a=2*Math.PI*i/SAMPLES;
            double x=width*Math.sin(a);
            double z=depth*(eight? Math.sin(2*a) : Math.cos(a));
            double y=12.4+1.85*Math.cos(a)+.9*Math.sin(3*a);
            points[i]=new Vec3(x,y,z).yRot((float)Math.toRadians(tilt));
            if (i>0) distances[i]=distances[i-1]+points[i].subtract(points[i-1]).horizontalDistance();
        }
        length=distances[SAMPLES];
    }

    static CrownFlight next(CrownFlight previous, RandomSource random) {
        // Start with a crossing. Alternate with an occasional full circuit.
        if (previous!=null && previous!=PERIMETER && random.nextInt(3)==0) return PERIMETER;
        CrownFlight[] routes=values();
        int n=random.nextInt(PERIMETER.ordinal()-(previous!=null && previous!=PERIMETER?1:0));
        if (previous!=null && n>=previous.ordinal()) n++;
        return routes[n];
    }

    double wrap(double distance) {
        return distance-Math.floor(distance/length)*length;
    }

    Vec3 point(double distance) {
        double d=wrap(distance);
        int a=0, b=SAMPLES;
        while (a+1<b) {
            int m=(a+b)/2;
            if (distances[m]<=d) a=m;
            else b=m;
        }
        return points[a].lerp(points[b],(d-distances[a])/(distances[b]-distances[a]));
    }

    /** Join ahead of the nearest tangent instead of jumping to parameter zero. */
    double join(Vec3 current,Vec3 heading,int direction) {
        double best=Double.MAX_VALUE, distance=0;
        for (int i=0;i<SAMPLES;i+=4) {
            Vec3 tangent=points[i+1].subtract(points[i]).normalize().scale(direction);
            double penalty=1-tangent.dot(heading);
            double score=current.distanceToSqr(points[i])+12*penalty*penalty;
            if (score<best) {
                best=score;
                distance=distances[i];
            }
        }
        return wrap(distance+direction*2.5);
    }

    record Step(double cursor, Vec3 offset) {}

    Step guide(double cursor, int direction, Vec3 current, float yaw) {
        // Keep a point ahead of the dragon, even while rejoining after a strike.
        // The lead exceeds the turning radius at 10 degrees/tick. A nearer
        // waypoint can otherwise leave the dragon chasing a point behind it.
        final double lead=4.6;
        Vec3 goal=point(cursor);
        for (int i=0;i<48 && goal.subtract(current).horizontalDistanceSqr()<lead*lead;i++) {
            cursor=wrap(cursor+direction*SPEED*.5);
            goal=point(cursor);
        }
        Vec3 delta=goal.subtract(current);
        float target=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        float course=Mth.approachDegrees(yaw,target,10);
        Vec3 step=Vec3.directionFromRotation(0,course).scale(SPEED);
        double height=point(cursor-direction*lead).y;
        return new Step(cursor,new Vec3(step.x,Mth.clamp(height-current.y,-.46,.46),step.z));
    }
}

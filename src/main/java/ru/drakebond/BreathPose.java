package ru.drakebond;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import ru.drakebond.worldgen.boss.CrownPose.Joint;

/** The mesh, hit cone and particles use the same seven neck joints and lower lip. */
public final class BreathPose {
    public static final int WINDUP = 8, DURATION = 20, END = WINDUP + DURATION, RECOVERY = 6;
    private static final Vec3 PIVOT = new Vec3(0, 3, 1);
    public final Joint[] neck = new Joint[7];
    public final Joint head;
    public final float jaw, weight;
    public final Vec3 mouth, direction;
    public final double reach;
    public final int rank;
    public final boolean frost,water,wither,leech;

    static int state(int age, int rank, boolean frost) {
        return age | rank << 8 | (frost ? 1024 : 0);
    }

    static float blend(float age) {
        return DragonStrike.ease(age / (WINDUP - 1)) * DragonStrike.ease((END + RECOVERY - age) / RECOVERY);
    }

    BreathPose(Vec3 base, float yaw, float roll, float size, Vec3 offset, int state, float partial, float length) {
        float age = (state & 255) + partial;
        rank = (state >> 8) & 3;
        frost = (state & 1024) != 0;
        water = (state & 2048) != 0;
        leech = (state & 4096) != 0;
        wither = (state & 8192) != 0;
        weight = blend(age);
        reach = length;
        float heading = yaw * Mth.DEG_TO_RAD;
        Vec3 aim = offset.scale(1.0 / size).yRot(heading).subtract(PIVOT).zRot(roll).add(PIVOT);
        Vec3 target = new Vec3(aim.x, 3.001 - aim.y, 1.5 - aim.z).scale(16);
        Vec3 point = new Vec3(0,14,-8);
        Vec3 ray = target.subtract(point);
        float bend = (float)Math.atan2(-ray.x, -ray.z);
        float behind = DragonStrike.ease((Math.abs(bend) - 1.53f) / 1.12f);
        float dip = (float)Math.atan2(ray.y, Math.max(1, ray.horizontalDistance()));
        float release = DragonStrike.ease((age - WINDUP + 3) / 3);
        float curl = DragonStrike.ease((float)(66 - ray.length()) / 42);
        float arch = .64f - .43f * release + 1.15f * curl;
        jaw = (.77f + .055f * Mth.sin(age * 1.32f)) * DragonStrike.ease((age - 2) / 6);
        for (int j=0; j<neck.length; j++) {
            float u = (j + 1f) / neck.length;
            float pitch = dip * (.28f + .55f * u) - arch * Mth.sin(u * Mth.PI)
                    + .032f * Mth.sin(age * .64f - j * .58f);
            float turn = bend * DragonStrike.ease(u * 1.12f);
            // Reach around the shoulder rather than folding the snout into the saddle.
            turn = Mth.lerp(behind,turn,Math.copySign(.82f + 1.27f * u,bend));
            pitch *= 1 - .66f * behind;
            neck[j] = new Joint(point, pitch, turn);
            point = point.add(neck[j].forward().scale(4.6));
        }
        Vec3 to = target.subtract(point);
        float headYaw = (float)Math.atan2(-to.x, -to.z);
        double skull = 1.4 / (Math.min(size, 1) + .4);
        double lip = (4 + 4.5 * jaw) * skull;
        float pitch = (float)(Math.atan2(to.y, to.horizontalDistance())
                - Math.asin(Math.min(.8, lip / Math.max(1, to.length()))));
        head = new Joint(point, pitch, headYaw);
        Vec3 down = new Vec3(Mth.sin(headYaw) * Mth.sin(pitch), Mth.cos(pitch), Mth.cos(headYaw) * Mth.sin(pitch));
        Vec3 nozzle = point.add(down.scale(lip)).add(head.forward().scale(21 * skull));
        Vec3 local = new Vec3(nozzle.x / 16, 3.001 - nozzle.y / 16, 1.5 - nozzle.z / 16);
        mouth = base.add(local.subtract(PIVOT).zRot(-roll).add(PIVOT).yRot(-heading).scale(size));
        Vec3 forward = head.forward().multiply(1,-1,-1).zRot(-roll).yRot(-heading);
        Vec3 line = base.add(offset).subtract(mouth);
        // Do not turn the stream back into the dragon if a target rushes underneath its chin.
        direction = line.dot(forward) > .05 ? line.normalize() : forward.normalize();
    }

    public double radius(double along) {
        if(leech)return (.23+.07*Math.sin(along*1.7))*(rank==3?1.3:1);
        return Art.multiplier(rank) * (.38 + (water?.58:wither?2.45:1.42) * along / Art.range(Art.FIRE,rank));
    }
}

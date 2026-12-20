package ru.drakebond;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Curvature of the actual flight path. A rider looking around while hovering stays level. */
final class FlightBank {
    private Vec3 previous, velocity = Vec3.ZERO;
    private float last, bank;

    void update(Vec3 position, boolean airborne) {
        Vec3 step = previous == null ? Vec3.ZERO : position.subtract(previous).multiply(1, 0, 1);
        previous = position;
        last = bank;
        float desired = 0;
        if (!airborne || step.lengthSqr() > 25) {
            velocity = Vec3.ZERO;
        } else {
            Vec3 next = velocity.lerp(step, .48);
            double speed = Math.min(velocity.length(), next.length());
            if (speed > .07 && velocity.dot(next) > 0) {
                double curve = Math.atan2(velocity.x * next.z - velocity.z * next.x, velocity.dot(next));
                desired = (float)Mth.clamp(curve * 5.2, -.59, .59)
                        * (float)Mth.clamp((speed - .07) / .31, 0, 1);
            }
            velocity = next;
        }
        bank += Mth.clamp((desired - bank) * (airborne ? .32f : .52f), -.11f, .11f);
        if (Math.abs(bank) < .001f) bank = 0;
    }

    float angle(float pt) { return Mth.lerp(pt, last, bank); }
}

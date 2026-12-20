package ru.drakebond;

import net.minecraft.world.phys.Vec3;

public final class FlightAndBreathCheck {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void turn(int sign) {
        var bank = new FlightBank();
        var p = Vec3.ZERO;
        for (int i=0; i<70; i++) {
            double theta = Math.toRadians(i * 5 * sign);
            p = p.add(-Math.sin(theta), 0, Math.cos(theta));
            bank.update(p,true);
            if (i>12) check(sign * bank.angle(1) > .3 && sign * bank.angle(1) <= .59, "turn direction");
        }
        for (int i=0; i<26; i++) bank.update(p,true);
        check(Math.abs(bank.angle(1)) < .001, "hovering");
        bank.update(p.add(250,0,-300),true);
        check(Math.abs(bank.angle(1)) < .001, "teleport");
    }

    public static void main(String[] args) {
        turn(-1);
        turn(1);
        Vec3 start = new Vec3(4,64,-100);
        Vec3 movement = new Vec3(1.11,-.23,-.81);
        int checks = 0;
        for (float scale : new float[]{.68f,1,1.15f})
            for (float yaw : new float[]{0,48,178,-125})
                for (float roll : new float[]{-.5f,0,.5f})
                    for (Vec3 offset : new Vec3[]{new Vec3(5,3,14), new Vec3(-9,-7,4), new Vec3(0,0,-12)})
                        for (int tick=1;tick<=BreathPose.DURATION;tick++) {
                            int state = BreathPose.state(tick+BreathPose.WINDUP,3,tick%2==0);
                            var a = new BreathPose(start,yaw,roll,scale,offset,state,0,20);
                            var b = new BreathPose(start.add(movement),yaw,roll,scale,offset,state,0,20);
                            check(a.weight==1 && a.jaw>.6f, "closed jaw");
                            Vec3 pivot = new Vec3(0,3,1);
                            Vec3 local = a.mouth.subtract(start).yRot(yaw * (float)Math.PI / 180).scale(1 / scale)
                                    .subtract(pivot).zRot(roll).add(pivot);
                            check(local.length()>1.4 && (Math.abs(local.x)>1 || local.z>2.2 || local.y>3.1),
                                    "mouth inside chest at " + local + " aim " + offset + " yaw " + yaw + " roll " + roll);
                            check(a.direction.dot(start.add(offset).subtract(a.mouth).normalize())>.9999,"aim");
                            for (double s : new double[]{0,1.7,10,20}) {
                                var delta=b.mouth.add(b.direction.scale(s)).subtract(a.mouth.add(a.direction.scale(s)));
                                check(delta.distanceTo(movement)<1e-8,"detached stream");
                                checks++;
                            }
                        }
        System.out.println("PASS flight banking, targeting, mouth and stream displacement: "+checks);
    }
}

package ru.drakebond.worldgen.boss;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import ru.drakebond.CrownBossSpells.Skill;

/**
 * Shared model-space rig. +Y is down and -Z is forward in the mesh.
 * This is also the server's source for joint centres and the launch socket.
 */
public final class CrownPose {
    public static final float SCALE = 1.5f;
    public static final double PIVOT = 2*SCALE;
    public static final float WING_SCALE = 1.1f;
    private static final double PIXEL = SCALE / 16.0;
    private static final float RAD = Mth.DEG_TO_RAD;
    public record Joint(Vec3 point, float pitch, float yaw) {
        public Vec3 forward() {
            return new Vec3(-Mth.sin(yaw)*Mth.cos(pitch), Mth.sin(pitch), -Mth.cos(yaw)*Mth.cos(pitch));
        }
    }

    public final Joint[] neck = new Joint[7], tail = new Joint[12];
    public final Joint head;
    public final float jaw, roll, armYaw, armRoll, foreRoll, wingSpread;
    private final Vec3 base;
    private final float rotation;
    private final float bank, incline;
    private final double lift;

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x*x*(3-2*x);
    }

    public CrownPose(Vec3 base, float bodyDegrees, Vec3 focus, float sit, float air,
                     float phase, Skill action, float until, float bank, float incline, float tuck) {
        this.base = base;
        this.bank=bank;
        this.incline=incline;
        this.rotation = -bodyDegrees*RAD;
        lift = (3.001 - .6*sit)*SCALE;
        // A held inhale, a quick snap and a slower recovery. Time is relative to the hit tick.
        float charge = action == null ? 0 : smooth(1-until/action.windup) * smooth(until/5);
        float snap = action==null ? 0 : smooth((5-until)/5) * smooth((until+8)/8);
        boolean bite = action == Skill.BITE;
        boolean flame = action == Skill.FIRE, ice = action == Skill.FROST;
        float hold = (flame || ice) ? smooth((5-until)/5)*smooth((until+(ice?18:14))/5) : 0;
        float open = bite ? smooth((12-until)/9)*smooth((until+1)/4)
                : Math.max(hold, Math.max(charge, snap));
        jaw = (.035f+.022f*Mth.sin(phase*0.6f))*(1-sit) + open*(bite?.94f:ice?.52f:.73f)+.36f*tuck;
        roll = (bite ? -.16f*charge : ice ? .15f*hold : .04f*charge) + .022f*Mth.sin(phase*.55f);

        // focus is the smoothed yaw, pitch and range from the shoulder in the body frame.
        Vec3 point = new Vec3(0,14,-8);
        Vec3 target = point.add(new Joint(Vec3.ZERO,(float)focus.y,(float)focus.x).forward().scale(focus.z/PIXEL));
        float bend = (float)focus.x;
        float dip = (float)focus.y;
        float sweep = ice ? frostYaw(-until)*Math.max(charge,hold) : 0;
        float arch = .37f*(1-air)+.10f*air + (bite?.85f:.38f)*charge - (bite?.40f:.14f)*snap;
        for (int i=0;i<neck.length;i++) {
            float t=(i+1f)/neck.length;
            float wave=Mth.sin(phase-i*.48f)*(.043f+.063f*air)*(1-.8f*open);
            float pitch=dip*(.32f+.68f*t) - arch*Mth.sin(t*Mth.PI) + wave;
            pitch=Mth.lerp(sit,pitch,.08f+.16f*t+.04f*Mth.sin(phase*.5f-i*.3f));
            float yaw=(bend+sweep*.42f)*smooth(t*1.17f)+.04f*Mth.sin(phase*.63f-i*.32f)*(1-open);
            neck[i]=new Joint(point,pitch,yaw);
            point=point.add(neck[i].forward().scale(4.6-(bite?.9:.35)*charge));
        }
        // Aim the skull at the target after curving the neck. Account for the lower lip.
        Vec3 delta=target.subtract(point);
        float yaw=(float)Math.atan2(-delta.x,-delta.z);
        yaw=bend+Mth.clamp(Mth.wrapDegrees((yaw-bend)/RAD)*RAD,-.48f,.48f);
        float pitch=(float)Math.atan2(delta.y-4-jaw*5,Math.max(9,delta.horizontalDistance()));
        pitch=Mth.clamp(pitch,-1.05f,1.32f)-charge*(bite?.48f:.28f) + .035f*Mth.sin(phase-3)*(1-open);
        head=new Joint(point,Mth.lerp(sit,pitch,.18f),Mth.lerp(sit,yaw+sweep,0));

        point=new Vec3(0,16,62);
        for (int i=0;i<tail.length;i++) {
            float t=(i+1f)/tail.length;
            float tailPitch=(.29f-.23f*t)*(1-air)+.11f*Mth.sin(phase-i*.45f)*(.45f+air);
            float yawTail=Mth.PI + (.12f+.37f*t)*Mth.sin(phase*.52f-i*.36f) + sit*t*4.2f;
            tail[i]=new Joint(point,tailPitch,yawTail);
            point=point.add(tail[i].forward().scale((1.5-1.2*t)*10-.7));
        }
        float buffet = action==Skill.BUFFET ? Math.max(charge,snap) : 0;
        // Lift the inside edge out of the line of fire, then blend back into the flap.
        float glide = action!=null && action.ranged() ? air*smooth((action.windup-until)/8)*smooth((until+10)/9) : 0;
        glide=Math.max(glide,air*Mth.clamp(Math.abs(bank)*1.25f,0,.7f));
        wingSpread = Math.max(air,buffet)*(1-.67f*tuck);
        armYaw=Mth.lerp(wingSpread,1.40f,.25f)+.13f*glide;
        float flap=Mth.lerp(glide,.10f+.73f*Mth.sin(phase),.56f+.06f*Mth.sin(phase));
        armRoll=Mth.lerp(air,.8f+.03f*Mth.sin(phase),Mth.lerp(tuck,flap,.38f))
                +buffet*(.46f*charge-.98f*snap);
        foreRoll=Mth.lerp(air,0,Mth.lerp(glide,-.75f*(Mth.sin(phase+2)+.5f),-.38f))*(1-tuck)-.32f*buffet;
    }

    public static float frostYaw(float age) { return RAD*(Mth.clamp((age-1)/13,0,1)*48-24); }

    public Vec3 world(Vec3 pixels) {
        Vec3 local=new Vec3(pixels.x*PIXEL,lift-pixels.y*PIXEL-PIVOT,SCALE*1.5-pixels.z*PIXEL);
        return base.add(0,PIVOT,0).add(local.zRot(-bank).xRot(incline).yRot(rotation));
    }
    public Vec3 mouth() {
        Vec3 down=new Vec3(Mth.sin(head.yaw)*Mth.sin(head.pitch), Mth.cos(head.pitch), Mth.cos(head.yaw)*Mth.sin(head.pitch));
        return world(head.point.add(head.forward().scale(24.5)).add(down.scale(4+jaw*5)));
    }
    public Vec3 wing(int side,float distance) {
        // ModelPart applies Z * Y * X. Vec3.zRot uses the opposite sign.
        // Both rolls are mirrored together, while the forearm reverses the yaw.
        Vec3 offset=new Vec3(side*Math.max(0,distance-28),0,0)
                .yRot(2*side*armYaw).zRot(side*foreRoll);
        offset=offset.add(side*Math.min(28,distance),0,0).yRot(-side*armYaw).zRot(side*armRoll);
        return world(offset.add(side*10,5,4).scale(WING_SCALE));
    }
}

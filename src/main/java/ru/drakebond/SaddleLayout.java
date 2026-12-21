package ru.drakebond;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Positions in the same saddle frame as DragonRenderer. The pilot sits at
 * the pitch pivot. One guest sits in the middle, two straddle the rear ridge. */
final class SaddleLayout {
    static final int CAPACITY=3;
    private static final float MAX_TILT=.55f;
    private Vec3 previous;
    private float oldPitch,pitch;

    static boolean canBoard(int count,boolean owner,boolean pilotPresent){
        return count>=0 && count<CAPACITY && (owner?!pilotPresent:pilotPresent);
    }

    void update(Vec3 position,boolean flying){
        Vec3 delta=previous==null?Vec3.ZERO:position.subtract(previous);
        previous=position;
        oldPitch=pitch;
        float target=0;
        if(flying&&delta.lengthSqr()<25){
            double forward=Math.max(.76,delta.horizontalDistance());
            target=Mth.clamp((float)Math.atan2(delta.y,forward),-MAX_TILT,MAX_TILT);
        }
        pitch+=Mth.clamp((target-pitch)*.48f,-.12f,.12f);
    }

    float pitch(float partial){return Mth.lerp(partial,oldPitch,pitch);}

    static Vec3 offset(float scale,int seat,int guests,float yaw,float pitch,float roll){
        double side=guests>1?Math.max(.52*scale,.52)*(seat==1?-1:1):0;
        double x=seat==0?0:side;
        double z=seat==0?0:-1.60*scale;
        // The back is 4 model pixels below the rotation axis. Use the same
        // roll-before-pitch order as the mesh. Keep the rider upright.
        double y=-.25*scale;
        double horizontal=x*Math.cos(roll)-y*Math.sin(roll);
        double height=x*Math.sin(roll)+y*Math.cos(roll);
        return new Vec3(horizontal,height*Math.cos(pitch)+z*Math.sin(pitch)-y,
                scale+z*Math.cos(pitch)-height*Math.sin(pitch)).yRot(-yaw*Mth.DEG_TO_RAD);
    }
}

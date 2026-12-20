package ru.drakebond.worldgen.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ru.drakebond.CrownBossSpells;

/** A single committed pass. No entity references or homing after the warning. */
final class CrownDive {
    static final int WINDUP=24, CLIMB=25;
    final Vec3 mark;
    private final Vec3 start, high, low, exit, direction;
    private final int strike;
    private int age;
    private boolean hit;

    private CrownDive(Vec3 start,Vec3 high,Vec3 low,Vec3 exit,Vec3 mark) {
        this.start=start;
        this.high=high;
        this.low=low;
        this.exit=exit;
        this.mark=mark;
        this.direction=low.subtract(high).multiply(1,0,1).normalize();
        strike=WINDUP+Mth.clamp((int)Math.ceil(high.distanceTo(low)/1.48),10,28);
    }

    static CrownDive plan(CrownMotherEntity boss,ServerPlayer player,Vec3 center) {
        Vec3 start=boss.position();
        Vec3 mark=player.position();
        if (mark.y>center.y+4 || start.y-mark.y<7) return null;
        Vec3 high=start.add(boss.getDeltaMovement().multiply(4,0,4)).add(0,1.65,0);
        Vec3 line=mark.subtract(high).multiply(1,0,1);
        if (line.length()<10 || line.length()>40) return null;
        // Front claws reach approximately two blocks ahead of the collision hull.
        Vec3 low=mark.subtract(line.normalize().scale(1.95)).add(0,1.15,0);
        if (!inside(low,center)) return null;
        // Pull through, banking back towards open sky. At the rim prefer a steep exit.
        Vec3 forward=line.normalize();
        Vec3 inward=center.subtract(low).multiply(1,0,1).normalize();
        for (double run : new double[]{11,6,2,0}) {
            Vec3 exit=low.add(forward.scale(run)).add(inward.scale(3.5));
            exit=new Vec3(exit.x,center.y+13,exit.z);
            if (!inside(exit,center)) continue;
            CrownDive pass=new CrownDive(start,high,low,exit,mark);
            if (pass.clearPath(boss,center)) return pass;
        }
        return null;
    }

    private static boolean inside(Vec3 p,Vec3 center) {
        Vec3 d=p.subtract(center);
        return d.horizontalDistanceSqr()<29*29 && Math.abs(d.z)<24;
    }

    private Vec3 point(int tick) {
        if (tick<=WINDUP) {
            double t=tick/(double)WINDUP;
            return start.lerp(high,1-Math.pow(1-t,3));
        }
        if (tick<=strike) {
            double t=(tick-WINDUP)/(double)(strike-WINDUP);
            double progress=.36*t+.64*t*t;
            Vec3 p=high.lerp(low,progress);
            return new Vec3(p.x,Mth.lerp(t*t*(3-2*t),high.y,low.y),p.z);
        }
        double t=(tick-strike)/(double)CLIMB;
        // A low, fast follow-through, then a banking climb, with no teleport.
        Vec3 through=low.add(direction.scale(5));
        Vec3 p=low.lerp(through,t).lerp(through.lerp(exit,t),t);
        return new Vec3(p.x,Mth.lerp(t*t*(3-2*t),low.y,exit.y),p.z);
    }

    private boolean clearPath(CrownMotherEntity boss,Vec3 center) {
        Vec3 previous=start;
        for (int i=1;i<=strike+CLIMB;i++) {
            Vec3 at=point(i);
            if (!inside(at,center) || !canMove(boss,previous,at)) return false;
            previous=at;
        }
        return true;
    }

    private static boolean canMove(CrownMotherEntity boss,Vec3 from,Vec3 to) {
        AABB swept=boss.getBoundingBox().move(from.subtract(boss.position())).expandTowards(to.subtract(from));
        return boss.level().hasChunkAt(BlockPos.containing(to)) && boss.level().noCollision(boss,swept);
    }

    boolean advance(CrownMotherEntity boss) {
        if (++age>strike+CLIMB) return false;
        Vec3 next=point(age);
        // Recheck because blocks can appear between the tell and the strike.
        if (boss.position().distanceToSqr(next)>10 || !canMove(boss,boss.position(),next)) return false;
        boss.setDeltaMovement(next.subtract(boss.position()));
        if (age<=WINDUP) CrownBossSpells.warnDive(boss,mark,age,WINDUP);
        if (age==WINDUP+1) CrownBossSpells.launchDive(boss);
        return true;
    }

    void afterMove(CrownMotherEntity boss,ServerLevel level) {
        if (age>WINDUP && age<strike+13) CrownBossSpells.trailDive(boss,age<=strike);
        if (age==strike && !hit && boss.position().distanceToSqr(low)<.36) {
            hit=true;
            CrownBossSpells.slam(level,boss,mark,direction);
        }
    }

    boolean liningUp() { return age<=WINDUP; }
    boolean pullingUp() { return age>strike; }
    float fold() {
        return Mth.clamp((age-WINDUP+5)/8f,0,1)*Mth.clamp((strike+3-age)/6f,0,1);
    }
}

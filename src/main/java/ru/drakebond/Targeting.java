package ru.drakebond;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.*;

final class Targeting {
    static boolean allowed(EndDrake d,LivingEntity v,boolean pvp,boolean friends){
        if(v==d || !v.isAlive() || EndCombat.dying(v) || v.isSpectator() || v.isInvulnerable() || v.isPassengerOfSameVehicle(d)
            || v instanceof ArmorStand || v.getUUID().equals(d.getOwnerUUID())|| !v.isAttackable())return false;
        if(d.wild!=null)return d.wild.hostileTo(v);
        var owner=d.getOwner();
        if(v instanceof GroveEntity g && g.serves(d))return false;
        if(v instanceof Revenant shade && shade.serves(d))return false;
        if(v instanceof Player player){
            if(!pvp||player.isCreative()||!(owner instanceof Player o)||!o.canHarmPlayer(player))return false;
            if(d.level().getServer()!=null&&!d.level().getServer().isPvpAllowed())return false;
        }
        if(!friends){
            if(v instanceof OwnableEntity own && d.getOwnerUUID()!=null && d.getOwnerUUID().equals(own.getOwnerUUID()))return false;
            if(d.isAlliedTo(v)||owner!=null&&owner.isAlliedTo(v))return false;
        }
        return true;
    }
    static HitResult clip(Entity d,Vec3 start,Vec3 end){
        return d.level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,d));
    }
    static boolean clear(Entity e,Vec3 start,Vec3 end){return clip(e,start,end).getType()==HitResult.Type.MISS;}
    static boolean visible(EndDrake d,LivingEntity v,Player p){
        if(!v.isAlive() || v.isInvisible() || (p!=null&&v.isInvisibleTo(p)))return false;
        Vec3 aim=EndCombat.center(v);
        return clear(d,d.getEyePosition(),aim) && (p==null||clear(p,p.getEyePosition(),aim));
    }
    /** Rank candidates by angular distance to the sight line; closer wins when the ray crosses both. */
    static boolean locks(int skill) {
        return skill==Art.ARC || skill==Art.FIRE || skill==Art.FROST || skill==Art.JET
                || skill==Art.FANG || skill==Art.PRISON || skill==Art.DEPTHS
                || skill==Art.LEECH || skill==Art.WITHER || skill==Art.ECHO || skill==Art.CHAINS
                || skill==Art.BOLT || skill==Art.DIVE || skill==Art.BLINK || skill==Art.SEAL;
    }
    static LivingEntity pick(EndDrake d,Player rider,int skill,int rank,boolean pvp,boolean friends){
        if(!locks(skill)||rank<1)return null;
        double max=Art.range(skill,rank);
        var eye=rider.getEyePosition();var forward=rider.getViewVector(1);
        Vec3 far=eye.add(forward.scale(max));
        var area=new AABB(eye,far).inflate(max*.46+2);
        double best=Double.POSITIVE_INFINITY;
        LivingEntity choice=null;
        for(var v:d.level().getEntitiesOfClass(LivingEntity.class,area)){
            if(!allowed(d,v,pvp,friends))continue;
            var center=EndCombat.center(v);var delta=center.subtract(eye);
            double distance=delta.length();
            if(distance<.01 || distance>max || d.getEyePosition().distanceTo(center)>max)continue;
            double dot=delta.dot(forward)/distance;
            boolean direct=EndCombat.clip(v,eye,far,.12)!=null;
            if(!direct && dot<.91)continue;
            double score=(direct?-1:1-dot)+distance*.000001;
            if(score<best && visible(d,v,rider)){
                best=score;choice=v;
            }
        }
        return choice;
    }
    record Impact(Vec3 point, boolean hit) {}

    static boolean area(int id) {
        return id==Art.METEOR || id==Art.BLIZZARD || id==Art.VORTEX || id==Art.ROOTS
                || id==Art.SPORES || id==Art.TREE || id==Art.RIFT || id==Art.GRAVITY || id==Art.COLLAPSE;
    }

    /** Ground spells accept an empty point or a visible target. Never pick behind a wall. */
    static Impact location(EndDrake d, Player p, int id, int rank, boolean pvp, boolean friends) {
        Vec3 eye=p.getEyePosition();
        Vec3 far=eye.add(p.getViewVector(1).scale(Art.range(id,rank)));
        HitResult block=clip(p,eye,far);
        Vec3 end=block.getLocation();
        boolean hit=block.getType()!=HitResult.Type.MISS;
        for(var e:d.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(2))) {
            if(!allowed(d,e,pvp,friends))continue;
            var contact=EndCombat.clip(e,eye,end,.35);
            if(contact!=null) {
                end=contact.point();
                hit=true;
            }
        }
        return new Impact(end,hit);
    }

    // Both the reticle and server projectile use this swept collision test, including the
    // rank-dependent radius and the same protections for the rider and friendly mobs.
    static Impact trace(EndDrake d, Vec3 start, Vec3 next, int rank, boolean pvp, boolean friends) {
        HitResult block = clip(d, start, next);
        Vec3 end = block.getLocation();
        boolean hit = block.getType() != HitResult.Type.MISS;
        double margin = .24 * Art.multiplier(rank);
        for (var v : d.level().getEntitiesOfClass(LivingEntity.class, new AABB(start,end).inflate(margin+4))) {
            if (!allowed(d,v,pvp,friends)) continue;
            var contact = EndCombat.clip(v,start,end,margin);
            if (contact != null) {
                end = contact.point();
                hit = true;
            }
        }
        return new Impact(end,hit);
    }
    static Vec3 aim(EndDrake d,Player p,int range){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getViewVector(1).scale(range));
        Vec3 point=clip(p,eye,end).getLocation();
        for(var v:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,point).inflate(4))){
            if(v==d||v==p||v.isPassengerOfSameVehicle(d)||v.isSpectator())continue;
            if(!v.isPickable()&&!(v instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon))continue;
            var hit=EndCombat.clip(v,eye,point,.1);
            if(hit!=null)point=hit.point();
        }
        return point.subtract(d.getEyePosition()).normalize();
    }
}

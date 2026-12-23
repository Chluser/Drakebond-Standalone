package ru.drakebond;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Server-only behaviour for natural adults. Tame and hatchling AI stay separate. */
final class WildDragon {
    enum Mode { REST, WALK, CRUISE, LAND }
    final boolean patrol;
    final EndDrake d;
    private final ServerLevel world;
    private final SkyRoute route;
    private UUID provoked;
    private int anger, nextMove, nextPlan, blocked, landAt, changeAt;
    private Vec3 destination, landing, waypoint;
    private Mode mode;

    WildDragon(EndDrake dragon,CompoundTag state){
        d=dragon;
        world=(ServerLevel)d.level();
        route=new SkyRoute((x,z)->WildPopulation.ceiling(world,x,z));
        patrol=state.getBoolean("Patrol");
        if(state.contains("X")){
            destination=new Vec3(state.getDouble("X"),state.getDouble("Y"),state.getDouble("Z"));
            if(!Double.isFinite(destination.lengthSqr()))destination=null;
        }
        if(state.getBoolean("Airborne")){
            cruise();
        }else ground(state.contains("Rest")?state.getBoolean("Rest"):d.getRandom().nextBoolean());
    }

    CompoundTag save(){
        var tag=new CompoundTag();
        tag.putBoolean("Patrol",patrol);
        tag.putBoolean("Airborne",d.isFlying());
        tag.putBoolean("Rest",mode==Mode.REST);
        if(destination!=null){
            tag.putDouble("X",destination.x);
            tag.putDouble("Y",destination.y);
            tag.putDouble("Z",destination.z);
        }
        return tag;
    }

    private boolean valid(LivingEntity x){
        return x!=null && x!=d && x.isAlive() && x.level()==world && !x.isSpectator() && !x.isInvulnerable()
                && !(x instanceof Player p && p.getAbilities().invulnerable) && !d.isAlliedTo(x) && d.canAttack(x);
    }

    boolean hostileTo(LivingEntity x){
        return x!=null && x==d.getTarget() && x.getUUID().equals(provoked) && valid(x);
    }

    void provoke(LivingEntity source){
        if(!valid(source))return;
        if(!hostileTo(source)){
            d.combat.stop();
            wake();
            d.setTarget(source);
            provoked=source.getUUID();
            d.playSound(net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL,.9F,1.14F);
        }
        anger=d.tickCount+20*35;
        waypoint=null;
    }

    private void wake(){
        d.setOrderedToSit(false);
        d.setInSittingPose(false);
        d.getNavigation().stop();
        landing=null;
    }

    private void ground(boolean rest){
        wake();
        mode=rest?Mode.REST:Mode.WALK;
        changeAt=d.tickCount+(rest?220:150)+d.getRandom().nextInt(rest?500:300);
        nextMove=d.tickCount;
        d.setInSittingPose(rest);
        // Keep contact with the supporting block on the first frame of the rest pose.
        if(rest)d.setDeltaMovement(0,-.08,0);
    }

    void beginFlight(double heading){
        destination=SkyRoute.destination(d.position(),heading,80+d.getRandom().nextInt(111));
        cruise();
    }

    private void cruise(){
        wake();
        mode=Mode.CRUISE;
        waypoint=null;
        blocked=0;
        d.setFlying(true);
        landAt=d.tickCount+(patrol?380:100)+d.getRandom().nextInt(patrol?610:240);
    }

    void tick(){
        int now=d.tickCount;
        var target=d.getTarget();
        if(provoked!=null || target!=null){
            if(now<anger && hostileTo(target) && d.distanceToSqr(target)<256*256){
                if(!d.rushing() && !d.veiled() && d.isFlying() && d.distanceToSqr(target)>32*32 &&
                        !d.hasLineOfSight(target)){
                    if(d.combat.windingUp())d.combat.stop();
                    fly(target.position().add(0,7,0),1.08);
                }else if(d.combat.ready(target))d.combat.pursue(target);
                return;
            }
            d.setTarget(null);
            provoked=null;
            d.combat.stop();
            if(d.isFlying())cruise();else ground(false);
        }
        if(d.rushing() || d.veiled())return;
        if(now%60==0 && d.getHealth()<d.getMaxHealth())
            d.heal(.5F+.25F*Drakebond.ranks(Drakebond.data(d))[4]);
        if(d.isInWater() || d.isInLava()){
            cruise();
            d.setDeltaMovement(0,.52,0);
            return;
        }
        if(mode==Mode.REST || mode==Mode.WALK){
            if(d.isFlying()){cruise();return;}
            if(now>=changeAt){
                if(mode==Mode.REST)ground(false);
                else if(d.getRandom().nextInt(4)==0)ground(true);
                else if(d.onGround() && room(new Vec3(0,6,0),.35)){
                    if(!patrol || destination==null)beginFlight(d.getRandom().nextDouble()*Math.PI*2);
                    else cruise();
                    d.setDeltaMovement(0,.55,0);
                    d.hasImpulse=true;
                }else ground(true);
            }else if(mode==Mode.WALK && now>=nextMove && d.getNavigation().isDone()){
                nextMove=now+50+d.getRandom().nextInt(70);
                Vec3 point=findPerch(5,14,9);
                if(point!=null)d.getNavigation().moveTo(point.x,point.y,point.z,.82);
            }else if(mode==Mode.REST && now>=nextMove){
                nextMove=now+60+d.getRandom().nextInt(80);
                double a=d.getRandom().nextDouble()*Math.PI*2;
                d.getLookControl().setLookAt(d.getX()+Math.cos(a)*8,d.getY()+1,d.getZ()+Math.sin(a)*8,6,4);
            }
            return;
        }

        if(d.onGround() && d.getDeltaMovement().y<=0){d.setFlying(false);ground(true);return;}
        if(!d.isFlying())d.setFlying(true);
        d.fallDistance=0;
        d.getNavigation().stop();
        if(mode==Mode.LAND){
            if(now>changeAt || landing==null){cruise();return;}
            Vec3 delta=landing.subtract(d.position());
            if(delta.horizontalDistance()<1.25){
                if(!room(new Vec3(delta.x,0,delta.z),.15) || delta.y>1.5){
                    cruise();
                    return;
                }
                Vec3 down=new Vec3(delta.x*.21,Mth.clamp(delta.y*.18,-.59,-.13),delta.z*.21);
                if(delta.y < -1 && !room(down,.12)){cruise();return;}
                d.setDeltaMovement(down);
            }else fly(landing.add(0,9,0),.73);
            return;
        }
        if(now>=landAt){
            landAt=now+65;
            Vec3 spot=findPerch(7,40,20);
            if(spot!=null){
                landing=spot;
                mode=Mode.LAND;
                waypoint=null;
                changeAt=now+160+(int)Math.abs(d.getY()-spot.y)*3;
                return;
            }
        }
        if(destination==null || destination.subtract(d.position()).horizontalDistance()<2.5)
            beginFlight(d.getRandom().nextDouble()*Math.PI*2);
        fly(destination,patrol?1.04:.75);
    }

    private Vec3 findPerch(int min,int max,int attempts){
        for(int i=0;i<attempts;i++){
            double angle=d.getRandom().nextDouble()*Math.PI*2;
            int distance=min+d.getRandom().nextInt(max-min+1);
            int x=Mth.floor(d.getX()+Math.cos(angle)*distance),z=Mth.floor(d.getZ()+Math.sin(angle)*distance);
            Vec3 p=WildPopulation.perch(world,x,z);
            if(p==null || (mode==Mode.WALK && Math.abs(p.y-d.getY())>4))continue;
            return p;
        }
        return null;
    }

    private boolean room(Vec3 step,double margin){
        var box=d.getBoundingBox().inflate(margin,0,margin).expandTowards(step);
        return WildPopulation.loaded(world,box.inflate(1)) && world.getWorldBorder().isWithinBounds(box)
                && world.noCollision(d,box) && !world.containsAnyLiquid(box);
    }

    private void fly(Vec3 goal,double speed){
        Vec3 here=d.position();
        if(waypoint==null || d.tickCount>=nextPlan || waypoint.subtract(here).horizontalDistance()<1.9){
            waypoint=route.next(here,goal);
            nextPlan=d.tickCount+10;
        }
        Vec3 delta=waypoint.subtract(here);
        double h=delta.horizontalDistance();
        float yaw=d.getYRot();
        if(h>.08)yaw=Mth.approachDegrees(yaw,(float)Math.toDegrees(Math.atan2(-delta.x,delta.z)),7.5F);
        d.setYRot(yaw);
        d.setYBodyRot(yaw);
        d.setYHeadRot(yaw);
        Vec3 face=Vec3.directionFromRotation(0,yaw);
        double alignment=h>.01?Math.max(0,face.dot(delta)/h):0;
        double advance=Math.min(speed,h*.32)*alignment*alignment;
        if(delta.y>Math.max(6,h*.68))advance*=.19;
        if(mode==Mode.LAND)advance=Math.min(advance,goal.subtract(here).horizontalDistance()*.29);
        double vertical=Mth.clamp(delta.y*.14,-.64,.78);
        Vec3 desired=face.scale(advance).add(0,vertical,0);
        Vec3 step=d.getDeltaMovement().lerp(desired,.36);
        // Final swept check catches protrusions and blocks placed since planning.
        if((h<.05 && goal.subtract(here).horizontalDistance()>7) || !room(step.scale(3),1.3)){
            waypoint=null;
            step=room(new Vec3(0,2,0),.1)?new Vec3(0,.57,0):Vec3.ZERO;
            if(++blocked>28){
                if(mode==Mode.CRUISE)beginFlight(Math.toRadians(yaw-90)+d.getRandom().nextDouble()-.5);
                else if(mode==Mode.LAND)cruise();
                blocked=0;
            }
        }else blocked=0;
        d.setDeltaMovement(step);
    }
}

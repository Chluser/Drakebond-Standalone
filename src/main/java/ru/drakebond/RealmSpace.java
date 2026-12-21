package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Collision policy shared by both teleports, temporary summons and aerial movement. */
final class RealmSpace {
    private RealmSpace(){}
    static boolean loaded(Level w,Vec3 p,double half){
        return p.y>=w.getMinBuildHeight()&&p.y<w.getMaxBuildHeight()
                &&w.hasChunksAt(BlockPos.containing(p.x-half,p.y,p.z-half),BlockPos.containing(p.x+half,p.y,p.z+half))
                &&w.getWorldBorder().isWithinBounds(BlockPos.containing(p.x-half,p.y,p.z-half))
                &&w.getWorldBorder().isWithinBounds(BlockPos.containing(p.x+half,p.y,p.z+half));
    }
    static boolean free(Entity x,AABB box,boolean bodies){
        Level w=x.level();
        if(box.minY<w.getMinBuildHeight()||box.maxY>=w.getMaxBuildHeight()
                ||!loaded(w,box.getCenter(),Math.max(box.getXsize(),box.getZsize())*.5+.1)
                ||!w.noCollision(x,box)||w.containsAnyLiquid(box))return false;
        if(bodies&&!w.getEntities(x,box,e->e.isAlive() && !e.isSpectator() && !e.isPassengerOfSameVehicle(x)
                && e instanceof LivingEntity).isEmpty())return false;
        for(var block:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY-.09,box.minZ),
                BlockPos.containing(box.maxX,box.maxY,box.maxZ))){
            var state=w.getBlockState(block);
            if(state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CAMPFIRE)||state.is(Blocks.SOUL_CAMPFIRE)
                    ||state.is(Blocks.POWDER_SNOW)||state.is(Blocks.SWEET_BERRY_BUSH)||state.is(Blocks.CACTUS)
                    ||state.is(BlockTags.FIRE)||state.is(Blocks.NETHER_PORTAL)||state.is(Blocks.END_PORTAL)
                    ||state.is(Blocks.END_GATEWAY)||state.is(Blocks.LAVA))return false;
        }
        return true;
    }
    static boolean stand(LivingEntity x,Vec3 p,boolean flying) {
        AABB box=x.getDimensions(x.getPose()).makeBoundingBox(p).deflate(.001);
        if(!free(x,box,true))return false;
        if(!flying&&!x.level().getBlockCollisions(x,box.move(0,-.17,0)).iterator().hasNext())return false;
        if(x instanceof EndDrake d && d.isVehicle()){
            double reach=d.getScale()+(d.hasGuests()?.66:.39);
            double seat=p.y+d.getPassengersRidingOffset();
            double overhead=d.hasGuests()?3.10:2.03;
            if(!free(d,new AABB(p.x-reach,seat-.1,p.z-reach,p.x+reach,seat+overhead,p.z+reach),true))return false;
        }
        return true;
    }
    static Vec3 floor(Entity x,Vec3 pos,double up,double depth) {
        var top=pos.add(0,up,0);
        if(!loaded(x.level(),top,1))return null;
        HitResult hit=Targeting.clip(x,top,pos.add(0,-depth,0));
        return hit.getType()==HitResult.Type.MISS?null:hit.getLocation().add(0,.035,0);
    }
    static Vec3 behind(EndDrake d,LivingEntity target){
        double gap=Math.max(4,d.getBbWidth()*.5+EndCombat.focus(target).getBbWidth()*.5+1.6);
        for(int angle:new int[]{0,24,-24,49,-49,72,-72}){
            Vec3 dir=Vec3.directionFromRotation(0,target.getYRot()+180+angle);
            Vec3 point=EndCombat.position(EndCombat.focus(target)).add(dir.scale(gap));
            Vec3 pos=floor(d,point,2,3.8);
            if(pos==null && d.isFlying())pos=point.add(0,.7,0);
            if(pos!=null && stand(d,pos,d.isFlying()) && Targeting.clear(d,pos.add(0,d.getEyeHeight(),0),EndCombat.center(target)))return pos;
        }
        return null;
    }
    static Vec3 recall(LivingEntity v,Vec3 home,boolean airborne){
        if(stand(v,home,airborne))return home;
        for(int k=0;k<8;k++){
            double a=k*Math.PI/4;
            Vec3 p=floor(v,home.add(Math.cos(a)*1.25,0,Math.sin(a)*1.25),1.25,1.5);
            if(p!=null&&stand(v,p,false)&&Targeting.clear(v,home.add(0,.7,0),p.add(0,.7,0)))return p;
        }
        return null;
    }
    static void jump(LivingEntity v,Vec3 at,Vec3 aim) {
        Elements.stop(v);
        v.fallDistance=0;
        if(v instanceof ServerPlayer player){
            player.connection.teleport(at.x,at.y,at.z,player.getYRot(),player.getXRot());
        }else if(v instanceof EndDrake d && aim!=null){
            Vec3 delta=aim.subtract(at);
            float yaw=(float)Math.atan2(-delta.x,delta.z)*Mth.RAD_TO_DEG;
            d.moveTo(at.x,at.y,at.z,yaw,0);
            d.yBodyRot=d.yHeadRot=yaw;
            d.setYHeadRot(yaw);
            for(Entity x:d.getPassengers()){
                d.positionRider(x);
                if(x instanceof ServerPlayer p){
                    boolean pilot=d.getControllingPassenger()==p;
                    if(pilot){
                        p.setYHeadRot(yaw);
                        p.connection.send(new ClientboundMoveVehiclePacket(d));
                    }
                    p.connection.teleport(p.getX(),p.getY(),p.getZ(),pilot?yaw:p.getYRot(),pilot?0:p.getXRot());
                    p.connection.resetPosition();
                }
            }
        }else v.teleportTo(at.x,at.y,at.z);
    }
    static boolean route(EndDrake d,Vec3 delta){
        AABB box=d.getBoundingBox().expandTowards(delta).deflate(.03);
        if(d.isVehicle())box=box.expandTowards(0,d.hasGuests()?2.92:1.84,0);
        return loaded(d.level(),box.getCenter(),Math.max(box.getXsize(),box.getZsize())*.5+.05)
                &&box.maxY<d.level().getMaxBuildHeight() && box.minY>d.level().getMinBuildHeight()
                &&!d.level().getBlockCollisions(d,box).iterator().hasNext();
    }
}

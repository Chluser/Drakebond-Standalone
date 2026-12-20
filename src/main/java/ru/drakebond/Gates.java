package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;
import java.util.*;

import static ru.drakebond.GateStaff.tip;

final class Gates {
    static Gates instance;
    private static final int OPEN_TICKS=36, MAX_WAIT=160;
    private static final TicketType<UUID> RECALL=TicketType.create("drakebond_gate",UUID::compareTo,240);
    private final Map<UUID,Call> pending=new HashMap<>();
    private final Map<UUID,Approach> incoming=new HashMap<>();
    Gates(){instance=this;}

    static void track(EndDrake d) {
        if(d.level() instanceof ServerLevel l && Drakebond.pet(d)) DragonIndex.of(l.getServer()).track(d);
    }

    @SubscribeEvent public void onLeave(EntityLeaveLevelEvent e) {
        if(!(e.getEntity() instanceof EndDrake d)||!(e.getLevel() instanceof ServerLevel l))return;
        if(l.getServer().overworld()==null)return;
        var reason=d.getRemovalReason();
        if(reason==Entity.RemovalReason.CHANGED_DIMENSION)return;
        var index=DragonIndex.of(l.getServer());
        if(reason==Entity.RemovalReason.KILLED||reason==Entity.RemovalReason.DISCARDED||!d.isTame())
            index.forget(d);
        else index.track(d);
    }

    @SubscribeEvent public void stopped(ServerStoppedEvent e){pending.clear();incoming.clear();}

    void request(ServerPlayer p, ItemStack staff){
        ServerLevel dest=p.serverLevel();
        var server=dest.getServer();
        if(!p.isAlive()||p.isSpectator()||p.getCooldowns().isOnCooldown(staff.getItem()))return;
        if(p.isPassenger()){tip(p,"dismount");return;}
        p.getCooldowns().addCooldown(staff.getItem(),12);
        var index=DragonIndex.of(server);
        UUID id=GateStaff.linked(staff);
        if(id==null){
            List<UUID> owned=index.ownedBy(p.getUUID());
            if(owned.size()!=1){tip(p,owned.isEmpty()?"missing":"choose");return;}
            id=owned.get(0);
        }
        if(pending.containsKey(id)||pending.values().stream().anyMatch(a->a.user.equals(p.getUUID()))){
            tip(p,"busy");return;
        }
        var dragon=DragonIndex.loaded(server,id);
        if(dragon!=null){
            if(!Drakebond.pet(dragon)||!p.getUUID().equals(dragon.getOwnerUUID())){tip(p,"owner");return;}
            index.track(dragon);
        }
        var ref=index.find(id);
        if(ref==null){tip(p,"missing");return;}
        if(!ref.owner().equals(p.getUUID())){tip(p,"owner");return;}
        if(ref.world().equals(dest.dimension())){tip(p,"here");return;}
        var from=server.getLevel(ref.world());
        if(from==null){tip(p,"offline");return;}
        var job=new Call(id,p,staff,from,ref.chunk());
        pending.put(id,job);
        from.getChunkSource().addRegionTicket(RECALL,ref.chunk(),2,id);
        tip(p,"search");
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        if(!pending.isEmpty())for(var c:new ArrayList<>(pending.values())){
            boolean keep=false;
            try{keep=c.advance(event.getServer());}
            catch(RuntimeException failure){
                com.mojang.logging.LogUtils.getLogger().error("Drakebond gate interrupted for {}",c.id,failure);
                var p=event.getServer().getPlayerList().getPlayer(c.user);
                if(p!=null)tip(p,"blocked");
            }finally{
                if(!keep){
                    pending.remove(c.id);
                    c.from.getChunkSource().removeRegionTicket(RECALL,c.chunk,2,c.id);
                }
            }
        }
        if(!incoming.isEmpty())incoming.entrySet().removeIf(x->{
            var flight=x.getValue();
            if(flight.advance())return false;
            flight.d.goalSelector.removeGoal(flight);
            return true;
        });
    }

    private final class Call {
        final UUID id,user;
        final ResourceKey<Level> target;
        final ItemStack staff;
        final ServerLevel from;
        final ChunkPos chunk;
        int age, stage;
        Vec3 spot,center,start,normal;
        Call(UUID id,ServerPlayer p,ItemStack staff,ServerLevel from,ChunkPos chunk){
            this.id=id;user=p.getUUID();this.staff=staff;this.from=from;this.chunk=chunk;target=p.level().dimension();
        }
        boolean advance(MinecraftServer server){
            ServerPlayer p=server.getPlayerList().getPlayer(user);
            if(p==null||!p.isAlive()||p.isSpectator())return false;
            ServerLevel dest=p.serverLevel();
            if(!dest.dimension().equals(target)||p.isPassenger()||
                    (p.getMainHandItem()!=staff && p.getOffhandItem()!=staff)){
                tip(p,"cancel");return false;
            }
            if(++age>MAX_WAIT){tip(p,"missing");return false;}
            if(dest.getEntity(id)!=null){tip(p,"here");return false;}
            if(!(from.getEntity(id) instanceof EndDrake d)) {
                if(stage!=0){tip(p,"missing");return false;}
                return true; // wait for the source chunk's asynchronous entity load
            }
            if(!Drakebond.pet(d)||!user.equals(d.getOwnerUUID())){tip(p,"owner");return false;}
            if(d.isPassenger()||d.isVehicle()||d.isLeashed()||!d.canChangeDimensions()){
                tip(p,"occupied");return false;
            }
            if(stage==0){
                spot=findGate(dest,d,p);
                if(spot==null){tip(p,"space");return false;}
                start=p.position();
                center=spot.add(0,d.getBbHeight()*.5,0);
                normal=start.subtract(spot).multiply(1,0,1).normalize();
                stage=OPEN_TICKS;
                broadcast(dest,center,normal,d.getBbWidth(),4);
                dest.playSound(null,center.x,center.y,center.z,SoundEvents.BEACON_ACTIVATE,SoundSource.NEUTRAL,2.1f,.68f);
                p.playNotifySound(SoundEvents.RESPAWN_ANCHOR_CHARGE,SoundSource.PLAYERS,.58f,1.04f);
                tip(p,"opening");
                return true;
            }
            if(p.position().distanceToSqr(start)>64){tip(p,"cancel");return false;}
            if(--stage>0)return true;
            if(!safe(dest,d,spot)||!ForgeHooks.onTravelToDimension(d,target)){
                tip(p,"blocked");return false;
            }
            EndDrake arrived=transfer(d,dest,spot,normal);
            if(arrived==null){tip(p,"blocked");return false;}
            track(arrived);
            GateStaff.bind(staff,arrived);
            p.getInventory().setChanged();
            p.containerMenu.broadcastChanges();
            var approach=new Approach(arrived,p);
            arrived.goalSelector.addGoal(0,approach);
            incoming.put(id,approach);
            dest.playSound(null,center.x,center.y,center.z,SoundEvents.ENDERMAN_TELEPORT,SoundSource.NEUTRAL,1.8f,.78f);
            dest.playSound(null,center.x,center.y,center.z,SoundEvents.ENDER_DRAGON_FLAP,SoundSource.NEUTRAL,2.1f,1.12f);
            broadcast(dest,center,normal,arrived.getBbWidth(),5);
            tip(p,"arrived",arrived.getName());
            return false;
        }
    }

    // Mirror Forge's non-player transfer, but validate admission before retiring the source.
    // The destination may reject an entity in EntityJoinLevelEvent. No backup entity is ever respawned.
    private static EndDrake transfer(EndDrake original,ServerLevel dest,Vec3 pos,Vec3 normal){
        if(dest.getEntity(original.getUUID())!=null||original.isRemoved())return null;
        if(!(original.getType().create(dest) instanceof EndDrake copy))return null;
        copy.restoreFrom(original);
        if(!copy.getUUID().equals(original.getUUID())||!Objects.equals(copy.getOwnerUUID(),original.getOwnerUUID()))return null;
        float yaw=(float)Math.toDegrees(Math.atan2(-normal.x,normal.z));
        copy.moveTo(pos.x,pos.y,pos.z,yaw,0);
        copy.setYHeadRot(yaw);copy.setYBodyRot(yaw);
        copy.setTarget(null);copy.setOrderedToSit(false);copy.setInSittingPose(false);
        copy.setDeltaMovement(Vec3.ZERO);copy.setOnGround(false);copy.fallDistance=0;
        copy.setPortalCooldown();
        if(copy.canFly()){copy.setFlying(true);}
        Drakebond.apply(copy,Drakebond.ranks(Drakebond.data(copy)),false);
        copy.setHealth(Math.min(original.getHealth(),copy.getMaxHealth()));
        if(!safe(dest,copy,pos))return null;
        if(!dest.addFreshEntity(copy))return null;
        if(copy.isRemoved() || dest.getEntity(copy.getUUID())!=copy){
            if(!copy.isRemoved())copy.discard();
            return null;
        }
        original.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        return copy;
    }

    private static boolean safe(ServerLevel l,EndDrake d,Vec3 point){
        var box=d.getDimensions(d.getPose()).makeBoundingBox(point).inflate(.16,0,.16);
        if(box.minY<l.getMinBuildHeight()+1||box.maxY>=l.getMaxBuildHeight())return false;
        if(!l.getWorldBorder().isWithinBounds(box.minX,box.minZ)||!l.getWorldBorder().isWithinBounds(box.maxX,box.maxZ))return false;
        if(!l.isLoaded(BlockPos.containing(point))||!l.noCollision(box)||l.containsAnyLiquid(box))return false;
        if(!l.getEntitiesOfClass(LivingEntity.class,box,x->x!=d&&x.isAlive()&&!x.isSpectator()).isEmpty())return false;
        if(!d.canFly()&&!l.getBlockState(BlockPos.containing(point.add(0,-.05,0))).isFaceSturdy(l,
                BlockPos.containing(point.add(0,-.05,0)),net.minecraft.core.Direction.UP))return false;
        return BlockPos.betweenClosedStream(box).noneMatch(b->{
            var state=l.getBlockState(b);
            return state.is(net.minecraft.tags.BlockTags.FIRE)||state.is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)
                    ||state.is(net.minecraft.world.level.block.Blocks.END_PORTAL)||state.is(net.minecraft.world.level.block.Blocks.END_GATEWAY);
        });
    }

    private static Vec3 findGate(ServerLevel l,EndDrake d,ServerPlayer p){
        double yaw=Math.toRadians(p.getYRot());
        int[] heights=d.canFly()?new int[]{4,2,6,1,0,8,-2,-4}:new int[]{0,1,-1,2,-2,3,-3};
        for(int offset=0;offset<=12;offset++)for(int sign:new int[]{1,-1}){
            if(sign<0&&(offset==0||offset==12))continue;
            double a=yaw+sign*offset*Math.PI/12;
            for(int delta:heights){
                double y=Math.floor(p.getY())+delta;
                double dy=y+d.getBbHeight()*.5-p.getY();
                double horizontal=Math.sqrt(400-dy*dy);
                Vec3 pos=new Vec3(p.getX()-Math.sin(a)*horizontal,y,p.getZ()+Math.cos(a)*horizontal);
                if(!safe(l,d,pos))continue;
                if(!Targeting.clear(p,p.getEyePosition(),pos.add(0,d.getBbHeight()*.5,0)))continue;
                boolean pass=true;
                for(int j=1;j<=10;j++){
                    var along=pos.lerp(p.position().add(0,Math.min(1,delta),0),j/13.);
                    if(!l.noCollision(d.getDimensions(d.getPose()).makeBoundingBox(along))){pass=false;break;}
                }
                if(pass)return pos;
            }
        }
        return null;
    }

    static void broadcast(ServerLevel l,Vec3 center,Vec3 normal,float size,int kind){
        var fx=new Sigils.Flash(-1,Art.ARC,1,kind,center,normal.scale(Math.max(2.6,size*.75)));
        for(var p:l.players())if(p.distanceToSqr(center)<80*80&&Sigils.accepts(p))
            Net.CH.send(PacketDistributor.PLAYER.with(()->p),fx);
    }

    private static final class Approach extends Goal {
        final EndDrake d;
        final ServerPlayer owner;
        int elapsed;
        Approach(EndDrake d,ServerPlayer p){
            this.d=d;owner=p;
            setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));
        }
        @Override public boolean canUse(){return true;}
        @Override public boolean canContinueToUse(){return true;}
        boolean advance(){
            if(!Drakebond.pet(d)||owner.isRemoved()||!owner.isAlive()||d.level()!=owner.level()
                    ||d.getTarget()!=null||d.isVehicle()||d.isPassenger()||d.isOrderedToSit()||!d.isTamedFor(owner)||++elapsed>100)return false;
            Vec3 delta=owner.position().subtract(d.position());
            double length=delta.length();
            if(length>48)return false;
            if(length<4.6){
                d.getNavigation().stop();
                d.getLookControl().setLookAt(owner,45,30);
                d.setZza(0);d.setYya(0);d.setXxa(0);
                double drop = d.getY()>owner.getY()+.25 && !d.onGround() ? -.12 : 0;
                d.setDeltaMovement(0,drop,0);d.hasImpulse=true;
                return elapsed<72 && d.getTarget()==null;
            }
            d.getLookControl().setLookAt(owner,45,30);
            if(!d.canFly()){
                if(elapsed%10==1)d.getNavigation().moveTo(owner,1.05);
                return true;
            }
            float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
            d.setYRot(yaw);d.setYBodyRot(yaw);d.setYHeadRot(yaw);
            double rise=Math.min(1.7,(length-4)*.24);
            Vec3 velocity=delta.add(0,rise,0).normalize().scale(Math.min(.64,Math.min(.18+elapsed*.06,(length-3)*.14)));
            if(!d.level().noCollision(d,d.getBoundingBox().move(velocity))){
                d.getNavigation().moveTo(owner,1.15);return false;
            }
            if(!d.isFlying()){d.setFlying(true);}
            d.getNavigation().stop();
            d.setZza(0);d.setYya(0);d.setXxa(0);
            d.setDeltaMovement(velocity);
            d.hasImpulse=true;d.fallDistance=0;
            return true;
        }
    }
}

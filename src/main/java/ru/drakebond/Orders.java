package ru.drakebond;

import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.*;
import java.util.*;

final class Orders extends SavedData {
    private static final String KEY="drakebond_orders";
    private static final TicketType<UUID> TICKET=TicketType.create(KEY,UUID::compareTo,34);
    private final Map<UUID,Plan> plans=new HashMap<>();
    private final Map<UUID,Hunt> running=new HashMap<>();
    private final Map<ServerPlayer,State> sent=new WeakHashMap<>();
    private final Map<ServerPlayer,Long> last=new WeakHashMap<>();
    private static final class Plan {
        final UUID owner;
        int missingDragon,missingTarget;
        final Map<UUID,Spot> targets=new LinkedHashMap<>();
        Plan(UUID owner){this.owner=owner;}
    }
    private record Spot(String world,long chunk,boolean player){}
    private static Spot spot(Entity e){
        return new Spot(e.level().dimension().location().toString(),e.chunkPosition().toLong(),e instanceof Player);
    }
    static Orders of(ServerLevel l){
        return l.getServer().overworld().getDataStorage().computeIfAbsent(Orders::load,Orders::new,KEY);
    }
    private static Orders load(CompoundTag t){
        Orders db=new Orders();
        for(Tag row:t.getList("Orders",Tag.TAG_COMPOUND)){
            CompoundTag c=(CompoundTag)row;
            if(!c.hasUUID("Dragon")||!c.hasUUID("Owner")||!c.hasUUID("Target"))continue;
            Plan plan=db.plans.computeIfAbsent(c.getUUID("Dragon"),k->new Plan(c.getUUID("Owner")));
            plan.targets.put(c.getUUID("Target"),new Spot(c.getString("World"),c.getLong("Chunk"),c.getBoolean("Player")));
        }
        return db;
    }
    @Override public CompoundTag save(CompoundTag tag){
        ListTag list=new ListTag();
        plans.forEach((id,plan)->plan.targets.forEach((uuid,place)->{
            CompoundTag c=new CompoundTag();
            c.putUUID("Dragon",id);c.putUUID("Owner",plan.owner);c.putUUID("Target",uuid);
            c.putString("World",place.world);c.putLong("Chunk",place.chunk);c.putBoolean("Player",place.player);
            list.add(c);
        }));
        tag.put("Orders",list);return tag;
    }
    static ItemStack held(Player p){
        if(p.getMainHandItem().is(GateStaff.STAFF.get()))return p.getMainHandItem();
        if(p.getOffhandItem().is(GateStaff.STAFF.get()))return p.getOffhandItem();
        return ItemStack.EMPTY;
    }
    static boolean candidate(Player p,Entity e,UUID id){
        return e!=null && e!=p && !e.getUUID().equals(id) && e.isAlive() && !e.isSpectator()
            && !e.isInvisibleTo(p) && !e.isInvisible() && !e.isPassengerOfSameVehicle(p)
            && !e.isInvulnerable() && e.isAttackable() && (e.isPickable()||e instanceof LivingEntity)
            && !(e instanceof Player other && other.isCreative());
    }
    static boolean sight(Player p,Entity e){
        return Targeting.clear(p,p.getEyePosition(),e.getBoundingBox().getCenter())
            ||Targeting.clear(p,p.getEyePosition(),e.getEyePosition());
    }
    record Toggle(int entity,boolean clear){}
    record State(UUID dragon,Set<UUID> marks){}
    static void register(){
        Net.CH.registerMessage(6,Toggle.class,(m,b)->{b.writeInt(m.entity);b.writeBoolean(m.clear);},
            b->new Toggle(b.readInt(),b.readBoolean()),(m,s)->{
                var ctx=s.get();var p=ctx.getSender();
                if(p!=null)ctx.enqueueWork(()->of(p.serverLevel()).toggle(p,m));
                ctx.setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        Net.CH.registerMessage(7,State.class,(m,b)->{b.writeUUID(m.dragon);b.writeCollection(m.marks,FriendlyByteBuf::writeUUID);},
            b->new State(b.readUUID(),new HashSet<>(b.readList(FriendlyByteBuf::readUUID))),(m,s)->{
                var ctx=s.get();ctx.enqueueWork(()->Rider.orders=m);ctx.setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static UUID resolve(ServerPlayer p,ItemStack staff){
        UUID id=GateStaff.linked(staff);
        if(id!=null)return id;
        if(p.getVehicle() instanceof EndDrake mount&&mount.isTamedFor(p))return mount.getUUID();
        var ids=DragonIndex.of(p.serverLevel().getServer()).ownedBy(p.getUUID());
        return ids.size()==1?ids.get(0):null;
    }
    private void sync(ServerPlayer p){
        var staff=held(p);
        if(staff.isEmpty()){sent.remove(p);return;}
        var id=resolve(p,staff);
        var plan=plans.get(id);
        Set<UUID> ids=plan!=null&&plan.owner.equals(p.getUUID())?Set.copyOf(plan.targets.keySet()):Set.of();
        var state=new State(id==null?new UUID(0,0):id,ids);
        if(!state.equals(sent.get(p))&&Sigils.accepts(p)){
            Net.CH.send(PacketDistributor.PLAYER.with(()->p),state);sent.put(p,state);
        }
    }
    private void toggle(ServerPlayer p,Toggle m){
        var staff=held(p);var level=p.serverLevel();
        if(staff.isEmpty()||!p.isAlive()||p.isSpectator()||p.isRemoved()||p.containerMenu!=p.inventoryMenu)return;
        long time=level.getServer().getTickCount();
        if(time-last.getOrDefault(p,-99L)<2)return;
        last.put(p,time);
        var id=resolve(p,staff);
        var ref=DragonIndex.of(level.getServer()).find(id);
        if(ref==null||!ref.owner().equals(p.getUUID())){GateStaff.tip(p,"missing");return;}
        var plan=plans.get(id);
        if(plan!=null&&!plan.owner.equals(p.getUUID())){remove(id);plan=null;}
        if(m.clear){
            remove(id);sync(p);GateStaff.tip(p,"cleared");return;
        }
        var e=level.getEntity(m.entity);
        if(e==null||!candidate(p,e,id))return;
        if(plan!=null&&plan.targets.remove(e.getUUID())!=null){
            setDirty();if(plan.targets.isEmpty())remove(id);
            sync(p);GateStaff.tip(p,"unmark",e.getName());return;
        }
        if(!sight(p,e))return;
        if(protectedTarget(p,e)){GateStaff.tip(p,"protected");return;}
        if(plan==null){plan=new Plan(p.getUUID());plans.put(id,plan);}
        if(GateStaff.linked(staff)==null && level.getEntity(id) instanceof EndDrake d && d.isTamedFor(p)){
            GateStaff.bind(staff,d);p.getInventory().setChanged();p.containerMenu.broadcastChanges();
        }
        plan.missingDragon=plan.missingTarget=0;
        plan.targets.put(e.getUUID(),spot(e));setDirty();
        sync(p);GateStaff.tip(p,"mark",e.getName(),plan.targets.size());
        if(level.getEntity(id) instanceof EndDrake d && d.isTamedFor(p))d.setOrderedToSit(false);
    }
    private static boolean protectedTarget(ServerPlayer p,Entity e){
        if(e instanceof Player other&&(!Art.config.hurtOtherPlayers||!p.canHarmPlayer(other)
            ||!p.serverLevel().getServer().isPvpAllowed()||other.isCreative()))return true;
        return !Art.config.friendlyFire&&(p.isAlliedTo(e)||e instanceof OwnableEntity pet&&p.getUUID().equals(pet.getOwnerUUID()));
    }
    private void stop(UUID id){
        var h=running.remove(id);
        if(h!=null){h.d.goalSelector.removeGoal(h);h.release();}
    }
    private void remove(UUID id){stop(id);if(plans.remove(id)!=null)setDirty();}
    static final class Events {
        // Acquire the movement goal before Dragon Mounts can teleport a distant pet to its owner.
        @SubscribeEvent public void beforeAI(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event){
            if(!(event.getEntity() instanceof EndDrake d)||!(d.level() instanceof ServerLevel l)||!Drakebond.pet(d))return;
            var db=of(l);
            if(!db.plans.containsKey(d.getUUID())||db.running.containsKey(d.getUUID()))return;
            if(d.isNoAi()||d.isVehicle()||d.isPassenger()||d.isLeashed()||d.isHatchling())return;
            if(!(d.getOwner() instanceof ServerPlayer))return;
            Gates.track(d);
            db.update(l.getServer(),d.getUUID());
        }
        @SubscribeEvent public void gone(EntityLeaveLevelEvent event){
            var e=event.getEntity();
            if(!(event.getLevel() instanceof ServerLevel l)||l.getServer().overworld()==null)return;
            var db=of(l);
            if(db.plans.isEmpty())return;
            boolean dead=e.getRemovalReason()!=null&&e.getRemovalReason().shouldDestroy();
            UUID id=e.getUUID();
            if(e instanceof EndDrake){if(dead)db.remove(id);else db.stop(id);}
            for(var key:new ArrayList<>(db.plans.keySet())){
                var plan=db.plans.get(key);
                if(!plan.targets.containsKey(id))continue;
                if(dead)plan.targets.remove(id);else plan.targets.put(id,spot(e));
                db.setDirty();
                if(plan.targets.isEmpty())db.remove(key);
            }
        }
        @SubscribeEvent public void tick(TickEvent.ServerTickEvent event){
            if(event.phase!=TickEvent.Phase.END)return;
            var server=event.getServer();var db=of(server.overworld());
            if(server.getTickCount()%5==0){
                for(var p:server.getPlayerList().getPlayers())db.sync(p);
                for(var id:new ArrayList<>(db.plans.keySet()))db.update(server,id);
            }
        }
    }
    private void update(net.minecraft.server.MinecraftServer server,UUID id){
        var plan=plans.get(id);if(plan==null)return;
        var p=server.getPlayerList().getPlayer(plan.owner);
        var ref=DragonIndex.of(server).find(id);
        if(p==null||!p.isAlive()||ref==null||!plan.owner.equals(ref.owner())||ref.world()!=p.level().dimension()){
            stop(id);return;
        }
        var l=p.serverLevel();
        var ent=l.getEntity(id);
        if(ent==null){
            if(plan.missingDragon++<32)ticket(l,ref.chunk(),id);
            stop(id);return;
        }
        plan.missingDragon=0;
        if(!(ent instanceof EndDrake d)||!Drakebond.pet(d)||!d.isTamedFor(p)){remove(id);return;}
        if(d.isPassenger()||d.isVehicle()||d.isNoAi()||d.isLeashed()||d.isHatchling()){stop(id);return;}
        Entity nearest=null;double best=Double.POSITIVE_INFINITY;
        UUID missingId=null;Spot waiting=null;double missing=Double.POSITIVE_INFINITY;
        for(var row:plan.targets.entrySet()){
            var v=l.getEntity(row.getKey());var place=row.getValue();
            if(v==null){
                if(!place.player&&place.world.equals(l.dimension().location().toString())){
                    var chunk=new ChunkPos(place.chunk);
                    double dist=d.distanceToSqr(chunk.getMiddleBlockX(),d.getY(),chunk.getMiddleBlockZ());
                    if(dist<missing){missing=dist;waiting=place;missingId=row.getKey();}
                }
                continue;
            }
            if(!v.isAlive()||v.isSpectator()||v.isInvulnerable()||v==d||v==p||v.isPassengerOfSameVehicle(d)||protectedTarget(p,v))continue;
            var now=spot(v);if(!now.equals(place)){row.setValue(now);setDirty();}
            double dist=d.distanceToSqr(v);
            if(dist<best){nearest=v;best=dist;}
        }
        if(waiting!=null&&missing<best){
            var chunk=new ChunkPos(waiting.chunk);
            ticket(l,chunk,id);
            // Give async loading time. Retire only a confirmed missing entity, never a logged-out player.
            if(l.getChunkSource().hasChunk(chunk.x,chunk.z)&&++plan.missingTarget>160){
                plan.missingTarget=0;
                plan.targets.remove(missingId);setDirty();
                if(plan.targets.isEmpty()){remove(id);return;}
            }
        }else plan.missingTarget=0;
        if(nearest==null){stop(id);return;}
        ticket(l,d.chunkPosition(),id);
        if(!(nearest instanceof Player))ticket(l,nearest.chunkPosition(),id);
        var h=running.get(id);
        if(h==null||h.d!=d){
            stop(id);d.setOrderedToSit(false);d.setInSittingPose(false);
            h=new Hunt(d);running.put(id,h);d.goalSelector.addGoal(-1,h);
        }
        h.target=nearest;
        h.focus();
    }
    private static void ticket(ServerLevel l,ChunkPos pos,UUID id){
        l.getChunkSource().addRegionTicket(TICKET,pos,2,id);
    }
    private static final class Hunt extends Goal {
        final EndDrake d;
        Entity target;
        int nextBite;
        Hunt(EndDrake dragon){
            d=dragon;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));
        }
        @Override public boolean canUse(){return target!=null&&target.isAlive()&&!d.isVehicle()&&!d.isOrderedToSit()&&!d.isLeashed();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        void focus(){if(d.getTarget()!=target)d.setTarget(target instanceof LivingEntity v?v:null);}
        void release(){
            if(!d.isRemoved()){
                if(d.getTarget()==target)d.setTarget(null);
                d.getNavigation().stop();
            }
            target=null;
        }
        @Override public void tick(){
            if(!canUse()||target.level()!=d.level()||!(d.getOwner() instanceof ServerPlayer p)||protectedTarget(p,target))return;
            focus();
            Vec3 eye=d.getEyePosition(),mid=target.getBoundingBox().getCenter(),delta=mid.subtract(eye);
            d.getLookControl().setLookAt(target,55,50);
            double distance=delta.length();
            if(target.getBoundingBox().distanceToSqr(eye)<Math.pow(1.7+d.getBbWidth()*.55,2)&&Targeting.clear(d,eye,mid)){
                d.getNavigation().stop();
                d.setDeltaMovement(d.getDeltaMovement().scale(.45));
                if(d.tickCount>=nextBite){
                    nextBite=d.tickCount+20;
                    d.doHurtTarget(target);
                }
                return;
            }
            if(!d.canFly() || (!d.isFlying() && distance<9 && Math.abs(target.getY()-d.getY())<2)){
                if(d.tickCount%8==0)d.getNavigation().moveTo(target,1.3);
                return;
            }
            Vec3 dir=target.position().subtract(d.position()).add(0,Math.min(5,distance*.15),0).normalize();
            float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
            d.setYRot(yaw);d.setYBodyRot(yaw);d.setYHeadRot(yaw);
            Vec3 move=dir.scale(Math.min(.85,distance*.15));
            if(d.onGround()||!d.level().noCollision(d,d.getBoundingBox().move(move.scale(2)))){
                Vec3 climb=new Vec3(0,.55,0);
                if(d.level().noCollision(d,d.getBoundingBox().move(climb)))move=climb;
                else {if(d.tickCount%8==0)d.getNavigation().moveTo(target,1.3);return;}
            }
            d.getNavigation().stop();
            if(!d.isFlying()){d.setFlying(true);}
            d.setDeltaMovement(move);d.hasImpulse=true;d.fallDistance=0;
        }
    }
}

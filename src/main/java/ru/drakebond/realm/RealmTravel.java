package ru.drakebond.realm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

import java.util.Map;
import java.util.WeakHashMap;

final class RealmTravel {
    private static final String LINK="DrakebondReturn";
    private record Entry(ResourceKey<Level> dimension,BlockPos center){}
    private static final Map<ServerPlayer,Entry> pending=new WeakHashMap<>();
    private RealmTravel(){}

    static void enter(ServerPlayer p,BlockPos center){
        pending.putIfAbsent(p,new Entry(p.level().dimension(),center));
    }

    // One transition even when a player's bounding box touches several tiles.
    // Wait until entity collision processing has finished before changing levels.
    static void endTick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || pending.isEmpty())return;
        var batch=Map.copyOf(pending);
        pending.clear();
        batch.forEach((p,entry)->{
            if(p.getServer()==event.getServer() && p.level().dimension()==entry.dimension
                    && p.isAlive() && !p.isRemoved() && !p.isOnPortalCooldown()
                    && p.blockPosition().closerThan(entry.center,4))cross(p,entry.center);
        });
    }

    private static void fail(ServerPlayer p,String key){
        p.displayClientMessage(Component.translatable("drakebond.realm."+key),true);
        p.setPortalCooldown(30);
    }

    private static void cross(ServerPlayer player,BlockPos center){
        ServerLevel from=player.serverLevel();
        if(!Fountain.loaded(from,center) || !Fountain.validFrame(from,center) || !Fountain.complete(from,center))return;
        if(player.isPassenger() || player.isVehicle()){
            fail(player,"dismount");
            return;
        }
        if(!player.canChangeDimensions()){fail(player,"blocked");return;}
        var server=from.getServer();
        CompoundTag forge=player.getPersistentData();
        CompoundTag kept=forge.getCompound(Player.PERSISTED_NBT_TAG);
        boolean returning=from.dimension()==DragonRealm.KEY;
        ServerLevel to;
        Vec3 pos=null;
        if(returning){
            var link=kept.getCompound(LINK);
            var id=ResourceLocation.tryParse(link.getString("Dimension"));
            to=id==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
            if(to!=null && to!=from && link.contains("Center",net.minecraft.nbt.Tag.TAG_LONG))
                pos=landing(to,BlockPos.of(link.getLong("Center")),player);
            if(pos==null){
                to=server.overworld();
                pos=spawnLanding(to,player);
            }
        }else{
            to=server.getLevel(DragonRealm.KEY);
            if(to==null){fail(player,"missing");return;}
            if(Fountain.prepareReturn(to))pos=landing(to,Fountain.RETURN,player);
        }
        if(pos==null){fail(player,"blocked");return;}
        player.teleportTo(to,pos.x,pos.y,pos.z,returning?player.getYRot():0,returning?0:-7);
        if(player.level()!=to){fail(player,"blocked");return;}
        if(returning)kept.remove(LINK);
        else{
            var link=new CompoundTag();
            link.putString("Dimension",from.dimension().location().toString());
            link.putLong("Center",center.asLong());
            kept.put(LINK,link);
        }
        forge.put(Player.PERSISTED_NBT_TAG,kept);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance=0;
        player.setPortalCooldown(40);
    }

    private static Vec3 landing(ServerLevel world,BlockPos center,ServerPlayer player){
        if(!world.getWorldBorder().isWithinBounds(center))return null;
        if(world.dimension()==DragonRealm.KEY){
            // Face the open canyon instead of spawning behind the fountain pillar.
            Vec3 overlook=floor(world,center.offset(1,1,3),player);
            if(overlook!=null)return overlook;
        }
        // Corners and the ledges beside each crystal are above the solid rim.
        for(BlockPos off:Fountain.FRAME){
            if(off.getY()!=0 || off.equals(BlockPos.ZERO))continue;
            Vec3 at=floor(world,center.offset(off).above(),player);
            if(at!=null)return at;
        }
        for(BlockPos pos:BlockPos.spiralAround(center,7,Direction.EAST,Direction.SOUTH)){
            if(pos.distSqr(center)<13)continue;
            for(int dy:new int[]{0,1,-1,2,-2}){
                Vec3 at=floor(world,pos.above(dy),player);
                if(at!=null)return at;
            }
        }
        return null;
    }

    private static Vec3 spawnLanding(ServerLevel world,ServerPlayer player){
        for(BlockPos pos:BlockPos.spiralAround(world.getSharedSpawnPos(),12,Direction.EAST,Direction.SOUTH)){
            Vec3 at=floor(world,world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos),player);
            if(at!=null)return at;
        }
        return null;
    }

    private static Vec3 floor(ServerLevel world,BlockPos feet,ServerPlayer p){
        if(!world.getWorldBorder().isWithinBounds(feet) || world.isOutsideBuildHeight(feet.above()))return null;
        var below=feet.below();
        var support=world.getBlockState(below);
        if(!support.isFaceSturdy(world,below,Direction.UP) || support.is(Blocks.MAGMA_BLOCK)
                || support.is(Blocks.CACTUS) || support.is(Blocks.CAMPFIRE) || support.is(Blocks.SOUL_CAMPFIRE)
                || !support.getFluidState().isEmpty())return null;
        for(int i=0;i<2;i++){
            var state=world.getBlockState(feet.above(i));
            if(state.is(DragonRealm.PORTAL.get()) || state.is(BlockTags.FIRE) || state.is(Blocks.END_PORTAL)
                    || state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_GATEWAY) || state.is(Blocks.POWDER_SNOW)
                    || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE))return null;
        }
        var spot=Vec3.atBottomCenterOf(feet);
        var box=p.getDimensions(Pose.STANDING).makeBoundingBox(spot);
        if(!world.noCollision(box) || world.containsAnyLiquid(box) ||
                !world.getEntities(p,box,e->e.isAlive() && !e.isSpectator() && e.isPickable()).isEmpty())return null;
        return spot;
    }
}

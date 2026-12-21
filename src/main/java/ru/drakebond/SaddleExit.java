package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.WeakHashMap;

/** Only voluntary dismounts are gated. Death, disconnect and teleports still detach passengers. */
public final class SaddleExit {
    private static final int[] ANGLES = {60, -60, 75, -75, 45, -45, 90, -90, 110, -110, 135, -135};
    private static final Map<ServerPlayer,Integer> nextHint=new WeakHashMap<>();
    private SaddleExit() {}

    static boolean grounded(EndDrake dragon) {
        // A rider's move packets do not reliably carry the mount's onGround flag.
        var support = dragon.getBoundingBox().deflate(.04).move(0, -.10, 0);
        return dragon.isInWater() || dragon.level().getBlockCollisions(dragon, support).iterator().hasNext();
    }

    public static boolean allowed(ServerPlayer player, EndDrake dragon) {
        if (!dragon.isAlive() || !player.isAlive() || !dragon.isTame()) return true;
        boolean airborne = !grounded(dragon);
        if (!airborne && find(dragon, player) != null) return true;
        if (player.tickCount >= nextHint.getOrDefault(player,0)) {
            player.displayClientMessage(Component.translatable(airborne ?
                    "drakebond.mount.land" : "drakebond.mount.blocked"), true);
            nextHint.put(player,player.tickCount+20);
        }
        return false;
    }

    static Vec3 find(EndDrake dragon, LivingEntity rider) {
        var world = dragon.level();
        double radius = Math.max(2.65, dragon.getBbWidth() * .5 + rider.getBbWidth() * .5 + 1.05);
        var body = dragon.getBoundingBox().inflate(.18);
        Vec3 water=null;
        for (int ring = 0; ring < 3; ring++) {
            for (int angle : ANGLES) {
                Vec3 offset = Vec3.directionFromRotation(0, dragon.getYRot() + angle).scale(radius + ring * .9);
                BlockPos feet = BlockPos.containing(dragon.position().add(offset));
                if (!world.hasChunkAt(feet)) continue;
                if(water==null && dragon.isInWater()){
                    // A pilot can disconnect over open water. Prefer dry ground
                    // but keep a clear water surface as an alternative to hovering.
                    for(int dy=2;dy>=-2;dy--){
                        BlockPos surface=feet.above(dy);
                        if(!world.getFluidState(surface.below()).is(FluidTags.WATER)||
                                !world.getFluidState(surface).isEmpty())continue;
                        Vec3 candidate=Vec3.atBottomCenterOf(surface);
                        var box=rider.getDimensions(Pose.STANDING).makeBoundingBox(candidate);
                        if(!body.intersects(box)&&RealmSpace.free(rider,box,true)
                                &&Targeting.clear(dragon,dragon.getEyePosition(),candidate.add(0,1,0)))water=candidate;
                        break;
                    }
                }
                for (int dy : new int[]{0, -1, 1, -2}) {
                    Vec3 pos = DismountHelper.findSafeDismountLocation(rider.getType(), world, feet.above(dy), true);
                    if (pos == null || pos.y < dragon.getY() - 2 || pos.y > dragon.getY() + 1.01) continue;
                    var floor = world.getBlockState(BlockPos.containing(pos.add(0, -.05, 0)));
                    if (floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)
                            || floor.is(Blocks.CACTUS) || floor.is(Blocks.POWDER_SNOW)) continue;
                    var box = rider.getDimensions(Pose.STANDING).makeBoundingBox(pos);
                    if (body.intersects(box) || !world.noCollision(rider, box) || world.containsAnyLiquid(box)) continue;
                    if (!world.getEntities(rider, box, e -> e.isAlive() && !e.isSpectator() && e.isPickable()).isEmpty()) continue;
                    if (Targeting.clear(dragon, dragon.position().add(0, 1.5, 0), pos.add(0, 1, 0))) return pos;
                }
            }
        }
        return water;
    }
}

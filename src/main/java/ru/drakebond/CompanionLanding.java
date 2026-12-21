package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Land after combat or loss of the pilot. Rear passengers never steer. */
final class CompanionLanding extends Goal {
    private final EndDrake dragon;
    private Vec3 landing;
    private int recalc;

    CompanionLanding(EndDrake dragon) {
        this.dragon = dragon;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        if (!dragon.isTame() || dragon.getControllingPassenger()!=null || dragon.isPassenger() || dragon.rushing() || !dragon.isFlying()
                || dragon.onGround() || dragon.isInWater()) return false;
        if(dragon.isVehicle())return true;
        var owner = dragon.getOwner();
        // Leave long-distance teleportation to DragonFollowOwnerGoal.
        return owner == null || owner.isSpectator() || dragon.isOrderedToSit() || dragon.isLeashed()
                || dragon.distanceToSqr(owner) < 32 * 32;
    }

    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() {
        dragon.getNavigation().stop();
        recalc = 0;
    }
    @Override public void stop() { landing = null; }

    @Override public void tick() {
        if (!canUse()) return;
        var owner = dragon.getOwner();
        boolean follow = !dragon.isVehicle() && owner != null && owner.isAlive() && !owner.isSpectator()
                && !dragon.isOrderedToSit() && !dragon.isLeashed();
        Vec3 here = dragon.position();
        Vec3 toward = follow ? owner.position().subtract(here).multiply(1, 0, 1) : Vec3.ZERO;
        double gap = toward.length();
        if (--recalc <= 0) {
            recalc = 8;
            Vec3 home = gap > 6 ? here.add(toward.normalize().scale(gap - 4.5)) : here;
            landing = findFloor(home);
            if (landing == null && gap > 1) landing = findFloor(owner.position().add(0, 2, 0));
            if (follow && !owner.onGround() && landing != null && owner.getY() - landing.y > 8)
                landing = null;
        }

        Vec3 goal = landing != null ? landing : here;
        if (landing == null && follow) {
            Vec3 towardOwner = gap > 5 ? toward.normalize().scale(gap - 4.5) : Vec3.ZERO;
            goal = here.add(towardOwner).with(Direction.Axis.Y, owner.getY() + 1);
        }
        Vec3 delta = goal.subtract(here);
        Vec3 flat = delta.multiply(1, 0, 1);
        double length = flat.length();
        Vec3 step = flat.normalize().scale(Math.min(.50, length * .25));
        // Fly clear of ledges until above the chosen patch. Push gently into the floor
        // on the last tick so collisions actually set onGround and restore walking.
        double dy = Mth.clamp(delta.y * .25, -.44, .35);
        if (landing != null) {
            if (length > 1.5) dy = Math.max(0, dy);
            else if (delta.y < .05) dy = Math.min(dy, -.12);
        }
        if (length > .3) {
            float yaw = (float)Math.toDegrees(Math.atan2(-flat.x, flat.z));
            dragon.setYRot(Mth.approachDegrees(dragon.getYRot(), yaw, 12));
            if (dragon.horizontalCollision && dragon.level().noCollision(dragon, dragon.getBoundingBox().move(0,.5,0)))
                dy = .32;
        }
        dragon.setDeltaMovement(step.x, dy, step.z);
        dragon.fallDistance = 0;
    }

    private Vec3 findFloor(Vec3 center) {
        var world = dragon.level();
        Vec3 water=null;
        for (int i = 0; i <= 16; i++) {
            Vec3 offset = i == 0 ? Vec3.ZERO : new Vec3(0, 0, i <= 8 ? 3 : 6).yRot(i * Mth.PI / 4);
            Vec3 start = center.add(offset).add(0, .4, 0);
            if (!world.hasChunkAt(BlockPos.containing(start))) continue;
            var hit = world.clip(new ClipContext(start, new Vec3(start.x, world.getMinBuildHeight(), start.z),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, dragon));
            if (hit.getType() != HitResult.Type.BLOCK) continue;
            var floor = world.getBlockState(hit.getBlockPos());
            if(dragon.isVehicle() && water==null && floor.getFluidState().is(net.minecraft.tags.FluidTags.WATER)){
                Vec3 pos=hit.getLocation();
                var room=dragon.getBoundingBox().move(pos.subtract(dragon.position())).expandTowards(0,1.9,0);
                if(world.noCollision(dragon,room))water=pos;
            }
            if (!floor.getFluidState().isEmpty() || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CAMPFIRE)
                    || floor.is(Blocks.SOUL_CAMPFIRE) || floor.is(Blocks.CACTUS)) continue;
            Vec3 pos = hit.getLocation();
            var box = dragon.getBoundingBox().move(pos.subtract(dragon.position())).deflate(.01);
            if (dragon.isVehicle())box=box.expandTowards(0,1.9,0);
            if (world.noCollision(dragon, box) && !world.containsAnyLiquid(box)) return pos;
        }
        return water;
    }
}

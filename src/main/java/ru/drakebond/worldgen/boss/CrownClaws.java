package ru.drakebond.worldgen.boss;

import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** The fracture mask is generated with the structure, in clockwise order.
 * Only the basalt hook and its hanging ornament may be broken, never the loot or floor. */
final class CrownClaws {
    private static final int[][][] HOOKS=load();
    static final int INTERVAL=34;
    static int count() { return HOOKS.length; }

    private static int[][][] load() {
        var stream=CrownClaws.class.getResourceAsStream("/assets/drakebond/worldgen/crown_claws.json");
        try (var reader=new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader,int[][][].class);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Cannot read Black Crown claw locations",ex);
        }
    }

    private static BlockPos at(BlockPos anchor,int[] cell) {
        return anchor.offset(cell[0],cell[1],cell[2]);
    }

    static boolean burst(ServerLevel level,BlockPos anchor,int index) {
        int[][] hook=HOOKS[index];
        BlockPos core=at(anchor,hook[0]),tip=at(anchor,hook[hook.length-1]);
        // Never generate missing chunks. Retry this claw when the arena is loaded again.
        for (int[] section:hook) {
            BlockPos center=at(anchor,section);
            if (!level.hasChunksAt(center.offset(-1,-4,-1),center.offset(1,1,1))) return false;
        }
        var state=level.getBlockState(core);
        boolean legacy=state.is(Blocks.POLISHED_BASALT);
        if (!legacy && !state.is(Blocks.LAVA)) return true;
        if (legacy) {
            // R6 through 2.0.2 used a solid core. Only fill an intact original shell.
            for (var face:net.minecraft.core.Direction.values())
                if (!level.getBlockState(core.relative(face)).is(Blocks.POLISHED_BASALT)) return true;
            level.setBlock(core,Blocks.LAVA.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
        // Remove the pendant from the bottom up, before removing its support.
        for (int i=4;i>0;i--) {
            BlockPos pos=tip.below(i);
            var block=level.getBlockState(pos);
            if (i==4 ? block.is(Blocks.LANTERN) || block.is(Blocks.SOUL_LANTERN) : block.is(Blocks.CHAIN))
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
        }
        for (int i=hook.length-1;i>0;i--) {
            BlockPos center=at(anchor,hook[i]);
            for (BlockPos pos:BlockPos.betweenClosed(center.offset(-1,-1,-1),center.offset(1,1,1))) {
                if (!pos.equals(core)) fracture(level,pos);
            }
        }
        for (int i=1;i<=3;i++) fracture(level,core.below(i));
        level.scheduleTick(core,Fluids.LAVA,1);
        level.gameEvent(null,GameEvent.EXPLODE,tip);
        level.playSound(null,tip,SoundEvents.GENERIC_EXPLODE,SoundSource.BLOCKS,5.5f,.64f+.055f*(index%5));
        level.playSound(null,core,SoundEvents.BASALT_BREAK,SoundSource.BLOCKS,4f,.63f);
        Vec3 mouth=Vec3.atCenterOf(core),end=Vec3.atCenterOf(tip);
        for (var player:level.players()) {
            if (player.distanceToSqr(mouth)>112*112) continue;
            level.sendParticles(player,ParticleTypes.EXPLOSION_EMITTER,true,end.x,end.y,end.z,1,0,0,0,0);
            level.sendParticles(player,ParticleTypes.EXPLOSION_EMITTER,true,mouth.x,mouth.y,mouth.z,1,0,0,0,0);
            level.sendParticles(player,new BlockParticleOption(ParticleTypes.BLOCK,Blocks.POLISHED_BASALT.defaultBlockState()),
                    true,end.x,end.y,end.z,64,1.8,1,1.8,.46);
            level.sendParticles(player,ParticleTypes.FLAME,true,mouth.x,mouth.y-1,mouth.z,55,1,.7,1,.42);
            level.sendParticles(player,ParticleTypes.LAVA,true,mouth.x,mouth.y-1,mouth.z,22,.55,.3,.55,.2);
            level.sendParticles(player,ParticleTypes.CAMPFIRE_COSY_SMOKE,true,end.x,end.y,end.z,14,1.3,1,1.3,.04);
        }
        return true;
    }

    private static void fracture(ServerLevel level,BlockPos pos) {
        var state=level.getBlockState(pos);
        if (state.is(Blocks.POLISHED_BASALT) || state.is(Blocks.RED_NETHER_BRICKS))
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
    }
}

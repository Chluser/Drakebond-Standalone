package ru.drakebond.realm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Relative to the block at the foot of the central column, level with the rim. */
final class Fountain {
    static final BlockPos RETURN = new BlockPos(8,5,8);
    static final int CHARGE = 60;
    static final List<BlockPos> FRAME;
    static final List<BlockPos> POOL;
    static final Direction[] SIDES={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    static {
        List<BlockPos> frame=new ArrayList<>(), pool=new ArrayList<>();
        for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++){
            int r2=x*x+z*z;
            // End podium radii 2.5 and 3.5. At Y-1 the squared distance also includes 1.
            if(r2+1<6.25)frame.add(new BlockPos(x,-1,z));
            if(r2>=6.25 && r2<12.25)frame.add(new BlockPos(x,0,z));
            if(r2>0 && r2<6.25)pool.add(new BlockPos(x,0,z));
        }
        for(int h=0;h<4;h++)frame.add(new BlockPos(0,h,0));
        FRAME=List.copyOf(frame);
        POOL=List.copyOf(pool);
    }
    private Fountain(){}

    static BlockPos socket(BlockPos center,Direction side){
        return center.relative(side,3).above();
    }

    static boolean loaded(Level world,BlockPos center){
        return world.hasChunksAt(center.offset(-3,0,-3),center.offset(3,0,3));
    }

    static boolean crystals(Level world,BlockPos center){
        for(Direction side:SIDES){
            BlockPos p=socket(center,side);
            if(!world.getBlockState(p).is(DragonRealm.CRYSTAL.get()) || !world.isEmptyBlock(p.above()))return false;
        }
        return true;
    }

    static boolean frame(Level world,BlockPos center,Block material){
        for(BlockPos off:FRAME)if(!world.getBlockState(center.offset(off)).is(material))return false;
        return true;
    }

    static boolean validFrame(Level world,BlockPos center){
        if(world.dimension()==DragonRealm.KEY)
            return RETURN.equals(center) && frame(world,center,Blocks.BEDROCK);
        return crystals(world,center) && frame(world,center,Blocks.OBSIDIAN);
    }

    static boolean tile(BlockState state,int slot){
        return state.is(DragonRealm.PORTAL.get()) && state.getValue(DragonPortal.SLOT)==slot;
    }

    static boolean complete(Level world,BlockPos center){
        for(int i=0;i<POOL.size();i++)
            if(!tile(world.getBlockState(center.offset(POOL.get(i))),i))return false;
        return true;
    }

    static boolean clear(Level world,BlockPos center){
        for(BlockPos rel:POOL)if(!world.isEmptyBlock(center.offset(rel)))return false;
        return true;
    }

    static void open(ServerLevel level,BlockPos center){
        for(int i=0;i<POOL.size();i++){
            level.setBlock(center.offset(POOL.get(i)),DragonRealm.PORTAL.get().defaultBlockState()
                    .setValue(DragonPortal.SLOT,i),Block.UPDATE_CLIENTS);
        }
        if(!complete(level,center)){
            close(level,center);
            return;
        }
        level.playSound(null,center,SoundEvents.END_PORTAL_SPAWN,SoundSource.BLOCKS,1.3f,1);
        for(BlockPos rel:POOL){
            BlockPos p=center.offset(rel);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,p.getX()+.5,p.getY()+.8,p.getZ()+.5,8,.35,.08,.35,.09);
            level.sendParticles(ParticleTypes.END_ROD,p.getX()+.5,p.getY()+.8,p.getZ()+.5,2,.28,.05,.28,.05);
        }
    }

    static void close(ServerLevel level,BlockPos center){
        for(int i=0;i<POOL.size();i++){
            BlockPos pos=center.offset(POOL.get(i));
            if(tile(level.getBlockState(pos),i))level.removeBlock(pos,false);
        }
    }

    /** The permanent return podium is part of the dimension. Never clear a player's build. */
    static boolean prepareReturn(ServerLevel world){
        world.getChunkAt(RETURN);
        if(complete(world,RETURN) && validFrame(world,RETURN))return true;
        for(BlockPos off:FRAME){
            BlockState s=world.getBlockState(RETURN.offset(off));
            if(!s.isAir() && !s.is(Blocks.BEDROCK) &&
                    !(off.getY()==-1 && (s.is(Blocks.STONE) || s.is(DragonRealm.STONE.get()))))return false;
        }
        for(int i=0;i<POOL.size();i++){
            BlockState s=world.getBlockState(RETURN.offset(POOL.get(i)));
            if(!s.isAir() && !tile(s,i))return false;
        }
        for(BlockPos rel:FRAME)world.setBlock(RETURN.offset(rel),Blocks.BEDROCK.defaultBlockState(),Block.UPDATE_CLIENTS);
        for(Direction side:SIDES){
            BlockPos torch=RETURN.above(2).relative(side);
            if(world.isEmptyBlock(torch))world.setBlock(torch,Blocks.WALL_TORCH.defaultBlockState()
                    .setValue(WallTorchBlock.FACING,side),Block.UPDATE_CLIENTS);
        }
        open(world,RETURN);
        return complete(world,RETURN);
    }
}

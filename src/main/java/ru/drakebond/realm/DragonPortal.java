package ru.drakebond.realm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A separate block/entity type keeps vanilla dragon respawn and credits out of this portal. */
@SuppressWarnings("deprecation")
final class DragonPortal extends BaseEntityBlock {
    static final IntegerProperty SLOT=IntegerProperty.create("cell",0,Fountain.POOL.size()-1);
    private static final VoxelShape OUTLINE=Block.box(0,0,0,16,12,16);

    DragonPortal(){
        super(BlockBehaviour.Properties.copy(Blocks.END_PORTAL).noLootTable().noCollission().noOcclusion());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(SLOT);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState state){return new Surface(p,state);}
    @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos p,CollisionContext ctx){return OUTLINE;}

    static final class Surface extends BlockEntity {
        Surface(BlockPos p,BlockState s){super(DragonRealm.SURFACE.get(),p,s);}
    }

    private static BlockPos center(BlockPos p,BlockState state){
        return p.subtract(Fountain.POOL.get(state.getValue(SLOT)));
    }

    @Override public void onPlace(BlockState state,Level world,BlockPos p,BlockState old,boolean moving){
        if(!world.isClientSide && state.getValue(SLOT)==0)world.scheduleTick(p,this,10);
    }

    @Override public void onRemove(BlockState state,Level world,BlockPos p,BlockState next,boolean moving){
        super.onRemove(state,world,p,next,moving);
        // If a command removed the one validating cell, another surviving cell closes the field.
        if(!world.isClientSide && !next.is(this) && state.getValue(SLOT)==0){
            BlockPos center=center(p,state);
            for(BlockPos off:Fountain.POOL){
                BlockPos other=center.offset(off);
                if(world.hasChunkAt(other) && world.getBlockState(other).is(this)){
                    world.scheduleTick(other,this,1);
                    break;
                }
            }
        }
    }

    @Override public void tick(BlockState state,ServerLevel world,BlockPos p,RandomSource random){
        BlockPos at=center(p,state);
        if(Fountain.loaded(world,at)){
            if(!Fountain.validFrame(world,at) || !Fountain.complete(world,at)){
                Fountain.close(world,at);
                return;
            }
            if(state.getValue(SLOT)!=0)return;
        }
        world.scheduleTick(p,this,10);
    }

    @Override public void animateTick(BlockState state,Level world,BlockPos p,RandomSource rng){
        world.addParticle(ParticleTypes.SMOKE,p.getX()+rng.nextDouble(),p.getY()+.8,p.getZ()+rng.nextDouble(),0,0,0);
    }

    @Override public void entityInside(BlockState s,Level level,BlockPos p,Entity entity){
        if(entity instanceof ServerPlayer player && level==player.level() && player.getY()<p.getY()+.75
                && player.isAlive() && !player.isSpectator() && !player.isOnPortalCooldown())
            RealmTravel.enter(player,center(p,s));
    }
}

package ru.drakebond.realm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

@SuppressWarnings("deprecation")
final class DragonCrystal extends BaseEntityBlock {
    private static final VoxelShape BASE=Block.box(0,0,0,16,3,16);
    private static final VoxelShape OUTLINE=Shapes.or(BASE,Block.box(4,3,4,12,24,12));
    private static final int LIGHT=1, STOP=2;
    private static final DustParticleOptions SPARK=new DustParticleOptions(new Vector3f(.78f,.21f,1),.85f);

    DragonCrystal(){
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f,1200)
                .lightLevel(s->15).sound(SoundType.AMETHYST).noOcclusion().pushReaction(PushReaction.BLOCK));
    }
    @Override public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){return OUTLINE;}
    @Override public VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){return BASE;}
    @Override public boolean canSurvive(BlockState s,LevelReader w,BlockPos pos){
        return w.getBlockState(pos.below()).is(Blocks.OBSIDIAN) && !w.isOutsideBuildHeight(pos.above())
                && w.isEmptyBlock(pos.above());
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        var state=defaultBlockState();
        return state.canSurvive(context.getLevel(),context.getClickedPos()) ? state : null;
    }
    @Override public BlockState updateShape(BlockState s,Direction face,BlockState next,LevelAccessor w,BlockPos p,BlockPos other){
        if(face.getAxis()==Direction.Axis.Y && !canSurvive(s,w,p))return Blocks.AIR.defaultBlockState();
        return super.updateShape(s,face,next,w,p,other);
    }
    @Override public void setPlacedBy(Level w,BlockPos p,BlockState state,LivingEntity user,ItemStack held){
        if(!(w instanceof ServerLevel level))return;
        level.playSound(null,p,SoundEvents.END_PORTAL_FRAME_FILL,SoundSource.BLOCKS,.8f,1.05f);
        if(w.dimension()==DragonRealm.KEY)return;
        for(Direction side:Fountain.SIDES){
            BlockPos center=p.below().relative(side.getOpposite(),3);
            if(!Fountain.loaded(w,center) || !Fountain.crystals(w,center))continue;
            if(user instanceof Player player){
                if(!Fountain.frame(w,center,Blocks.OBSIDIAN))
                    player.displayClientMessage(Component.translatable("drakebond.realm.frame"),true);
                else if(!Fountain.clear(w,center) && !Fountain.complete(w,center))
                    player.displayClientMessage(Component.translatable("drakebond.realm.empty"),true);
            }
        }
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Prism(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return createTickerHelper(type,DragonRealm.PRISM.get(),(w,p,s,be)->be.tick(w,p));
    }

    static final class Prism extends BlockEntity {
        private int progress;
        private long litAt=Long.MIN_VALUE;
        Direction toward;
        Prism(BlockPos p,BlockState state){super(DragonRealm.PRISM.get(),p,state);}
        @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(3,2,3);}

        @Override public boolean triggerEvent(int event,int data){
            if(event!=LIGHT && event!=STOP)return super.triggerEvent(event,data);
            if(level!=null && level.isClientSide){
                litAt=level.getGameTime();
                toward=event==LIGHT?Direction.from3DDataValue(data):null;
            }
            return true;
        }

        float charge(float partial){
            if(toward==null || level==null)return 0;
            float age=level.getGameTime()-litAt+partial;
            return age>=0 && age<Fountain.CHARGE ? age/Fountain.CHARGE : 0;
        }

        private void broadcast(ServerLevel world,BlockPos center,int event){
            for(var side:Fountain.SIDES)
                world.blockEvent(Fountain.socket(center,side),DragonRealm.CRYSTAL.get(),event,side.getOpposite().get3DDataValue());
        }

        private void tick(Level w,BlockPos pos){
            if(w.isClientSide){
                if(w.random.nextInt(3)==0){
                    double angle=w.random.nextDouble()*2*Math.PI;
                    w.addParticle(SPARK,pos.getX()+.5+Math.cos(angle)*.34,pos.getY()+.34+w.random.nextDouble()*1.7,
                            pos.getZ()+.5+Math.sin(angle)*.34,0,.025,0);
                }
                return;
            }
            // Only the north socket can conduct this fountain. Unloaded neighbours
            // never force chunk loads. A partial ritual restarts safely after a reload.
            if(!(w instanceof ServerLevel world) || world.dimension()==DragonRealm.KEY)return;
            if(progress==0 && Math.floorMod(w.getGameTime()+pos.asLong(),10)!=0)return;
            BlockPos center=pos.south(3).below();
            if(!Fountain.loaded(world,center)){progress=0;return;}
            if(!Fountain.crystals(w,center) || !Fountain.clear(w,center) || !Fountain.frame(w,center,Blocks.OBSIDIAN)){
                if(progress>0)broadcast(world,center,STOP);
                progress=0;
                return;
            }
            if(progress++==0)broadcast(world,center,LIGHT);
            if(progress%15==0 && progress<Fountain.CHARGE)
                world.playSound(null,center,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1.15f,.6f+progress/55f);
            if(progress%2==0){
                double a=progress*.245, r=2.15-progress*.027;
                for(int i=0;i<4;i++,a+=Math.PI/2){
                    world.sendParticles(ParticleTypes.REVERSE_PORTAL,center.getX()+.5+r*Math.cos(a),
                            center.getY()+.85+progress*.027,center.getZ()+.5+r*Math.sin(a),3,.085,.12,.085,.045);
                }
            }
            if(progress>=Fountain.CHARGE){
                progress=0;
                Fountain.open(world,center);
            }
        }
    }
}

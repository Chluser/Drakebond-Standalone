package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.*;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class Nest extends Block {
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"drakebond");
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,"drakebond");
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"drakebond");
    public static final RegistryObject<EntityType<EndDrake>> DRAKE=TYPES.register("end_drake",()->EntityType.Builder.of(EndDrake::new,MobCategory.CREATURE).sized(EndDrake.BASE_WIDTH,EndDrake.BASE_HEIGHT).clientTrackingRange(24).updateInterval(3).build("drakebond:end_drake"));
    public static final RegistryObject<Nest> EGG=BLOCKS.register("astral_egg",Nest::new);
    static final RegistryObject<Item> SHELL=ITEMS.register("astral_egg",()->new BlockItem(EGG.get(),new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    static final RegistryObject<Item> SPAWN=ITEMS.register("end_drake_spawn_egg",()->new ForgeSpawnEggItem(DRAKE,0x211c39,0xc98bff,new Item.Properties()));
    public static final IntegerProperty STAGE=IntegerProperty.create("stage",0,3);
    public static final BooleanProperty ACTIVE=BooleanProperty.create("active");
    static void init(IEventBus bus){
        TYPES.register(bus);BLOCKS.register(bus);ITEMS.register(bus);
        // The integrated dragon engine registers attributes for this same stable entity ID.
        bus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS)e.accept(SPAWN.get());
            if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)e.accept(SHELL.get());
        });
        // New vanilla eggs use the breed-aware upstream hatchable block. Saved astral eggs still hatch here.
    }
    private static void convert(PlayerInteractEvent.RightClickBlock e){
        Level l=e.getLevel();
        if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getItemStack().isEmpty()||e.getEntity().isSpectator()||
            !e.getEntity().mayBuild()||!l.mayInteract(e.getEntity(),e.getPos())||!l.getBlockState(e.getPos()).is(Blocks.DRAGON_EGG)
            ||e.getUseBlock()==net.minecraftforge.eventbus.api.Event.Result.DENY)return;
        if(!l.isClientSide)l.setBlockAndUpdate(e.getPos(),active());
        e.setCancellationResult(InteractionResult.sidedSuccess(l.isClientSide));e.setCanceled(true);
    }
    static BlockState active(){return EGG.get().defaultBlockState().setValue(ACTIVE,true);}
    Nest(){
        super(Properties.of().strength(.6f,8).noOcclusion().randomTicks().sound(SoundType.AMETHYST).lightLevel(s->s.getValue(ACTIVE)?4+2*s.getValue(STAGE):0));
        registerDefaultState(stateDefinition.any().setValue(STAGE,0).setValue(ACTIVE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(STAGE,ACTIVE);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return box(2,0,2,14,16,14);}
    @Override public boolean isRandomlyTicking(BlockState s){return s.getValue(ACTIVE);}
    private static void schedule(Level l,BlockPos p){
        if(!l.isClientSide && Pace.hatch()>0 && !l.getBlockTicks().hasScheduledTick(p,EGG.get()))
            l.scheduleTick(p,EGG.get(),Pace.hatch()/4);
    }
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
        if(s.getValue(ACTIVE)&&!l.isClientSide)schedule(l,p);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!l.isClientSide){
            if(!s.getValue(ACTIVE))l.setBlockAndUpdate(p,s.setValue(ACTIVE,true));
            schedule(l,p);
            player.displayClientMessage(Component.translatable("drakebond.hatch",s.getValue(STAGE)+1),true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public void animateTick(BlockState s,Level l,BlockPos p,RandomSource r){
        if(s.getValue(ACTIVE))l.addParticle(ParticleTypes.REVERSE_PORTAL,p.getX()+r.nextDouble(),p.getY()+.8,p.getZ()+r.nextDouble(),0,.07,0);
    }
    @Override public void randomTick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){
        if(Pace.hatch()==0&&r.nextFloat()<.1f)advance(s,l,p);
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource r){
        if(Pace.hatch()==0||!s.getValue(ACTIVE))return;
        advance(s,l,p);
        if(l.getBlockState(p).is(this))schedule(l,p);
    }
    private void advance(BlockState s,ServerLevel l,BlockPos p){
        if(!s.getValue(ACTIVE)||!s.equals(l.getBlockState(p)))return;
        int n=s.getValue(STAGE);
        if(n==3){
            var hatch=DRAKE.get().create(l);
            if(hatch==null)return;
            hatch.setEndBreedForLegacyEgg();hatch.setBaby(true);hatch.moveTo(p.getX()+.5,p.getY()+1,p.getZ()+.5,l.random.nextFloat()*360,0);
            if(!l.noCollision(hatch)||!l.addFreshEntity(hatch))return;
            if(!l.removeBlock(p,false)){hatch.discard();return;}
            hatch.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,hatch.getYRot(),0);
        }else l.setBlockAndUpdate(p,s.setValue(STAGE,n+1));
        l.sendParticles(ParticleTypes.END_ROD,p.getX()+.5,p.getY()+.6,p.getZ()+.5,8+n*5,.25,.35,.25,.04);
        l.playSound(null,p,n==3?SoundEvents.TURTLE_EGG_HATCH:SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1,.75f+n*.19f);
    }
}

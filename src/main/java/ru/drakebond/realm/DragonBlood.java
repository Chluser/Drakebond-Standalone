package ru.drakebond.realm;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidInteractionRegistry;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;
import ru.drakebond.Drakebond;

import java.util.List;
import java.util.function.Consumer;

public final class DragonBlood {
    public static final int FUEL_TICKS=3*16000;
    private static final String ID="dragon_blood", SOLID="solidified_dragon_blood";
    private static final DeferredRegister<FluidType> TYPES=DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES,Drakebond.ID);
    private static final DeferredRegister<Fluid> FLUIDS=DeferredRegister.create(ForgeRegistries.FLUIDS,Drakebond.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Drakebond.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    private static final RegistryObject<FluidType> TYPE=TYPES.register(ID,BloodType::new);
    public static final RegistryObject<FlowingFluid> SOURCE=FLUIDS.register(ID,Source::new);
    public static final RegistryObject<FlowingFluid> FLOW=FLUIDS.register("flowing_"+ID,Flow::new);
    public static final RegistryObject<LiquidBlock> POOL=BLOCKS.register(ID,Pool::new);
    public static final RegistryObject<Block> FROZEN=BLOCKS.register(SOLID,()->new HalfTransparentBlock(
            BlockBehaviour.Properties.copy(Blocks.BLUE_ICE).strength(2.5F,6).requiresCorrectToolForDrops()
                    .noOcclusion().lightLevel(state->3)));
    public static final RegistryObject<Item> BUCKET=ITEMS.register(ID+"_bucket",()->new BucketItem(SOURCE,
            new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET).fireResistant()){
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("drakebond.blood.cooling").withStyle(ChatFormatting.GRAY));
        }
    });
    public static final RegistryObject<Item> FUEL=ITEMS.register(SOLID,()->new BlockItem(FROZEN.get(),new Item.Properties().fireResistant()){
        @Override public int getBurnTime(ItemStack stack,RecipeType<?> recipe){return FUEL_TICKS;}
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("drakebond.blood.fuel").withStyle(ChatFormatting.GOLD));
        }
    });

    private DragonBlood(){}
    static void register(IEventBus bus){
        TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)event.accept(BUCKET.get());
            if(event.getTabKey()==CreativeModeTabs.NATURAL_BLOCKS)event.accept(FUEL.get());
        });
        bus.addListener((FMLCommonSetupEvent event)->event.enqueueWork(()->{
            FluidInteractionRegistry.addInteraction(TYPE.get(),new FluidInteractionRegistry.InteractionInformation(
                    ForgeMod.WATER_TYPE.get(),state->(state.isSource()?Blocks.OBSIDIAN:Blocks.COBBLESTONE).defaultBlockState()));
        }));
    }

    private static final class BloodType extends FluidType {
        BloodType(){
            super(Properties.create().descriptionId("block.drakebond.dragon_blood").temperature(1350)
                    .density(3600).viscosity(7600).lightLevel(12).motionScale(.0023)
                    .canSwim(false).canDrown(false).canExtinguish(false).canHydrate(false)
                    .canConvertToSource(false).fallDistanceModifier(.5F)
                    .pathType(BlockPathTypes.LAVA).adjacentPathType(BlockPathTypes.DANGER_FIRE)
                    .sound(SoundActions.BUCKET_FILL,SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY,SoundEvents.BUCKET_EMPTY_LAVA));
        }
        @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer){consumer.accept(new Appearance());}
        @Override public void setItemMovement(ItemEntity item){
            Vec3 v=item.getDeltaMovement();
            item.setDeltaMovement(v.x*.92,v.y+(v.y<.06?.0005:0),v.z*.92);
        }
        @Override public boolean move(FluidState state,LivingEntity entity,Vec3 input,double gravity){
            double old=entity.getY();
            entity.moveRelative(.018F,input);
            entity.move(MoverType.SELF,entity.getDeltaMovement());
            Vec3 drag=entity.getDeltaMovement().scale(.46);
            if(!entity.isNoGravity())drag=drag.add(0,-gravity/4,0);
            if(entity.horizontalCollision && entity.isFree(drag.x,drag.y+.60-entity.getY()+old,drag.z))
                drag=new Vec3(drag.x,.3,drag.z);
            entity.setDeltaMovement(drag);
            return true;
        }
    }

    private static final class Appearance implements IClientFluidTypeExtensions {
        private static final ResourceLocation STILL=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"block/dragon_blood_still");
        private static final ResourceLocation FLOWING=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"block/dragon_blood_flow");
        @Override public ResourceLocation getStillTexture(){return STILL;}
        @Override public ResourceLocation getFlowingTexture(){return FLOWING;}
        @Override public Vector3f modifyFogColor(Camera camera,float partial,ClientLevel world,int distance,float dark,Vector3f color){
            return new Vector3f(.28F,.009F,.036F);
        }
        @Override public void modifyFogRender(Camera camera,FogRenderer.FogMode mode,float distance,float partial,
                                              float near,float far,FogShape shape){
            RenderSystem.setShaderFogStart(.05F);
            RenderSystem.setShaderFogEnd(camera.getEntity()!=null && camera.getEntity().isSpectator()?12F:1.55F);
        }
    }

    /** Inherit lava's slope search, fire spread, sizzle and popping droplets.
     * Keep an independent fluid identity so the two liquids cannot refill each other. */
    private abstract static class Blood extends LavaFluid {
        @Override public FluidType getFluidType(){return TYPE.get();}
        @Override public Fluid getSource(){return SOURCE.get();}
        @Override public Fluid getFlowing(){return FLOW.get();}
        @Override public boolean isSame(Fluid other){return other instanceof Blood;}
        @Override public Item getBucket(){return BUCKET.get();}
        @Override public boolean canConvertToSource(FluidState state,Level world,BlockPos pos){return false;}
        @Override protected boolean canConvertToSource(Level world){return false;}
        @Override public BlockState createLegacyBlock(FluidState state){
            return POOL.get().defaultBlockState().setValue(LiquidBlock.LEVEL,getLegacyLevel(state));
        }
        @Override public void animateTick(Level level,BlockPos pos,FluidState state,RandomSource rng){
            super.animateTick(level,pos,state,rng);
            if(rng.nextInt(39)!=0 || !level.isEmptyBlock(pos.above()))return;
            double x=pos.getX()+rng.nextDouble(),y=pos.getY()+state.getHeight(level,pos),z=pos.getZ()+rng.nextDouble();
            level.addParticle(ParticleTypes.LAVA,x,y,z,0,.1,0);
            level.addParticle(ParticleTypes.SMALL_FLAME,x,y,z,(rng.nextDouble()-.5)*.11,.1,(rng.nextDouble()-.5)*.11);
        }
    }
    private static final class Source extends Blood {
        @Override public int getAmount(FluidState state){return 8;}
        @Override public boolean isSource(FluidState state){return true;}
    }
    private static final class Flow extends Blood {
        Flow(){registerDefaultState(defaultFluidState().setValue(LEVEL,7));}
        @Override protected void createFluidStateDefinition(StateDefinition.Builder<Fluid,FluidState> builder){
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }
        @Override public int getAmount(FluidState state){return state.getValue(LEVEL);}
        @Override public boolean isSource(FluidState state){return false;}
    }

    private static final class Pool extends LiquidBlock {
        private static final BooleanProperty COOLING=BooleanProperty.create("cooling");
        Pool(){
            super(SOURCE,BlockBehaviour.Properties.copy(Blocks.LAVA).noLootTable()
                    .lightLevel(state->state.getValue(COOLING)?7:12));
            registerDefaultState(defaultBlockState().setValue(COOLING,false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
            super.createBlockStateDefinition(builder);
            builder.add(COOLING);
        }
        @Override public void entityInside(BlockState state,Level world,BlockPos pos,Entity entity){
            if(!world.isClientSide && entity.getY()<pos.getY()+state.getFluidState().getHeight(world,pos))entity.lavaHurt();
        }
        private static boolean cools(Level world,BlockState state){
            return world.dimension()==Level.OVERWORLD && state.getValue(LEVEL)==0;
        }
        @Override public void onPlace(BlockState state,Level world,BlockPos pos,BlockState old,boolean moving){
            super.onPlace(state,world,pos,old,moving);
            if(world instanceof ServerLevel server && cools(world,state) && !state.getValue(COOLING))
                server.scheduleTick(pos,this,1200+server.random.nextInt(3601));
        }
        // Block ticks persist with the chunk and are separate from fluid flow.
        // Only a bucket-sized source can yield fuel. Currents drain normally.
        @Override public void tick(BlockState state,ServerLevel world,BlockPos pos,RandomSource random){
            if(!cools(world,state))return;
            if(!state.getValue(COOLING)){
                world.setBlock(pos,state.setValue(COOLING,true),Block.UPDATE_CLIENTS);
                world.scheduleTick(pos,this,2400+random.nextInt(2401));
                world.sendParticles(ParticleTypes.SMOKE,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,5,.22,.07,.22,.015);
            }else{
                world.setBlockAndUpdate(pos,FROZEN.get().defaultBlockState());
                world.playSound(null,pos,SoundEvents.GLASS_PLACE,SoundSource.BLOCKS,.8F,.65F);
                world.sendParticles(ParticleTypes.CLOUD,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,12,.3,.08,.3,.05);
            }
        }
    }
}

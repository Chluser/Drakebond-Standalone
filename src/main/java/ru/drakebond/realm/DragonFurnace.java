package ru.drakebond.realm;

import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.drakebond.Drakebond;

import java.util.List;

/** A normal three-slot furnace, with two smelting ticks per world tick. */
public final class DragonFurnace extends FurnaceBlock {
    private static final String ID="dragon_furnace";
    private static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS=
            DeferredRegister.create(ForgeRegistries.BLOCKS,Drakebond.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    private static final DeferredRegister<BlockEntityType<?>> TILES=
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,Drakebond.ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS,Drakebond.ID);

    public static final RegistryObject<DragonFurnace> BLOCK=BLOCKS.register(ID,DragonFurnace::new);
    private static final RegistryObject<BlockEntityType<Tile>> TILE=TILES.register(ID,
            ()->BlockEntityType.Builder.of(Tile::new,BLOCK.get()).build(null));
    private static final RegistryObject<RecipeSerializer<Refining>> REFINING=
            SERIALIZERS.register("dragon_smelting",Serializer::new);
    private static final RegistryObject<Item> ITEM=ITEMS.register(ID,()->new BlockItem(BLOCK.get(),
            new Item.Properties().fireResistant().rarity(Rarity.RARE)){
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("drakebond.furnace.speed").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("drakebond.furnace.refine").withStyle(ChatFormatting.GRAY));
        }
    });

    static void register(IEventBus bus){
        // Later tiers have a furnace output, but remain sealed in Survival.
        for(String mineral:List.of("adamant","draconite"))
            ITEMS.register("raw_"+mineral,()->new Item(new Item.Properties()));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TILES.register(bus);
        SERIALIZERS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if(event.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)event.accept(ITEM.get());
        });
    }

    private DragonFurnace(){
        super(BlockBehaviour.Properties.copy(Blocks.FURNACE).lightLevel(state->state.getValue(LIT)?14:0));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Tile(pos,state);}

    @Override protected void openContainer(Level level,BlockPos pos,Player player){
        if(level.getBlockEntity(pos) instanceof Tile tile){
            player.openMenu(tile);
            player.awardStat(Stats.INTERACT_WITH_FURNACE);
        }
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        if(level.isClientSide)return null;
        return createTickerHelper(type,TILE.get(),(w,p,s,tile)->{
            AbstractFurnaceBlockEntity.serverTick(w,p,s,tile);
            // The first step can change LIT. Preserve vanilla fuel use per item,
            // recipe speed (including modded recipes), XP, remainders and output checks.
            if(!tile.isRemoved() && tile.getBlockState().is(this))
                AbstractFurnaceBlockEntity.serverTick(w,p,tile.getBlockState(),tile);
        });
    }
    @Override public void animateTick(BlockState state,Level level,BlockPos pos,RandomSource random){
        super.animateTick(state,level,pos,random);
        if(!state.getValue(LIT) || random.nextInt(3)!=0)return;
        Direction face=state.getValue(FACING);
        double x=pos.getX()+.5+face.getStepX()*.54, z=pos.getZ()+.5+face.getStepZ()*.54;
        double offset=(random.nextDouble()-.5)*.49;
        level.addParticle(ParticleTypes.REVERSE_PORTAL,x+face.getStepZ()*offset,pos.getY()+.29,z+face.getStepX()*offset,
                face.getStepX()*.04,.05,face.getStepZ()*.04);
    }

    static final class Tile extends AbstractFurnaceBlockEntity {
        Tile(BlockPos pos,BlockState state){super(TILE.get(),pos,state,RecipeType.SMELTING);}
        @Override protected Component getDefaultName(){return BLOCK.get().getName();}
        @Override protected AbstractContainerMenu createMenu(int window,Inventory inventory){
            return new FurnaceMenu(window,inventory,this,dataAccess){
                @Override protected boolean canSmelt(ItemStack input){
                    return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING,new Preview(input),level).isPresent();
                }
            };
        }
    }

    // Only the dragon menu's shift-click lookup gets this special preview container.
    private static final class Preview extends SimpleContainer {
        Preview(ItemStack stack){super(stack);}
    }

    private static final class Refining extends SmeltingRecipe {
        Refining(SmeltingRecipe recipe){
            super(recipe.getId(),recipe.getGroup(),recipe.category(),recipe.getIngredients().get(0),
                    recipe.getResultItem(RegistryAccess.EMPTY),recipe.getExperience(),recipe.getCookingTime());
        }
        @Override public boolean matches(Container inventory,Level level){
            return (inventory instanceof Tile || inventory instanceof Preview) && super.matches(inventory,level);
        }
        @Override public boolean isSpecial(){return true;}
        @Override public RecipeSerializer<?> getSerializer(){return REFINING.get();}
        @Override public ItemStack getToastSymbol(){return new ItemStack(ITEM.get());}
    }

    /** Reuse the standard recipe schema and network encoding, including Forge ingredients. */
    private static final class Serializer implements RecipeSerializer<Refining> {
        @Override public Refining fromJson(ResourceLocation id,JsonObject json){
            return new Refining(SMELTING_RECIPE.fromJson(id,json));
        }
        @Override public Refining fromNetwork(ResourceLocation id,FriendlyByteBuf buf){
            return new Refining(SMELTING_RECIPE.fromNetwork(id,buf));
        }
        @Override public void toNetwork(FriendlyByteBuf buf,Refining recipe){SMELTING_RECIPE.toNetwork(buf,recipe);}
    }
}

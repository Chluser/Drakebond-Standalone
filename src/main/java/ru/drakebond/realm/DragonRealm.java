package ru.drakebond.realm;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.drakebond.Drakebond;

import java.util.List;

public final class DragonRealm {
    public static final ResourceKey<Level> KEY=ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"dragon_realm"));
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Drakebond.ID);
    private static final DeferredRegister<BlockEntityType<?>> TILES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,Drakebond.ID);
    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS=
            DeferredRegister.create(Registries.CHUNK_GENERATOR,Drakebond.ID);
    private static final float ROCK_HARDNESS=Blocks.DEEPSLATE.defaultDestroyTime()*13f/10f;
    private static final float BASALT_HARDNESS=Blocks.DEEPSLATE.defaultDestroyTime()*2f;
    public static final RegistryObject<Block> STONE=rock("dragonstone",Blocks.STONE,false,ROCK_HARDNESS);
    public static final RegistryObject<Block> TUFF=rock("ash_tuff",Blocks.TUFF,false,ROCK_HARDNESS);
    public static final RegistryObject<Block> SHALE=rock("lilac_shale",Blocks.DEEPSLATE,true,ROCK_HARDNESS);
    public static final RegistryObject<Block> BASALT=rock("night_basalt",Blocks.BASALT,true,BASALT_HARDNESS);
    static final List<RegistryObject<Block>> ROCKS=List.of(STONE,TUFF,SHALE,BASALT);
    static final java.util.EnumMap<OreBand,List<RegistryObject<Block>>> ORES=oreVariants();

    private static java.util.EnumMap<OreBand,List<RegistryObject<Block>>> oreVariants(){
        var ores=new java.util.EnumMap<OreBand,List<RegistryObject<Block>>>(OreBand.class);
        for(var band:OreBand.values()){
            ores.put(band,ROCKS.stream().map(host->rock(host.getId().getPath()+"_"+band.id+"_ore",
                    Blocks.DIAMOND_ORE,host==SHALE || host==BASALT,
                    2f*(host==BASALT?BASALT_HARDNESS:ROCK_HARDNESS),band)).toList());
        }
        return ores;
    }

    private static RegistryObject<Block> rock(String id,Block analogue,boolean layered,float hardness){
        return rock(id,analogue,layered,hardness,null);
    }

    private static RegistryObject<Block> rock(String id,Block analogue,boolean layered,float hardness,OreBand ore){
        var type=BLOCKS.register(id,()->{
            var properties=BlockBehaviour.Properties.copy(analogue).destroyTime(hardness).requiresCorrectToolForDrops();
            if(ore!=null)return OreHarvest.create(properties,layered,ore);
            return layered?new RotatedPillarBlock(properties):new Block(properties);
        });
        ITEMS.register(id,()->ore==null ? new BlockItem(type.get(),new Item.Properties())
                : OreHarvest.item(type.get(),ore));
        return type;
    }
    public static final RegistryObject<Block> CRYSTAL=BLOCKS.register("dragon_crystal",DragonCrystal::new);
    public static final RegistryObject<Block> PORTAL=BLOCKS.register("dragon_portal",DragonPortal::new);
    static final RegistryObject<BlockEntityType<DragonCrystal.Prism>> PRISM=TILES.register("dragon_crystal",
            ()->BlockEntityType.Builder.of(DragonCrystal.Prism::new,CRYSTAL.get()).build(null));
    static final RegistryObject<BlockEntityType<DragonPortal.Surface>> SURFACE=TILES.register("dragon_portal",
            ()->BlockEntityType.Builder.of(DragonPortal.Surface::new,PORTAL.get()).build(null));

    public static final RegistryObject<Item> HEART=ITEMS.register("dragon_heart",()->new Item(
            new Item.Properties().rarity(Rarity.EPIC).fireResistant().stacksTo(16)){
        @Override public boolean isFoil(ItemStack stack){return true;}
    });
    public static final RegistryObject<Item> CRYSTAL_ITEM=ITEMS.register("dragon_crystal",()->new BlockItem(
            CRYSTAL.get(),new Item.Properties().rarity(Rarity.RARE).fireResistant().stacksTo(16)){
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("drakebond.realm.build").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("drakebond.realm.place").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    });

    private DragonRealm(){}
    public static void register(IEventBus bus){
        GENERATORS.register("dragon_crags",()->CragGenerator.CODEC);
        GENERATORS.register(bus);
        BLOCKS.register(bus);
        TILES.register(bus);
        ITEMS.register(bus);
        MetalGear.register(bus);
        DragonFurnace.register(bus);
        MinecraftForge.EVENT_BUS.addListener(OreHarvest::onBreak);
        MinecraftForge.EVENT_BUS.addListener(OreHarvest::onSpeed);
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if(event.getTabKey()==CreativeModeTabs.INGREDIENTS)event.accept(HEART.get());
            if(event.getTabKey()==CreativeModeTabs.NATURAL_BLOCKS){
                for(var rock:ROCKS)event.accept(rock.get());
                for(var variants:ORES.values())for(var ore:variants)event.accept(ore.get());
            }
            if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)event.accept(CRYSTAL_ITEM.get());
        });
        MinecraftForge.EVENT_BUS.addListener(RealmTravel::endTick);
    }
}

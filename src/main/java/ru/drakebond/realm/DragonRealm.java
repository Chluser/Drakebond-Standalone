package ru.drakebond.realm;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
        BLOCKS.register(bus);
        TILES.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if(event.getTabKey()==CreativeModeTabs.INGREDIENTS)event.accept(HEART.get());
            if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)event.accept(CRYSTAL_ITEM.get());
        });
        MinecraftForge.EVENT_BUS.addListener(RealmTravel::endTick);
    }
}

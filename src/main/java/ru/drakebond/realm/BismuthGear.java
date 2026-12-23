package ru.drakebond.realm;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.drakebond.Drakebond;

final class BismuthGear {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    private static final RegistryObject<Item> RAW=ITEMS.register("raw_bismuth",()->new Item(new Item.Properties()));
    private static final RegistryObject<Item> INGOT=ITEMS.register("bismuth_ingot",()->new Item(new Item.Properties()));
    private static final Tier TOOLS=TierSortingRegistry.registerTier(
            new ForgeTier(4,retained(Tiers.DIAMOND.getUses()),boosted(Tiers.DIAMOND.getSpeed()),
                    Tiers.DIAMOND.getAttackDamageBonus(),Tiers.DIAMOND.getEnchantmentValue(),
                    BlockTags.create(id("needs_bismuth_tool")),BismuthGear::repair),
            id("bismuth"),List.of(Tiers.NETHERITE),List.of());
    private static final RegistryObject<Item> SWORD=ITEMS.register("bismuth_sword",()->
            new SwordItem(TOOLS,weaponExtra(3),-2f,new Item.Properties()));
    private static final RegistryObject<Item> AXE=ITEMS.register("bismuth_axe",()->
            new AxeItem(TOOLS,weaponExtra(5),-3f,new Item.Properties()));
    private static final RegistryObject<Item> PICK=ITEMS.register("bismuth_pickaxe",()->
            new PickaxeItem(TOOLS,1,-2f,new Item.Properties()));
    private static final RegistryObject<Item> SHOVEL=ITEMS.register("bismuth_shovel",()->
            new ShovelItem(TOOLS,2f,-3f,new Item.Properties()));
    private static final RegistryObject<Item> HOE=ITEMS.register("bismuth_hoe",()->
            new HoeItem(TOOLS,-3,0,new Item.Properties()));
    private static final List<RegistryObject<Item>> SUIT=java.util.Arrays.stream(ArmorItem.Type.values())
            .<RegistryObject<Item>>map(slot->ITEMS.register("bismuth_"+slot.getName(),()->new Plate(slot))).toList();

    private BismuthGear(){}
    private static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath(Drakebond.ID,key);}
    private static Ingredient repair(){return Ingredient.of(INGOT.get());}

    static void register(IEventBus bus){
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.INGREDIENTS){
                e.accept(RAW.get());
                e.accept(INGOT.get());
            }
            if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)
                for(var item:List.of(PICK,SHOVEL,AXE,HOE))e.accept(item.get());
            if(e.getTabKey()==CreativeModeTabs.COMBAT){
                e.accept(SWORD.get());
                e.accept(AXE.get());
                for(var piece:SUIT)e.accept(piece.get());
            }
        });
    }

    // Round per item, before summing equipment bonuses. For a positive integer,
    // keeping 90% rounded up is exactly the same as removing its whole tenths.
    private static int retained(int value){return value-value/10;}
    private static int boosted(float value){return (int)Math.ceil(value*1.2);}

    // Round the displayed hit including the player's base point and the tier,
    // then supply only the extra damage expected by SwordItem and AxeItem.
    private static int weaponExtra(int diamondExtra){
        int base=1+(int)TOOLS.getAttackDamageBonus();
        return boosted(base+diamondExtra)-base;
    }

    private enum Metal implements ArmorMaterial {
        BISMUTH;
        @Override public int getDurabilityForType(ArmorItem.Type type){
            return retained(ArmorMaterials.DIAMOND.getDurabilityForType(type));
        }
        @Override public int getDefenseForType(ArmorItem.Type type){
            return retained(ArmorMaterials.DIAMOND.getDefenseForType(type));
        }
        @Override public float getToughness(){return (float)Math.ceil(ArmorMaterials.DIAMOND.getToughness()*.9);}
        @Override public float getKnockbackResistance(){return 0;}
        @Override public int getEnchantmentValue(){return ArmorMaterials.DIAMOND.getEnchantmentValue();}
        @Override public SoundEvent getEquipSound(){return ArmorMaterials.IRON.getEquipSound();}
        @Override public Ingredient getRepairIngredient(){return repair();}
        @Override public String getName(){return "drakebond:bismuth";}
    }

    private static final class Plate extends ArmorItem {
        Plate(Type type){super(Metal.BISMUTH,type,new Item.Properties());}
        @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String type){
            return "minecraft:textures/atlas/blocks.png";
        }
        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
            consumer.accept(BismuthArmorRenderer.INSTANCE);
        }
    }
}

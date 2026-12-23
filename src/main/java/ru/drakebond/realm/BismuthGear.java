package ru.drakebond.realm;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
            new ForgeTier(4,(int)Math.round(Tiers.DIAMOND.getUses()*.9),Tiers.DIAMOND.getSpeed()*1.2f,
                    Tiers.DIAMOND.getAttackDamageBonus(),Tiers.DIAMOND.getEnchantmentValue(),
                    BlockTags.create(id("needs_bismuth_tool")),BismuthGear::repair),
            id("bismuth"),List.of(Tiers.NETHERITE),List.of());
    private static final RegistryObject<Item> SWORD=ITEMS.register("bismuth_sword",Blade::new);
    private static final RegistryObject<Item> AXE=ITEMS.register("bismuth_axe",()->
            new AxeItem(TOOLS,(float)weaponBonus(5)-TOOLS.getAttackDamageBonus(),-3f,new Item.Properties()));
    private static final RegistryObject<Item> PICK=ITEMS.register("bismuth_pickaxe",()->
            new PickaxeItem(TOOLS,1,-2.8f,new Item.Properties()));
    private static final RegistryObject<Item> SHOVEL=ITEMS.register("bismuth_shovel",()->
            new ShovelItem(TOOLS,1.5f,-3f,new Item.Properties()));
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

    // The total shown for a player includes one base point. Scale the total first.
    private static double weaponBonus(int diamondExtra){
        return (1+Tiers.DIAMOND.getAttackDamageBonus()+diamondExtra)*1.2-1;
    }

    private static Multimap<Attribute,AttributeModifier> adjust(Multimap<Attribute,AttributeModifier> original,
                                                                Attribute stat,double amount){
        var result=ImmutableMultimap.<Attribute,AttributeModifier>builder();
        original.forEach((key,value)->result.put(key,key==stat?
                new AttributeModifier(value.getId(),value.getName(),amount,value.getOperation()):value));
        return result.build();
    }

    private static final class Blade extends SwordItem {
        private final Multimap<Attribute,AttributeModifier> modifiers;
        Blade(){
            super(TOOLS,3,-2.4f,new Item.Properties());
            // SwordItem's constructor takes an integer extra, but the bonus here is fractional.
            modifiers=adjust(super.getDefaultAttributeModifiers(EquipmentSlot.MAINHAND),Attributes.ATTACK_DAMAGE,weaponBonus(3));
        }
        @Override public float getDamage(){return (float)weaponBonus(3);}
        @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot){
            return slot==EquipmentSlot.MAINHAND?modifiers:super.getDefaultAttributeModifiers(slot);
        }
    }

    private enum Metal implements ArmorMaterial {
        BISMUTH;
        @Override public int getDurabilityForType(ArmorItem.Type type){
            return (int)Math.round(ArmorMaterials.DIAMOND.getDurabilityForType(type)*.9);
        }
        double protection(ArmorItem.Type type){return ArmorMaterials.DIAMOND.getDefenseForType(type)*.9;}
        @Override public int getDefenseForType(ArmorItem.Type type){return (int)Math.round(protection(type));}
        @Override public float getToughness(){return ArmorMaterials.DIAMOND.getToughness()*.9f;}
        @Override public float getKnockbackResistance(){return 0;}
        @Override public int getEnchantmentValue(){return ArmorMaterials.DIAMOND.getEnchantmentValue();}
        @Override public SoundEvent getEquipSound(){return ArmorMaterials.IRON.getEquipSound();}
        @Override public Ingredient getRepairIngredient(){return repair();}
        @Override public String getName(){return "drakebond:bismuth";}
    }

    private static final class Plate extends ArmorItem {
        private final Multimap<Attribute,AttributeModifier> modifiers;
        Plate(Type type){
            super(Metal.BISMUTH,type,new Item.Properties());
            // Keep the 10% reduction per piece even though ArmorMaterial reports whole points.
            modifiers=adjust(super.getDefaultAttributeModifiers(type.getSlot()),Attributes.ARMOR,Metal.BISMUTH.protection(type));
        }
        @Override public Multimap<Attribute,AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot){
            return slot==getEquipmentSlot()?modifiers:super.getDefaultAttributeModifiers(slot);
        }
        @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String type){
            return "minecraft:textures/atlas/blocks.png";
        }
        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
            consumer.accept(BismuthArmorRenderer.INSTANCE);
        }
    }
}

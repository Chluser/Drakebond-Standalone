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

/** All sets share the same crafting, repair and atlas conventions. */
final class MetalGear implements ArmorMaterial {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Drakebond.ID);
    static final MetalGear BISMUTH=new MetalGear("bismuth",Tiers.NETHERITE,4);
    static final MetalGear TUNGSTEN=new MetalGear("tungsten",BISMUTH.tier,5);
    static final MetalGear ADAMANT=new MetalGear("adamant",TUNGSTEN.tier,6);
    static final MetalGear DRACONITE=new MetalGear("draconite",ADAMANT.tier,7);

    private final String metal;
    private final int rank;
    private final Tier tier;
    private final RegistryObject<Item> raw, ingot, sword, axe, pick, shovel, hoe;
    private final List<RegistryObject<Item>> suit;

    private MetalGear(String metal,Tier previous,int rank){
        this.metal=metal;
        this.rank=rank;
        raw=ITEMS.register("raw_"+metal,()->new Item(new Item.Properties()));
        ingot=metal.equals("adamant")?raw:ITEMS.register(metal+"_ingot",()->new Item(new Item.Properties()));
        tier=TierSortingRegistry.registerTier(new ForgeTier(rank,
                scale(retained(Tiers.DIAMOND.getUses())),scale(boosted(Tiers.DIAMOND.getSpeed())),
                scale((int)Tiers.DIAMOND.getAttackDamageBonus()),getEnchantmentValue(),
                BlockTags.create(id("needs_"+metal+"_tool")),this::getRepairIngredient),
                id(metal),List.of(previous),List.of());

        sword=ITEMS.register(metal+"_sword",()->
                new SwordItem(tier,damage(boosted(7)),speed(2),new Item.Properties()));
        axe=ITEMS.register(metal+"_axe",()->
                new AxeItem(tier,damage(boosted(9)),speed(1),new Item.Properties()));
        pick=ITEMS.register(metal+"_pickaxe",()->
                new PickaxeItem(tier,damage(5),speed(2),new Item.Properties()));
        shovel=ITEMS.register(metal+"_shovel",()->
                new ShovelItem(tier,damage(6),speed(1),new Item.Properties()));
        hoe=ITEMS.register(metal+"_hoe",()->
                new HoeItem(tier,damage(1),speed(4),new Item.Properties()));
        suit=java.util.Arrays.stream(ArmorItem.Type.values())
                .<RegistryObject<Item>>map(slot->ITEMS.register(metal+"_"+slot.getName(),()->new Plate(this,slot))).toList();
    }

    private static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath(Drakebond.ID,key);}

    static void register(IEventBus bus){
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            BISMUTH.populate(event);
            TUNGSTEN.populate(event);
            ADAMANT.populate(event);
            DRACONITE.populate(event);
        });
    }

    private void populate(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.INGREDIENTS){
            e.accept(raw.get());
            if(ingot!=raw)e.accept(ingot.get());
        }
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)
            for(var item:List.of(pick,shovel,axe,hoe))e.accept(item.get());
        if(e.getTabKey()==CreativeModeTabs.COMBAT){
            e.accept(sword.get());
            e.accept(axe.get());
            for(var piece:suit)e.accept(piece.get());
        }
    }

    private static int retained(int value){return value-value/10;}
    private static int boosted(float value){return (int)Math.ceil(value*1.2);}
    // Round at each step so bonuses apply to the previous set's displayed values.
    private int scale(int bismuth){
        if(rank==4)return bismuth;
        int tungsten=boosted(bismuth);
        if(rank==5)return tungsten;
        int adamant=(tungsten*13+9)/10;
        return rank==6?adamant:(adamant*3+1)/2;
    }

    // Scale the totals the player sees before subtracting player and tier bonuses.
    private int damage(int total){return scale(total)-1-(int)tier.getAttackDamageBonus();}
    private float speed(int total){return scale(total)-4;}

    @Override public int getDurabilityForType(ArmorItem.Type type){
        return scale(retained(ArmorMaterials.DIAMOND.getDurabilityForType(type)));
    }
    @Override public int getDefenseForType(ArmorItem.Type type){
        return scale(retained(ArmorMaterials.DIAMOND.getDefenseForType(type)));
    }
    @Override public float getToughness(){return scale((int)Math.ceil(ArmorMaterials.DIAMOND.getToughness()*.9));}
    @Override public float getKnockbackResistance(){return 0;}
    @Override public int getEnchantmentValue(){return scale(ArmorMaterials.DIAMOND.getEnchantmentValue());}
    @Override public SoundEvent getEquipSound(){return ArmorMaterials.IRON.getEquipSound();}
    @Override public Ingredient getRepairIngredient(){return Ingredient.of(ingot.get());}
    @Override public String getName(){return Drakebond.ID+":"+metal;}

    private static final class Plate extends ArmorItem {
        Plate(MetalGear gear,Type type){super(gear,type,new Item.Properties());}
        @Override public String getArmorTexture(ItemStack stack,Entity entity,EquipmentSlot slot,String type){
            return "minecraft:textures/atlas/blocks.png";
        }
        @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
            consumer.accept(MetalArmorRenderer.INSTANCE);
        }
    }
}

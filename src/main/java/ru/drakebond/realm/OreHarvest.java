package ru.drakebond.realm;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.List;

final class OreHarvest {
    private OreHarvest(){}

    static BlockItem item(Block block,OreBand band){
        return new BlockItem(block,new Item.Properties()){
            @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
                String key=switch(band){
                    case BISMUTH -> "netherite";
                    case ADAMANT -> "tungsten";
                    case TUNGSTEN -> "bismuth";
                    default -> "locked";
                };
                lines.add(Component.translatable("drakebond.ore."+key)
                        .withStyle(key.equals("locked")?ChatFormatting.RED:ChatFormatting.GRAY));
                if(band!=OreBand.BISMUTH)
                    lines.add(Component.translatable("drakebond.ore.furnace").withStyle(ChatFormatting.DARK_AQUA));
            }
        };
    }

    // Predict the server restriction on the client so weak picks do not show false cracks.
    static void onSpeed(PlayerEvent.BreakSpeed event){
        if(event.getEntity().isCreative())return;
        var band=bandOf(event.getState());
        if(band!=null && !suitable(band,event.getState(),event.getEntity().getMainHandItem()))
            event.setNewSpeed(0);
    }

    private static final class Materials {
        static final java.util.Map<Block,OreBand> INDEX=new java.util.IdentityHashMap<>();
        static {
            DragonRealm.ORES.forEach((band,variants)->variants.forEach(v->INDEX.put(v.get(),band)));
        }
    }

    private static OreBand bandOf(BlockState state){return Materials.INDEX.get(state.getBlock());}

    @SuppressWarnings("deprecation")
    static boolean suitable(OreBand band,BlockState state,ItemStack tool){
        if(band==OreBand.ADAMANT)return tool!=null && MetalGear.TUNGSTEN.isPick(tool);
        if(band==OreBand.TUNGSTEN)return tool!=null && MetalGear.BISMUTH.isPick(tool);
        if(band!=OreBand.BISMUTH)return false;
        if(tool==null || tool.isEmpty() || !tool.isCorrectToolForDrops(state))return false;
        if(tool.getItem() instanceof TieredItem item){
            var tier=item.getTier();
            if(TierSortingRegistry.isTierSorted(tier)){
                var tiers=TierSortingRegistry.getSortedTiers();
                int netherite=tiers.indexOf(Tiers.NETHERITE);
                return netherite>=0 && tiers.indexOf(tier)>=netherite;
            }
            return tier.getLevel()>=Tiers.NETHERITE.getLevel();
        }
        // Multi-tools may implement the Forge harvest check without extending TieredItem.
        return tool.canPerformAction(ToolActions.PICKAXE_DIG);
    }

    static void onBreak(BlockEvent.BreakEvent event){
        var player=event.getPlayer();
        if(player==null || player.isCreative())return;
        var state=event.getState();
        var band=bandOf(state);
        if(band!=null && !suitable(band,state,player.getMainHandItem()))event.setCanceled(true);
    }

    @SuppressWarnings("deprecation")
    static Block create(BlockBehaviour.Properties properties,boolean layered,OreBand ore){
        if(ore==OreBand.DRACONITE){
            properties.strength(-1,3600000).pushReaction(PushReaction.BLOCK).noLootTable();
            return layered?new RotatedPillarBlock(properties):new Block(properties);
        }
        // Gate direct loot queries as well, including explosions and machines with no tool.
        if(layered)return new RotatedPillarBlock(properties){
            @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder loot){
                return suitable(ore,state,loot.getOptionalParameter(LootContextParams.TOOL))?super.getDrops(state,loot):List.of();
            }
        };
        return new Block(properties){
            @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder loot){
                return suitable(ore,state,loot.getOptionalParameter(LootContextParams.TOOL))?super.getDrops(state,loot):List.of();
            }
        };
    }
}

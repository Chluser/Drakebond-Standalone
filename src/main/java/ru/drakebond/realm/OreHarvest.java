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
                boolean open=band==OreBand.BISMUTH;
                lines.add(Component.translatable(open?"drakebond.ore.netherite":"drakebond.ore.locked")
                        .withStyle(open?ChatFormatting.GRAY:ChatFormatting.RED));
            }
        };
    }

    // Predict the server restriction on the client so weak picks do not show false cracks.
    static void onSpeed(PlayerEvent.BreakSpeed event){
        if(event.getEntity().isCreative() || !event.getState().is(net.minecraftforge.common.Tags.Blocks.NEEDS_NETHERITE_TOOL))return;
        for(var block:DragonRealm.ORES.get(OreBand.BISMUTH)){
            if(event.getState().is(block.get()) && !suitable(event.getState(),event.getEntity().getMainHandItem())){
                event.setNewSpeed(0);
                return;
            }
        }
    }

    @SuppressWarnings("deprecation")
    static boolean suitable(BlockState state,ItemStack tool){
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
        for(var entry:DragonRealm.ORES.entrySet()){
            for(var variant:entry.getValue())if(state.is(variant.get())){
                if(entry.getKey()!=OreBand.BISMUTH || !suitable(state,player.getMainHandItem()))
                    event.setCanceled(true);
                return;
            }
        }
    }

    @SuppressWarnings("deprecation")
    static Block create(BlockBehaviour.Properties properties,boolean layered,OreBand ore){
        if(ore!=OreBand.BISMUTH){
            properties.strength(-1,3600000).pushReaction(PushReaction.BLOCK).noLootTable();
            return layered?new RotatedPillarBlock(properties):new Block(properties);
        }
        // Gate direct loot queries as well, including explosions and machines with no tool.
        if(layered)return new RotatedPillarBlock(properties){
            @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder loot){
                return suitable(state,loot.getOptionalParameter(LootContextParams.TOOL))?super.getDrops(state,loot):List.of();
            }
        };
        return new Block(properties){
            @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder loot){
                return suitable(state,loot.getOptionalParameter(LootContextParams.TOOL))?super.getDrops(state,loot):List.of();
            }
        };
    }
}

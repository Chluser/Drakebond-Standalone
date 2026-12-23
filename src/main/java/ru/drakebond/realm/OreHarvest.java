package ru.drakebond.realm;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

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
}

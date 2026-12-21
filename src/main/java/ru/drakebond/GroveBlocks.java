package ru.drakebond;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.eventbus.api.IEventBus;

final class GroveBlocks {
    private GroveBlocks(){}
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Drakebond.ID);
    static final RegistryObject<Block> HEART=BLOCKS.register("tree_heart",()->new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(SoundType.WOOD)
                    .lightLevel(s->11).pushReaction(PushReaction.BLOCK).noLootTable()));
    static final RegistryObject<Block> GREEN=foliage("life_leaves",MapColor.PLANT,3);
    static final RegistryObject<Block> FRUIT=foliage("sunfruit_leaves",MapColor.PLANT,10);
    static final RegistryObject<Block> AMBER=foliage("fading_leaves",MapColor.COLOR_ORANGE,0);
    static final RegistryObject<Block> ROT=foliage("rotten_leaves",MapColor.COLOR_BROWN,0);
    private static RegistryObject<Block> foliage(String key,MapColor color,int light){
        return BLOCKS.register(key,()->new Block(BlockBehaviour.Properties.of().mapColor(color)
                .strength(.22f).sound(SoundType.AZALEA_LEAVES).noOcclusion().noLootTable()
                .isSuffocating((s,l,p)->false).isViewBlocking((s,l,p)->false)
                .lightLevel(s->light).pushReaction(PushReaction.DESTROY)));
    }
    static void register(IEventBus bus){BLOCKS.register(bus);}
}

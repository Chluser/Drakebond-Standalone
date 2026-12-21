package ru.drakebond;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

import java.io.File;
import java.util.Arrays;
import java.util.UUID;

/** Exercise the production save codec offline. An optional file is opened read-only. */
public final class GroveSaveCheck {
    private static void check(CompoundTag snapshot) {
        CompoundTag copy=LifeTree.load(snapshot).save(new CompoundTag());
        ListTag before=snapshot.getList("Trees",Tag.TAG_COMPOUND);
        ListTag after=copy.getList("Trees",Tag.TAG_COMPOUND);
        if(before.isEmpty()||before.size()!=after.size())throw new AssertionError("Tree count");
        for(Tag item:before) {
            CompoundTag old=((CompoundTag)item).copy();
            CompoundTag saved=after.stream().map(t->(CompoundTag)t)
                    .filter(t->t.getLong("Root")==old.getLong("Root")).findFirst().orElseThrow().copy();
            // The set of completed blocks has no iteration order.
            long[] a=old.getLongArray("Built"),b=saved.getLongArray("Built");
            Arrays.sort(a);Arrays.sort(b);
            old.remove("Built");saved.remove("Built");
            if(!Arrays.equals(a,b)||!saved.equals(old))throw new AssertionError("Growth, harvest or decay state changed");
        }
    }
    public static void main(String[] args) throws Exception {
        CompoundTag snapshot=new CompoundTag();
        ListTag trees=new ListTag();
        snapshot.put("Trees",trees);
        for(int i=0;i<3;i++){
            CompoundTag t=new CompoundTag();
            var root=new BlockPos(-17+i*33,64,15);
            t.putLong("Root",root.asLong());t.putUUID("Dragon",UUID.randomUUID());t.putUUID("Owner",UUID.randomUUID());
            t.putInt("Rank",i+1);t.putLong("Start",1041);t.putLong("End",1041+ElementRules.duration(Art.TREE,i+1));
            t.putInt("Next",i==0?1:120);t.putInt("Harvests",i);t.putBoolean("Spent",i==2);
            t.putLongArray("Built",new long[]{root.asLong(),root.above().asLong()});
            t.putLongArray("Leaves",new long[]{root.above(4).east(3).asLong(),root.above(4).west().asLong()});
            trees.add(t);
        }
        check(snapshot);
        if(args.length!=0)check(NbtIo.readCompressed(new File(args[0])).getCompound("data"));
        System.out.println("PASS tree persistence at growth, harvest and decay"+(args.length==0?"":" and in a recorded save"));
    }
}

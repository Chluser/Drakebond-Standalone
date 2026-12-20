package ru.drakebond;

import ru.drakebond.legacy.dragon.TameableDragon;
import ru.drakebond.legacy.dragon.breed.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The stable Alpha 1 entity id now runs the integrated Dragon Mounts engine. */
public final class EndDrake extends TameableDragon {
    public EndDrake(EntityType<? extends EndDrake> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }
    void setEndBreedForLegacyEgg() {
        var breed = BreedRegistry.registry(level().registryAccess()).get(DragonBreed.BuiltIn.END);
        if (breed != null) setBreed(breed);
    }
    @Override public void readAdditionalSaveData(CompoundTag original) {
        boolean legacy = !original.contains(NBT_BREED, 8)
            && (original.contains("Harness") || original.contains("Clutches") || original.contains("GrowthDuration"));
        CompoundTag tag = original;
        if (legacy) {
            tag = original.copy();
            tag.putString(NBT_BREED, "drakebond:end");
            tag.putBoolean("Saddle", tag.getBoolean("Harness"));
            tag.putInt("ReproCount", Math.max(0, tag.getInt("Clutches")));
            int ticks=tag.getInt("Age"), previous=tag.getInt("GrowthDuration");
            if (ticks < 0 && previous > 0) tag.putInt("Age", Math.round(Math.max(-1f,ticks/(float)previous)*BASE_GROWTH_TIME));
        }
        super.readAdditionalSaveData(tag);
        if (legacy && tag.contains("Health",99))
            setHealth(net.minecraft.util.Mth.clamp(tag.getFloat("Health"),0F,getMaxHealth()));
    }
}

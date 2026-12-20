package ru.drakebond;

import ru.drakebond.legacy.dragon.TameableDragon;
import ru.drakebond.legacy.dragon.breed.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The stable Alpha 1 entity id now runs the integrated Dragon Mounts engine. */
public final class EndDrake extends TameableDragon {
    private static final EntityDataAccessor<Long> STRIKE =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> FLYING =
        SynchedEntityData.defineId(EndDrake.class, EntityDataSerializers.BOOLEAN);
    final CompanionCombat combat = new CompanionCombat(this);

    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new CompanionCombat.Defend(this));
        goalSelector.addGoal(4, new CompanionLanding(this));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STRIKE, 0L);
        entityData.define(FLYING, false);
    }

    @Override public void setFlying(boolean flying) {
        super.setFlying(flying);
        if (isServer()) entityData.set(FLYING, flying);
    }

    @Override public boolean shouldFly() {
        // A low pursuit may never cross the usual height threshold on a remote client.
        if (!isServer() && isTame() && !isVehicle()) return entityData.get(FLYING);
        return super.shouldFly();
    }

    void showStrike(DragonStrike strike) {
        entityData.set(STRIKE, strike == null ? 0L : strike.encode(level().getGameTime()));
    }

    public DragonStrike.Frame strikeFrame(float partial) {
        return DragonStrike.frame(entityData.get(STRIKE), level().getGameTime(), partial);
    }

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

package ru.drakebond.legacy.mixins.client;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forge 47 falls back to comparing physical key codes even for disjoint
 * contexts. Rider routes a usable slot and attack/use/pick exclusively.
 * Keep actual collisions between skills and all other controls visible. */
@Mixin(KeyMapping.class)
public abstract class MountedControlsMixin {
    @Inject(method="same",at=@At("RETURN"),cancellable=true,require=0)
    private void drakebond_checkMountedKeys(KeyMapping other,CallbackInfoReturnable<Boolean> result) {
        if(!result.getReturnValueZ())return;
        String a=((KeyMapping)(Object)this).getName(),b=other.getName();
        if(drakebond_exclusive(a,b)||drakebond_exclusive(b,a))result.setReturnValue(false);
    }
    @Unique
    private static boolean drakebond_exclusive(String slot,String action){
        return (slot.equals("key.drakebond.slot_1")||slot.equals("key.drakebond.slot_2")||slot.equals("key.drakebond.slot_3"))
                && (action.equals("key.attack")||action.equals("key.use")||action.equals("key.pickItem"));
    }
}

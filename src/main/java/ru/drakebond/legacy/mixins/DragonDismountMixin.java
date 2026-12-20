package ru.drakebond.legacy.mixins;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.drakebond.EndDrake;
import ru.drakebond.SaddleExit;

@Mixin(Player.class)
public abstract class DragonDismountMixin {
    @Inject(method = "wantsToStopRiding", at = @At("RETURN"), cancellable = true)
    private void drakebond_checkLanding(CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && (Object)this instanceof ServerPlayer player
                && player.getVehicle() instanceof EndDrake dragon && !SaddleExit.allowed(player, dragon))
            result.setReturnValue(false);
    }
}

package ru.drakebond.legacy.client;

import ru.drakebond.legacy.dragon.TameableDragon;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * A heavily hardcoded class to display a message after the dismount controls display when a player mounts a dragon.
 * {@link MountControlsMessenger#sendControlsMessage()} is called from a dragon when the LocalPlayer mounts.
 * Messages include information about flight controls, such as how to ascend/descend.
 * A hardcoded design was decided as an expanded functionality doesn't really make any sense for the
 * direction of the mod, and would instead be wasted resources.
 */
public class MountControlsMessenger
{
    private static int delay = 0;

    public static void sendControlsMessage()
    {
        // the length the initial "dismount" message is displayed for, in ticks.
        // Our message displays after 60 ticks (after the dismount message.)
        // taken from Gui#setOverlayMessage.
        delay = 60;
    }

    public static void tick()
    {
        if (delay > 0)
        {
            var player = Minecraft.getInstance().player;
            if (player == null || !(player.getVehicle() instanceof TameableDragon dragon))
            {
                delay = 0;
                return;
            }

            --delay;

            if (delay==0 && dragon.getControllingPassenger()!=player)
                player.displayClientMessage(Component.translatable("drakebond.mount.passenger"), true);
            else if (delay == 0)
                player.displayClientMessage(Component.translatable("mount.dragon.vertical_controls",
                        Minecraft.getInstance().options.keyJump.getTranslatedKeyMessage(),
                        KeyMappings.FLIGHT_DESCENT_KEY.getTranslatedKeyMessage()), true);
        }
    }
}

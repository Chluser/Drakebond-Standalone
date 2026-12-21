package ru.drakebond.legacy.client;

import ru.drakebond.legacy.DMLConfig;
import ru.drakebond.legacy.dragon.TameableDragon;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import java.util.UUID;

public class MountCameraManager
{
    private static CameraType previousPerspective = CameraType.FIRST_PERSON;
    private static UUID localMount;
    private static boolean switched;

    // A vanilla passenger-list update detaches and reattaches all the riders.
    // Compare the local vehicle after the packet, once per client tick.
    public static void tick()
    {
        var mc=Minecraft.getInstance();
        UUID now=mc.player!=null && mc.player.getVehicle() instanceof TameableDragon mount?mount.getUUID():null;
        if(java.util.Objects.equals(now,localMount))return;
        release();
        if(now==null)return;
        localMount=now;
        if(DMLConfig.thirdPersonOnMount()){
            previousPerspective=mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            switched=true;
        }
        MountControlsMessenger.sendControlsMessage();
    }

    public static void release()
    {
        if(switched)Minecraft.getInstance().options.setCameraType(previousPerspective);
        switched=false;
        localMount=null;
    }

    public static void setMountCameraAngles(Camera camera)
    {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof TameableDragon && !mc.options.getCameraType().isFirstPerson())
        {
            var offsets = DMLConfig.getCameraPerspectiveOffset(mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK);
            camera.move(0, offsets[1].get(), offsets[2].get());
            camera.move(-camera.getMaxZoom(offsets[0].get()), 0, 0); // do distance calcs AFTER our new position is set
        }
    }
}

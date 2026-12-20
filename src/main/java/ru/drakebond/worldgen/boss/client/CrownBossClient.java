package ru.drakebond.worldgen.boss.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.drakebond.worldgen.boss.CrownBossRegistry;

@Mod.EventBusSubscriber(modid="drakebond", bus=Mod.EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class CrownBossClient {
    private CrownBossClient() {}

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CrownBossRegistry.MOTHER.get(), CrownMotherRenderer::new);
    }
}

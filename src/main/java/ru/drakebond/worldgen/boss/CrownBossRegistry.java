package ru.drakebond.worldgen.boss;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.drakebond.Drakebond;

public final class CrownBossRegistry {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Drakebond.ID);
    public static final RegistryObject<SoundEvent> AWAKENING = SOUNDS.register("entity.crown_mother.awakening",
            () -> SoundEvent.createFixedRangeEvent(ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"entity.crown_mother.awakening"),80));
    public static final RegistryObject<SoundEvent> CROWN_OF_ASH = SOUNDS.register("music.crown_of_ash",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"music.crown_of_ash")));
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Drakebond.ID);
    public static final RegistryObject<EntityType<CrownMotherEntity>> MOTHER = ENTITIES.register("crown_mother",
            () -> EntityType.Builder.<CrownMotherEntity>of(CrownMotherEntity::new, MobCategory.MONSTER)
                    .sized(4.125f, 4.125f).clientTrackingRange(12).updateInterval(1)
                    .build("drakebond:crown_mother"));

    private CrownBossRegistry() {}

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(CrownBossRegistry::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(MOTHER.get(), CrownMotherEntity.attributes().build());
    }
}

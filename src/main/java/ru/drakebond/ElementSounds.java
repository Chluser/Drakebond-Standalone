package ru.drakebond;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.HashMap;
import java.util.Map;

/** Short original, mono positional cues. Impact layers are played at the point of contact. */
final class ElementSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Drakebond.ID);
    private static final Map<Integer,RegistryObject<SoundEvent>> voices=new HashMap<>();
    private ElementSounds() {}
    static void register(IEventBus bus) {
        for(int i=Art.FIRE;i<Art.COUNT;i++){
            if(i==Art.CARGO)continue;
            String name="skill."+Art.KEYS[i];
            voices.put(i,SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Drakebond.ID,name))));
        }
        SOUNDS.register(bus);
    }
    static void cast(EndDrake d,int art,Vec3 pos) {
        var voice=voices.get(art);
        if(voice!=null&&!d.isSilent())d.level().playSound(null,pos.x,pos.y,pos.z,voice.get(),SoundSource.NEUTRAL,
                1.15f,.98f+d.getRandom().nextFloat()*.04f);
    }
}

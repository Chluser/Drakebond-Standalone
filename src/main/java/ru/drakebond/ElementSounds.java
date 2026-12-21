package ru.drakebond;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.HashMap;
import java.util.Map;

/** Cast at the source, fracture and impact at contact. All cues are mono positional sounds. */
final class ElementSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Drakebond.ID);
    private static final Map<String,RegistryObject<SoundEvent>> voices=new HashMap<>();
    private ElementSounds() {}
    static void register(IEventBus bus) {
        for(int i=0;i<Art.COUNT;i++)if(i!=Art.CARGO)register(Art.KEYS[i]);
        for(String cue:new String[]{"ice_hit","ice_tap","shatter","fire_hit","bite","water_hit","decay","wood_hit","ritual","arcane_hit",
                "ghost_hit","soul_break","magma_hit","chain_snap","thunder_hit","gale_hit","warp_hit","void_break"})register(cue);
        SOUNDS.register(bus);
    }
    private static void register(String key){
        String name="skill."+key;
        voices.put(key,SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(Drakebond.ID,name))));
    }
    static void cast(EndDrake d,int art,Vec3 pos) {
        if(!d.isSilent())play(d.level(),Art.KEYS[art],pos,1.04f,1);
    }
    static void play(Level level,String key,Vec3 pos,float volume,float pitch){
        if(level.isClientSide)return;
        var cue=voices.get(key).get();
        level.playSound(null,pos.x,pos.y,pos.z,cue,SoundSource.NEUTRAL,volume,
                pitch*(.967f+level.random.nextFloat()*.066f));
    }
}

package ru.drakebond.worldgen.boss.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.drakebond.Drakebond;
import ru.drakebond.worldgen.boss.CrownBossRegistry;
import ru.drakebond.worldgen.boss.CrownMotherEntity;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** A single local, non-positional music stream, even if several Mothers are tracked. */
@Mod.EventBusSubscriber(modid=Drakebond.ID, value=Dist.CLIENT)
public final class CrownBattleMusic {
    // The level owns tracked bosses. Don't scan every loaded entity outside the dungeon.
    private static final Set<CrownMotherEntity> mothers=Collections.newSetFromMap(new WeakHashMap<>());
    private static Theme theme;
    private static int checkIn;

    private CrownBattleMusic() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof CrownMotherEntity mother && event.getLevel().isClientSide)
            mothers.add(mother);
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof CrownMotherEntity mother && event.getLevel().isClientSide)
            mothers.remove(mother);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getInstance();
        if (theme!=null && theme.world!=mc.level) reset(mc);
        if (theme==null && mothers.isEmpty()) return;
        if (mc.level==null || mc.player==null || mc.isPaused() || --checkIn>0) return;
        checkIn=4;
        if (mc.options.getSoundSourceVolume(SoundSource.MUSIC)<=0 ||
                mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0) {
            if (theme!=null) reset(mc);
            return;
        }

        // A resource reload can stop the channel without stopping the encounter.
        var sounds=mc.getSoundManager();
        if (theme!=null && (theme.isStopped() || !sounds.isActive(theme))) theme=null;
        boolean fighting=false;
        for (var mother : mothers) {
            if (mother.activeEncounter() && mother.validVictim(mc.player)) {
                fighting=true;
                break;
            }
        }
        if (theme!=null) {
            theme.fighting=fighting;
        } else if (fighting) {
            mc.getMusicManager().stopPlaying();
            theme=new Theme(mc.level);
            sounds.play(theme);
            if (!sounds.isActive(theme)) {
                theme=null;
                checkIn=40;
            }
        }
    }

    @SubscribeEvent
    public static void vanillaMusic(PlaySoundEvent event) {
        var sound=event.getSound();
        if (theme!=null && !theme.isStopped() && sound!=null && sound.getSource()==SoundSource.MUSIC
                && sound.getLocation().getNamespace().equals("minecraft")) event.setSound(null);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        mothers.clear();
        reset(Minecraft.getInstance());
    }

    private static void reset(Minecraft mc) {
        if (theme!=null) mc.getSoundManager().stop(theme);
        theme=null;
        checkIn=0;
    }

    private static final class Theme extends AbstractTickableSoundInstance {
        private final ClientLevel world;
        private boolean fighting=true;
        private float fade;

        Theme(ClientLevel world) {
            super(CrownBossRegistry.CROWN_OF_ASH.get(),SoundSource.MUSIC,SoundInstance.createUnseededRandom());
            this.world=world;
            relative=true;
            attenuation=Attenuation.NONE;
            looping=true;
            volume=.012f;
        }

        @Override public void tick() {
            // Let the roar lead. A brief trip over the boundary reverses the fade in place.
            fade=Mth.approach(fade,fighting ? 1f : 0f,fighting ? 1f/52 : 1f/34);
            volume=.39f*fade*fade*(3-2*fade);
            if (!fighting && fade<=0) stop();
        }
    }
}

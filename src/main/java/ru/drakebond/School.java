package ru.drakebond;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import java.util.Arrays;

import static ru.drakebond.Art.*;

/** The seven positions belong to the save. Only the server chooses the spells behind them. */
enum School {
    CLASSIC("classic", new int[]{BLAST, ARC, ROAR, FIRE, FROST, GRACE}, 0,1,2,3,4,5),
    EMBER("fire", new int[]{FIRE, FANG, TRAIL, MANTLE, METEOR, PHOENIX}, 3,0,1,2,4,5),
    RIME("ice", new int[]{FROST, LANCE, PRISON, SHELL, BLIZZARD, ZERO}, 4,0,1,2,3,5),
    TIDE("water", new int[]{JET, VORTEX, WAVE, CLEANSE, DOME, DEPTHS}, 3,1,0,5,2,4),
    GROVE("forest", new int[]{ROOTS, SPORES, GRACE, GUARDS, THORNS, TREE}, 2,3,5,1,0,4),
    GHOST("ghost", new int[]{LEECH, VEIL, DREAD, DOUBLE, ECHO, ARMY}, 3,4,2,0,1,5),
    NETHER("nether", new int[]{BLAST, ERUPT, CHAINS, WITHER, BASTION, RIFT}, 0,4,2,3,5,1),
    AETHER("aether", new int[]{BOLT, BLADE, ROAR, DASH, DIVE, TEMPEST}, 1,3,2,4,0,5),
    END("end", new int[]{ARC, BLINK, MIASMA, GRAVITY, SEAL, COLLAPSE}, 1,3,0,2,4,5);

    private static final School[] ALL = values();
    final String key;
    private final int[] arts, legacy;

    School(String key, int[] arts, int... legacy) {
        this.key = key;
        this.arts = Arrays.copyOf(arts,N);
        this.arts[CARGO] = CARGO;
        this.legacy = legacy;
    }

    static School of(EndDrake dragon) {
        if (dragon.getBreed() == null) return CLASSIC;
        ResourceLocation id = dragon.getBreed().id(dragon.level().registryAccess());
        if (id == null || !Drakebond.ID.equals(id.getNamespace())) return CLASSIC;
        return switch (id.getPath()) {
            case "fire" -> EMBER;
            case "ice" -> RIME;
            case "water" -> TIDE;
            case "forest" -> GROVE;
            case "ghost" -> GHOST;
            case "nether" -> NETHER;
            case "aether" -> AETHER;
            case "end" -> END;
            default -> CLASSIC;
        };
    }

    static School byId(int id) { return id>=0 && id<ALL.length ? ALL[id] : CLASSIC; }
    int spell(int page) { return page<0 || page>=N ? -1 : arts[page]; }
    int index(int spell) {
        for (int i=0; i<N; i++) if (arts[i]==spell) return i;
        return -1;
    }

    void migrate(CompoundTag data) {
        if (data.getString("School").equals(key)) return;
        // A legacy purchase maps one-to-one, including equipped slots. Keep cargo and its
        // inventory in place. Never reinterpret the same save twice after a reload.
        if ((!data.contains("School", Tag.TAG_STRING) || CLASSIC.key.equals(data.getString("School")))
                && this != CLASSIC && data.contains("Levels",Tag.TAG_INT_ARRAY)) {
            int[] old = Rules.abilityRanks(data.getIntArray("Levels"));
            int[] next = old.clone();
            int first = data.getInt("Primary"), second = data.getInt("Secondary");
            var snapshot = new CompoundTag();
            snapshot.putIntArray("Levels",old);
            snapshot.putInt("Primary",first);
            snapshot.putInt("Secondary",second);
            data.put("BeforeSchools",snapshot);
            for (int i=0; i<CARGO; i++) {
                int prev=legacy[i];
                next[i]=old[prev];
                if (first==prev+1) data.putInt("Primary",i+1);
                if (second==prev+1) data.putInt("Secondary",i+1);
                String oldCd=Sigils.CD[prev];
                if (data.contains(oldCd)) data.putLong(Sigils.CD[arts[i]],data.getLong(oldCd));
            }
            data.putIntArray("Levels",next);
        }
        data.putString("School",key);
        data.putInt("Revision",data.getInt("Revision")+1);
    }
}

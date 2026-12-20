package ru.drakebond;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** World-wide lookup. No entity snapshot is stored here or inside a staff. */
final class DragonIndex extends SavedData {
    record Entry(UUID owner, ResourceKey<Level> world, ChunkPos chunk) {}
    private final Map<UUID, Entry> locations = new HashMap<>();

    static DragonIndex of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DragonIndex::load, DragonIndex::new, "drakebond_dragons");
    }

    private static DragonIndex load(CompoundTag tag) {
        DragonIndex index = new DragonIndex();
        for (var value : tag.getList("Locations", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)value;
            var id = ResourceLocation.tryParse(row.getString("Dimension"));
            if (id == null || !row.hasUUID("Dragon") || !row.hasUUID("Owner")) continue;
            index.locations.put(row.getUUID("Dragon"), new Entry(row.getUUID("Owner"),
                    ResourceKey.create(Registries.DIMENSION, id), new ChunkPos(row.getLong("Chunk"))));
        }
        return index;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        ListTag rows = new ListTag();
        locations.forEach((uuid, entry) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("Dragon", uuid);
            row.putUUID("Owner", entry.owner());
            row.putString("Dimension", entry.world().location().toString());
            row.putLong("Chunk", entry.chunk().toLong());
            rows.add(row);
        });
        tag.put("Locations", rows);
        return tag;
    }

    void track(EndDrake dragon) {
        if (!dragon.isTame() || dragon.getOwnerUUID() == null) return;
        var last = locations.get(dragon.getUUID());
        if (last != null && last.world() == dragon.level().dimension()
                && last.owner().equals(dragon.getOwnerUUID()) && last.chunk().equals(dragon.chunkPosition())) return;
        locations.put(dragon.getUUID(), new Entry(dragon.getOwnerUUID(), dragon.level().dimension(), dragon.chunkPosition()));
        setDirty();
    }

    void forget(EndDrake dragon) {
        var old = locations.get(dragon.getUUID());
        if (old != null && old.world() == dragon.level().dimension()) {
            locations.remove(dragon.getUUID());
            setDirty();
        }
    }

    Entry find(UUID id) { return locations.get(id); }

    List<UUID> ownedBy(UUID owner) {
        return locations.entrySet().stream().filter(e -> owner.equals(e.getValue().owner()))
                .map(Map.Entry::getKey).limit(2).toList();
    }

    static EndDrake loaded(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof EndDrake d && !d.isRemoved()) return d;
        }
        return null;
    }
}

package ru.drakebond.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Shares the same candidate function with chunk generation, /locate and the throwable locator. */
final class CrownPlacement extends RandomSpreadStructurePlacement {
    static final Codec<CrownPlacement> CODEC = RecordCodecBuilder.create(instance ->
            placementCodec(instance).and(Codec.intRange(32, 4096).fieldOf("spacing")
                    .forGetter(CrownPlacement::spacing)).apply(instance, CrownPlacement::new));

    private CrownPlacement(Vec3i offset, FrequencyReductionMethod reduction, float frequency, int salt,
                           Optional<ExclusionZone> exclusion, int spacing) {
        super(offset, reduction, frequency, salt, exclusion, spacing, spacing - 1, RandomSpreadType.LINEAR);
    }

    @Override public StructurePlacementType<?> type() {
        return CrownWorldgen.PLACEMENT.get();
    }

    @Override public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
        return Grid.candidate(seed, salt(), spacing(), chunkX, chunkZ);
    }

    static final class Grid {
        private Grid() {}

        static ChunkPos candidate(long seed, int salt, int size, int chunkX, int chunkZ) {
            int col = Math.floorDiv(chunkX, size);
            int row = Math.floorDiv(chunkZ, size);
            long phase = RandomSupport.mixStafford13(seed ^ salt);
            // Shift whole rows together so the minimum horizontal gap stays exactly one cell.
            // Staggering adjacent rows allows each site to vary in Z. At size 500 even the
            // closest diagonal has dx >= 200 and dz >= 470, so its length exceeds 500.
            int dx = Math.floorMod(phase, size) + (row & 1) * (size / 2) + jitter(phase ^ row, size / 20);
            int margin = size / 32;
            // Keep the doorway one chunk north of the start inside the same cell.
            int dz = 1 + margin + Math.floorMod(phase >>> 32, size - 2 * margin - 1)
                    + jitter(phase ^ ChunkPos.asLong(col, row), margin);
            return new ChunkPos(col * size + Math.floorMod(dx, size), row * size + dz);
        }

        private static int jitter(long key, int radius) {
            return Math.floorMod(RandomSupport.mixStafford13(key), 2 * radius + 1) - radius;
        }
    }
}

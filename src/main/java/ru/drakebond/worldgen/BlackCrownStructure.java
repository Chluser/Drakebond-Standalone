package ru.drakebond.worldgen;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The locate point is centered at the threshold, not in the final arena. */
public final class BlackCrownStructure extends Structure {
    public static final Codec<BlackCrownStructure> CODEC = simpleCodec(BlackCrownStructure::new);

    public BlackCrownStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return CrownWorldgen.CROWN.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        // Vanilla only scans starts within eight chunks when decorating a chunk.
        // Our arena stretches south of the entrance: offset the entrance one
        // full chunk north so the far wall is +8, not +9. Keep locate_offset in sync.
        int z = chunk.getMiddleBlockZ() - 16;
        // Inspect only a few heights at structure starts. Generation does not load neighboring chunks.
        int[][] samples = {{0,-25},{0,0},{-29,9},{29,9},{-23,42},{0,44},{23,42},
                {0,70},{-33,90},{33,90},{-29,119},{29,119},{0,137}};
        int[] heights = new int[samples.length];
        int sea = context.chunkGenerator().getSeaLevel();
        int waterRisk = 0;
        for (int i = 0; i < heights.length; i++) {
            heights[i] = context.chunkGenerator().getBaseHeight(x + samples[i][0], z + samples[i][1],
                    Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            if (heights[i] < sea - 3) waterRisk++;
        }
        int entry = heights[1];
        Arrays.sort(heights);
        int y = Math.max(Math.max(entry + 3, heights[heights.length * 3 / 4] + 4), sea + 7);
        // Keep the site off the bottom of large lakes and away from dramatic cliffs/high peaks.
        if (waterRisk > 4 || heights[heights.length - 1] > y + 23 || y - entry > 22 ||
                y + BlackCrownPiece.MAX_Y >= context.heightAccessor().getMaxBuildHeight()) {
            return Optional.empty();
        }
        // The staircase stands on the natural surface instead of cutting through it.
        int size = ApproachGrade.MAX_ROWS + 2;
        int[] center = new int[size], clearance = new int[size];
        boolean[] ground = new boolean[size];
        for (int i = 1; i < size; i++) {
            int rowZ = z - i;
            center[i] = height(context, x, rowZ, Heightmap.Types.OCEAN_FLOOR_WG);
            clearance[i] = Math.max(center[i], Math.max(
                    height(context, x - 1, rowZ, Heightmap.Types.OCEAN_FLOOR_WG),
                    height(context, x + 1, rowZ, Heightmap.Types.OCEAN_FLOOR_WG)));
            ground[i] = height(context, x, rowZ, Heightmap.Types.WORLD_SURFACE_WG) == center[i];
        }
        int[] fitted = null;
        // May lift the whole structure slightly on uneven sites, but never lower a stair into existing terrain.
        for (int lift = 0; lift <= 6 && fitted == null; lift++) {
            if (y + lift + BlackCrownPiece.MAX_Y >= context.heightAccessor().getMaxBuildHeight()) break;
            fitted = ApproachGrade.fit(y + lift, center, clearance, ground);
            if (fitted != null) y += lift;
        }
        if (fitted == null) return Optional.empty();
        BlockPos anchor = new BlockPos(x, y, z);
        int[] floors = fitted;
        return Optional.of(new GenerationStub(anchor, builder -> {
            builder.addPiece(new BlackCrownPiece(anchor));
            builder.addPiece(new BlackCrownApproachPiece(anchor, floors));
        }));
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getBaseHeight(x, z, type, context.heightAccessor(), context.randomState());
    }
}

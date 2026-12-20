package ru.drakebond.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Additive stairs, independent of the fortress template. Never excavates or places air. */
final class BlackCrownApproachPiece extends StructurePiece {
    private static final int HALF_WIDTH = 5;
    private static final int SUPPORT_DEPTH = 20;
    private static final BlockState BRICK = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState STAIR = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, Direction.SOUTH);
    private final BlockPos threshold;
    private final int[] floors;

    BlackCrownApproachPiece(BlockPos threshold, int[] floors) {
        super(CrownWorldgen.CROWN_APPROACH.get(), 1, new BoundingBox(
                threshold.getX() - HALF_WIDTH, floors[floors.length - 1] - SUPPORT_DEPTH,
                threshold.getZ() - floors.length, threshold.getX() + HALF_WIDTH,
                threshold.getY() + 4, threshold.getZ() - 1));
        this.threshold = threshold;
        this.floors = floors.clone();
    }

    BlackCrownApproachPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(CrownWorldgen.CROWN_APPROACH.get(), tag);
        this.threshold = BlockPos.of(tag.getLong("Threshold"));
        this.floors = tag.getIntArray("Floors");
        if (floors.length < 1 || floors.length > ApproachGrade.MAX_ROWS)
            throw new IllegalArgumentException("Invalid Black Crown approach grade");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Threshold", threshold.asLong());
        tag.putIntArray("Floors", floors);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBounds, ChunkPos chunk, BlockPos piecePosition) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int index = 0; index < floors.length; index++) {
            int row = index + 1;
            int y = floors[index];
            int z = threshold.getZ() - row;
            int rest = floors.length - row;
            int width = rest <= 1 ? 2 : rest <= 5 ? 3 : row > 7 ? 4 : HALF_WIDTH;
            boolean stair = rest == 0 || floors[index + 1] < y;
            for (int x = -width; x <= width; x++) {
                int worldX = threshold.getX() + x;
                pos.set(worldX, y, z);
                if (!chunkBounds.isInside(pos)) continue;
                BlockState underfoot = level.getBlockState(pos);
                // Grass and snow on the shoulders used to leave missing treads.
                // Preserve solid banks and keep the full width of the deck walkable.
                if (!underfoot.isAir() && !underfoot.canBeReplaced()) continue;
                pos.setY(y + 1);
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
                pos.setY(y);
                BlockState tread = stair ? STAIR : (x == 0 && row % 6 < 2)
                        ? Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState()
                        : Math.abs(x) == width ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                        : Math.abs(x) == 3 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : BRICK;
                level.setBlock(pos, tread, Block.UPDATE_CLIENTS);

                // A short bed ties neighbouring treads together. Narrow piers reach the actual ground at intervals.
                int depth = ((Math.abs(x) == width || Math.abs(x) <= 1)
                        && (row % 4 == 1 || rest == 0)) ? SUPPORT_DEPTH : 2;
                for (int down = 1; down <= depth; down++) {
                    pos.setY(y - down);
                    if (level.isOutsideBuildHeight(pos) || !chunkBounds.isInside(pos)) break;
                    BlockState below = level.getBlockState(pos);
                    if (!below.isAir() && !below.canBeReplaced()) break;
                    level.setBlock(pos, down < 3 ? BRICK : Blocks.SMOOTH_BASALT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }

                // Low lantern plinths belong to the deck, never to the natural banks.
                if (!stair && rest > 2 && Math.abs(x) == width && row % 5 == 2) {
                    pos.setY(y + 1);
                    if (!chunkBounds.isInside(pos) || !level.getBlockState(pos).isAir()) continue;
                    level.setBlock(pos, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    pos.setY(y + 2);
                    if (chunkBounds.isInside(pos) && level.getBlockState(pos).isAir())
                        level.setBlock(pos, Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}

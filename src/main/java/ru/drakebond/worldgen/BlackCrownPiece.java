package ru.drakebond.worldgen;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import ru.drakebond.worldgen.boss.CrownEncounter;

/** One indexed, compressed blueprint; each decoration pass writes only the target chunk. */
final class BlackCrownPiece extends StructurePiece {
    static final int MIN_X = -58, MAX_X = 58, MIN_Z = 0, MAX_Z = 148, MIN_Y = -40, MAX_Y = 48;
    private static final String BLUEPRINT = "/assets/drakebond/worldgen/black_crown.bin";
    private static final ResourceLocation HALL_LOOT = ResourceLocation.fromNamespaceAndPath("drakebond", "chests/black_crown/hall");
    private static final ResourceLocation ARENA_LOOT = ResourceLocation.fromNamespaceAndPath("drakebond", "chests/black_crown/arena");
    private final BlockPos anchor;

    BlockPos entrance() { return anchor; }

    BlackCrownPiece(BlockPos anchor) {
        super(CrownWorldgen.CROWN_PIECE.get(), 0, new BoundingBox(
                anchor.getX() + MIN_X, anchor.getY() + MIN_Y, anchor.getZ() + MIN_Z,
                anchor.getX() + MAX_X, anchor.getY() + MAX_Y, anchor.getZ() + MAX_Z));
        this.anchor = anchor;
    }

    BlackCrownPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(CrownWorldgen.CROWN_PIECE.get(), tag);
        this.anchor = BlockPos.of(tag.getLong("Anchor"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Anchor", anchor.asLong());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBounds, ChunkPos chunk, BlockPos piecePosition) {
        int cx = chunk.x - (anchor.getX() >> 4), cz = chunk.z - (anchor.getZ() >> 4);
        List<Column> columns = Blueprint.CHUNKS.get(ChunkPos.asLong(cx, cz));
        if (columns == null) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Column column : columns) {
            int x = anchor.getX() + column.x(), z = anchor.getZ() + column.z();
            for (Run run : column.runs()) {
                for (int y = run.lo(); y <= run.hi(); y++) {
                    pos.set(x, anchor.getY() + y, z);
                    if (level.isOutsideBuildHeight(pos) || !chunkBounds.isInside(pos)) continue;
                    if (run.foundation() || run.state().isAir()) {
                        BlockState previous = level.getBlockState(pos);
                        if (run.foundation() ? previous.isSolid() : previous.isAir()) continue;
                    }
                    boolean chest = run.state().is(Blocks.CHEST);
                    if (level.setBlock(pos, run.state(), Block.UPDATE_CLIENTS)) {
                        if (chest && level.getBlockEntity(pos) instanceof ChestBlockEntity cache) {
                            ResourceLocation loot = column.z() < 70 ? HALL_LOOT : ARENA_LOOT;
                            cache.setLootTable(loot, fixtureSeed(level.getSeed(), pos.asLong()));
                            cache.setChanged();
                        } else if (run.guard() != null && level.getBlockEntity(pos) instanceof SpawnerBlockEntity cage) {
                            cage.setEntityId(run.guard(),
                                    RandomSource.create(fixtureSeed(level.getSeed(), pos.asLong())));
                            cage.setChanged();
                        }
                    }
                }
            }
        }
        BlockPos nest = CrownEncounter.eggAt(anchor);
        if (chunkBounds.isInside(nest)) CrownEncounter.placeEgg(level,nest);
    }

    /** Mix the seed and exact immutable position, not decoration order or the current chunk stream. */
    private static long fixtureSeed(long worldSeed, long position) {
        long value = worldSeed ^ (position * 0x9E3779B97F4A7C15L);
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        // Zero instructs vanilla to draw a fresh seed when opened, not to use this result.
        return value == 0 ? 1 : value;
    }

    private record Run(int lo, int hi, BlockState state, boolean foundation, EntityType<?> guard) {}
    private record Column(int x, int z, List<Run> runs) {}

    /** Read once before the first chunk pass; no resource parsing or inter-chunk writes during placement. */
    private static final class Blueprint {
        private static final Map<Long, List<Column>> CHUNKS = read();

        private static Map<Long, List<Column>> read() {
            InputStream raw = BlackCrownPiece.class.getResourceAsStream(BLUEPRINT);
            if (raw == null) throw new IllegalStateException("Missing Black Crown blueprint");
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))) {
                if (in.readInt() != 0x44424331) throw new IOException("Unknown blueprint format");
                int size = in.readUnsignedShort();
                BlockState[] palette = new BlockState[size];
                EntityType<?>[] guards = new EntityType<?>[size];
                boolean[] foundation = new boolean[size];
                for (int i = 0; i < size; i++) {
                    String token = in.readUTF();
                    // The blueprint identifies the guard explicitly, independent of coordinates.
                    if (token.startsWith("spawner:")) {
                        var id=ResourceLocation.fromNamespaceAndPath("minecraft",token.substring(8));
                        guards[i]=BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                                .orElseThrow(() -> new IOException("Unknown Crown guard " + id));
                        palette[i]=Blocks.SPAWNER.defaultBlockState();
                        continue;
                    }
                    foundation[i] = token.startsWith("@");
                    palette[i] = parse(foundation[i] ? token.substring(1) : token);
                }
                Map<Long, List<Column>> result = new HashMap<>();
                int columns = in.readInt();
                for (int i = 0; i < columns; i++) {
                    int x = in.readShort(), z = in.readShort(), n = in.readUnsignedByte();
                    if (x < MIN_X || x > MAX_X || z < MIN_Z || z > MAX_Z) throw new IOException("Invalid column bounds");
                    List<Run> runs = new ArrayList<>(n);
                    for (int j = 0; j < n; j++) {
                        int lo = in.readByte(), hi = in.readByte(), state = in.readUnsignedByte();
                        if (lo < MIN_Y || hi > MAX_Y || lo > hi || state >= palette.length)
                            throw new IOException("Invalid block run");
                        runs.add(new Run(lo, hi, palette[state], foundation[state], guards[state]));
                    }
                    // Anchor is (8,8) in its own chunk, one chunk north of the vanilla start.
                    long key = ChunkPos.asLong(Math.floorDiv(x + 8, 16), Math.floorDiv(z + 8, 16));
                    result.computeIfAbsent(key, k -> new ArrayList<>()).add(new Column(x, z, List.copyOf(runs)));
                }
                result.replaceAll((key, value) -> List.copyOf(value));
                return Map.copyOf(result);
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("Invalid Black Crown blueprint", e);
            }
        }

        private static BlockState parse(String token) {
            String[] halves = token.split(":", 2);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("minecraft", halves[0]);
            Block block = BuiltInRegistries.BLOCK.getOptional(id)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown block " + token));
            BlockState state = block.defaultBlockState();
            if (halves.length > 1) {
                for (String binding : halves[1].split(",")) {
                    String[] pair = binding.split("=", 2);
                    Property<?> property = block.getStateDefinition().getProperty(pair[0]);
                    if (property == null) throw new IllegalArgumentException("Unknown property " + token);
                    state = apply(state, property, pair[1]);
                }
            }
            return state;
        }

        private static <T extends Comparable<T>> BlockState apply(BlockState state, Property<T> property, String value) {
            return state.setValue(property, property.getValue(value).orElseThrow());
        }
    }
}

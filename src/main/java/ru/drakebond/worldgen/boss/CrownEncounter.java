package ru.drakebond.worldgen.boss;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;
import ru.drakebond.Drakebond;
import ru.drakebond.legacy.dragon.breed.BreedRegistry;
import ru.drakebond.legacy.dragon.egg.HatchableEggBlock;

/** Dimension-local record and loaded-chunk marker. Worldgen only writes the block/BE, never a living mob. */
@SuppressWarnings("deprecation")
public final class CrownEncounter {
    private static final String EGG_ID = "black_crown_egg";
    private static final String STORE = "drakebond_black_crown_encounters";
    private static final ResourceLocation ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"defeat_dragon_mother");
    private static final ResourceLocation REWARD_BREED = ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"nether");
    private static final int EGG_Z = 123, ARENA_Z = 105, ARENA_Y = -5;
    private static final byte UNSEEN = 0, ACTIVE = 1, VICTORY = 2, CLAIMED = 3;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Drakebond.ID);
    private static final DeferredRegister<BlockEntityType<?>> TILE_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Drakebond.ID);
    private static final RegistryObject<Block> EGG = BLOCKS.register(EGG_ID, CrownEgg::new);
    private static final RegistryObject<BlockEntityType<EggMarker>> MARKER = TILE_TYPES.register(EGG_ID,
            () -> BlockEntityType.Builder.of(EggMarker::new, EGG.get()).build(null));

    private CrownEncounter() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        TILE_TYPES.register(bus);
        MinecraftForge.EVENT_BUS.addListener(CrownEncounter::tickRuins);
    }

    public static BlockPos eggAt(BlockPos anchor) { return anchor.offset(0,0,EGG_Z); }

    public static boolean cleared(ServerLevel level, BlockPos anchor) {
        return store(level).state(eggAt(anchor)) >= VICTORY;
    }

    /** Includes encounters stored before the placement grid changed. */
    public static void forEachActiveEntrance(ServerLevel level, java.util.function.Consumer<BlockPos> visit) {
        store(level).arenas.forEach((egg,state) -> {
            if (state == ACTIVE) visit.accept(BlockPos.of(egg).north(EGG_Z));
        });
    }

    /** Called only by the owning structure decoration chunk, after its fixed geometry. */
    public static void placeEgg(WorldGenLevel level, BlockPos center) {
        if (level.setBlock(center, EGG.get().defaultBlockState(), Block.UPDATE_CLIENTS)
                && level.getBlockEntity(center) instanceof EggMarker marker) {
            marker.generated = true;
            marker.setChanged();
        }
    }

    public static boolean defeat(ServerLevel level, BlockPos anchor, UUID bossId, @Nullable ServerPlayer killer) {
        if (killer == null || killer.isCreative() || killer.isSpectator()
                || !bossId.equals(stableId(level,anchor))) return false;
        Store store = store(level);
        BlockPos at = eggAt(anchor);
        if (store.state(at) != ACTIVE) return false;
        store.set(at, VICTORY);
        // Keep the terminal gate in world data even if the egg's chunk is unloaded.
        level.getDataStorage().save();
        if (level.hasChunkAt(at)) {
            BlockState state = level.getBlockState(at);
            if (state.is(EGG.get())) level.setBlock(at, state.setValue(CrownEgg.UNLOCKED,true), Block.UPDATE_ALL);
        }
        var advancement = level.getServer().getAdvancements().getAdvancement(ADVANCEMENT);
        if (advancement != null) killer.getAdvancements().award(advancement,"defeat_mother");
        killer.displayClientMessage(Component.translatable("drakebond.crown.egg.ready"),false);
        return true;
    }

    // Independent of the egg block: collecting the reward must not stop the collapse.
    private record Rupture(int index,long due) {}

    static void collapse(ServerLevel level,BlockPos anchor) {
        Store store=store(level);
        BlockPos egg=eggAt(anchor);
        if (store.state(egg)<VICTORY) return;
        store.pending.putIfAbsent(egg.asLong(),new Rupture(0,level.getGameTime()+10));
        store.setDirty();
    }

    private static void tickRuins(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.dimension()!=Level.OVERWORLD || level.players().isEmpty()) return;
        Store store=level.getDataStorage().get(Store::load,STORE);
        if (store==null || store.pending.isEmpty()) return;
        long now=level.getGameTime();
        var iter=store.pending.entrySet().iterator();
        while (iter.hasNext()) {
            var entry=iter.next();
            Rupture current=entry.getValue();
            if (current.due>now) continue;
            BlockPos anchor=BlockPos.of(entry.getKey()).offset(0,0,-EGG_Z);
            Vec3 center=Vec3.atCenterOf(anchor.offset(0,ARENA_Y,ARENA_Z));
            if (level.players().stream().noneMatch(p->p.distanceToSqr(center)<96*96)
                    || !CrownClaws.burst(level,anchor,current.index)) {
                entry.setValue(new Rupture(current.index,now+20));
                continue;
            }
            if (current.index+1==CrownClaws.count()) iter.remove();
            else {
                // Roll once per gap and keep the exact due tick across saves.
                int gap=level.random.nextIntBetweenInclusive(2,6);
                entry.setValue(new Rupture(current.index+1,now+gap));
            }
            store.setDirty();
        }
    }

    private static UUID stableId(ServerLevel level, BlockPos anchor) {
        String key = Drakebond.ID + ":black_crown:" + level.dimension().location() + ":" + level.getSeed() + ":" + anchor.asLong();
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    private static Store store(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Store::load,Store::new,STORE);
    }

    private static final class Store extends SavedData {
        private final Map<Long,Byte> arenas = new HashMap<>();
        private final Map<Long,Rupture> pending = new HashMap<>();

        static Store load(CompoundTag root) {
            Store store = new Store();
            for (Tag n : root.getList("Arenas",Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag)n;
                byte state = entry.getByte("state");
                if (state >= ACTIVE && state <= CLAIMED) store.arenas.put(entry.getLong("egg"),state);
                if ((state==VICTORY || state==CLAIMED) && entry.contains("nextClaw",Tag.TAG_INT)) {
                    int index=entry.getInt("nextClaw");
                    if (index>=0 && index<CrownClaws.count())
                        store.pending.put(entry.getLong("egg"),new Rupture(index,entry.getLong("clawTime")));
                }
            }
            return store;
        }

        byte state(BlockPos p) { return arenas.getOrDefault(p.asLong(),UNSEEN); }
        void set(BlockPos p, byte value) {
            if (value != state(p)) {
                arenas.put(p.asLong(),value);
                setDirty();
            }
        }

        @Override public CompoundTag save(CompoundTag root) {
            var list = new ListTag();
            arenas.forEach((egg,state) -> {
                CompoundTag entry = new CompoundTag();
                entry.putLong("egg",egg);
                entry.putByte("state",state);
                Rupture rupture=pending.get(egg);
                if (rupture!=null) {
                    entry.putInt("nextClaw",rupture.index);
                    entry.putLong("clawTime",rupture.due);
                }
                list.add(entry);
            });
            root.put("Arenas",list);
            return root;
        }
    }

    private static boolean allArenaEntityChunksLoaded(ServerLevel level, BlockPos center) {
        for (int x = (center.getX()-49)>>4; x <= (center.getX()+49)>>4; ++x)
            for (int z = (center.getZ()-39)>>4; z <= (center.getZ()+39)>>4; ++z)
                if (!level.areEntitiesLoaded(ChunkPos.asLong(x,z))) return false;
        return true;
    }

    private static final class EggMarker extends BlockEntity {
        private boolean generated;
        private int consecutiveMissing;

        EggMarker(BlockPos at, BlockState state) { super(MARKER.get(),at,state); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            generated = tag.getBoolean("NaturalCrown");
        }

        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putBoolean("NaturalCrown",generated);
        }

        void tick(Level world, BlockPos at, BlockState state) {
            if (!generated || !(world instanceof ServerLevel level)
                    || Math.floorMod(level.getGameTime()+at.asLong(),20L) != 0) return;
            Store store = store(level);
            byte stage = store.state(at);
            if (stage == CLAIMED) {
                level.removeBlock(at,false);
                return;
            }
            if (stage == VICTORY) {
                if (!state.getValue(CrownEgg.UNLOCKED))
                    level.setBlock(at,state.setValue(CrownEgg.UNLOCKED,true),Block.UPDATE_ALL);
                return;
            }
            BlockPos anchor = at.offset(0,0,-EGG_Z);
            BlockPos center = anchor.offset(0,ARENA_Y,ARENA_Z);
            UUID id = stableId(level,anchor);
            // A reloaded living entity is authoritative. Never run this until its chunk can tick entities.
            if (!level.isPositionEntityTicking(center) || !level.areEntitiesLoaded(ChunkPos.asLong(center.getX()>>4,center.getZ()>>4))) {
                consecutiveMissing = 0;
                return;
            }
            if (level.getEntity(id) != null) {
                consecutiveMissing = 0;
                if (stage == UNSEEN) store.set(at,ACTIVE); // entity saved before first record
                return;
            }
            // Recover only from a missing entity when all chunks it could inhabit are loaded for eight checks.
            // A partially loaded/disconnected arena can never create a second mother.
            if (stage == ACTIVE) {
                if (!allArenaEntityChunksLoaded(level,center)) {
                    consecutiveMissing = 0;
                    return;
                }
                if (++consecutiveMissing < 8) return;
            }
            if (level.players().stream().noneMatch(p -> !p.isRemoved() && p.distanceToSqr(
                    center.getX()+.5,center.getY()+.5,center.getZ()+.5) <= 72*72)) return;
            var mother = CrownBossRegistry.MOTHER.get().create(level);
            if (mother == null) return;
            mother.setUUID(id);
            mother.moveTo(center.getX()+.5,center.getY(),center.getZ()+.5,180f,0f);
            mother.bindCrown(anchor);
            if (level.noCollision(mother) && level.addFreshEntity(mother)) {
                store.set(at,ACTIVE);
                consecutiveMissing = 0;
            }
        }
    }

    private static final class CrownEgg extends BaseEntityBlock {
        static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");
        private static final VoxelShape OUTLINE = Block.box(2,0,2,14,16,14);

        CrownEgg() {
            super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1f,3_600_000f)
                    .pushReaction(PushReaction.BLOCK).noLootTable().noOcclusion()
                    .lightLevel(s -> s.getValue(UNLOCKED) ? 4 : 0));
            registerDefaultState(stateDefinition.any().setValue(UNLOCKED,false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
            builder.add(UNLOCKED);
        }

        @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
        @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx) { return OUTLINE; }
        @Override public BlockEntity newBlockEntity(BlockPos at, BlockState state) { return new EggMarker(at,state); }

        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
            return level.isClientSide ? null : createTickerHelper(type,MARKER.get(),(w,p,s,b) -> b.tick(w,p,s));
        }

        @Override public ItemStack getCloneItemStack(BlockGetter world, BlockPos at, BlockState state) {
            return ItemStack.EMPTY;
        }

        @Override public boolean onDestroyedByPlayer(BlockState state,Level level,BlockPos at,Player player,
                                                     boolean willHarvest,FluidState fluid) { return false; }

        @Override public InteractionResult use(BlockState state,Level world,BlockPos at,Player player,
                                               InteractionHand hand,BlockHitResult hit) {
            if (player.isSpectator()) return InteractionResult.PASS;
            if (world.isClientSide) return InteractionResult.SUCCESS;
            if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)
                    || !(level.getBlockEntity(at) instanceof EggMarker marker) || !marker.generated)
                return InteractionResult.CONSUME;
            Store store = store(level);
            if (store.state(at) != VICTORY) {
                serverPlayer.displayClientMessage(Component.translatable("drakebond.crown.egg.sealed"),true);
                return InteractionResult.CONSUME;
            }
            if (player.isCreative()) {
                serverPlayer.displayClientMessage(Component.translatable("drakebond.crown.egg.survival"),true);
                return InteractionResult.CONSUME;
            }
            int slot = player.getInventory().getFreeSlot();
            if (slot < 0) {
                serverPlayer.displayClientMessage(Component.translatable("drakebond.crown.egg.full"),true);
                return InteractionResult.CONSUME;
            }
            var breed = BreedRegistry.get(REWARD_BREED,level.registryAccess());
            if (breed == null) {
                serverPlayer.displayClientMessage(Component.translatable("drakebond.crown.egg.unavailable"),true);
                return InteractionResult.CONSUME;
            }
            ItemStack reward = HatchableEggBlock.Item.create(breed,level.registryAccess());
            store.set(at,CLAIMED);
            // Commit the one-use permission before issuing an item; duplicate clicks, or reloading this chunk, cannot issue a second.
            level.getDataStorage().save();
            player.getInventory().setItem(slot,reward);
            player.inventoryMenu.broadcastChanges();
            level.removeBlock(at,false);
            level.playSound(null,at,SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.6f,1.2f);
            return InteractionResult.CONSUME;
        }
    }
}

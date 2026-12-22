package ru.drakebond.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.Util;
import java.util.concurrent.CompletableFuture;
import com.mojang.logging.LogUtils;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import ru.drakebond.Drakebond;
import ru.drakebond.worldgen.boss.CrownEncounter;

import java.util.*;

/** Uses the world's structure placement and real starts, including terrain rejection.
 * A visited fortress can still have a living boss, so map references are irrelevant. */
public final class CrownSearch {
    private static final ResourceKey<Structure> KEY=ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"black_crown"));
    private static final int RINGS=8;
    private final Map<Long,Optional<BlockPos>> starts=new LinkedHashMap<>(128,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Long,Optional<BlockPos>> e){return size()>512;}
    };

    public static Deque<ChunkPos> candidates(ServerLevel level,BlockPos from){
        Deque<ChunkPos> result=new ArrayDeque<>();
        if(!level.getServer().getWorldData().worldGenOptions().generateStructures())return result;
        var holder=level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(KEY);
        if(holder.isEmpty())return result;
        var state=level.getChunkSource().getGeneratorState();
        Map<ChunkPos,Double> distances=new HashMap<>();
        for(var placement:state.getPlacementsForStructure(holder.get())){
            if(!(placement instanceof RandomSpreadStructurePlacement spread))continue;
            int spacing=spread.spacing();
            int regionX=Math.floorDiv(from.getX()>>4,spacing),regionZ=Math.floorDiv(from.getZ()>>4,spacing);
            for(int i=-RINGS;i<=RINGS;i++)for(int j=-RINGS;j<=RINGS;j++){
                ChunkPos chunk=spread.getPotentialStructureChunk(state.getLevelSeed(),
                        (regionX+i)*spacing,(regionZ+j)*spacing);
                BlockPos pos=spread.getLocatePos(chunk);
                if(!level.getWorldBorder().isWithinBounds(pos))continue;
                double x=pos.getX()-from.getX(),z=pos.getZ()-from.getZ();
                if(spread.isStructureChunk(state,chunk.x,chunk.z))distances.put(chunk,x*x+z*z);
            }
        }
        // A live arena in an existing save may be off the current placement grid.
        // Its start chunk is one chunk south of the entrance (see BlackCrownStructure).
        CrownEncounter.forEachActiveEntrance(level,door->{
            if(level.getWorldBorder().isWithinBounds(door)){
                double dx=door.getX()-from.getX(),dz=door.getZ()-from.getZ();
                distances.put(new ChunkPos(door.south(16)),dx*dx+dz*dz);
            }
        });
        distances.keySet().stream().sorted(Comparator.comparingDouble(distances::get)).forEach(result::add);
        return result;
    }

    private boolean loading;

    public BlockPos next(ServerLevel level,Deque<ChunkPos> candidates){
        while(!candidates.isEmpty()){
            ChunkPos pos=candidates.getFirst();
            Optional<BlockPos> anchor=starts.get(pos.toLong());
            if(anchor==null){
                var chunk=level.getChunkSource().getChunkNow(pos.x,pos.z);
                if(chunk==null){
                    if(!loading)requestStart(level,pos);
                    return null;
                }
                anchor=resolve(level,chunk);
                starts.put(pos.toLong(),anchor);
            }
            candidates.removeFirst();
            if(anchor.isPresent() && !CrownEncounter.cleared(level,anchor.get()))return anchor.get();
        }
        return null;
    }

    private void requestStart(ServerLevel level,ChunkPos pos){
        loading=true;
        var source=level.getChunkSource();
        // On the main thread getChunkFuture waits for generation. The async entry
        // point schedules the same work in Minecraft's chunk manager without waiting.
        // Only the server thread reads starts, updates this cache or touches players.
        CompletableFuture.supplyAsync(()->source.getChunkFuture(pos.x,pos.z,ChunkStatus.STRUCTURE_STARTS,true),
                        Util.backgroundExecutor())
                .thenCompose(future->future)
                .whenCompleteAsync((result,error)->{
                    loading=false;
                    if(error!=null)LogUtils.getLogger().warn("Could not check the Black Crown at {}",pos,error);
                    Optional<BlockPos> found=error==null ? result.left().flatMap(c->resolve(level,c)) : Optional.empty();
                    starts.put(pos.toLong(),found);
                },level.getServer());
    }

    private static Optional<BlockPos> resolve(ServerLevel level,ChunkAccess chunk){
        var crown=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(KEY);
        if(crown==null)return Optional.empty();
        var start=chunk.getStartForStructure(crown);
        if(start!=null && start.isValid()){
            for(var piece:start.getPieces())if(piece instanceof BlackCrownPiece main)return Optional.of(main.entrance());
        }
        return Optional.empty();
    }
}

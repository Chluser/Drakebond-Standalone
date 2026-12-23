package ru.drakebond.realm;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** No global generation state. All height queries, lighting and terrain use the same profile. */
public final class CragGenerator extends ChunkGenerator {
    static final Codec<CragGenerator> CODEC=BiomeSource.CODEC.fieldOf("biome_source")
            .xmap(CragGenerator::new,CragGenerator::getBiomeSource).codec();

    private CragGenerator(BiomeSource biomes){super(biomes);}
    @Override protected Codec<? extends ChunkGenerator> codec(){return CODEC;}
    @Override public int getMinY(){return CragTerrain.MIN;}
    @Override public int getGenDepth(){return CragTerrain.HEIGHT;}
    @Override public int getSeaLevel(){return CragTerrain.MIN+1;}

    private static CragLandscape terrain(RandomState random,int x,int z,int size){
        long seed=random.getOrCreateRandomFactory(DragonRealm.KEY.location()).at(0,0,0).nextLong();
        return new CragLandscape(seed,x,z,size);
    }
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures,ChunkAccess chunk){
        int left=chunk.getPos().getMinBlockX(),back=chunk.getPos().getMinBlockZ();
        var sampler=terrain(random,left,back,16);
        var column=new BlockState[CragTerrain.HEIGHT];
        var surface=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        // One generation worker owns the chunk. The light pass scans the completed
        // sections. Pools contain only enclosed source blocks, with no flowing edges.
        var sections=chunk.getSections();
        for(var section:sections)section.acquire();
        try{
            for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                int top=CragFlora.paint(sampler,x,z,column);
                int max=Math.min(top,chunk.getMaxBuildHeight()-1);
                int min=Math.max(CragTerrain.MIN,chunk.getMinBuildHeight());
                for(int y=min;y<=max;y++){
                    BlockState state=column[y-CragTerrain.MIN];
                    if(!state.isAir())
                        sections[chunk.getSectionIndex(y)].setBlockState(x,y&15,z,state,false);
                }
                update(surface,Heightmap.Types.WORLD_SURFACE_WG,column,x,z,min,max);
                update(floor,Heightmap.Types.OCEAN_FLOOR_WG,column,x,z,min,max);
            }
        }finally{
            for(var section:sections)section.release();
        }
        return CompletableFuture.completedFuture(chunk);
    }

    private static void update(Heightmap map,Heightmap.Types type,BlockState[] column,int x,int z,int min,int max){
        for(int y=max;y>=min;y--){
            var state=column[y-CragTerrain.MIN];
            if(type.isOpaque().test(state)){
                map.update(x,y,z,state);
                return;
            }
        }
    }

    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor world,RandomState random){
        var column=new BlockState[CragTerrain.HEIGHT];
        int top=CragFlora.paint(terrain(random,x,z,1),0,0,column);
        int min=Math.max(world.getMinBuildHeight(),CragTerrain.MIN);
        for(int y=Math.min(top,world.getMaxBuildHeight()-1);y>=min;y--)
            if(type.isOpaque().test(column[y-CragTerrain.MIN]))return y+1;
        return world.getMinBuildHeight();
    }

    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor world,RandomState random){
        var column=new BlockState[CragTerrain.HEIGHT];
        int top=CragFlora.paint(terrain(random,x,z,1),0,0,column);
        var result=new BlockState[world.getHeight()];
        for(int i=0;i<result.length;i++){
            int y=i+world.getMinBuildHeight();
            result[i]=y<CragTerrain.MIN || y>top?Blocks.AIR.defaultBlockState():column[y-CragTerrain.MIN];
        }
        return new NoiseColumn(world.getMinBuildHeight(),result);
    }

    @Override public void applyBiomeDecoration(WorldGenLevel world,ChunkAccess chunk,StructureManager structures){
        super.applyBiomeDecoration(world,chunk,structures);
        if(world.getLevel().dimension()!=DragonRealm.KEY)return;
        // During decoration the neighbouring terrain, including cave mouths
        // across chunk boundaries, is available. The vein radius is two blocks.
        var tile=chunk.getPos();
        OreBand.generate(world.getSeed(),tile.x,tile.z,(ore,x,y,z)->{
            var pos=new BlockPos(x,y,z);
            if(!world.ensureCanWrite(pos))return;
            var state=world.getBlockState(pos);
            for(int i=0;i<DragonRealm.ROCKS.size();i++){
                if(!state.is(DragonRealm.ROCKS.get(i).get()))continue;
                if(y==CragTerrain.LEDGE && Math.abs(x-CragTerrain.PORTAL_X)<=2
                        && Math.abs(z-CragTerrain.PORTAL_Z)<=2)return;
                if(ore==OreBand.DRACONITE && !buried(world,pos))return;
                // Select the host per voxel. One connected vein can change
                // matrix several times without changing its mineral pattern.
                var placed=DragonRealm.ORES.get(ore).get(i).get().defaultBlockState();
                if(state.hasProperty(RotatedPillarBlock.AXIS))
                    placed=placed.setValue(RotatedPillarBlock.AXIS,state.getValue(RotatedPillarBlock.AXIS));
                world.setBlock(pos,placed,2);
                return;
            }
        });
    }

    private static boolean buried(WorldGenLevel world,BlockPos pos){
        for(Direction face:Direction.values()){
            BlockPos neighbor=pos.relative(face);
            if(!world.getBlockState(neighbor).isSolidRender(world,neighbor))return false;
        }
        return true;
    }

    @Override public void applyCarvers(WorldGenRegion w,long seed,RandomState random,BiomeManager biomes,
            StructureManager structures,ChunkAccess chunk,GenerationStep.Carving step){}
    @Override public void buildSurface(WorldGenRegion w,StructureManager structures,RandomState random,ChunkAccess chunk){}
    @Override public void spawnOriginalMobs(WorldGenRegion region){}
    @Override public void addDebugScreenInfo(List<String> lines,RandomState random,BlockPos pos){}
}

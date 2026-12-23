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

    private static BlockState[] palette(){
        return new BlockState[]{Blocks.AIR.defaultBlockState(),Blocks.BEDROCK.defaultBlockState(),
                DragonRealm.STONE.get().defaultBlockState(),DragonRealm.TUFF.get().defaultBlockState(),
                DragonRealm.SHALE.get().defaultBlockState(),DragonRealm.BASALT.get().defaultBlockState()};
    }
    private static CragTerrain terrain(RandomState random,int x,int z){
        long seed=random.getOrCreateRandomFactory(DragonRealm.KEY.location()).at(0,0,0).nextLong();
        return new CragTerrain(seed,x & ~15,z & ~15);
    }
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
            RandomState random, StructureManager structures,ChunkAccess chunk){
        int left=chunk.getPos().getMinBlockX(),back=chunk.getPos().getMinBlockZ();
        var sampler=terrain(random,left,back);
        var blocks=palette();
        byte[] column=new byte[CragTerrain.HEIGHT];
        var surface=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var floor=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        // ChunkStatus already runs this stage on a generation worker. All blocks
        // are inert solids, with no fluid updates or luminous blocks to enqueue.
        var sections=chunk.getSections();
        for(var section:sections)section.acquire();
        try{
            for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                int top=sampler.column(left+x,back+z,column);
                int max=Math.min(top,chunk.getMaxBuildHeight()-1);
                int min=Math.max(CragTerrain.MIN,chunk.getMinBuildHeight());
                for(int y=min;y<=max;y++){
                    byte value=column[y-CragTerrain.MIN];
                    if(value!=CragTerrain.AIR)
                        sections[chunk.getSectionIndex(y)].setBlockState(x,y&15,z,blocks[value],false);
                }
                while(max>=min && column[max-CragTerrain.MIN]==CragTerrain.AIR)max--;
                if(max>=min){
                    var state=blocks[column[max-CragTerrain.MIN]];
                    surface.update(x,max,z,state);
                    floor.update(x,max,z,state);
                }
            }
        }finally{
            for(var section:sections)section.release();
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor world,RandomState random){
        var column=new byte[CragTerrain.HEIGHT];
        int top=terrain(random,x,z).column(x,z,column);
        int min=Math.max(world.getMinBuildHeight(),CragTerrain.MIN);
        for(int y=Math.min(top,world.getMaxBuildHeight()-1);y>=min;y--)
            if(column[y-CragTerrain.MIN]!=CragTerrain.AIR)return y+1;
        return world.getMinBuildHeight();
    }

    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor world,RandomState random){
        var column=new byte[CragTerrain.HEIGHT];
        terrain(random,x,z).column(x,z,column);
        var result=new BlockState[world.getHeight()];
        var blocks=palette();
        for(int i=0;i<result.length;i++){
            int j=i+world.getMinBuildHeight()-CragTerrain.MIN;
            result[i]=blocks[j<0||j>=column.length?CragTerrain.AIR:column[j]];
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

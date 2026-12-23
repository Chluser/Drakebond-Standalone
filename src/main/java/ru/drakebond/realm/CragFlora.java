package ru.drakebond.realm;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;

import static ru.drakebond.realm.CragLandscape.*;
import static ru.drakebond.realm.CragTerrain.*;

/** The decorator only writes into the current column. Patch fields are continuous across chunks. */
final class CragFlora {
    private static final BlockState[] PALETTE={
            Blocks.AIR.defaultBlockState(),Blocks.BEDROCK.defaultBlockState(),
            DragonRealm.STONE.get().defaultBlockState(),DragonRealm.TUFF.get().defaultBlockState(),
            DragonRealm.SHALE.get().defaultBlockState(),DragonRealm.BASALT.get().defaultBlockState(),
            Blocks.GRASS_BLOCK.defaultBlockState(),Blocks.DIRT.defaultBlockState(),Blocks.COARSE_DIRT.defaultBlockState(),
            Blocks.MOSS_BLOCK.defaultBlockState(),Blocks.CLAY.defaultBlockState(),Blocks.CALCITE.defaultBlockState(),
            Blocks.BLACKSTONE.defaultBlockState(),Blocks.MAGMA_BLOCK.defaultBlockState(),
            Blocks.WATER.defaultBlockState(),Blocks.LAVA.defaultBlockState(),Blocks.CRIMSON_NYLIUM.defaultBlockState(),
            DragonBlood.POOL.get().defaultBlockState()
    };
    private static final Block[] FLOWERS={Blocks.ALLIUM,Blocks.BLUE_ORCHID,Blocks.AZURE_BLUET,
            Blocks.CORNFLOWER,Blocks.WHITE_TULIP,Blocks.LILY_OF_THE_VALLEY};
    private static final BlockState LICHEN_UP=lichen(Direction.UP),LICHEN_DOWN=lichen(Direction.DOWN);
    private static final BlockState[] RISING=points(Direction.UP),FALLING=points(Direction.DOWN);
    private static final BlockState VINE=Blocks.CAVE_VINES.defaultBlockState().setValue(GrowingPlantHeadBlock.AGE,25);
    private static final BlockState STEM=Blocks.CAVE_VINES_PLANT.defaultBlockState();

    private static BlockState lichen(Direction dir){
        return Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(dir),true);
    }
    private static BlockState[] points(Direction dir){
        BlockState spike=Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION,dir);
        return new BlockState[]{spike.setValue(PointedDripstoneBlock.THICKNESS,DripstoneThickness.TIP),
                spike.setValue(PointedDripstoneBlock.THICKNESS,DripstoneThickness.FRUSTUM),
                spike.setValue(PointedDripstoneBlock.THICKNESS,DripstoneThickness.MIDDLE),
                spike.setValue(PointedDripstoneBlock.THICKNESS,DripstoneThickness.BASE)};
    }

    private CragFlora(){}

    /** Populate the scratch column and return its highest non-air block. */
    static int paint(CragLandscape land,int dx,int dz,BlockState[] blocks){
        int x=land.left+dx,z=land.back+dz,high=land.top(dx,dz)-MIN;
        byte[] base=land.column(dx,dz);
        for(int i=0;i<=high;i++)blocks[i]=PALETTE[base[i]];
        if(Math.hypot(x-PORTAL_X,z-PORTAL_Z)<5.7)return high+MIN;
        var climate=land.climate(dx,dz);

        // A single column can intersect several cave galleries, an overhang and a meadow.
        for(int i=1;i<high;){
            if(base[i]!=AIR){i++;continue;}
            int lo=i;
            while(i<high && base[i]==AIR)i++;
            if(i-lo>=3 && lo+MIN<86)gallery(land,climate,blocks,x,z,lo,i-1,base[lo-1]);
        }
        byte soil=base[high];
        var t=land.terrain;
        double roll=unit(land.seed+404,x,z);
        if(soil==CINDERS){
            if(roll<.28)blocks[++high]=Blocks.CRIMSON_ROOTS.defaultBlockState();
            else if(roll>.94)blocks[high]=Blocks.SHROOMLIGHT.defaultBlockState();
        }else if(soil==WATER){
            if(base[high-1]!=WATER && roll<.27)blocks[high]=Blocks.SEAGRASS.defaultBlockState();
            else if(roll<.09 && t.noise(201,x,z,5)>.24)blocks[++high]=Blocks.LILY_PAD.defaultBlockState();
        }else if(soil==TURF || soil==MOSS || soil==COARSE){
            double green=t.noise(202,x,z,13),cluster=t.noise(203,x,z,4);
            double exposure=CragTerrain.ramp(9,36,Math.hypot(x-PORTAL_X,z-PORTAL_Z));
            double bloom=t.noise(204,x,z,9)+.32*cluster+.47*(climate.bloom()-.5)
                    +(.42*(climate.wet()-.5)-.72*climate.heat())*exposure;
            double kind=unit(land.seed+411,x,z);
            if(soil!=MOSS && cluster>-.24 && roll<.38 && waterEdge(land,dx,dz,high)){
                int stems=kind<.18?3:kind<.74?2:1;
                for(int i=0;i<stems;i++)blocks[++high]=Blocks.SUGAR_CANE.defaultBlockState();
            }else if(soil==COARSE){
                if(roll<.08)blocks[++high]=Blocks.DEAD_BUSH.defaultBlockState();
            }else if(bloom>.28 && roll<Math.min(.53,.08+.5*(bloom-.17))){
                double hue=t.noise(205,x,z,18)+.36*(kind-.5);
                if(hue<-.3){
                    blocks[++high]=Blocks.PINK_PETALS.defaultBlockState()
                            .setValue(PinkPetalsBlock.AMOUNT,1+(int)(4*kind));
                }else if(hue>.41 && kind>.72){
                    high=pair(blocks,high,Blocks.LILAC);
                }else{
                    int color=Math.floorMod((int)Math.floor(4*hue+1.5+cluster*.82),FLOWERS.length);
                    blocks[++high]=FLOWERS[color].defaultBlockState();
                }
            }else if(roll<.38+.18*green+.19*cluster+(.32*climate.wet()-.15-.19*climate.heat())*exposure){
                boolean fern=green+.73*climate.wet()>.79 || soil==MOSS;
                if(kind<.16 && cluster>-.24)
                    high=pair(blocks,high,fern?Blocks.LARGE_FERN:Blocks.TALL_GRASS);
                else blocks[++high]=(fern?Blocks.FERN:Blocks.GRASS).defaultBlockState();
            }else if(soil==MOSS && roll>.73)blocks[++high]=Blocks.MOSS_CARPET.defaultBlockState();
        }
        return high+MIN;
    }

    private static int pair(BlockState[] blocks,int top,Block plant){
        blocks[top+1]=plant.defaultBlockState();
        blocks[top+2]=plant.defaultBlockState().setValue(DoublePlantBlock.HALF,DoubleBlockHalf.UPPER);
        return top+2;
    }

    private static boolean waterEdge(CragLandscape land,int x,int z,int i){
        return land.column(x-1,z)[i]==WATER || land.column(x+1,z)[i]==WATER ||
                land.column(x,z-1)[i]==WATER || land.column(x,z+1)[i]==WATER;
    }

    private static void gallery(CragLandscape land,Climate climate,BlockState[] b,int x,int z,int lo,int hi,byte floor){
        var t=land.terrain;
        int room=hi-lo+1;
        int y=lo+MIN;
        // Keep the main flight window and the gate clear of spires and vines.
        if(Math.abs(x-8)<=7 && z>=56 && z<=74 && y<=-8 && hi+MIN>=-27)return;
        long key=land.seed+84017L*(y>>4);
        double root=unit(key+1,x,z),roof=unit(key+2,x,z),color=unit(key+3,x,z);
        double patch=t.noise(210,x,z,7);
        double damp=t.noise(211,x,z,23)+patch*.44+(y<-54?-.21:.12)
                +.94*(climate.wet()-.48)-.57*climate.heat();
        boolean wet=floor==WATER;
        boolean hot=floor==LAVA || floor==BLOOD || floor==MAGMA || floor==CHAR;
        boolean lush=!hot && (wet || damp>-.06);
        int hanging=0;
        if(lush){
            if(roof<.096+patch*.08 && room>4){
                hanging=1+(int)(color*Math.min(9,room-3));
                for(int n=0;n<hanging;n++){
                    boolean glow=n==hanging-1 || unit(key+8+n,x,z)<.24;
                    b[hi-n]=(n==hanging-1?VINE:STEM).setValue(CaveVines.BERRIES,glow);
                }
            }else if(roof>.976 && room>4)b[hi]=Blocks.SPORE_BLOSSOM.defaultBlockState();
            else if(roof>.88)b[hi]=Blocks.HANGING_ROOTS.defaultBlockState();
            else if(roof>.80)b[hi]=LICHEN_UP;

            if(wet){
                if(root<.065 && patch>-.28)b[lo]=Blocks.LILY_PAD.defaultBlockState();
            }else if(patch+root>.05){
                b[lo-1]=Blocks.MOSS_BLOCK.defaultBlockState();
                if(root<.12)b[lo]=Blocks.FERN.defaultBlockState();
                else if(root<.26)b[lo]=Blocks.GRASS.defaultBlockState();
                else if(root<.51)b[lo]=Blocks.MOSS_CARPET.defaultBlockState();
                else if(root>.945)b[lo]=LICHEN_DOWN;
            }else if(root<.19)b[lo]=LICHEN_DOWN;
            return;
        }

        // Stalactites and stalagmites share a mineral field but have independent tips.
        double seam=t.noise(212,x,z,5)+.37*t.noise(213,x,z,2.4)+.44*t.noise(214,x,z,69);
        if(seam>.13 && room>=5){
            int available=room-3;
            if(roof<.36+.36*seam){
                hanging=1+(int)(Math.min(10,available-1)*Math.min(.95,seam)*(.36+.64*color));
                spike(b,hi,-1,hanging,FALLING,seam);
            }
            if(!hot && root<.27+.3*seam && available>hanging){
                int up=1+(int)(Math.min(8,available-hanging-1)*Math.min(.95,seam)*(.94-.46*color));
                spike(b,lo,1,up,RISING,seam);
            }
        }else{
            if(roof<.082)b[hi]=LICHEN_UP;
            if(!hot && root<.1)b[lo]=LICHEN_DOWN;
            else if(!hot && patch>.44 && y<-37 && climate.heat()<.57){
                b[lo-1]=Blocks.WARPED_NYLIUM.defaultBlockState();
                if(root<.43)b[lo]=(color<.6?Blocks.WARPED_ROOTS:Blocks.NETHER_SPROUTS).defaultBlockState();
                else if(root>.88)b[lo-1]=Blocks.SHROOMLIGHT.defaultBlockState();
            }
        }
    }

    private static void spike(BlockState[] b,int at,int step,int length,BlockState[] points,double concentration){
        if(concentration>.55)b[at-step]=Blocks.DRIPSTONE_BLOCK.defaultBlockState();
        int base=length>=5?Math.min(length-3,(int)(concentration*2)):0;
        for(int i=0;i<base;i++)b[at+i*step]=Blocks.DRIPSTONE_BLOCK.defaultBlockState();
        for(int i=base;i<length;i++){
            int left=length-i;
            b[at+i*step]=points[left==1?0:left==2?1:i==base?3:2];
        }
    }
}

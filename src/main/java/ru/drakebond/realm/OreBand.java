package ru.drakebond.realm;

import java.util.SplittableRandom;

/** Vertical profiles and connected vein shapes. Positions are in absolute block coordinates. */
enum OreBand {
    ADAMANT("adamant",CragTerrain.MIN+1,CragTerrain.MIN+1,-60,2.0/3,.578,0x27ec39b7L),
    TUNGSTEN("tungsten",-70,15,100,1,.575,0x71bcc3d1L),
    BISMUTH("bismuth",-21,0,120,2,.700,0x545ff195L),
    DRACONITE("draconite",100,CragTerrain.MAX-1,CragTerrain.MAX-1,2,.222,0x6a924aecL);

    // In an unbroken 1.20.1 stone column, all three vanilla diamond passes
    // together produce ~18.67 blocks per 16 x 16 x 81 eligible volume.
    static final double DIAMONDS=18.67/(16*16*81);
    private static final double MEAN_SIZE=.63*2 + .36*6 + .01*12;
    private static final int[] STEP={1,-1,16,-16,256,-256};
    final String id;
    final int min,peak,max;
    final double rate;
    private final long salt;
    private final double attempts;

    OreBand(String id,int min,int peak,int max,double rate,double meanWeight,long salt){
        this.id=id;
        this.min=min;
        this.peak=peak;
        this.max=max;
        this.rate=rate;
        this.salt=salt;
        // The narrow horns have much less stone near the top than at their
        // roots. The mean profile weights were measured across 8,192
        // CragTerrain chunks, counting only eligible stone in each band.
        this.attempts=256*DIAMONDS*rate/(meanWeight*MEAN_SIZE);
    }

    boolean contains(int y){return y>=min && y<=max;}

    double weight(int y){
        if(!contains(y))return 0;
        if(y==peak)return 1;
        double rise=y<peak ? (double)(y-min)/(peak-min) : (double)(max-y)/(max-peak);
        return .10+.90*rise;
    }

    @FunctionalInterface
    interface Target {
        void replace(OreBand ore,int x,int y,int z);
    }

    static void generate(long seed,int chunkX,int chunkZ,Target target){
        int[] offsets=new int[15];
        long chunkSeed=seed^(chunkX*341873128712L+chunkZ*132897987541L);
        for(OreBand ore:ALL){
            var random=new SplittableRandom(chunkSeed^ore.salt);
            // Include the one-layer halo for veins entering a band. The actual
            // output, not merely the centre, is clipped to the inclusive limits.
            for(int y=ore.min-1;y<=ore.max+1;y++){
                double chance=ore.attempts*ore.weight(Math.max(ore.min,Math.min(ore.max,y)));
                for(double draw=random.nextDouble();draw<chance;draw+=1){
                    int x=(chunkX<<4)+random.nextInt(16);
                    int z=(chunkZ<<4)+random.nextInt(16);
                    int roll=random.nextInt(100);
                    // Vanilla pass weights 7 : 4 : 1/9, with compact ore clusters.
                    int size=roll<63?random.nextInt(1,4):roll<99?random.nextInt(4,9):random.nextInt(9,16);
                    grow(ore,target,random,x,y,z,size,offsets);
                }
            }
        }
    }

    private static final OreBand[] ALL=values();

    private static void grow(OreBand ore,Target target,SplittableRandom random,
                             int x,int y,int z,int size,int[] offsets){
        // Local 4-bit coordinates around (8,8,8). Every addition shares a
        // face with a previous voxel. A vein can extend into the next chunk.
        offsets[0]=0x888;
        int count=1;
        next: for(int tries=0;count<size && tries<128;tries++){
            int candidate=offsets[random.nextInt(count)]+STEP[random.nextInt(6)];
            if(Math.abs((candidate&15)-8)>2 || Math.abs(((candidate>>4)&15)-8)>2
                    || Math.abs((candidate>>8)-8)>1)continue;
            for(int i=0;i<count;i++)if(offsets[i]==candidate)continue next;
            offsets[count++]=candidate;
        }
        for(int i=0;i<count;i++){
            int pos=offsets[i];
            int height=y+(pos>>8)-8;
            if(ore.contains(height))target.replace(ore,x+(pos&15)-8,height,z+((pos>>4)&15)-8);
        }
    }
}

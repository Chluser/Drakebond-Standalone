package ru.drakebond.realm;

import java.util.Arrays;

import static ru.drakebond.realm.CragTerrain.MIN;
import static ru.drakebond.realm.CragTerrain.MAX;
import static ru.drakebond.realm.CragTerrain.HEIGHT;

public final class OreCheck {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }

    private static void curve(OreBand band,int lo,int peak,int hi,double rate){
        check(band.min==lo && band.peak==peak && band.max==hi,"height limits");
        check(band.weight(peak)==1 && Math.abs(rate-band.rate)<1e-10,"rate or mode");
        check(band.weight(lo)>0 && band.weight(hi)>0,"inclusive bounds");
        for(int y=MIN;y<MAX;y++){
            if(y<lo || y>hi)check(band.weight(y)==0,"outside band");
            if(y>lo && y<=peak)check(band.weight(y)>band.weight(y-1),"rising side");
            if(y>=peak && y<hi)check(band.weight(y)>band.weight(y+1),"falling side");
        }
    }

    private static long fingerprint(long seed,int x,int z){
        long[] hash={0};
        OreBand.generate(seed,x,z,(type,a,y,b)->hash[0]=hash[0]*37+type.ordinal()+a*173L+y*71L+b);
        return hash[0];
    }

    public static void main(String[] args){
        curve(OreBand.ADAMANT,-95,-95,-60,2.0/3);
        curve(OreBand.TUNGSTEN,-70,15,100,1);
        curve(OreBand.BISMUTH,-21,0,120,2);
        curve(OreBand.DRACONITE,100,303,303,2);
        check(fingerprint(555,-4,9)==fingerprint(555,-4,9),"repeatability");
        check(fingerprint(555,-4,9)!=fingerprint(556,-4,9),"different world");
        int[][] hits=new int[4][HEIGHT];
        int[] across=new int[4];
        int samples=16384;
        for(int n=0;n<samples;n++){
            int cx=(n&127)-64,cz=(n>>7)-64;
            OreBand.generate(156389214L,cx,cz,(type,x,y,z)->{
                check(type.contains(y),"voxel outside band");
                int dx=x-(cx<<4),dz=z-(cz<<4);
                check(dx>=-2 && dx<=17 && dz>=-2 && dz<=17,"decoration area");
                if((x>>4)!=cx || (z>>4)!=cz)across[type.ordinal()]++;
                hits[type.ordinal()][y-MIN]++;
            });
        }
        // Check the distribution after veins have grown, including both ends.
        for(OreBand ore:OreBand.values()){
            int[] freq=hits[ore.ordinal()];
            check(across[ore.ordinal()]>0,"chunk seam");
            double total=Arrays.stream(freq).sum();
            double norm=0;
            for(int y=ore.min;y<=ore.max;y++)norm+=ore.weight(y);
            for(int y=ore.min;y<=ore.max;y+=6){
                int actual=0;
                double expected=0;
                for(int h=y;h<=Math.min(y+5,ore.max);h++){
                    actual+=freq[h-MIN];
                    expected+=total*ore.weight(h)/norm;
                }
                check(Math.abs(actual-expected)<Math.max(.1*expected,12*Math.sqrt(expected)),
                        "vertical profile "+ore+" Y="+y);
            }
        }
        System.out.println("PASS four ore curves, strict voxel limits, cross-chunk veins and seed stability");
    }
}

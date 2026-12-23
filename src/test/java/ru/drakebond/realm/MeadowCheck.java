package ru.drakebond.realm;

import java.util.Arrays;
import java.util.HashSet;
import static ru.drakebond.realm.CragTerrain.*;
import static ru.drakebond.realm.CragLandscape.*;

/** Pure worldgen regression checks. No registry or running world required. */
public final class MeadowCheck {
    private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static void bank(byte liquid,byte near,int x,int y,int z){
        if(near==AIR || fluid(near) && near!=liquid)
            throw new AssertionError("exposed liquid at "+x+","+y+","+z);
    }

    public static void main(String[] args){
        long[] totals=new long[BLOOD+1];
        var fingerprints=new HashSet<Long>();
        int exposedWater=0,caveWater=0,hot=0,columns=0;
        for(int i=1;i<=8;i++){
            long seed=5878368121L*i;
            long signature=0;
            for(int sz=-112;sz<144;sz+=16)for(int sx=-112;sx<144;sx+=16){
                var patch=new CragLandscape(seed,sx,sz,16);
                for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                    byte[] line=patch.column(x,z);
                    int wx=sx+x,wz=sz+z,top=patch.top(x,z)-MIN;
                    check(line[0]==BEDROCK && top>=1 && top<HEIGHT && line[top]!=AIR,"height");
                    if(x==15 && z==15){
                        var single=new CragLandscape(seed,wx,wz,1);
                        check(Arrays.equals(line,single.column(0,0)),"single column query");
                        check(single.top(0,0)==patch.top(x,z),"height query");
                    }
                    if(Math.hypot(wx-PORTAL_X,wz-PORTAL_Z)<=5)
                        check(top+MIN==LEDGE && line[top]==STONE,"portal floor");
                    for(int j=1;j<=top;j++){
                        byte b=line[j];
                        if(j+MIN<=BLOOD_LEVEL)check(b!=AIR && b!=LAVA && b!=WATER,"deep pool");
                        else check(b!=BLOOD,"blood above the deep layer");
                        totals[b]++;
                        if(!fluid(b))continue;
                        bank(b,line[j-1],wx,j+MIN,wz);
                        bank(b,patch.column(x-1,z)[j],wx,j+MIN,wz);
                        bank(b,patch.column(x+1,z)[j],wx,j+MIN,wz);
                        bank(b,patch.column(x,z-1)[j],wx,j+MIN,wz);
                        bank(b,patch.column(x,z+1)[j],wx,j+MIN,wz);
                        if(b==WATER){
                            signature=signature*31+wx*257+wz;
                            if(j==top)exposedWater++;
                            else if(line[j+1]==AIR)caveWater++;
                        }else if(b==LAVA)hot++;
                    }
                    for(int j=top+1;j<HEIGHT;j++)check(line[j]==AIR,"block above reported surface");
                    columns++;
                }
            }
            check(fingerprints.add(signature),"identical lake footprint across seeds");
        }
        check(exposedWater>500 && caveWater>500 && hot>500,"pools");
        check(totals[BLOOD]>1000 && BLOOD_LEVEL==-80,"deep blood");
        check(totals[TURF]>8000 && totals[DIRT]>8000 && totals[MOSS]>300 && totals[CINDERS]>300,"soil");
        var climates=new HashSet<String>();
        var regions=new CragTerrain(159891341L,0,0);
        for(int z=-2048;z<=2048;z+=64)for(int x=-2048;x<=2048;x+=64){
            var zone=regions.climate(x,z);
            if(zone.heat()>.9)climates.add("volcanic");
            else if(zone.wet()>.9 && zone.bloom()>.7)climates.add("meadow");
            else if(zone.wet()<.12 && zone.heat()<.1)climates.add("dry");
        }
        check(climates.size()==3,"regional variety in one world");
        System.out.println("PASS "+columns+" columns, "+fingerprints.size()+" seeds, shorelines, soil, query parity. "+
            "Surface water "+exposedWater+", cave water "+caveWater+", upper lava "+hot+", turf "+totals[TURF]);
    }
}

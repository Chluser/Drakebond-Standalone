package ru.drakebond.realm;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static ru.drakebond.realm.CragTerrain.*;

/** The surface pass samples a one-column border. Only the centre is written to the chunk. */
final class CragLandscape {
    static final byte TURF=6, DIRT=7, COARSE=8, MOSS=9, CLAY=10, CALCITE=11,
            CHAR=12, MAGMA=13, WATER=14, LAVA=15, CINDERS=16;
    private static final int GRID=44, REACH=42;
    private final Climate[] climate;
    final long seed;
    final int left,back;
    private final int stride;
    final CragTerrain terrain;
    private final List<Basin> pools=new ArrayList<>(3);
    private final byte[][] columns;
    private final int[] tops;

    CragLandscape(long seed,int left,int back,int size){
        this.seed=seed;
        this.left=left;
        this.back=back;
        this.stride=size+2;
        terrain=new CragTerrain(seed,left,back);
        climate=new Climate[size*size];
        for(int i=Math.floorDiv(left-1-REACH,GRID);i<=Math.floorDiv(left+size+REACH,GRID);i++)
            for(int j=Math.floorDiv(back-1-REACH,GRID);j<=Math.floorDiv(back+size+REACH,GRID);j++){
                Site s=candidate(i,j);
                if(s!=null && s.x+2*s.rx>=left-1 && s.x-2*s.rx<=left+size &&
                        s.z+2*s.rz>=back-1 && s.z-2*s.rz<=back+size && separated(s,i,j))place(s);
            }

        columns=new byte[stride*stride][HEIGHT];
        tops=new int[columns.length];
        for(int dz=-1;dz<=size;dz++)for(int dx=-1;dx<=size;dx++){
            int idx=index(dx,dz),x=left+dx,z=back+dz;
            byte[] line=columns[idx];
            int top=terrain.column(x,z,line);
            for(int i=0;i<pools.size();i++)top=pools.get(i).shape(terrain,x,z,line,top);
            // The very lowest open pockets in the night basalt share a lava
            // level. Filling all connected air below it leaves no loose edges.
            for(int y=MIN+1;y<=-80;y++)if(line[y-MIN]==AIR)line[y-MIN]=LAVA;
            tops[idx]=Math.max(top,-80);
        }
        for(int dz=0;dz<size;dz++)for(int dx=0;dx<size;dx++)soil(dx,dz);
    }

    private int index(int x,int z){return (z+1)*stride+x+1;}
    byte[] column(int x,int z){return columns[index(x,z)];}
    int top(int x,int z){return tops[index(x,z)];}
    static boolean fluid(byte b){return b==WATER || b==LAVA;}

    Climate climate(int dx,int dz){return climate[dz*(stride-2)+dx];}

    private record Site(long key,int x,int z,int rx,int rz,double priority,Climate zone){}

    private Site candidate(int i,int j){
        long key=net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(seed+341873128712L*i+132897987541L*j);
        int x=i*GRID+(int)(GRID*unit(key,130,0)),z=j*GRID+(int)(GRID*unit(key,131,0));
        Climate zone=terrain.climate(x,z);
        if(unit(key,132,0)>.19+.78*zone.wet()+.69*zone.heat())return null;
        // A wide distribution of radii favours small backwaters over large lakes.
        double scale=unit(key,133,0);
        int rx=7+(int)((6+9*scale)*unit(key,134,0));
        int rz=7+(int)((6+9*scale)*unit(key,135,0));
        if(Math.hypot((x-PORTAL_X)/(rx+7.),(z-PORTAL_Z)/(rz+7.))<2)return null;
        return new Site(key,x,z,rx,rz,unit(key,136,0),zone);
    }

    // Only the higher-priority catchment may occupy overlapping space. Check
    // neighbours even outside the chunk so results never depend on load order.
    private boolean separated(Site s,int i,int j){
        for(int a=i-2;a<=i+2;a++)for(int b=j-2;b<=j+2;b++){
            if(a==i && b==j)continue;
            Site other=candidate(a,b);
            if(other==null || Math.abs(s.x-other.x)>=2*(s.rx+other.rx) ||
                    Math.abs(s.z-other.z)>=2*(s.rz+other.rz))continue;
            if(other.priority>s.priority || other.priority==s.priority && other.key>s.key)return false;
        }
        return true;
    }

    private int sample(int x,int z,byte[] line){
        return new CragTerrain(seed,x,z).column(x,z,line);
    }

    private void place(Site s){
        byte[] line=new byte[HEIGHT];
        int x=s.x,z=s.z,rx=s.rx,rz=s.rz;
        int center=sample(x,z,line);
        if(center<-71)return;
        boolean approach=x+2*rx>=-36 && x-2*rx<=64 && z+2*rz>=-5 && z-2*rz<=95;
        boolean thin=line[center-8-MIN]==AIR;
        boolean ground=false;
        int low=center;
        // A shelf too narrow for a lake can still support a smaller tarn.
        for(int pass=0;pass<2;pass++){
            low=center;
            int high=center;
            boolean hollow=thin;
            for(int k=0;k<8;k++){
                double angle=k*Math.PI/4;
                int y=sample(x+(int)Math.round(rx*1.14*Math.cos(angle)),z+(int)Math.round(rz*1.14*Math.sin(angle)),line);
                low=Math.min(low,y);
                high=Math.max(high,y);
                if(y>MIN+10 && line[y-8-MIN]==AIR)hollow=true;
            }
            ground=!approach && !hollow && low>-70 && high<83 && high-low<24;
            if(ground || pass==1 || approach || thin || Math.max(rx,rz)<10)break;
            rx=Math.max(7,rx*2/3);
            rz=Math.max(7,rz*2/3);
        }
        int cavernLevel=-34-(int)(unit(s.key,137,0)*24);
        boolean cave=low-cavernLevel>=18 && (!ground || unit(s.key,138,0)<.09);
        if(!ground && !cave)return;
        int level=cave?cavernLevel:(center+low)/2-1;
        double fire=s.zone.heat()*.96+(1-s.zone.wet())*(cave?.44:.18)+(level<-46?.19:0);
        pools.add(new Basin(x,z,rx,rz,level,unit(s.key,139,0)<fire,cave));
    }

    private record Basin(int cx,int cz,int rx,int rz,int level,boolean hot,boolean cave){
        int shape(CragTerrain t,int x,int z,byte[] line,int top){
            double u=(x-cx)/(double)rx,v=(z-cz)/(double)rz;
            double radius=Math.sqrt(u*u+v*v);
            if(radius>=2)return top;
            int field=cave?114:100;
            double detail=t.noise(field,x,z,5),warp=t.noise(field+1,x,z,9);
            double shoal=t.noise(field+2,x,z,3.8);
            // Warp the waterline more than the outer lip so coves stay inside
            // the catchment. Separate fields prevent stacked pools from matching.
            double r=radius+(.26*warp+.14*detail+.085*shoal)*(1-ramp(1.05,1.9,radius));
            if(r>=1.72)return top;
            double ridge=t.noise(field+3,x,z,4.7);
            int bank=level+(int)Math.round((.92+.83*ridge+.44*detail)*(1+1.6*ramp(1,1.56,r)));
            bank=Math.max(level,bank);
            int bed=level-1-(int)Math.round((hot?3:5)*(1-ramp(.14,1,r))*(.91+.28*ridge));
            boolean spur=hot && r>.61 && r<1.38 && ridge+.48*shoal>.53;
            if(spur)bank=level+1+(int)(6*(ridge+.48*shoal-.53));
            byte stone=level<-24?BASALT:STONE;
            boolean pool=r<1 && !spur;
            int floor=pool?bed:bank;
            int roof=level+3+(int)Math.round((11+3*detail+2*warp)*(1-ramp(.48,1.72,r)));
            if(cave){
                int edge=level+2+(int)Math.round(10*ramp(1.34,1.72,r));
                if(edge>=roof)return top;
                if(r>1.34)floor=Math.max(floor,edge-1);
                // Open the chamber into any intersecting natural tunnels.
                if(floor<roof)Arrays.fill(line,floor-MIN+1,roof-MIN+1,AIR);
            }else{
                floor=(int)Math.round(lerp(floor,top,ramp(1.39,1.72,r)));
                if(floor>top)Arrays.fill(line,top-MIN+1,floor-MIN+1,stone);
                if(floor<top)Arrays.fill(line,floor-MIN+1,top-MIN+1,AIR);
            }
            // A continuous stone liner runs below the water and up the bank.
            // Its width exceeds one block even on the smallest, most indented shore.
            int bottom=Math.max(MIN+1,level-8);
            if(r<1.46){
                for(int y=bottom;y<=floor;y++)if(line[y-MIN]==AIR)line[y-MIN]=stone;
            }
            if(spur){
                Arrays.fill(line,level-5-MIN,floor-MIN+1,BASALT);
                line[floor-MIN]=CHAR;
            }else if(pool){
                line[bed-MIN]=hot?(detail>.36?MAGMA:CHAR):(warp+detail>.05?CLAY:stone);
                Arrays.fill(line,bed-MIN+1,level-MIN+1,hot?LAVA:WATER);
            }else if(r<1.25+.12*warp && line[floor-MIN]!=AIR){
                if(hot)line[floor-MIN]=detail>.53?MAGMA:CHAR;
                else if(detail>.21)line[floor-MIN]=detail>.65?CALCITE:CLAY;
            }
            top=Math.max(top,pool?level:floor);
            while(line[top-MIN]==AIR)top--;
            return top;
        }
    }

    private void soil(int dx,int dz){
        int x=left+dx,z=back+dz;
        int pos=index(dx,dz),y=tops[pos];
        byte[] c=columns[pos];
        int h=y-MIN;
        Climate zone=terrain.climate(x,z);
        climate[dz*(stride-2)+dx]=zone;
        if(c[h]<STONE || c[h]>BASALT || y>88 || y<-51 || c[h-1]==AIR)return;
        double distance=Math.hypot(x-PORTAL_X,z-PORTAL_Z);
        if(distance<5.7)return;
        int a=tops[pos-1],b=tops[pos+1],d=tops[pos-stride],e=tops[pos+stride];
        int relief=Math.max(Math.max(a,b),Math.max(d,e))-Math.min(Math.min(a,b),Math.min(d,e));
        int fall=y-Math.min(Math.min(a,b),Math.min(d,e));
        double patch=terrain.noise(74,x,z,6);
        double moisture=terrain.noise(73,x,z,21)*.71+zone.wet()-.42;
        double heat=zone.heat()*ramp(8,31,distance);
        if(relief>3 || fall>1 || y>63+moisture*17+patch*6)return;
        if(heat+.37*patch>.7){
            double ash=terrain.noise(222,x,z,8);
            c[h]=ash>.31?CINDERS:patch>.42?CHAR:BASALT;
            return;
        }
        if(relief==3 && patch<.28 || moisture+.47*patch<-.83+heat*.39)return;
        if(distance<7.5 && patch<.25)return;
        int depth=2+(int)Math.round((moisture+1)*.86);
        if(fall>0)depth=2;
        // Avoid exposed strips of dirt along the underside of an arch.
        for(int i=2;i<=depth;i++)if(c[h-i]==AIR){depth=i-1;break;}
        c[h]=patch>.56 && moisture>.28?MOSS:patch+moisture*.76<-.67?COARSE:TURF;
        for(int i=1;i<depth && c[h-i]>=STONE && c[h-i]<=BASALT;i++)c[h-i]=DIRT;
    }
}

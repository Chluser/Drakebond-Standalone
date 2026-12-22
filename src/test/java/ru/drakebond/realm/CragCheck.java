package ru.drakebond.realm;

import java.util.Arrays;
import java.util.Random;

import static ru.drakebond.realm.CragTerrain.*;

public final class CragCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}

    private static int walkFromGate(long seed) {
        final int W=56,D=82;
        int[] top=new int[W*D];
        byte[] strip=new byte[HEIGHT];
        for(int cz=0;cz<96;cz+=16)for(int cx=0;cx<80;cx+=16){
          var s=new CragTerrain(seed,cx,cz);
          for(int z=cz;z<cz+16;z++)for(int x=cx;x<cx+16;x++){
            if(x<8||x>=W+8||z<8||z>=D+8)continue;
            int y=s.column(x,z,strip);top[(z-8)*W+x-8]=y;
          }
        }
        // Start just beyond the south rim, finish over the middle of the arch.
        int start=4*W+1,goal=W*57;
        int[] steps=new int[top.length],q=new int[steps.length];
        Arrays.fill(steps,-1);q[0]=start;steps[start]=0;
        int first=0,last=1;
        while(first<last){
          int a=q[first++];
          if(a==goal)return steps[a];
          for(int d:new int[]{1,-1,W,-W}){
            int b=a+d;
            if(b<0||b>=q.length||Math.abs(a%W-b%W)>1||steps[b]!=-1||Math.abs(top[b]-top[a])>1)continue;
            steps[b]=steps[a]+1;q[last++]=b;
          }
        }
        return -1;
      }

    public static void main(String[] args){
        Random r=new Random(58264);
        int[] counts=new int[6];
        int low=MAX,high=MIN,overhang=0,columns=0;
        byte[] line=new byte[HEIGHT],other=new byte[HEIGHT];
        for(int i=0;i<32;i++){
            long seed=r.nextLong();
            var home=new CragTerrain(seed,0,0);
            for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                if((x-8)*(x-8)+(z-8)*(z-8)>121)continue;
                check(home.column(x,z,line)==LEDGE && line[LEDGE-MIN]==STONE,"portal landing");
                for(int y=1;y<=LEDGE-MIN;y++)check(line[y]!=AIR,"solid apron");
            }
            // The south pass crosses the spine of the entry bridge. There must be room
            // to fly through it, not just a valley with a solid wall in the middle.
            for(int x=-4;x<=4;x++)for(int z=53;z<=61;z++){
                int wx=x+8,wz=z+8;
                var bridge=new CragTerrain(seed,wx&~15,wz&~15);
                int y=bridge.column(wx,wz,line);
                if(z==57)check(y>=8,"missing arch crest");
                for(int h=-27;h<=-8;h++)check(line[h-MIN]==AIR,"obstructed pass");
            }
            for(int test=0;test<40;test++){
                int x0=(r.nextInt(48000000)-24000000)&~15;
                int z0=(r.nextInt(48000000)-24000000)&~15;
                var tile=new CragTerrain(seed,x0,z0);
                var alt=new CragTerrain(seed,x0+1,z0+1);
                for(int dx=0;dx<16;dx+=2)for(int dz=0;dz<16;dz+=2){
                    int x=x0+dx+1,z=z0+dz+1,top=tile.column(x,z,line);
                    if(dx==14 || dz==14){
                        check(alt.column(x,z,other)==top && Arrays.equals(line,other),"patch mismatch");
                    }
                    low=Math.min(low,top);
                    high=Math.max(high,top);
                    check(line[0]==BEDROCK && top>=MIN+1 && top<MAX && line[top-MIN]!=AIR,"world bounds");
                    boolean opening=false;
                    for(int n=1;n<HEIGHT;n++){
                        int id=line[n];
                        check(id>=AIR && id<=BASALT && id!=BEDROCK,"invalid material");
                        check(n<=top-MIN || id==AIR,"wrong top");
                        if(n<top-MIN-8 && id==AIR)opening=true;
                        counts[id]++;
                    }
                    if(opening)overhang++;
                    columns++;
                }
            }
        }
        for(int i=0;i<96;i++){
            check(walkFromGate(i*132897987541L)>0,"no continuous approach at seed index "+i);
        }
        check(high>215 && low<-42 && overhang>5000,"terrain relief");
        for(int i=2;i<=5;i++)check(counts[i]>10000,"missing rock");
        System.out.println("PASS "+columns+" columns, 32 seeds, 96 walking routes, top Y "+low+".."+high+
                ", caves/overhangs "+overhang+", palette "+Arrays.toString(counts));
    }
}

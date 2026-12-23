package ru.drakebond;

import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

/** Local height-field A*. Unknown cells are closed. Altitude is the height of
 * the feet, so a high saddle can be crossed without taking a long detour. */
final class SkyRoute {
    static final int STEP=7, EXTENT=9, WIDTH=EXTENT*2+1, CLOSED=10000;
    static final double LEG=500;
    interface Floor { int minimum(int x,int z); }

    static Vec3 destination(Vec3 from,double angle,double altitude){
        return new Vec3(from.x+LEG*Math.cos(angle),altitude,from.z+LEG*Math.sin(angle));
    }

    private record Node(int x,int z,double altitude,double cost,double score,Node parent){}
    private final Floor floor;
    private final int[] levels=new int[WIDTH*WIDTH];
    private final double[] costs=new double[WIDTH*WIDTH];
    private final PriorityQueue<Node> queue=new PriorityQueue<>(Comparator.comparingDouble(Node::score));
    private int ox,oz;

    SkyRoute(Floor floor){this.floor=floor;}
    private static int index(int x,int z){return (z+EXTENT)*WIDTH+x+EXTENT;}
    private int minimum(int x,int z){
        int i=index(x,z);
        if(levels[i]==Integer.MIN_VALUE)levels[i]=floor.minimum(ox+x*STEP,oz+z*STEP);
        return levels[i];
    }

    Vec3 next(Vec3 start,Vec3 target){
        ox=(int)Math.floor(start.x);
        oz=(int)Math.floor(start.z);
        double tx=target.x-start.x,tz=target.z-start.z;
        double distance=Math.hypot(tx,tz);
        if(distance<1)return target;
        // Keep the true bearing over open ground, including headings that are
        // not aligned with the search grid. Switch to A* before reaching a ridge.
        double crest=Double.NEGATIVE_INFINITY;
        double end=Math.min(distance,STEP*8);
        for(double ray=0;ray<end;ray+=STEP){
            double ahead=Math.min(end,ray+STEP);
            int safe=floor.minimum((int)Math.floor(start.x+tx*ahead/distance),(int)Math.floor(start.z+tz*ahead/distance));
            if(safe>=CLOSED){crest=CLOSED;break;}
            if(safe>start.y+Math.max(-ahead*.5,Math.min(ahead*.55,target.y-start.y)))
                crest=Math.max(crest,safe-Math.max(0,ahead-12)*.48);
        }
        if(crest==Double.NEGATIVE_INFINITY)return target;
        double fraction=Math.min(1,STEP*8/distance);
        int gx=(int)Math.round(tx*fraction/STEP),gz=(int)Math.round(tz*fraction/STEP);
        Arrays.fill(levels,Integer.MIN_VALUE);
        Arrays.fill(costs,Double.POSITIVE_INFINITY);
        queue.clear();
        // Keep the search bounded independently of the 500-block destination.
        Node root=new Node(0,0,start.y,0,0,null),best=root;
        queue.add(root);
        costs[index(0,0)]=0;
        double bestRemaining=Math.hypot(gx,gz)*STEP;
        for(int budget=0;budget<85 && !queue.isEmpty();budget++){
            Node n=queue.poll();
            if(n.cost>costs[index(n.x,n.z)])continue;
            double remaining=Math.hypot(n.x-gx,n.z-gz)*STEP;
            if(remaining<bestRemaining){best=n;bestRemaining=remaining;}
            if(remaining==0)break;
            for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
                int x=n.x+dx,z=n.z+dz;
                if((dx==0 && dz==0)||Math.abs(x)>EXTENT||Math.abs(z)>EXTENT)continue;
                int index=index(x,z);
                boolean diagonal=dx!=0 && dz!=0;
                double length=diagonal?STEP*1.41421356:STEP;
                if(costs[index]<=n.cost+length)continue;
                int required=minimum(x,z);
                if(diagonal)required=Math.max(required,Math.max(minimum(n.x,z),minimum(x,n.z)));
                if(required>=CLOSED)continue;
                double y=Math.max(required,n.altitude-length*.42);
                double rise=Math.max(0,y-n.altitude);
                double cost=n.cost+length+rise*1.75+Math.max(0,y-start.y)*.035;
                if(cost>=costs[index])continue;
                costs[index]=cost;
                queue.add(new Node(x,z,y,cost,cost+1.12*STEP*Math.hypot(gx-x,gz-z),n));
            }
        }
        // A broad ridge can exhaust the local search before any expensive
        // climb leaves the queue. Start climbing while there is still runway.
        if(bestRemaining>0 && crest>start.y && crest<CLOSED){
            double advance=Math.min(9,distance);
            return new Vec3(start.x+tx*advance/distance,crest+2,start.z+tz*advance/distance);
        }
        if(best==root){
            // Short approach or the edge of active terrain.
            if(gx==0 && gz==0)return target;
            return start;
        }
        // Anticipate the steepest upcoming climb. Only skip collinear nodes:
        // cutting a corner would throw away the clearance checked above.
        double height=start.y+Math.max(-12,Math.min(12,target.y-start.y));
        Node waypoint=best;
        for(Node n=best;n!=root;n=n.parent){
            double range=STEP*Math.hypot(n.x,n.z);
            height=Math.max(height,n.altitude-Math.max(0,range-11)*.53);
            if(n.parent!=root && (n.x*n.parent.z!=n.z*n.parent.x || range>26))waypoint=n.parent;
        }
        double x=start.x+waypoint.x*STEP,z=start.z+waypoint.z*STEP;
        if(bestRemaining==0 && fraction==1 && waypoint==best){x=target.x;z=target.z;}
        return new Vec3(x,height,z);
    }
}

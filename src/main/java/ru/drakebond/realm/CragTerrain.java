package ru.drakebond.realm;

import net.minecraft.world.level.levelgen.RandomSupport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A pure column sampler. A patch only caches the spires whose footprints reach
 * its chunk. It never requests another chunk or depends on generation order. */
final class CragTerrain {
    static final int MIN=-96, HEIGHT=400, MAX=MIN+HEIGHT;
    static final byte AIR=0,BEDROCK=1,STONE=2,TUFF=3,SHALE=4,BASALT=5;
    static final int PORTAL_X=8, PORTAL_Z=8, LEDGE=4;
    private static final int CELL=88;
    private final long seed;
    private final List<Spire> spires=new ArrayList<>();

    CragTerrain(long seed,int minX,int minZ){
        this.seed=seed;
        int left=minX-PORTAL_X, back=minZ-PORTAL_Z;
        // Leave the flight corridor open. Each bank gets its own sequence of
        // heights, spacing and lean, including the first ridges seen from the gate.
        if(left<160 && left>-175 && back<220 && back>-108){
            for(int side=-1;side<=1;side+=2){
                long ridge=mix(seed,side,29);
                int z=19+(int)(unit(ridge,0,1)*24);
                for(int n=1;z<137;n++){
                    double radius=21+unit(ridge,n,2)*14;
                    int x=side*(int)(radius+21+unit(ridge,n,3)*27);
                    double height=65+unit(ridge,n,4)*84;
                    double angle=(side==1?Math.PI:0)+(unit(ridge,n,5)-.5)*2.65;
                    add(left,back,x,z,radius,height,angle,.44+unit(ridge,n,6)*.46);
                    z+=31+(int)(unit(ridge,n,7)*27);
                }
            }
        }
        for(int i=Math.floorDiv(left-115,CELL);i<=Math.floorDiv(left+130,CELL);i++)
            for(int j=Math.floorDiv(back-115,CELL);j<=Math.floorDiv(back+130,CELL);j++){
                long site=mix(seed+31337,i,j);
                int x=i*CELL+14+(int)(unit(site,1,0)*60);
                int z=j*CELL+14+(int)(unit(site,2,0)*60);
                if(Math.abs(x)<105 && z>-51 && z<129)continue;
                double crags=ramp(-.63,.66,noise(90,x,z,206)+.31*noise(91,x,z,86));
                if(unit(site,3,0)<.04+.36*(1-crags))continue;
                double r=22+unit(site,4,0)*28;
                double strength=unit(site,5,0);
                double summit=73+strength*strength*181;
                double angle=unit(site,6,0)*Math.PI*2;
                double lean=.45+unit(site,7,0)*.52;
                add(left,back,x,z,r,summit,angle,lean);
                if(strength>.65-.55*crags){
                    // Smaller secondary fangs share the direction of their parent ridge.
                    add(left,back,x-(int)(Math.sin(angle)*r*.69),z+(int)(Math.cos(angle)*r*.69),
                            r*.59,summit*.64,angle+.23,lean);
                }
            }
    }

    private void add(int x,int z,int cx,int cz,double radius,double height,double angle,double lean){
        double reach=radius*1.65+12;
        // Include a one-block slope stencil on all four sides of the tile.
        if(cx<x-1-reach || cx>x+16+reach || cz<z-1-reach || cz>z+16+reach)return;
        spires.add(new Spire(cx,cz,radius,height,Math.cos(angle),Math.sin(angle),lean));
    }

    // Three tapering octagonal frusta form a horn. Intersect the vertical line
    // with the side planes, retaining the underside wherever a tip curls outward.
    private record Spire(int x,int z,double radius,double height,double cos,double sin,double lean){
        private static final double[] LEVEL={0,.34,.71,1};
        private static final double[] WIDTH={1,.57,.29,.047};
        private static final double[] BEND={0,.105,.43,1};
        int stamp(byte[] column,double wx,double wz,int top,double detail){
            double dx=wx-x,dz=wz-z;
            double u=dx*cos+dz*sin,v=Math.abs(dz*cos-dx*sin)*1.24;
            if(v>radius || Math.abs(u)>radius*1.25)return top;
            double base=Math.min(top,12),rise=height+detail-base;
            for(int k=0;k<3;k++){
                double r=radius*WIDTH[k],taper=r-radius*WIDTH[k+1];
                if(v>r)break;
                double shift=radius*lean*BEND[k], drift=radius*lean*(BEND[k+1]-BEND[k]);
                double lo=0, hi=Math.min(1,(r-v)/taper);
                for(int face=0;face<2;face++){
                    double a=face==0?1:1.415;
                    double half=r*a-(face==0?0:v), shrink=taper*a;
                    hi=Math.min(hi,(u-shift+half)/(drift+shrink));
                    double speed=drift-shrink;
                    if(speed>0)lo=Math.max(lo,(u-shift-half)/speed);
                    else if(speed<0)hi=Math.min(hi,(u-shift-half)/speed);
                    else if(u>shift+half)hi=-1;
                }
                if(hi<lo)continue;
                double y0=base+rise*LEVEL[k],h=rise*(LEVEL[k+1]-LEVEL[k]);
                int first=(int)Math.floor(y0+lo*h), last=(int)Math.floor(y0+hi*h);
                Arrays.fill(column,first-MIN,last-MIN+1,STONE);
                top=Math.max(top,last);
            }
            return top;
        }
    }

    private static long mix(long salt,int i,int j){
        return RandomSupport.mixStafford13(salt + i*341873128712L + j*132897987541L);
    }
    static double unit(long salt,int i,int j){return (mix(salt,i,j)>>>11)*0x1.0p-53;}
    private static double ease(double t){return t*t*(3-2*t);}
    static double ramp(double a,double b,double v){return ease(Math.min(1,Math.max(0,(v-a)/(b-a))));}
    static double lerp(double a,double b,double t){return a+(b-a)*t;}
    double noise(int id,double x,double z,double scale){
        double u=x/scale,v=z/scale;
        int i=(int)Math.floor(u),j=(int)Math.floor(v);
        long key=seed+id*73428767L;
        double t=ease(u-i);
        return 2*lerp(lerp(unit(key,i,j),unit(key,i+1,j),t),
                lerp(unit(key,i,j+1),unit(key,i+1,j+1),t),ease(v-j))-1;
    }

    // Independent long wavelengths: neighbouring valleys can share a climate
    // without sharing the same ground cover, flowers or cave formations.
    record Climate(double heat,double wet,double bloom){}
    Climate climate(int x,int z){
        double u=x+noise(81,x,z,74)*38, v=z+noise(82,x,z,87)*47;
        double heat=ramp(.15,.64,noise(83,u,v,176)+.26*noise(84,u,v,69));
        double wet=ramp(-.52,.46,noise(85,u,v,148)+.31*noise(86,u,v,55));
        double flower=ramp(-.42,.51,noise(87,u,v,107));
        return new Climate(heat,wet*(1-heat),flower);
    }

    /** Returns the top solid Y and writes the column bottom to top, including cavities. */
    int column(int worldX,int worldZ,byte[] out){
        Arrays.fill(out,AIR);
        int x=worldX-PORTAL_X,z=worldZ-PORTAL_Z;
        double dist=Math.sqrt((double)x*x+(double)z*z);
        out[0]=BEDROCK;
        if(dist<=11){
            Arrays.fill(out,1,59,BASALT);
            Arrays.fill(out,59,LEDGE-MIN+1,STONE);
            return LEDGE;
        }
        double away=ramp(65,192,dist);
        double grain=noise(1,x,z,4), shelf=noise(2,x,z,14),wide=noise(3,x,z,87);
        double bend=noise(4,x,z,69)*23+noise(5,x,z,158)*52;
        double across=x+away*bend+noise(6,x,z,34)*7;
        int lane=(int)Math.floor(across/212+.5);
        double channel=across-lane*212;
        double width=31+9*noise(7,x,z,63);
        double bank=ramp(width-17,width+9,Math.abs(channel)+grain*1.7+shelf*5);
        // Secondary fractures occasionally breach the ridges between the main valleys.
        double branch=z+x*.57+noise(8,x,z,85)*49;
        double cleft=Math.abs(branch-337*Math.floor((branch+168.5)/337));
        bank*=1-away*(1-ramp(5,22,cleft+2*grain))*ramp(-.72,.05,noise(9,x,z,141));
        double floor=-61+wide*11+noise(10,x,z,23)*6;
        double rolling=ramp(-.65,.62,noise(90,x,z,206));
        double land=22+wide*32+(noise(11,x,z,38)*14+shelf*6)*(.4+.83*rolling);
        double raw=lerp(floor,land,bank);
        double rough=grain*1.42+noise(12,x,z,9)*2.8;
        // Keep the terraced canyon walls. Fine sediment softens the high plains.
        double meadow=ramp(.73,1,bank);
        double terraced=lerp(raw,Math.floor(raw/6)*6,.45*(1-meadow))+rough*(1-.83*meadow);
        // A tongue of rock joins the arrival shelf to the plateau behind it.
        double approach=1-ramp(11,32+7*shelf,dist);
        approach=Math.max(approach,(1-ramp(7,42,Math.abs(x+shelf*4)))*(1-ramp(24,92,-z))*(1-ramp(-12,19,z)));
        int top=(int)Math.round(lerp(terraced,LEDGE,approach));
        top=Math.max(MIN+10,top);
        Arrays.fill(out,1,top-MIN+1,STONE);

        double px=x+noise(13,x,z,19)*4.2+grain*.96;
        double pz=z+noise(14,x,z,23)*4.8+shelf*1.25;
        if(dist>17)for(int i=0;i<spires.size();i++)
            top=spires.get(i).stamp(out,px,pz,top,grain*2+shelf*4);

        // Rib-shaped bridges are solid intervals above an open canyon. Each is
        // anchored at both ends and narrows toward the middle of the span.
        if(Math.abs(channel)<60){
            int span=(int)Math.floor((z-57)/188.0+.5);
            long key=mix(seed+47,lane,span);
            boolean entrance=lane==0 && span==0;
            if(entrance || unit(key,1,1)>.25){
                double center=57+span*188+(entrance?0:unit(key,2,2)*76-38);
                double tilt=entrance?.18:unit(key,3,3)*.84-.42;
                double axis=entrance?x:channel;
                double along=z-center-axis*tilt-3.8*Math.sin(axis*.075);
                double t=Math.min(1,Math.abs(axis)/46);
                double rim=noise(35,x,z,7);
                double half=Math.max(3.6,(entrance?5.3:3.9+unit(key,4,4)*4)+5*t*t+shelf*1.6+grain+rim*.85);
                if(Math.abs(along)<half){
                    double edge=ramp(.43,1,Math.abs(along)/half);
                    int crest=(int)Math.floor((entrance?16:13+unit(key,5,5)*48)-t*t*10
                            +shelf*1.75*(entrance?ramp(1.6,4,Math.abs(along)):1)+edge*(rough-2.8));
                    int bottom=(int)Math.floor(crest-5-(entrance?46:68)*t*t*t+rough*.85-edge*2);
                    bottom=Math.min(crest,Math.max(MIN+1,bottom));
                    if(t==1)bottom=Math.min(top,bottom);
                    // Notches in the edges expose overlapping lips of stone rather
                    // than extruding a flat-sided slab down from the bridge deck.
                    for(int y=bottom;y<=crest;y++){
                        double notch=noise(65,x+z*.5,y,6)*1.95+grain*.7;
                        if(half-Math.abs(along)>notch || y==crest || t>.88){
                            out[y-MIN]=STONE;
                            top=Math.max(top,y);
                        }
                    }
                }
            }
        }

        // A winding shelf joins the arrival terrace to the first crossing.
        // Blend its shoulders into the surrounding rock without cutting a straight road.
        if(x>4 && x<56 && z>-9 && z<83){
            double pathZ=1+(x-10)*.27;
            double pathX=34+4*Math.sin((z-8)*.055);
            double bendDistance=Math.hypot(x-34,z-8);
            double east=x<34?Math.abs(z-pathZ):bendDistance;
            double south=z<8?bendDistance:Math.hypot(x-pathX,Math.max(0,z-67));
            double distance=Math.min(east,south);
            if(distance<14){
                double weight=1-ramp(2.4,11+shelf*2+grain,distance);
                double step=east<south?4+ramp(10,34,x)*4:8+Math.sin((z-8)*.042)*3;
                int ledge=(int)Math.round(lerp(top,step,weight));
                if(ledge>top)Arrays.fill(out,top-MIN+1,ledge-MIN+1,STONE);
                else if(ledge<top){
                    Arrays.fill(out,ledge-MIN+1,top-MIN+1,AIR);
                    // A shelf can cut through a projecting horn or arch. Keep the
                    // walking surface connected through that hollow slice.
                    if(out[ledge-MIN]==AIR){
                        int below=ledge-1;
                        while(below>MIN && out[below-MIN]==AIR)below--;
                        Arrays.fill(out,below-MIN+1,ledge-MIN+1,STONE);
                    }
                }
                top=ledge;
            }
        }
        // A high bank can rise through the deck. Ease that ridge into the
        // walkable crown while preserving the bridge's hollow underside.
        if(z>38 && z<86 && Math.abs(x)<44){
            double side=Math.abs(z-57-.18*x-3.8*Math.sin(x*.075));
            if(side<9){
                double t=x/46.0;
                int crest=(int)Math.floor(16-10*t*t);
                double weight=(1-ramp(1.9,9,side))*(1-ramp(35,44,Math.abs(x)));
                int grade=(int)Math.round(lerp(top,crest,weight));
                if(top>grade && out[grade-MIN]!=AIR){
                    Arrays.fill(out,grade-MIN+1,top-MIN+1,AIR);
                    top=grade;
                }
            }
        }
        // Two intersecting tunnel levels. Their floors stay above the unbroken bedrock.
        int deep=(int)(-60+18*noise(15,x,z,59));
        int low=(int)(-27+24*noise(16,x,z,71));
        double caverns=noise(92,x,z,136);
        hollow(out,deep,13+4*caverns-43*Math.abs(noise(17,x,z,42))+grain*1.5);
        double chamber=15-5*caverns-55*Math.abs(noise(18,x,z,53))+shelf*3;
        // Leave headroom under the approach so a cavern cannot sever it.
        if(x>=-12 && x<49 && z>=-12 && z<75)chamber=Math.min(chamber,-low);
        hollow(out,low,chamber);
        while(out[top-MIN]==AIR)top--;
        double dip=wide*10+noise(19,x,z,36)*6+shelf*1.9+grain*.7;
        int seam=(int)Math.floor(dip);
        int root=(int)(-26+dip*1.6+noise(20,x,z,8)*5);
        int cap=(int)(89+noise(21,x,z,75)*38+dip);
        int purple=2+(int)(2.6*(1+noise(22,x,z,27)));
        int pale=(int)(noise(23,x,z,42)*7);
        int drift=(int)(noise(24,x,z,52)*9);
        for(int i=1;i<=top-MIN;i++){
            if(out[i]==AIR)continue;
            int y=i+MIN;
            int layer=Math.floorMod(y-seam+13+(y*drift>>6),45);
            if(y<root)out[i]=BASALT;
            else if(layer<purple || layer==purple+3 && purple>=6)out[i]=SHALE;
            else if(y>=cap && (layer<16 || layer>21) || layer>=28 && layer<28+pale)out[i]=TUFF;
        }
        return top;
    }

    private static void hollow(byte[] out,int mid,double radius){
        if(radius<=0)return;
        int a=Math.max(1,(int)Math.ceil(mid-radius)-MIN),b=(int)Math.floor(mid+radius)-MIN;
        if(a<=b)Arrays.fill(out,a,b+1,AIR);
    }
}

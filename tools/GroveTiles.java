import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Original 16 px tiles. Run with Java 17 from the project root. */
class GroveTiles {
    static BufferedImage tile;
    static final String DIR="src/main/resources/assets/drakebond/textures/block/";
    static void start(){tile=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);}
    static void p(int x,int y,int c){tile.setRGB(x&15,y&15,0xff000000|c);}
    static void save(String name) throws Exception {
        File f=new File(DIR+name+".png");f.getParentFile().mkdirs();
        ImageIO.write(tile,"png",f);
    }
    static void stamp(int x,int y,char key,String[] pattern,int[] ink){
        for(int j=0;j<pattern.length;j++)for(int i=0;i<pattern[j].length();i++){
            int v=pattern[j].charAt(i)-key;
            if(v>=0&&v<ink.length)p(i+x,j+y,ink[v]);
        }
    }
    static void canopy(String name,int[] ink,int stage) throws Exception {
        start();
        Random random=new Random(731365);
        for(int y=0;y<16;y++)for(int x=0;x<16;x++)
            if(random.nextFloat()>.51f+.10f*stage)p(x,y,ink[random.nextInt(2)]);
        int[] bark={0x33231a,0x68472c,0x825a36};
        for(int j=0;j<16;j++){
            int x=(j+j/3-2)&15;
            p(x,j,bark[0]);p(x+1,j,bark[1]);
            if(j%4==0)p(x+2,j,ink[2]);
            int z=(16-j/2)&15;
            p(z,j,bark[1]);
        }
        String[][] stamps={
            {".443","352.","12.."},
            {"35.","254","123",".1."},
            {"..4",".43","351","21."},
            {"44.","352",".1."},
            {"...4",".443","352.","21.."}
        };
        int[][] coords={{0,0},{5,1},{9,0},{13,2},{2,4},{7,4},{11,5},{15,6},
          {0,8},{4,7},{7,8},{12,8},{14,11},{2,11},{5,12},{10,11},{8,14},{13,15},{-1,13},
          {6,15},{4,3},{12,12},{11,2},{9,6},{3,10},{12,7},{15,4},{7,11},{1,15},{8,2}};
        for(int[] at:coords){
            int ix=random.nextInt(stamps.length);
            double j=random.nextDouble();
            if(stage==2 && j<.27)continue;
            int[] hue=ink.clone();
            if(j>.57){hue[5]=ink[4];hue[4]=ink[3];hue[3]=ink[2];}
            stamp(at[0],at[1],'0',stamps[ix],hue);
        }
        if(stage==2){
            for(int i=0;i<27;i++)p(random.nextInt(16),random.nextInt(16),i%4==0?0x997347:0x302314);
        }
        if(name.equals("sunfruit_leaves")) {
            int[] gold={0x4a2d15,0x9d4514,0xe37215,0xffaf1a,0xffe252,0xfffed0,0x314820,0x80b32f,0xdbed6c};
            stamp(1,1,'0',new String[]{"..7..8.","786077.","..606..",".00000.","0154320","0243320","0233210",".02210.","..000.."},gold);
            stamp(10,8,'0',new String[]{"778.7",".607.",".000.","05430","04320","03210",".000."},gold);
        }
        save(name);
    }
    public static void main(String[] args) throws Exception {
        int[] leaf={0x162514,0x1e3c18,0x2d531e,0x3e7028,0x599534,0x8dbb43};
        canopy("life_leaves",leaf,0);canopy("sunfruit_leaves",leaf,0);
        canopy("fading_leaves",new int[]{0x382713,0x57321c,0x87461c,0xb3611d,0xda8b31,0xf4c548},1);
        canopy("rotten_leaves",new int[]{0x211c14,0x302a1a,0x45381e,0x594624,0x71582d,0x8a713c},2);
        start();
        Random r=new Random(2178);
        int[] bark={0x311e14,0x4d3021,0x5c3c28,0x73492e,0x8d653c,0xa07c46};
        for(int x=0;x<16;x++){
            int g=r.nextInt(4);
            for(int y=0;y<16;y++){
                if(r.nextInt(4)==0)g=r.nextInt(4);
                p(x,y,bark[g+r.nextInt(3)]);
            }
        }
        stamp(0,0,'0',new String[]{
          "..32.........23.","...42...0...24..","....02.030.20...","0....0035300....",
          ".20..0243420...2","..32024323420.32","...02432623420..","...02326462320..",
          "..0023265623200.","0230243262342023","4...024323420..4","...230243420....",
          "...2..02320.02..","..3....060.024..",".2.....020..03..",".0.....030...0.."},
          new int[]{0x382517,0x472b16,0x375020,0x689331,0xc0e453,0xffb52b,0xffeb87});
        save("tree_heart");
    }
}

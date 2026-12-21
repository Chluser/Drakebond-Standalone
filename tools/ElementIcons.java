import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/** Rebuild the 24-pixel ability glyphs without external art, fonts or a graphics runtime. */
class ElementIcons {
    static final int[][] colors={
        {0x381524,0x821f24,0xd53519,0xff691a,0xffb52b,0xffed85,0xfffce5},
        {0x192750,0x26449c,0x296ae7,0x359eff,0x6ddfff,0xc0faff,0xf6ffff},
        {0x1e1b54,0x33358b,0x2a61e7,0x1397df,0x19e5df,0x88fff7,0xeaffff},
        {0x142a33,0x185031,0x248047,0x51b93a,0x9fe738,0xdcff75,0xf8ffce},
        {0x312040,0x5c266e,0x7b42a3,0xba56e8,0xe798ff,0xffdcff,0xffffff},
        {0x402532,0x703529,0xb05520,0xea8b22,0xffc33f,0xffea8a,0xfffbdc},
        {0x241d2a,0x532c23,0x7a4728,0xb5723b,0xdca454,0xffdb8b,0xfffcd3}
    };
    static int palette;
    static final BufferedImage atlas=new BufferedImage(168,72,BufferedImage.TYPE_INT_ARGB);
    static BufferedImage img;
    static Graphics2D g;
    static void start(int p){
        palette=p; img=new BufferedImage(24,24,BufferedImage.TYPE_INT_ARGB);g=img.createGraphics();
    }
    static void color(int v){g.setColor(new Color(colors[v>=10?v/10-1:palette][v%10]));}
    static void box(int v,int x,int y,int w,int h){color(v);g.fillRect(x,y,w,h);}
    static void dot(int v,int x,int y){box(v,x,y,1,1);}
    static void path(int v,int...xy){color(v);for(int k=2;k<xy.length;k+=2)g.drawLine(xy[k-2],xy[k-1],xy[k],xy[k+1]);}
    static void poly(int v,int...xy){
        Polygon p=new Polygon();
        for(int i=0;i<xy.length;i+=2)p.addPoint(xy[i],xy[i+1]);
        color(v);g.fillPolygon(p);g.drawPolygon(p);
    }
    static void oval(int v,int x,int y,int w,int h){color(v);g.fillOval(x,y,w,h);}
    static void star(int x,int y,int v){
        box(v,x-1,y,3,1);box(v,x,y-1,1,3);dot(6,x,y);
    }
    static void leaf(int x,int y,int s){
        poly(32+10,x,y,x+2*s,y-4,x+6*s,y-5,x+4*s,y-1);
        path(44,x,y,x+2*s,y-4,x+6*s,y-5);
        path(45,x,y,x+3*s,y-3);
    }
    static void finish(int n) {
        g.dispose();
        int hue=colors[palette][0]|0xff000000;
        int offset=(n%7)*24,row=(n/7)*24;
        for(int y=0;y<24;y++)for(int x=0;x<24;x++) {
            int rgba=img.getRGB(x,y);
            if(rgba==0){
                for(int[] adjacent:new int[][]{{-1,0},{1,0},{0,-1},{0,1}}) {
                    int i=x+adjacent[0],j=y+adjacent[1];
                    if(i>=0&&i<24&&j>=0&&j<24&&img.getRGB(i,j)!=0)rgba=hue;
                }
            }
            atlas.setRGB(offset+x,row+y,rgba);
        }
    }
    static void fire(){
        start(0); // blazing fang
        poly(2,2,2,10,5,21,3,18,11,14,16,10,19,4,22,10,15,12,10,6,9,6,13);
        poly(4,3,3,10,6,20,4,16,9,13,9,6,7);
        poly(6,13,7,18,6,16,12,11,17,7,19,12,13);
        poly(5,6,7,10,8,7,13);path(3,10,20,16,17,20,12);star(20,16,5);finish(0);
        start(0); // fire trail
        poly(2,1,21,9,12,2,14,14,7,7,6,22,2,16,12,16,8,7,21,8,16);
        poly(4,3,19,12,10,5,13,19,5,14,12,8,18,10,13);
        path(6,4,18,14,10,10,11,19,5);path(3,13,20,18,15,17,19);star(4,6,4);finish(1);
        start(0); // flame aura
        poly(2,4,16,3,8,7,12,11,1,14,8,16,6,20,15,15,21,8,21);
        poly(4,6,16,7,11,10,12,11,6,16,14,17,10,18,16,15,19,9,20);
        poly(6,9,17,12,12,15,18,12,20);
        path(3,5,12,1,14,1,17,6,19,15,17,22,13,22,10,19,9);
        path(5,1,15,4,17,12,16,21,11);finish(2);
        start(0); // shower
        for(int k=0;k<3;k++){
            int x=new int[]{5,11,18}[k], y=new int[]{14,19,11}[k];
            poly(3,x-3,y,x-1,y-6,x+4,y-10,x+2,y-5,x+4,y-6,x+2,y);
            poly(5,x-2,y,x+2,y-6,x+1,y-2);
            oval(2,x-3,y-2,6,6);oval(4,x-2,y-2,4,4);box(6,x-1,y-1,2,2);
        }
        star(4,4,5);star(19,19,4);finish(3);
        start(0); // phoenix
        for(int s:new int[]{-1,1}){
            int x=s==1?12:11;
            poly(2,x,15,x+s*10,3,x+s*9,10,x+s*5,14,x+s*8,13,x+s*4,17,x,18);
            poly(4,x,14,x+s*9,5,x+s*7,10,x+s*3,13,x+s*6,12,x,17);
            path(5,x,14,x+s*5,10,x+s*9,4);
        }
        poly(4,9,11,11,6,14,6,16,8,13,8,13,14,15,20,12,18,10,22,9,16);
        path(6,15,7,12,7,11,11,12,16,11,19);star(11,2,5);finish(4);
    }
    static void ice(){
        start(1); // piercing lance
        path(2,2,21,13,7,17,4);path(5,4,21,16,7);
        poly(3,5,13,11,7,22,1,17,12,10,17,12,12);
        poly(5,5,13,10,7,21,2,11,11);
        path(6,4,20,20,3);path(4,10,17,16,12,20,5);star(6,6,4);star(18,18,5);finish(5);
        start(1); // prison
        poly(2,2,15,5,4,8,9,12,1,16,8,19,3,22,15,17,21,7,21);
        poly(4,3,15,5,6,9,18,15,17,19,6,21,15,17,19,8,20);
        poly(3,7,10,12,2,17,10,13,21,10,20);
        poly(5,7,10,12,2,11,17);
        path(6,5,7,5,14,8,18);path(6,12,3,16,10,13,17);path(1,10,15,11,10,14,10,14,14);box(6,11,7,3,3);finish(6);
        start(1); // shield
        poly(2,2,5,12,1,21,5,19,16,12,22,5,16);
        poly(4,3,6,12,2,20,6,18,15,12,20,6,15);
        poly(1,6,7,12,4,18,7,16,14,12,17,8,14);
        poly(3,6,7,12,4,12,17,8,14);
        path(6,3,6,12,2,20,6);path(5,6,7,12,9,18,7);path(6,12,5,12,16);star(12,10,6);star(19,17,5);finish(7);
        start(1); // blizzard
        path(2,1,8,18,8,22,6,21,3,17,2,15,4);
        path(5,2,7,17,7,21,5,19,3,16,4);
        path(3,2,12,16,12,19,15,17,20,13,21,11,19);
        path(6,1,11,16,11,20,14,18,19,15,20);
        path(4,5,14,12,14,14,16);star(6,18,4);star(9,3,5);star(22,10,5);finish(8);
        start(1); // absolute zero
        for(int j=0;j<6;j++){
            double a=j*Math.PI/3;
            int x=12+(int)Math.round(Math.sin(a)*10), y=12+(int)Math.round(Math.cos(a)*10);
            int i=(x+12)/2,k=(y+12)/2;
            path(5,12,12,x,y);
            path(4,i,k,i+(int)Math.round(Math.sin(a+.8)*4),k+(int)Math.round(Math.cos(a+.8)*4));
            path(4,i,k,i+(int)Math.round(Math.sin(a-.8)*4),k+(int)Math.round(Math.cos(a-.8)*4));dot(6,x,y);
        }
        poly(2,7,12,12,6,17,12,12,18);poly(4,8,12,12,7,16,12,12,16);
        poly(6,10,12,12,8,14,12,12,15);finish(9);
    }
    static void water(){
        start(2); // jet
        poly(2,2,20,7,10,6,14,13,6,15,2,21,3,22,10,18,14,11,15,5,21);
        poly(3,3,19,12,8,17,3,20,4,19,10,13,12);
        path(5,4,18,17,5,20,6,17,10);path(6,5,19,17,8);
        path(4,11,18,21,12);star(6,6,4);star(18,18,5);finish(10);
        start(2); // vortex
        path(3,2,9,7,14,14,14,22,9,21,5,16,2,9,2,2,6,2,8);
        path(5,2,8,7,12,14,12,21,8,20,5,14,3,7,4,4,7,8,10,16,8);
        path(6,4,7,12,10,17,7,12,5,9,7);
        path(4,4,13,9,17,15,16,20,12);path(5,8,18,11,20,16,18);path(3,14,20,10,22);finish(11);
        start(2); // tsunami
        poly(2,1,20,7,14,9,7,15,3,20,4,22,10,19,8,15,11,16,16,22,19,14,21);
        poly(3,2,19,8,13,11,6,16,3,21,6,15,7,13,12,15,17,20,19,10,19);
        poly(4,3,18,10,11,12,6,18,4,21,7,15,6,11,12,13,16);
        path(6,4,17,8,13,10,7,14,4,19,4,21,6);path(5,3,20,11,17,17,20);star(5,7,4);dot(6,18,12);finish(12);
        start(2); // healing rain
        poly(2,12,1,20,13,20,17,15,22,9,22,4,17,4,13);
        poly(4,12,3,18,13,18,17,14,20,9,20,6,17,6,14);
        poly(3,12,6,17,14,14,19,9,18);
        box(6,11,10,3,9);box(6,8,13,9,3);star(5,5,5);star(20,7,4);finish(13);
        start(2); // dome
        poly(2,2,17,3,10,7,6,12,4,17,6,21,10,22,17,16,20,7,20);
        poly(3,3,16,4,10,7,7,16,6,20,11,20,16,16,18,9,18);
        path(5,2,16,4,9,10,5,15,5,20,10,21,16);
        path(4,6,17,8,9,12,5,16,9,18,17);path(6,3,16,8,18,16,18,21,16);
        star(8,9,6);star(18,3,4);path(6,13,9,13,14);finish(14);
        start(2); // pressure
        oval(2,5,5,15,15);oval(3,6,6,13,13);oval(1,8,8,9,9);
        path(6,6,12,8,8,12,6);path(5,11,18,16,16,18,12);
        poly(5,8,3,10,3,10,1,14,1,14,3,16,3,12,7);
        poly(4,8,21,10,21,10,22,14,22,14,21,16,21,12,17);
        poly(4,2,8,6,12,2,16);poly(4,22,8,18,12,22,16);star(12,12,6);finish(15);
    }
    static void forest(){
        start(3); // roots
        poly(72,10,5,13,7,14,14,21,19,16,19,12,16,11,22,8,18,3,20,6,15,10,12);
        path(74,11,6,11,14,8,16,5,18);path(73,13,15,17,17,20,17,22,14);
        path(3,8,19,8,13,5,11,4,8);path(4,13,16,16,12,20,10);
        leaf(11,10,-1);leaf(12,7,1);star(4,12,4);finish(16);
        start(3); // poison
        poly(2,1,13,5,6,11,3,16,4,21,9,22,14,15,12,10,15,8,12);
        poly(4,2,11,7,6,11,4,16,6,20,10,13,9,9,12,7,10);
        box(5,7,6,3,2);box(6,15,7,2,2);box(53,10,13,4,6);box(55,10,14,1,5);
        path(52,10,18,7,21,16,21,13,18);star(4,17,54);star(20,17,4);star(19,3,54);finish(17);
        start(3); // little tree face
        box(72,5,7,14,13);box(73,6,9,12,8);box(70,7,11,10,5);
        box(65,8,12,2,3);box(65,14,12,2,3);box(74,11,15,2,4);
        path(73,6,9,4,6,4,3,3,1);path(74,17,9,20,7,20,3,21,1);
        path(74,4,6,1,4);path(74,20,6,22,4);
        box(3,5,7,14,3);leaf(11,8,-1);leaf(12,7,1);
        path(4,5,18,9,21,14,21,19,18);finish(18);
        start(3); // thorns
        poly(72,3,6,12,3,21,6,19,14,12,21,5,14);
        poly(2,5,7,12,4,19,7,17,14,12,19,7,14);
        path(4,4,7,12,10,20,7);path(5,7,14,12,19,17,14);
        poly(5,10,13,12,4,14,13,12,17);
        poly(65,5,14,1,8,9,12);poly(65,19,14,22,8,15,12);
        path(6,12,5,12,13);finish(19);
        start(3); // life tree
        for(int i=0;i<5;i++){
            int x=new int[]{1,4,8,13,15}[i],y=new int[]{7,4,1,4,8}[i];
            oval(2,x,y,8,7);oval(4,x+1,y,6,5);path(5,x+1,y+2,x+4,y);
        }
        poly(73,7,21,11,15,8,10,12,13,16,9,13,15,15,20,20,21,10,20,4,22);
        path(65,6,21,12,17,12,13,7,9);path(64,12,16,18,10);
        star(12,7,6);star(5,13,65);star(19,14,65);finish(20);
    }
    public static void main(String[] args) throws IOException {
        fire();ice();water();forest();
        String root="src/main/resources/assets/drakebond/textures/";
        ImageIO.write(atlas,"png",new File(root+"gui/elements.png"));
        start(5);
        poly(1,2,8,4,5,11,5,13,8,12,12,9,15,5,14,2,11);
        poly(3,3,8,5,6,11,6,12,10,9,14,5,13);
        poly(4,4,7,9,6,11,9,8,12,5,12);star(6,9,6);
        path(72,7,6,8,3,10,1);poly(43,7,4,3,4,1,1,5,1);
        path(45,2,1,5,2,7,4);star(12,4,65);g.dispose();
        File fruit=new File(root+"item/sunfruit.png");fruit.getParentFile().mkdirs();
        ImageIO.write(img.getSubimage(0,0,16,16),"png",fruit);
    }
}

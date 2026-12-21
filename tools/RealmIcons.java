import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

/** Original 24-pixel glyphs in spell ID order. Compile alongside ElementIcons.java. */
class RealmIcons extends ElementIcons {
    static void ghost(){
        colors[2]=new int[]{0x15213c,0x263164,0x15516e,0x2e978d,0x41e6bc,0xabfff1,0xf2ffff};
        start(2); // Siphon, a spectral flame cupped by the reverse current
        poly(2,2,12,6,9,7,5,9,12,5,14,9,18,16,19,21,15,18,20,10,22,4,19);
        path(4,3,14,6,17,11,19,16,19);path(5,3,11,6,9,6,13,9,16);
        poly(3,10,13,14,9,13,2,19,6,19,11,21,9,19,15,14,17,10,15);
        poly(5,11,13,16,8,15,5,18,8,17,13,14,15);box(6,13,12,3,2);star(6,4,54);finish(0);
        start(2); // Veil
        poly(2,2,18,5,12,5,7,10,3,16,3,20,7,20,13,15,20,16,15,9,21,9,17,4,21);
        poly(4,5,16,8,10,8,6,12,4,16,4,19,8,19,12,16,16,15,13,11,18,11,15);
        poly(5,9,9,11,5,16,5,18,8,18,12,15,11,12,14);
        box(1,11,8,2,3);box(1,16,8,2,3);path(6,10,6,12,4,15,4);
        star(3,6,54);star(20,18,5);finish(1);
        start(4); // Dread mask
        poly(2,1,3,7,7,11,5,16,7,22,3,20,12,17,16,17,19,14,21,12,17,10,21,7,19,7,16,3,12);
        poly(4,3,6,9,9,11,6,15,9,20,6,18,13,15,16,14,19,12,15,9,19,8,15,5,12);
        poly(1,4,9,10,11,10,15,6,14);poly(1,19,9,13,11,13,15,17,14);
        path(35,6,11,9,13);path(35,17,11,14,13);star(12,5,5);dot(6,11,8);finish(2);
        start(2); // Twin profiles
        for(int j=0;j<2;j++){
            int x=j==0?2:8,y=j==0?1:6,k=j==0?50:30;
            poly(k+2,x,y,x+7,y+3,x+11,y+2,x+10,y+6,x+13,y+9,x+12,y+12,x+6,y+11,x+3,y+15,x+3,y+9,x,y+9,x+3,y+5);
            path(k+5,x+2,y+2,x+7,y+4,x+10,y+4,x+9,y+6,x+12,y+9);
            poly(k+4,x+5,y+7,x+8,y+7,x+12,y+10,x+6,y+10);
            box(1,x+6,y+6,3,2);dot(6,x+7,y+6);
        }
        star(18,3,5);star(4,19,4);finish(3);
        start(4); // Echo
        for(int s:new int[]{-1,1}){
            path(3,12+6*s,4,12+9*s,7,12+10*s,13,12+7*s,18);
            path(5,12+5*s,7,12+7*s,11,12+5*s,15);
            path(34,12+6*s,8,12+6*s,13);
        }
        poly(2,12,2,16,11,12,21,8,11);poly(4,12,5,14,11,12,18,10,11);
        poly(6,12,8,13,11,12,14,11,11);star(6,19,35);finish(4);
        start(2); // The fallen
        for(int[] at:new int[][]{{2,8},{15,8},{7,3}}){
            int x=at[0],y=at[1],w=x==7?10:7;
            box(1,x,y,w,10);box(4,x+1,y+1,w-2,7);
            box(5,x+1,y+1,w-2,3);
            box(0,x+1,y+4,2,2);box(0,x+w-3,y+4,2,2);
            path(3,x+1,y+9,x+3,y+12,x+w-2,y+9);dot(6,x+2,y+2);
        }
        path(53,3,17,8,20,15,20,21,17);path(35,7,19,12,17,17,19);star(12,19,5);finish(5);
    }
    static void nether(){
        start(0); // Eruption
        poly(1,1,20,4,14,9,14,13,12,16,14,20,15,22,21);
        path(3,2,19,7,14,10,17,12,15,18,17,21,19);
        poly(3,5,6,10,11,9,3,13,8,18,2,16,12,21,8,16,15,12,13,8,16);
        poly(5,9,10,12,12,15,6,14,12,18,11,14,16,12,15,9,20,11,14);
        path(6,10,12,12,14,15,11);star(5,4,5);star(20,6,4);finish(6);
        start(0); // Chains
        for(int k=0;k<3;k++){
            int x=k*6+2,y=13-6*k;
            for(int j=0;j<3;j++)path(1+j,x+j,y+5,x+j,y+3,x+4,y,x+7,y,x+8,y+2,x+8,y+4,x+3,y+8-j,x+1,y+8-j,x,y+6);
            path(5,x,y+4,x+4,y,x+6,y);path(4,x+7,y+4,x+4,y+7);
        }
        path(6,8,15,15,8);star(4,7,4);star(18,17,5);finish(7);
        start(2); // Soul smoke
        for(int j=0;j<4;j++){
            int x=3+j*4,y=16-j*3;
            oval(1,x-1,y-2,8,7);oval(52,x,y-2,6,4);
            path(34,x,y-1,x+3,y+2,x+5,y);
        }
        poly(0,6,8,10,4,15,4,18,7,18,12,14,15,13,18,10,16,10,14,6,12);
        box(3,7,7,10,5);box(5,8,6,8,2);
        box(0,8,9,3,3);box(0,13,9,3,3);dot(4,9,10);dot(4,14,10);
        path(34,2,21,8,17,13,19,19,15);star(19,3,5);finish(8);
        start(5); // Lava seams in heavy plates
        poly(1,3,5,12,2,21,5,20,14,17,18,12,22,6,18,4,14);
        for(int j=0;j<3;j++){
            int y=4+j*4;
            poly(51,5,y,12,y+3,19,y,18,y+4,12,y+8,6,y+4);
            path(53,5,y,12,y+3,19,y);
            path(2,6,y+3,12,y+6,18,y+3);
        }
        path(4,3,5,12,2,21,5,20,12);poly(3,12,6,15,11,12,16,9,11);poly(6,12,8,13,11,12,13,11,11);finish(9);
        start(0); // Gate
        poly(1,2,21,3,8,7,3,16,3,21,8,22,21);
        poly(3,6,19,6,9,10,6,14,6,17,9,17,19);
        poly(1,7,18,8,10,12,8,16,10,16,18);
        for(int s:new int[]{-1,1}){
            int x=12+8*s;
            path(63,x,19,x,8,12+4*s,4,12,4);
            for(int y=8;y<20;y+=4)box(53,x-1,y,3,2);
            path(5,12+4*s,13,12+3*s,17);
        }
        box(4,10,2,5,4);box(6,11,3,2,2);star(12,11,5);
        path(3,6,20,12,18,20,20);finish(10);
    }

    static void sky(){
        start(1); // Branching current
        path(3,3,7,5,11,9,10,7,16,2,18);
        path(5,2,7,5,10,10,9);path(4,17,8,21,12,16,16,19,19);
        poly(2,11,2,19,2,13,9,18,9,6,22,10,13,5,13);
        poly(5,12,3,17,3,11,10,16,10,9,18,12,12,7,12);
        path(6,14,3,9,11,13,11,10,15);star(4,4,65);star(19,18,65);finish(11);
        start(1); // Crescent with trailing ribbons
        poly(2,2,21,9,16,15,9,19,1,20,7,18,13,12,19,6,21);
        poly(4,4,20,10,17,16,11,19,4,18,12,12,18);
        path(6,3,21,10,19,15,15,19,9,19,3);
        path(3,2,14,8,12,13,6);path(5,2,10,7,9,10,6);star(5,4,5);star(19,17,5);finish(12);
        start(1); // Dash
        for(int j=0;j<3;j++){
            int y=j*4+5;
            path(3,j+2,y,9+j,y,12+j,y+1);
            path(5,j+4,y-1,9+j,y-1);
        }
        poly(3,11,2,22,11,11,21,14,14,6,18,15,11);
        poly(5,14,6,21,11,14,17,17,11);
        path(6,15,6,21,11,16,15);path(4,5,17,1,18);star(6,20,65);finish(13);
        start(1); // Falcon
        for(int s:new int[]{-1,1}){
            poly(2,12,11,12+5*s,5,12+10*s,2,12+9*s,10,12+6*s,8,12+5*s,14,12+3*s,12,12,21);
            path(5,12,12,12+4*s,7,12+10*s,3);
            path(4,12+3*s,11,12+7*s,7);
            path(65,12+9*s,20,12+5*s,18,12+4*s,16);
        }
        poly(64,9,6,15,6,12,21);poly(6,11,8,13,8,12,16);star(12,21,65);finish(14);
        start(1); // Storm
        for(int[] at:new int[][]{{2,6},{7,2},{13,5}}){
            int x=at[0],y=at[1];oval(1,x,y,10,9);oval(3,x,y,9,6);box(5,x+2,y+1,4,2);
        }
        path(4,2,16,6,15);path(5,16,18,20,15);
        poly(63,11,9,17,9,13,14,16,14,8,22,10,16,7,16);
        path(66,13,10,10,15,13,15,10,19);star(19,4,5);finish(15);
    }
    static void end(){
        start(4); // Two ends of the same portal
        for(int j=0;j<2;j++){
            int x=j*14+2;
            oval(2,x,3,6,18);oval(4,x+1,4,4,16);oval(1,x+2,6,2,12);
            path(5,x,12,x+1,6,x+2,4,x+4,4);
        }
        poly(3,4,11,11,11,11,7,19,12,11,17,11,14,4,14);
        path(6,5,12,16,12,12,9);star(9,4,5);star(15,20,5);finish(16);
        start(4); // Dragon's breath
        poly(2,2,2,10,6,9,3,15,9,11,12,8,9,7,12);
        path(5,3,3,11,8,10,6,15,10);
        for(int[] at:new int[][]{{11,10},{15,14},{5,14},{10,13}}){
            int x=at[0],y=at[1];oval(2,x,y,7,7);oval(4,x+1,y,5,5);box(5,x+2,y+1,2,2);
        }
        path(3,3,19,10,20,17,20,22,19);star(19,7,5);star(6,13,5);finish(17);
        start(4); // Gravity
        oval(1,2,15,20,7);oval(4,3,16,18,5);oval(1,5,17,14,3);
        for(int x:new int[]{4,16}){box(53,x,8,4,4);box(5,x,8,3,1);path(3,x+1,13,x+1,16);}
        poly(3,9,2,14,2,14,10,17,10,12,18,7,10,9,10);
        poly(5,11,3,13,3,13,11,15,11,12,15,9,11,11,11);path(6,12,4,12,12);star(18,4,5);finish(18);
        start(4); // Hourglass
        path(3,4,4,2,8,2,15,6,19,16,21,21,16,21,10,18,5);
        path(5,3,9,3,14,6,17);path(5,20,15,20,11,18,8);
        poly(2,6,4,17,4,16,8,13,11,16,15,17,19,6,19,7,15,10,11,7,8);
        poly(5,8,6,15,6,12,11,11,11);poly(4,12,13,16,18,8,18);
        box(64,5,3,14,2);box(64,5,18,14,2);box(66,6,3,7,1);star(12,12,6);star(20,4,4);finish(19);
        start(4); // Accretion disc
        oval(3,4,4,16,16);oval(5,5,5,14,14);oval(1,6,6,12,12);oval(0,7,7,10,10);
        path(4,4,12,1,16,4,17,11,15,19,10,22,7,19,6);
        path(5,2,16,6,16,15,12,21,7);path(6,4,15,11,14,16,11);
        path(3,8,8,10,7,13,7);star(5,4,5);star(18,18,4);finish(20);
    }
    public static void main(String[] args)throws IOException {
        ghost();nether();sky();end();
        ImageIO.write(atlas,"png",new File("src/main/resources/assets/drakebond/textures/gui/realms.png"));
        if(args.length>0){
            var preview=new java.awt.image.BufferedImage(1008,432,java.awt.image.BufferedImage.TYPE_INT_RGB);
            var view=preview.createGraphics();view.setColor(new java.awt.Color(0x151e2f));view.fillRect(0,0,1008,432);
            view.drawImage(atlas,0,0,1008,432,null);view.dispose();
            ImageIO.write(preview,"png",new File(args[0]));
        }
    }
}

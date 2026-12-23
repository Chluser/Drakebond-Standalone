import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Run with java tools/BloodTiles.java. The three sprites use the same ruby ramp. */
final class BloodTiles {
    static final Path ROOT=Path.of("src/main/resources/assets/drakebond/textures/block");
    static final int[] HOT={0x39071f,0x510522,0x690723,0x810821,0x990c26,0xb41329,0xce192e,0xe93138,0xff6146,0xffb476};
    static final int[] ICE={0x270b23,0x420921,0x590922,0x770e2c,0x991032,0xb61d3b,0xde3450,0xff6a72,0xffaba0,0xffddd2};
    static final double TURN=2*PI;
    static void pool(boolean flow)throws Exception{
        int side=flow?32:16,frames=32;
        var image=new BufferedImage(side,side*frames,BufferedImage.TYPE_INT_ARGB);
        for(int frame=0;frame<frames;frame++){
            double t=TURN*frame/frames;
            for(int y=0;y<side;y++)for(int x=0;x<side;x++){
                double u=x*TURN/16,v=(y*TURN/16-(flow?2*t:0))*(flow?.5:1);
                // Closed curves in space and time keep the surface and frame seam invisible.
                double a=u+.49*sin(2*v+t)+.24*cos(v-t+u);
                double b=v+.52*cos(2*u-t)+.18*sin(u+2*t);
                double swirl=sin(a+b+.48*sin(t))+cos(2*a-b+t)+.8*sin(2*b+t);
                double ripple=cos(3*a+2*b-t)+sin(4*b-2*a+t)+.66*cos(5*a-b+2*t);
                int tone=(int)round(3.55+1.12*swirl+.61*ripple);
                if(abs(swirl+.29*ripple)<.21 && ripple>.1)tone+=2;
                if(swirl>1.3 && ripple>1.68)tone=8;
                if(swirl>1.85 && ripple>2.16)tone=9;
                image.setRGB(x,y+side*frame,0xff000000|HOT[max(0,min(9,tone))]);
            }
        }
        ImageIO.write(image,"png",ROOT.resolve(flow?"dragon_blood_flow.png":"dragon_blood_still.png").toFile());
    }

    static void crystal()throws Exception{
        String[] pattern={
            "4545566675554543",
            "5866444553211662",
            "5723333344216852",
            "5622345453167412",
            "4223444541673212",
            "4224433335632112",
            "4334321153211342",
            "6533211432114542",
            "5643115721135442",
            "4563256211354421",
            "4442552113444321",
            "4324521123443231",
            "4256211233332531",
            "6572112233325421",
            "5522233344453211",
            "3211222212211120"
        };
        var image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            int k=pattern[y].charAt(x)-'0';
            int alpha=k>=6?248:k<=2?237:211;
            image.setRGB(x,y,(alpha<<24)|ICE[k]);
        }
        ImageIO.write(image,"png",ROOT.resolve("solidified_dragon_blood.png").toFile());
    }
    public static void main(String[] args)throws Exception{pool(false);pool(true);crystal();}
}

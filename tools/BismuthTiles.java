import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Java 17, run from the project root. Item sprites and the colour tables used by the live atlas. */
final class BismuthTiles {
    static final File ROOT=new File("src/main/resources/assets/drakebond/textures");
    static final int[] METAL={
            0x321732,0x542054,0x672784,0xa342c8,0xe472df,0x8e2144,
            0xc53546,0xf34c46,0xff8844,0xffc248,0xffe875,0xfff9cd
    };
    static void tile(String name,String... rows)throws Exception{
        BufferedImage image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        if(rows.length!=16)throw new IllegalArgumentException(name);
        for(int y=0;y<16;y++){
            if(rows[y].length()!=16)throw new IllegalArgumentException(name+" row "+y);
            for(int x=0;x<16;x++){
                int k=Character.digit(rows[y].charAt(x),16);
                if(k>=0)image.setRGB(x,y,0xff000000|METAL[k]);
            }
        }
        ImageIO.write(image,"png",new File(ROOT,"item/"+name+".png"));
    }
    static void palette(String name,int[] values,int... hues)throws Exception{
        if(values.length!=hues.length)throw new IllegalArgumentException(name);
        var base=new BufferedImage(values.length,1,BufferedImage.TYPE_INT_ARGB);
        var tinted=new BufferedImage(values.length,1,BufferedImage.TYPE_INT_ARGB);
        for(int x=0;x<values.length;x++){
            base.setRGB(x,0,0xff000000|values[x]*0x010101);
            tinted.setRGB(x,0,0xff000000|hues[x]);
        }
        var dir=new File(ROOT,"palettes");
        dir.mkdirs();
        ImageIO.write(base,"png",new File(dir,"iron_"+name+".png"));
        ImageIO.write(tinted,"png",new File(dir,"bismuth_"+name+".png"));
    }
    public static void main(String[] args)throws Exception{
        // Only metal luminance keys. Minecraft keeps the handle colours as supplied by the active pack.
        palette("tools",new int[]{0x18,0x44,0x6b,0x96,0xbe,0xc1,0xd8,0xff},
                0x321732,0x742894,0xb352d0,0xb92949,0xf24a46,0xee4943,0xffbd3f,0xfff7bc);
        palette("armor",new int[]{0x19,0x2d,0x6b,0x96,0xc6,0xd8,0xff},
                0x321732,0x532052,0x7d2aaa,0xae42bc,0xef5446,0xffbc41,0xfff3a6);
        palette("worn",new int[]{0xb7,0xbe,0xc2,0xd1,0xd9,0xe5,0xff},
                0x562260,0x8230a6,0xb443ad,0xe44349,0xff8041,0xffc13e,0xfff3a6);
        tile("raw_bismuth",
            "................",
            ".......0000.....",
            "....000ba880....",
            "...0baa886520...",
            "..097669942100..",
            "..0775a87321960.",
            ".05321a73229870.",
            ".0a431122098530.",
            ".0bb8a900ba6320.",
            ".0879665a853210.",
            "..063277661240..",
            "..053421534320..",
            "...0243223200...",
            "....0001200.....",
            ".......00.......",
            "................");
        palette("ingot",new int[]{0x35,0x58,0x5e,0x72,0x82,0xa8,0xd8,0xff},
                0x321732,0x5b2159,0x632589,0xa13dba,0xca344d,0xf65942,0xffbd42,0xfff5ac);
    }
}

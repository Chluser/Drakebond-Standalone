import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Java 17. Palette tables and original pixel ornaments for the dragon furnace. */
final class ForgeTiles {
    static final File ROOT=new File("src/main/resources/assets/drakebond/textures");
    static final int[] STEEL={0x18202d,0x293342,0x404c60,0x637185,0x8897a7,0xb7c5d0,0xe1edf3,0xfeffff};
    static final int[] RIM={
        0x110e1c,0x20182f,0x332641,0x493856,0x72627f,0x9588a4,
        0x7e4528,0xc17a39,0xf4b94f,0xffedb2,0x4b1f72,0x8739c2,0xc66bff,0xffd5ff
    };
    static void tile(String path,int[] palette,String... rows)throws Exception{
        BufferedImage image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        if(rows.length!=16)throw new IllegalArgumentException(path);
        for(int y=0;y<16;y++){
            if(rows[y].length()!=16)throw new IllegalArgumentException(path+" row "+y);
            for(int x=0;x<16;x++){
                int k=Character.digit(rows[y].charAt(x),16);
                if(k>=0)image.setRGB(x,y,0xff000000|palette[k]);
            }
        }
        save(path,image);
    }
    static void save(String path,BufferedImage image)throws Exception{
        ImageIO.write(image,"png",new File(ROOT,path+".png"));
    }
    static void palette(String name,int... rgb)throws Exception{
        var table=new BufferedImage(rgb.length,1,BufferedImage.TYPE_INT_ARGB);
        for(int x=0;x<rgb.length;x++)table.setRGB(x,0,0xff000000|rgb[x]);
        save("palettes/"+name,table);
    }
    // Mirror the two halves of the metalwork around the central flame.
    static void trim(String name,boolean lit,String... left)throws Exception{
        String[] pattern=new String[16];
        for(int y=0;y<16;y++){
            String s=left[y];
            if(lit)s=s.replace('a','b').replace('c','d').replace('8','9');
            pattern[y]=s+new StringBuilder(s).reverse();
        }
        tile("block/dragon_furnace_"+name,RIM,pattern);
    }
    public static void main(String[] args)throws Exception{
        palette("tungsten_tools",STEEL[0],STEEL[2],STEEL[3],STEEL[4],STEEL[5],STEEL[5],STEEL[6],STEEL[7]);
        palette("tungsten_armor",STEEL[0],STEEL[1],STEEL[2],STEEL[3],STEEL[4],STEEL[6],STEEL[7]);
        palette("tungsten_worn",STEEL[1],STEEL[2],STEEL[3],STEEL[4],STEEL[5],STEEL[6],STEEL[7]);
        palette("tungsten_ingot",STEEL);
        int[] SUN={0x603408,0x874708,0xb96c05,0xe9a109,0xffcf0c,0xffec32,0xffff8c,0xffffed};
        palette("diamond",0x145e53,0x11727a,0x1c919a,0x1aaaa7,0x20c5b5,0x2ce0d8,0x4aedd9,0xa1fbe8,0xd5fff6,0xffffff);
        palette("adamant_gem",SUN[0],SUN[1],SUN[2],SUN[3],SUN[4],0xffdf12,SUN[5],SUN[6],0xffffc1,SUN[7]);
        palette("adamant_tools",SUN[0],SUN[2],SUN[3],SUN[4],SUN[5],SUN[5],SUN[6],SUN[7]);
        palette("adamant_armor",SUN[0],SUN[1],SUN[2],SUN[3],SUN[4],SUN[6],SUN[7]);
        palette("adamant_worn",SUN[1],SUN[2],SUN[3],SUN[4],SUN[5],SUN[6],SUN[7]);
        palette("furnace_stone",0x111111,0x212121,0x3c3b3b,0x504e4e,0x5d5b5b,0x686868,0x777777,
                0x7f7f7f,0x858585,0x919191,0x9d9d9d,0xa8a8a8,0xb0b0b0,0xc5c5c5,
                0xc35d1b,0xff8f00,0xffd800,0xffff97,0xffffff);
        palette("furnace_dragon",0x0d0915,0x181020,0x1b1524,0x211c30,0x2d233b,0x3d3049,0x443650,
                0x493752,0x50425c,0x584c65,0x675772,0x766080,0x836992,0x9584a4,
                0x8c1f67,0xdb3964,0xff873d,0xffd766,0xfff6cf);
        trim("crest",false,
            ".90.....",".881..34",".4751232","..47a231",
            "4..22a20","..0cb003",".200aac2","30..2244",
            "1.340000","..190...","...8....","...7....",
            "1.......","..6....8",".1876676","..11.001");
        trim("crest_on",true,
            ".90.....",".881..34",".4751232","..47b231",
            "4..22bc0","..0dc803",".2008cc2","30..2244",
            "1.340000","..190...","...8....","...7....",
            "1.......","..6....8",".1876676","..11.001");
        trim("wing",false,
            "........",".87.....",".61...4.","...4...4",
            "..554..1","..11452a","...3543b","..43123c",
            "..03212b","...0123a","....0213",".....01a",
            ".......1",".62.....",".76.....","........");
        trim("seal",false,
            "........",".87...1.",".61..134","...13421",
            "..14210a",".1421aab","..31abc3","...1bc4b",
            "...1bc4b","..31abc3",".1421aab","..14210a",
            "...13421",".61..134",".87...1.","........");
        tile("item/raw_tungsten",STEEL,
            "................","......0000......",".....065430.....","..00065433300...",
            ".0754432266540..",".0543217654330..","013221354324410.","012122342265530.",
            ".01224311754420.",".07654324332210.",".05443211103210.","..032123544210..",
            "...0104322110...",".....0211000....","......000.......","................");
        int[] violet={0x32154d,0x52207b,0x7728ac,0x9032c6,0xb357f0,0xd78eff,0xf1c3ff,0xffefff};
        palette("draconite_tools",violet[0],violet[2],violet[3],violet[4],violet[5],violet[5],violet[6],violet[7]);
        palette("draconite_armor",violet[0],violet[1],violet[2],violet[3],violet[4],violet[6],violet[7]);
        palette("draconite_worn",violet[1],violet[2],violet[3],violet[4],violet[5],violet[6],violet[7]);
        palette("draconite_ingot",violet);
        tile("item/raw_draconite",violet,
                "................","........00......",".......0750.....","...00.06540.....",
                "..074065531.00..","..0650453210640.","..0542353216530.",".01332343215320.",
                ".0753223224320..",".0543221243210..","..03221124310...","...011223210....",
                "....0212110.....",".....01100......","......00........","................");
    }
}

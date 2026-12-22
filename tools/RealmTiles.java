import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Java 17, run from the project root. Item grids and tiles for the dragon fountain. */
class RealmTiles {
    static final String DIR="src/main/resources/assets/drakebond/textures/";
    static final int[] VIOLET={0x100c1d,0x231631,0x352445,0x523665,0x805397,0xa875c3,0xe29aff,0xffdbff,
            0x471069,0x6b19a4,0x9425cf,0xbc49f7,0xec6bff,0xa296c7,0x583f94,0x251548};
    static void tile(String name,int[] palette,String... rows)throws Exception{
        BufferedImage image=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        if(rows.length!=16)throw new IllegalArgumentException(name);
        for(int y=0;y<16;y++){
            if(rows[y].length()!=16)throw new IllegalArgumentException(name+" row "+y);
            for(int x=0;x<16;x++){
                int index=Character.digit(rows[y].charAt(x),16);
                if(index>=0)image.setRGB(x,y,0xff000000|palette[index]);
            }
        }
        save(image,name);
    }
    static void save(BufferedImage image,String name)throws Exception{
        ImageIO.write(image,"png",new File(DIR+name+".png"));
    }
    public static void main(String[] args)throws Exception{
        tile("item/dragon_crystal",VIOLET,
            ".......66.......",
            "......6768......",
            ".....6b99b8.....",
            ".....67cb98.....",
            ".....66ba68.....",
            ".....6ab7b8.....",
            ".....676ba8.....",
            ".....6ba978.....",
            ".....6a9698.....",
            "......6a98......",
            "....43.6c.34....",
            "..43aac77caa34..",
            ".d2124899842124.",
            ".124532aa235421.",
            "..011225522110..",
            ".....001100.....");
        tile("item/dragon_heart",new int[]{0x1f0a25,0x441638,0x77143c,0xa0183b,0xcd2342,0xf8394a,
                0xff7150,0xffbd73,0xffedd4,0x352548,0x685071,0xa5868c,0xf2bc73,0xffec94,0x6d3e2e,0x492433},
            "...0........0...",
            "...0b......b0...",
            "...0ac0..0ca0...",
            "..0090c00c0900..",
            ".09865100355b90.",
            "0b077654355540a0",
            "0a05445555532090",
            ".09735265253090.",
            "..0a4268724300..",
            ".009a357643a900.",
            "...0095542900...",
            "....0a343a0.....",
            ".....09290......",
            "......0b0.......",
            ".......0........",
            "................");
        tile("block/crystal_dais",VIOLET,
            "dd354443334453dd",
            "d70212244221207d",
            "3053332112333503",
            "423aa98bb89aa324",
            "413a18bccb81a314",
            "42298bc77cb89224",
            "4228b677776b8224",
            "342bc777777cb243",
            "342bc777777cb243",
            "4228b677776b8224",
            "42298bc77cb89224",
            "413a18bccb81a314",
            "423aa98bb89aa324",
            "3053332112333503",
            "d70212244221207d",
            "dd354443334453dd");
        String[] foot=new String[16],trim=new String[16];
        for(int y=0;y<16;y++){
            foot[y]=switch(y%3){
                case 0->"3212321bc1232123";
                case 1->"153111c77c111351";
                default->"0110200880020110";
            };
            trim[y]=switch(y%3){
                case 0->"5523323454332345";
                case 1->"3241444323441423";
                default->"1112110011021112";
            };
        }
        tile("block/crystal_foot",VIOLET,foot);
        tile("block/crystal_trim",VIOLET,trim);
        BufferedImage facets=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            int u=x&7, band=(y+u/2+(x<8?0:3))%9;
            int c=u==0?0xffffff:u==7?0x644598:band==0?0xfffaff:band==1?0xe1c7ff:
                    band==8?0xb5a6ed:u<3?0xc6a2f6:0x9e76dc;
            facets.setRGB(x,y,0xff000000|c);
        }
        save(facets,"block/crystal_facets");
    }
}

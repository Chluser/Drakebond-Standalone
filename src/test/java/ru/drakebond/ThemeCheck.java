package ru.drakebond;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** No graphics context or world needed. Check atlas coverage and the actual pairs
 * used by the tab selection, equipped abilities, XP bar, and confirmation buttons. */
public final class ThemeCheck {
    private static double linear(int value){
        double v=(value&255)/255d;
        return v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);
    }
    private static double luma(int argb){
        return .2126*linear(argb>>>16)+.7152*linear(argb>>>8)+.0722*linear(argb);
    }
    private static void contrast(int light,int dark,DragonTheme theme){
        if((luma(light)+.05)/(luma(dark)+.05)<4.5)throw new AssertionError("Low contrast "+theme);
    }
    public static void main(String[] args)throws IOException {
        String[] order={"fire","ice","water","forest","ghost","nether","aether","end"};
        Set<Integer> accents=new HashSet<>(),rows=new HashSet<>();
        if(DragonTheme.of(School.CLASSIC)!=DragonTheme.CLASSIC)throw new AssertionError("fallback");
        for(var school:School.values()){
            DragonTheme t=DragonTheme.of(school);
            if(school==School.CLASSIC)continue;
            if(t.row<0||t.row>=order.length||!school.key.equals(order[t.row])
                    ||!accents.add(t.accent)||!rows.add(t.row))throw new AssertionError(school);
            contrast(t.light,t.selected,t);
            contrast(t.accent,t.selected,t);
            contrast(t.button,0xff112632,t);
            contrast(t.buttonHover,0xff112632,t);
        }
        if(rows.size()!=BreedBanner.ROWS||rows.size()!=order.length)throw new AssertionError("missing row");
        try(var stream=ThemeCheck.class.getResourceAsStream("/assets/drakebond/textures/gui/breeds.png")){
            if(stream==null)throw new AssertionError("missing portraits");
            var atlas=ImageIO.read(stream);
            if(atlas.getWidth()<BreedBanner.WIDTH || atlas.getHeight()<BreedBanner.HEIGHT*BreedBanner.ROWS)
                throw new AssertionError("small atlas");
            Set<Integer> checksums=new HashSet<>();
            for(int y=0;y<order.length;y++){
                int signature=1;
                for(int v=4;v<atlas.getHeight()/order.length-4;v+=3)
                    for(int x=0;x<atlas.getWidth();x+=3)
                        signature=31*signature+atlas.getRGB(x,y*atlas.getHeight()/order.length+v);
                if(!checksums.add(signature))throw new AssertionError("repeated art "+order[y]);
            }
        }
        System.out.println("PASS 8 portrait rows, 8 palettes, contrast and classic fallback");
    }
}

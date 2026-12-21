package ru.drakebond;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;

/** One texel per GUI unit, even on large displays. The texture manager samples
 * the portrait sheet once on first use and again only on a resource reload. */
final class BreedBanner extends SimpleTexture {
    private static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"gui/breed_headers");
    static final int WIDTH=252, HEIGHT=62, ROWS=8, FADE=86;
    private BreedBanner(){
        super(ResourceLocation.fromNamespaceAndPath(Drakebond.ID,"textures/gui/breeds.png"));
    }

    static void prepare(TextureManager manager){
        if(!(manager.getTexture(ATLAS,null) instanceof BreedBanner))manager.register(ATLAS,new BreedBanner());
    }

    @Override protected TextureImage getTextureImage(ResourceManager resources){
        try(var original=super.getTextureImage(resources)){
            NativeImage art=original.getImage();
            NativeImage atlas=new NativeImage(WIDTH,HEIGHT*ROWS,false);
            try {
                for(int row=0;row<ROWS;row++){
                    int top=row*art.getHeight()/ROWS,bottom=(row+1)*art.getHeight()/ROWS;
                    // Inset the sample window on the painted sheet. A resource pack can
                    // also supply a native grid (252 x 496) with no padding at all.
                    int pad=(bottom-top)>HEIGHT*2?3:0;
                    for(int y=0;y<HEIGHT;y++){
                        int v=top+pad+(2*y+1)*(bottom-top-2*pad)/(2*HEIGHT);
                        for(int x=0;x<WIDTH;x++){
                            int u=(2*x+1)*art.getWidth()/(2*WIDTH);
                            int pixel=art.getPixelRGBA(u,v);
                            // Let the original dark sky show through under the name and XP.
                            float t=Math.min(1,x/(float)FADE);
                            int alpha=Math.round((pixel>>>24)*t*t*(3-2*t));
                            atlas.setPixelRGBA(x,row*HEIGHT+y,(alpha<<24)|(pixel&0xffffff));
                        }
                    }
                }
                return new TextureImage(new TextureMetadataSection(false,true),atlas);
            }catch(RuntimeException failure){
                atlas.close();
                throw failure;
            }
        }catch(IOException failure){
            return new TextureImage(failure);
        }
    }

    static void draw(GuiGraphics g,DragonTheme theme,int width){
        if(theme.row>=0)g.blit(ATLAS,width-WIDTH,0,0,theme.row*HEIGHT,WIDTH,HEIGHT,WIDTH,HEIGHT*ROWS);
    }
}

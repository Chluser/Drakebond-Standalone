package ru.drakebond;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import ru.drakebond.legacy.client.DragonModel;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

/** Bake Minecraft's actual cube definitions. Catch mismatches between the
 * authoring layout and the UVs the client submits, including mirrored limbs. */
public final class DragonAtlasCheck implements VertexConsumer {
    private static final int SIZE=256;
    private final BitSet solid=new BitSet(),web=new BitSet();
    private final Set<String> panels=new HashSet<>();
    private boolean membrane;
    private int count,u0,v0,u1,v1,planes;

    private static void require(boolean value,String what){
        if(!value)throw new AssertionError(what);
    }
    private static BufferedImage load(String breed,String layer)throws IOException {
        var path="/assets/drakebond/textures/entity/dragon/"+breed+"/"+layer+".png";
        try(var stream=DragonAtlasCheck.class.getResourceAsStream(path)){
            require(stream!=null,path);
            var image=ImageIO.read(stream);
            require(image.getWidth()==SIZE&&image.getHeight()==SIZE,path+" dimensions");
            return image;
        }
    }

    private void verify(String breed)throws IOException {
        var body=load(breed,"body");
        var glow=load(breed,"glow");
        var mask=load(breed,"dissolve");
        var seat=breed.equals("crown_mother")?null:load(breed,"saddle");
        int cutouts=0,painted=0;
        for(int p=0;p<SIZE*SIZE;p++){
            int x=p%SIZE,y=p/SIZE;
            int base=body.getRGB(x,y)>>>24,light=glow.getRGB(x,y)>>>24;
            boolean covered=base!=0||light!=0;
            if(covered!=(mask.getRGB(x,y)>>>24!=0))throw new AssertionError(breed+" death pixel "+x+","+y);
            if(solid.get(p))require(base==255,breed+" solid");
            else if(web.get(p)){
                if(covered)painted++;else cutouts++;
                if(seat!=null)require(seat.getRGB(x,y)>>>24==0,breed+" saddle");
                if(breed.equals("ghost")||breed.equals("ice"))require(base==0,breed+" glow-only web");
            }else require(!covered,breed+" unused UV");
        }
        require(cutouts>0&&painted>8700,breed+" membrane boundary");
    }
    public static void main(String[] args)throws IOException {
        var audit=new DragonAtlasCheck();
        var root=DragonModel.createSharedBodyLayer().bakeRoot();
        root.visit(new PoseStack(),(pose,path,index,cube)->{
            audit.membrane=cube.maxY==cube.minY;
            if(audit.membrane)audit.planes++;
            cube.compile(pose,audit,0,0,1,1,1,1);
            require(audit.count%4==0,path);
        });
        require(audit.planes==10 && audit.panels.size()==10,"five independent front/back panel pairs");
        require(!audit.solid.intersects(audit.web),"material overlap");
        require(audit.solid.cardinality()+audit.web.cardinality()==44620,"active atlas area");
        for(var school:School.values())if(school!=School.CLASSIC)audit.verify(school.key);
        audit.verify("crown_mother");
        System.out.println("PASS Minecraft baked mesh, 9 hides, 44620 UV texels, 10 mirrored membranes and death coverage");
    }
    @Override public VertexConsumer uv(float u,float v){
        int a=Math.round(u*SIZE),b=Math.round(v*SIZE);
        if(count%4==0){u0=u1=a;v0=v1=b;}
        u0=Math.min(u0,a);u1=Math.max(u1,a);v0=Math.min(v0,b);v1=Math.max(v1,b);
        return this;
    }
    @Override public void endVertex(){
        if(++count%4!=0 || u0==u1 || v0==v1)return;
        // Flat cubes also emit four zero-area sides with placeholder UVs.
        // Only a quad spanning actual texels can sample an out-of-bounds pixel.
        require(u0>=0&&v0>=0&&u1<=SIZE&&v1<=SIZE,"UV outside atlas");
        if(membrane)panels.add(u0+"/"+v0);
        BitSet bits=membrane?web:solid;
        for(int y=v0;y<v1;y++)bits.set(y*SIZE+u0,y*SIZE+u1);
    }
    @Override public VertexConsumer vertex(double x,double y,double z){return this;}
    @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
    @Override public VertexConsumer overlayCoords(int a,int b){return this;}
    @Override public VertexConsumer uv2(int a,int b){return this;}
    @Override public VertexConsumer normal(float a,float b,float c){return this;}
    @Override public void defaultColor(int r,int g,int b,int a){}
    @Override public void unsetDefaultColor(){}
}

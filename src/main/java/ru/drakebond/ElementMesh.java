package ru.drakebond;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Small, untextured spell primitives, emitted into the shared world render buffer. */
record ElementMesh(VertexConsumer out,Matrix4f matrix,Vec3 eye) {
    static final double TAU=Math.PI*2;
    static final Vec3 UP=new Vec3(0,1,0), EAST=new Vec3(1,0,0), SOUTH=new Vec3(0,0,1);
    void vertex(Vec3 v,int rgb,int a) {
        out.vertex(matrix,(float)(v.x-eye.x),(float)(v.y-eye.y),(float)(v.z-eye.z))
                .color(rgb>>16&255,rgb>>8&255,rgb&255,Math.min(255,Math.max(0,a))).endVertex();
    }
    void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int alpha){
        vertex(a,color,alpha);vertex(b,color,alpha);vertex(c,color,alpha);vertex(d,color,alpha);
    }
    static Vec3 radial(double theta,double radius) {
        return new Vec3(Math.sin(theta)*radius,0,Math.cos(theta)*radius);
    }
    void line(Vec3 from,Vec3 to,double size,int color,int alpha){
        if(size<=0||alpha<=0)return;
        Vec3 across=to.subtract(from).cross(from.subtract(eye)).normalize().scale(size*.5);
        quad(from.add(across),to.add(across),to.subtract(across),from.subtract(across),color,alpha);
    }
    void glow(Vec3 from,Vec3 to,double size,int color,int alpha){
        line(from,to,size*2.7,color,alpha/5);
        line(from,to,size,color,alpha);
        line(from,to,size*.3,0xffffff,alpha*3/4);
    }
    void ring(Vec3 mid,double r,double width,int color,int alpha){
        arc(mid,r,width,color,alpha,0,TAU,0,0);
    }
    void arc(Vec3 mid,double r,double width,int color,int alpha,double start,double span,double rise,double endHeight){
        if(r<=.001||alpha<=0)return;
        int n=(int)Math.max(6,Math.min(72,(9+6*r*(1+Math.max(0,rise)))*Math.abs(span)/TAU));
        Vec3 prev=mid.add(radial(start,r));
        for(int i=1;i<=n;i++){
            double f=i/(double)n;
            Vec3 cur=mid.add(radial(start+span*f,r*(1+rise*f))).add(0,endHeight*f,0);
            line(prev,cur,width,color,alpha);
            prev=cur;
        }
    }
    void crystal(Vec3 low,Vec3 high,double r,int color,int alpha){
        Vec3 axis=high.subtract(low).normalize();
        Vec3 x=axis.cross(Math.abs(axis.y)>.96?EAST:UP).normalize().scale(r);
        Vec3 z=axis.cross(x);
        Vec3 core=low.lerp(high,.43);
        Vec3[] sides={core.add(x),core.add(z),core.subtract(x),core.subtract(z)};
        for(int k=0;k<4;k++){
            Vec3 a=sides[k],b=sides[(k+1)%4];
            quad(low,a,high,b,k==0?0xf9ffff:color,k==2?alpha/2:alpha);
        }
    }
    void orb(Vec3 mid,double r,int color,int alpha,double t){
        if(r<=.01)return;
        int n=24;
        for(int i=0;i<8;i++){
            double a=TAU*(i/16.-.25), b=a+TAU/16;
            Vec3 base=mid.add(0,r*Math.sin(a),0),top=mid.add(0,r*Math.sin(b),0);
            for(int j=0;j<n;j++){
                double v=TAU*j/n+t*.014, w=v+TAU/n;
                Vec3 p=base.add(radial(v,r*Math.cos(a))),q=base.add(radial(w,r*Math.cos(a)));
                Vec3 x=top.add(radial(w,r*Math.cos(b))),y=top.add(radial(v,r*Math.cos(b)));
                quad(p,q,x,y,color,((i+j)%5==0?alpha*2:alpha));
                if(j%4==0)line(p,y,.022*r,color,Math.min(145,alpha*4));
            }
        }
        ring(mid,r,.04*r,color,Math.min(168,alpha*6));
    }
    void billow(Vec3 p,double width,double height,double depth,int face,int top,int edge,int a){
        Vec3 b=p.add(-width,-height,-depth),c=b.add(width*2,0,0),d=c.add(0,height*2,0),e=b.add(0,height*2,0);
        Vec3 f=b.add(0,0,depth*2),g=c.add(0,0,depth*2),h=d.add(0,0,depth*2),i=e.add(0,0,depth*2);
        quad(b,c,d,e,face,a);quad(g,f,i,h,face,a);
        quad(c,g,h,d,edge,a);quad(f,b,e,i,edge,a);
        quad(e,d,h,i,top,a);quad(f,g,c,b,face,a);
    }
    void rock(Vec3 center,double s,float angle,int shade,int alpha) {
        Vec3 x=EAST.scale(s).yRot(angle);
        Vec3 y=UP.scale(s).xRot(angle*.7f).yRot(angle);
        Vec3 z=SOUTH.scale(s).xRot(angle*.7f).yRot(angle);
        Vec3 a=center.subtract(x).subtract(y).subtract(z),b=a.add(x.scale(2)),c=b.add(y.scale(2)),d=a.add(y.scale(2));
        Vec3 back=z.scale(2);
        Vec3 e=a.add(back),f=b.add(back),g=c.add(back),h=d.add(back);
        quad(a,b,c,d,shade,alpha);quad(e,f,g,h,shade,alpha);
        quad(a,b,f,e,0xffd64b0b,alpha);quad(c,d,h,g,0xff933117,alpha);
        quad(b,c,g,f,0xff53222b,alpha);quad(a,d,h,e,0xff80272c,alpha);
    }
}

package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

/** Distant scenery beyond the pier in the isolated deck dimension. Distances are in metres. */
final class PortPanorama {
    private final BufferBuilder out=Tesselator.getInstance().getBuilder();
    private final Matrix4f view;
    private final float day;
    private final Random random=new Random(3341);

    PortPanorama(Matrix4f view,float day) {
        this.view=view;
        this.day=day;
    }

    private static int mix(int a,int b,float k) {
        return (int)Mth.lerp(k,a>>16,b>>16)<<16 | (int)Mth.lerp(k,a>>8&255,b>>8&255)<<8 |
                (int)Mth.lerp(k,a&255,b&255);
    }
    private void point(float x,float y,float z,int c) {
        out.vertex(view,x,y,z).color(c>>16&255,c>>8&255,c&255,255).endVertex();
    }
    private void wall(float x,float z,float u,float v,float floor,float top,int low,int high) {
        point(x,floor,z,low); point(u,floor,v,low); point(u,top,v,high); point(x,top,z,high);
    }
    private void plane(float x,float z,float w,float d,float y,int col) {
        point(x-w,y,z-d,col); point(x+w,y,z-d,col); point(x+w,y,z+d,col); point(x-w,y,z+d,col);
    }
    private void tower(float x,float z,float r,float bottom,float top,int col) {
        int shadow=mix(col,0x121831,.36f);
        wall(x-r,z+r,x+r,z+r,bottom,top,shadow,col);
        wall(x-r,z-r,x-r,z+r,bottom,top,shadow,shadow);
        wall(x+r,z-r,x+r,z+r,bottom,top,shadow,col);
        wall(x-r,z-r,x+r,z-r,bottom,top,shadow,shadow);
        plane(x,z,r,r,top,mix(col,0xffe4ce,.22f));
    }
    private void disc(float x,float y,float z,float radius,int color) {
        for(int i=0;i<20;i++) {
            double a=i*Math.PI/10,b=a+Math.PI/10;
            point(x,y,z,color);
            point(x+(float)Math.cos(a)*radius,y+(float)Math.sin(a)*radius,z,color);
            point(x+(float)Math.cos(b)*radius,y+(float)Math.sin(b)*radius,z,color);
            point(x,y,z,color);
        }
    }
    void render(ResourceLocation world,float time,boolean hatch) {
        boolean desert=world.equals(TatooineTowns.WORLD),city=world.equals(Coruscant.CITY);
        out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        int horizon=mix(0x293457,desert?0xffce99:city?0xdbcfdc:0xbce4f6,day);
        int high=mix(0x040921,desert?0x8496bd:city?0x648cbd:0x3670ad,day);
        int ground=mix(0x12172b,desert?0xe4bd86:city?0x655969:0x377b96,day);
        for(int i=0;i<4;i++) {
            int x=i==0||i==3?-4000:4000,z=i<2?-4000:4000;
            int u=i==0||i==2?-x:x,v=i==1||i==3?-z:z;
            wall(x,z,u,v,-2000,0,ground,horizon);
            wall(x,z,u,v,0,2300,horizon,high);
        }
        plane(0,0,4000,4000,2300,high);
        float floor=desert?.96f:city?-74:-55;
        plane(0,0,4000,4000,floor,city?horizon:ground);
        var stars=new Random(4141);
        if(day<.45f) for(int i=0;i<140;i++) {
            float x=stars.nextFloat()*4000-2000,y=stars.nextFloat()*1000;
            wall(x,-2000,x+1.7f,-2000,y,y+1.7f,0xd9e1ff,0xd9e1ff);
        }
        disc(-750,480,-3000,88,day>.5?0xfff9cc:0xb9d0f2);
        if(desert && day>.5) disc(-515,350,-3000,62,0xffb65a);
        if(city && hatch) {
            // Match the surface fog beyond the far side of the concourse.
            wall(140,-700,140,700,-80,0,horizon,horizon);
            wall(140,-700,140,700,0,125,horizon,high);
        }
        for(int i=0;i<160;i++) {
            float x=random.nextInt(1200)-600,z=-120-random.nextInt(460);
            float r=6+random.nextInt(16);
            if(city) {
                float y=14+random.nextInt(135)+(i%9==0?85:0);
                int col=mix(mix(0x252d49,0x977e79,day*.8f),horizon,Math.min(.86f,-z/660));
                if(hatch && x>0) continue;
                tower(x,z,r,-80,y,col);
                tower(x,z,r*.64f,y,y+12,col);
                tower(x,z,1,y+12,y+36,col);
                for(int j=0;j<7;j++) wall(x-r*.86f,z+r+.1f,x+r*.86f,z+r+.1f,y-j*7-3,y-j*7-1,
                        j%3==0?0xffc179:0x7ec8ed,0xffd6a2);
            } else if(desert) {
                int col=mix(0x342b45,z<-300?0xd69a78:0xc1825a,day);
                float y=z<-310?random.nextInt(62):3+random.nextInt(9);
                tower(x,z,r*1.4f,-36,y,col);
                tower(x,z,r*.75f,y,y+6,col);
                if(i%5==0) tower(x,z,1,y,y+19,col);
            } else {
                int col=mix(0x282949,0xdeb891,day);
                float y=random.nextInt(37);
                tower(x,z,r*1.7f,-57,0,mix(0x182645,0x526245,day));
                tower(x,z,r,0,y,col);
                for(int j=0;j<4;j++) tower(x,z,r*(1-j*.19f),y+j*3,y+j*3+3,mix(0x162843,0x519389,day));
                if(i%6==0) tower(x,z,.7f,y+12,y+28,col);
            }
        }
        // Elevated guide lights chase toward the runway ahead of the bow.
        for(int i=0;i<18;i++) for(int side:new int[]{-1,1}) {
            int light=Math.floorMod(i+(int)(time*.34f),6)<2?0xfff3cc:0x927859;
            plane(side*30,85+i*8,1.4f,2,desert?1.01f:0,light);
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(out.end());
    }
}

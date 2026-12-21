package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.client.VenatorHull.Mesh;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The Providence uses the common fleet atlas. +Z is forward, origin at the launch deck. */
final class ProvidenceHull {
    private static final int PLATE=0, STEEL=2, DARK=3, CITY=4, DRIVE=8, FLARE=9, WHITE=10,
            GRILLE=11, BAY=12, GLASS=13, WINDOWS=14, HATCH=15;
    private static final int SILVER=0xe4ebff, INDIGO=0x354cab, BRASS=0xffcb52, ICE=0x8aeaff;
    private static final Mesh hull=new Mesh(), upper=new Mesh(), lower=new Mesh(), jets=new Mesh();
    // Longitudinal stations: distance, half-beam and height above the waterline.
    private static final int[][] RIBS={
            {-223,36,17},{-206,47,23},{-181,57,28},{-159,63,31},{-140,65,32},
            {-118,65,32},{-112,65,32},{-103,65,32},{-95,65,32},{-86,65,32},
            {-80,65,32},{-61,63,31},{-47,60,29},{-22,54,25},{0,48,23},
            {24,46,22},{37,46,22},{42,46,22},{50,46,22},{54,46,22},{74,48,23},
            {99,51,25},{116,53,26},{120,53,26},{124,53,26},{130,53,26},
            {155,52,26},{179,50,24},{204,43,21},{223,32,15},{238,20,8},{250,5,3}
    };

    static {
        for(int side : new int[]{-1,1}) {
            hull.side=upper.side=lower.side=jets.side=side;
            for(int i=1;i<RIBS.length;i++) shell(RIBS[i-1],RIBS[i]);
            island();
            gallery();
            engine(30);
            if(side==1) engine(0);
        }
    }

    private static Vec3[] section(int[] rib) {
        double z=rib[0], w=rib[1], h=rib[2];
        return new Vec3[]{hull.p(0,h,z),hull.p(.45*w,h*.96,z),hull.p(.78*w,h*.78,z),
                hull.p(.95*w,h*.49,z),hull.p(w,h*.27,z),hull.p(w,-h*.27,z),
                hull.p(.94*w,-h*.56,z),hull.p(.68*w,-h*.86,z),hull.p(.36*w,-h,z),hull.p(0,-h,z)};
    }

    private static void shell(int[] from,int[] to) {
        var a=section(from);
        var b=section(to);
        int z=from[0];
        boolean band=z==-118 || z==-103 || z==-86 || z==37 || z==50 || z==120;
        boolean bay=z>=-159 && z< -61;
        for(int i=0;i<a.length-1;i++) {
            int tile=i>=6 ? STEEL : PLATE;
            int tint=band ? INDIGO : SILVER;
            if(i==4) {
                if(bay) continue;
                tile=CITY;
                tint=0xffe6be;
            } else if(z==116 || z==124) tint=BRASS;
            else if(z>=130 && i<=3) tile=DARK;
            hull.quad(tile,tint,a[i],b[i],b[i+1],a[i+1]);
            if(i==4 && z<223) {
                // Rows of lit viewports follow the changing beam, just outside the armour.
                for(int d=z+1;d<to[0]-2;d+=5) {
                    double w=from[1]+.25, slope=(to[1]-from[1])/(double)(to[0]-z);
                    double x=w+slope*(d-z);
                    hull.quad(WHITE,d%3==0?ICE:0xffdf99,hull.p(x,.6,d),hull.p(x+slope*2,.6,d+2),
                            hull.p(x+slope*2,-.6,d+2),hull.p(x,-.6,d));
                }
            }
        }
        if(z==-223 || to[0]==250) {
            var edge=z==-223?a:b;
            for(int i=0;i<4;i++) hull.quad(STEEL,SILVER,edge[i],edge[i+1],edge[8-i],edge[9-i]);
        }
    }

    private static void island() {
        hull.tier(STEEL,CITY,0,21,22,-184,-22,0,16,36,-170,-31);
        hull.tier(PLATE,STEEL,0,12,36,-158,-124,0,7,68,-176,-157);
        hull.tier(DARK,DARK,0,13,65,-180,-153,0,21,70,-186,-149);
        hull.tier(PLATE,CITY,0,21,70,-186,-149,0,18,76,-182,-152);
        hull.end(GLASS,ICE,0,17,71,74,-148.9);
        hull.wall(WINDOWS,0xffe8aa,21.1,70,73,-181,-154);
        hull.box(STEEL,2,9,76,78,-176,-160);
        hull.box(DARK,5,6,78,85,-171,-170);
        hull.tier(STEEL,DARK,0,8,-28,-124,-86,0,5,-48,-111,-98);
        hull.box(STEEL,0,9,-51,-47,-116,-93);
        for(int z:new int[]{-115,-94,-73,-52,69,90,142,169}) {
            double y=z<0?36:25;
            hull.box(STEEL,4,11,y-4,y+3,z-4,z+4);
            hull.top(WHITE,ICE,6,7,y+(z%2==0?13:8)+.05,z,z+1);
            hull.box(DARK,6,7,y+3,y+(z%2==0?13:8),z,z+1);
        }
        for(int z:new int[]{-46,-69,-92,-115}) {
            hull.tier(STEEL,DARK,35,50,16,z-7,z+7,38,48,26,z-5,z+5);
            for(int t : new int[]{-2,2}) hull.box(DARK,44,55,24,25.8,z+t-1,z+t+1);
        }
        for(int z:new int[]{82,108,140,172}) {
            hull.box(STEEL,21,32,17,25,z-5,z+5);
            for(int x:new int[]{23,28}) hull.box(DARK,x,x+2,24,26,z+2,z+14);
        }
        hull.tier(DARK,STEEL,0,20,21,124,200,0,12,29,134,180);
        hull.box(GRILLE,0,8,29,30,141,168);
    }

    private static void gallery() {
        hull.wall(DARK,0x303955,49,-10,10,-160,-60);
        for(int z=-156;z<=-64;z+=23) hull.box(DARK,50,64,-9,9,z-1,z);
        for(int z:new int[]{-159,-61}) hull.end(STEEL,SILVER,49,65,-9,9,z);
        for(int y:new int[]{-9,9}) {
            hull.top(GRILLE,SILVER,49,66,y,-159,-61);
            hull.wall(STEEL,SILVER,66,y-1,y+1,-159,-61);
            for(int z=-156;z< -63;z+=8)
                hull.wall(WHITE,ICE,66.1,y-.45,y+.45,z,z+3);
        }
        for(int z=-156;z< -64;z+=23) {
            hull.wall(BAY,ICE,50,-8,8,z,z+22);
            upper.wall(HATCH,SILVER,62,3,9,z,z+22);
            upper.wall(WHITE,ICE,62.1,3,3.4,z+4,z+18);
            lower.wall(HATCH,SILVER,62,-9,-3,z,z+22);
        }
    }

    private static void engine(int x) {
        for(int i=0;i<12;i++) {
            double a=i*Math.PI/6, b=(i+1)*Math.PI/6;
            for(int z=-246;z< -222;z+=6) {
                double r=z==-240?11:14;
                hull.quad(z==-240?GRILLE:STEEL,SILVER,ring(x,a,r,z),ring(x,b,r,z),
                        ring(x,b,14,z+6),ring(x,a,14,z+6));
                if(z==-240) hull.quad(DARK,SILVER,ring(x,a,14,z),ring(x,b,14,z),ring(x,b,r,z),ring(x,a,r,z));
            }
            jets.quad(FLARE,ICE,ring(x,a,9,-246),ring(x,b,9,-246),ring(x,b,2,-277),ring(x,a,2,-277));
        }
        hull.end(DRIVE,0xffffff,x-12,x+12,-12,12,-246.1);
    }

    private static Vec3 ring(int x,double a,double r,int z) {
        return hull.p(x+r*Math.cos(a),r*Math.sin(a),z);
    }

    static void render(PoseStack ps,MultiBufferSource buffers,float time,float throttle,float open) {
        var out=buffers.getBuffer(VenatorHull.Skin.SOLID);
        hull.draw(ps.last().pose(),out,255);
        float slide=6*open*open*(3-2*open);
        ps.pushPose();
        ps.translate(0,slide,0);
        upper.draw(ps.last().pose(),out,255);
        ps.translate(0,-2*slide,0);
        lower.draw(ps.last().pose(),out,255);
        ps.popPose();
        ps.pushPose();
        ps.translate(0,0,-246);
        ps.scale(1,1,.3f+throttle+.04f*Mth.sin(time*.8f));
        ps.translate(0,0,246);
        jets.draw(ps.last().pose(),buffers.getBuffer(RenderType.entityTranslucentEmissive(FleetModels.ATLAS)),
                (int)(100+120*throttle));
        ps.popPose();
    }

    static void distant(Matrix4f matrix,VertexConsumer out,boolean engines) {
        if(engines) jets.draw(matrix,out,255);
        else {
            hull.draw(matrix,out,255);
            upper.draw(matrix,out,255);
            lower.draw(matrix,out,255);
        }
    }

    static void project(PoseStack ps,MultiBufferSource.BufferSource buffers,float time) {
        var type=RenderType.entityTranslucentEmissive(FleetModels.ATLAS);
        hull.draw(ps.last().pose(),buffers.getBuffer(type),-(int)(152+22*Mth.sin(time*.17f)));
        buffers.endBatch(type);
    }
}

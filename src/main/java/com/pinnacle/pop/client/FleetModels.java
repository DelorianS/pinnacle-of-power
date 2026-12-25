package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.fleet.DockedFighter;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

import static com.pinnacle.pop.fleet.FleetFrame.*;

/** Shared hangar and flight meshes. All measurements are in blocks, with the bow at positive Z. */
public final class FleetModels {
    static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,
            "textures/entity/venator.png");

    record Material(int tile, int tint) {}
    private static final Material
            IVORY = new Material(0,0xfffcf4), MAROON = new Material(1,0xdbbfcf),
            STEEL = new Material(2,0xe0edff), SPAR = new Material(3,0xb5c8ec),
            SILVER = new Material(0,0x93accc), COBALT = new Material(0,0x41649a),
            NAVY = new Material(2,0x5278ba), DEEP = new Material(3,0x4c6397),
            COPPER = new Material(0,0xffb844), TRENCH = new Material(4,0xff7559),
            CABINS = new Material(4,0xcaf1ff), DECK = new Material(6,0xe6feff),
            PEARL = new Material(9,0xe1ffff), AMBER = new Material(9,0xffdd87),
            CREST = new Material(7,0xfffcf2), DRIVE = new Material(8,0xffffff),
            INFERNO = new Material(8,0xff5316), EXHAUST = new Material(9,0x5af1ff), BURN = new Material(9,0xff5a29),
            TEAL = new Material(10,0x65fdff), HOT = new Material(10,0xff4518),
            GOLD = new Material(10,0xffcf62), VENT = new Material(11,0xc6dbff),
            WINDOW = new Material(13,0xc3e6ff), RED_EYE = new Material(10,0xff9b41),
            STRIP = new Material(14,0xff976b), HATCH = new Material(15,0xe2f3ff);

    private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float u, float v, float w, float h) {}
    record Frame(double x, double y, double z, double radius, double height) {
        Vec3[] points() {
            double x0=x-radius, x1=x+radius, y0=y-height, y1=y+height;
            double w=radius*.64,h=height*.54;
            return new Vec3[]{p(x-w,y1,z),p(x+w,y1,z),p(x1,y+h,z),p(x1,y-h,z),
                    p(x+w,y0,z),p(x-w,y0,z),p(x0,y-h,z),p(x0,y+h,z)};
        }
    }

    private static Vec3 p(double x,double y,double z){ return new Vec3(x,y,z); }

    static final class Mesh {
        final List<Face> faces = new ArrayList<>();
        final double scale;
        Mesh(double scale) { this.scale=scale; }

        // Static tints describe top, sunlit and shadowed planes even in a fully dark dimension.
        void face(Material m,double shade,Vec3 a,Vec3 b,Vec3 c,Vec3 d) {
            int color=m.tint;
            if (m.tile<4 || m.tile==7 || m.tile==11 || m.tile==15) {
                color=((int)((color>>16&255)*shade)<<16) | ((int)((color>>8&255)*shade)<<8) |
                        (int)((color&255)*shade);
            }
            float u=m.tile%4*.25f+.0008f,v=m.tile/4*.25f+.0008f;
            float w=.2484f,h=.2484f;
            if (m.tile<4 || m.tile==11) {
                // Reserve the full markings and lights. Crop plating by area for small details.
                w*=(float)Mth.clamp(a.distanceTo(b)/scale,.09,1);
                h*=(float)Mth.clamp(b.distanceTo(c)/scale,.09,1);
                u+=(.2484f-w)*.39f;
                v+=(.2484f-h)*.26f;
            }
            faces.add(new Face(a,b,c,d,color,u,v,w,h));
        }

        void loft(Material crown, Material side, Material seam, Frame... frames) {
            Vec3[] last=frames[0].points();
            cap(side,last);
            for (int j=1;j<frames.length;j++) {
                Vec3[] next=frames[j].points();
                for (int k=0;k<8;k++) {
                    int l=(k+1)%8;
                    double shade=switch(k){case 0->1;case 1->.94;case 2->.81;case 3->.65;
                        case 4->.5;case 5->.55;case 6->.66;default->.84;};
                    Material tile=switch(k){case 0->crown;case 2,6->seam;default->side;};
                    face(tile,shade,last[k],last[l],next[l],next[k]);
                }
                last=next;
            }
            cap(side,last);
        }

        void cap(Material m, Vec3[] r) {
            face(m,.79,r[0],r[1],r[2],r[7]);
            face(m,.75,r[7],r[2],r[3],r[6]);
            face(m,.65,r[6],r[3],r[4],r[5]);
        }

        void box(Material m,double x,double y,double z,double w,double h,double d) {
            slab(m,m,x-w*.5,y,z-d*.5,z+d*.5,h,x+w*.5,y,z-d*.5,z+d*.5,h);
        }

        /** Join two vertical chords for swept, tapered wings, armor and radiator vanes. */
        void slab(Material skin, Material edge, double x,double y,double tail,double nose,double h,
                   double x1,double y1,double tail1,double nose1,double h1) {
            Vec3 a=p(x,y+h*.5,tail),b=p(x1,y1+h1*.5,tail1),c=p(x1,y1+h1*.5,nose1),d=p(x,y+h*.5,nose);
            Vec3 e=p(x,y-h*.5,tail),f=p(x1,y1-h1*.5,tail1),g=p(x1,y1-h1*.5,nose1),i=p(x,y-h*.5,nose);
            face(skin,1,d,c,b,a);
            face(edge,.76,d,c,g,i);
            face(edge,.62,a,b,f,e);
            face(edge,.81,c,b,f,g);
            face(edge,.66,d,a,e,i);
            face(skin,.53,i,g,f,e);
        }

        void end(Material m,double x,double y,double z,double w,double h) {
            face(m,.95,p(x-w,y+h,z),p(x+w,y+h,z),p(x+w,y-h,z),p(x-w,y-h,z));
        }

        // A soft throat flare and tapering, crossed jets with a smaller white-hot core.
        // All planes live in the ship's frame, so the exhaust foreshortens as it banks.
        void plume(Material m,double x,double y,double z,double radius) {
            double r=radius*1.98, a=z+radius*1.85, b=z-radius*7.8, t=r*.56;
            end(m,x,y,z-radius*.09,r,r);
            face(m,1,p(x-r,y,a),p(x+r,y,a),p(x+t,y,b),p(x-t,y,b));
            face(m,1,p(x,y-r,a),p(x,y+r,a),p(x,y+t,b),p(x,y-t,b));
            Material core=m==EXHAUST?PEARL:AMBER;
            double c=radius*.72, throat=z+radius, wake=z-radius*4.4;
            for(int s=-1;s<=1;s+=2) {
                double d=c*s;
                face(core,1,p(x-c,y-d,throat),p(x+c,y+d,throat),
                        p(x+c*.3,y+d*.3,wake),p(x-c*.3,y-d*.3,wake));
            }
        }

        void draw(Matrix4f matrix,VertexConsumer out,int opacity) {
            draw(matrix,out,opacity,LightTexture.FULL_BRIGHT);
        }

        void draw(Matrix4f matrix,VertexConsumer out,int opacity,int light) {
            for (int i=0;i<faces.size();i++) {
                Face q=faces.get(i);
                vertex(out,matrix,q.a,q.rgb,opacity,light,q.u,q.v);
                vertex(out,matrix,q.b,q.rgb,opacity,light,q.u+q.w,q.v);
                vertex(out,matrix,q.c,q.rgb,opacity,light,q.u+q.w,q.v+q.h);
                vertex(out,matrix,q.d,q.rgb,opacity,light,q.u,q.v+q.h);
            }
        }
        static void vertex(VertexConsumer out,Matrix4f mat,Vec3 p,int color,int opacity,int light,float u,float v) {
            out.vertex(mat,(float)p.x,(float)p.y,(float)p.z).color(color>>16&255,color>>8&255,color&255,opacity)
                    .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(0,1,0).endVertex();
        }
    }

    private record Hull(Mesh body, Mesh drive, double exhaustPlane) {}
    // Keep references to complete parts of the distant hull, without its engine
    // plumes. Each piece spins about its own centre as it drifts from the blast.
    private record Fragment(Mesh skin, Vec3 pivot, Vec3 velocity, float pitch, float roll) {}
    private static final List<Fragment> WRECK=new ArrayList<>();
    private static void fragment(Mesh body,int first,Vec3 pivot,Vec3 velocity,float pitch,float roll) {
        var piece=new Mesh(body.scale);
        piece.faces.addAll(body.faces.subList(first,body.faces.size()));
        WRECK.add(new Fragment(piece,pivot,velocity,pitch,roll));
    }

    static void wreckage(PoseStack ps,MultiBufferSource buffers,float age) {
        var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(ATLAS));
        int alpha=(int)(255*Mth.clamp((43-age)/24,0,1));
        for(var part:WRECK) {
            Vec3 pivot=part.pivot;
            Vec3 p=pivot.add(part.velocity.scale(age));
            ps.pushPose();
            ps.translate(p.x,p.y,p.z);
            ps.mulPose(Axis.XP.rotationDegrees(age*part.pitch));
            ps.mulPose(Axis.ZP.rotationDegrees(age*part.roll));
            ps.translate(-pivot.x,-pivot.y,-pivot.z);
            part.skin.draw(ps.last().pose(),out,alpha);
            ps.popPose();
        }
    }

    private static final Mesh GEAR = new Mesh(6);
    private static final Hull KITE = interceptor(), FORK = cruiser(true), SCARAB = drone(), LANCER = escort(true);
    // A fighter 250 m away has a wingspan of only ~20 pixels at 720p.
    private static final Hull FAR_KITE = smallCraft(true), FAR_SCARAB = smallCraft(false),
            FAR_FORK = cruiser(false), FAR_LANCER = escort(false);

    static void patrol(Matrix4f matrix, VertexConsumer out, boolean engines) {
        (engines ? FAR_LANCER.drive : FAR_LANCER.body).draw(matrix,out,255);
    }

    private static Hull interceptor() {
        Mesh b=new Mesh(9), jets=new Mesh(9);
        // Long maroon spine, pale shoulders and a faceted smoke canopy under a gold rollover hoop.
        b.loft(MAROON,IVORY,STEEL,new Frame(0,1.56,-5.42,.72,.46),new Frame(0,1.8,-3,1.36,.88),
                new Frame(0,1.75,1.15,1.25,.78),new Frame(0,1.52,4.6,.61,.48),new Frame(0,1.4,6.5,.18,.17));
        b.loft(SPAR,SPAR,SPAR,new Frame(0,2.35,-2.1,.86,.24),new Frame(0,2.43,-.9,1.03,1.08),
                new Frame(0,2.27,1.16,.94,.89),new Frame(0,2.11,2.72,.58,.15));
        b.loft(WINDOW,WINDOW,WINDOW,new Frame(0,2.52,-1.68,.97,.4),new Frame(0,2.48,-.88,1.06,1.08),
                new Frame(0,2.38,1.12,.98,.83),new Frame(0,2.18,2.61,.62,.15));
        for(double z : new double[]{-.88,1.12}) {
            boolean aft=z<0;
            double h=aft?1.13:.88,w=aft?1.1:1.02,y=aft?2.48:2.38;
            b.loft(COPPER,COPPER,COPPER,new Frame(0,y,z-.055,w,h),new Frame(0,y,z+.055,w,h));
        }
        b.box(VENT,0,2.58,-3.05,1.27,.15,1.35);
        b.box(COPPER,0,1.73,5.86,.45,.17,.32);
        b.end(TEAL,0,1.42,6.51,.106,.05);
        for(int s : new int[]{-1,1}) {
            b.slab(IVORY,STEEL,s*.76,1.59,-4.64,3.87,.67,s*5.46,1.28,-3.88,-.88,.22);
            b.slab(MAROON,SPAR,s*.94,1.64,-3.81,2.28,.67,s*5.5,1.31,-3.14,-1.41,.26);
            b.slab(COPPER,COPPER,s*2.64,1.68,.51,.66,.3,s*5.5,1.4,-1.45,-1.32,.12);
            b.box(CREST,s*3.36,1.76,-1.46,1.17,.24,1.17);
            b.slab(MAROON,SPAR,s*5.33,1.28,-3.84,-.82,.24,s*6.09,2.02,-4.3,-2.31,.12);
            b.box(s<0?HOT:TEAL,s*6.09,2.03,-3.1,.12,.14,1.26);
            // Slanted fins with recessed heat exchangers and clipped gold tips.
            b.slab(MAROON,STEEL,s*1.79,2.1,-5.23,-.46,.6,s*3.25,3.5,-5.6,-3.63,.12);
            b.slab(COPPER,COPPER,s*3.08,3.39,-5.58,-3.3,.18,s*3.25,3.54,-5.6,-3.63,.09);
            b.slab(VENT,SPAR,s*2.09,2.42,-4.61,-1.79,.56,s*2.92,3.21,-4.93,-3.68,.21);
            double x=s*1.89;
            b.loft(IVORY,STEEL,SPAR,new Frame(x,1.68,-6.12,.68,.65),
                    new Frame(x,1.68,-4.2,.9,.87),new Frame(x,1.68,-1.9,.79,.76),
                    new Frame(x,1.68,-.2,.51,.55));
            b.loft(MAROON,MAROON,MAROON,new Frame(x,1.68,-6.49,.62,.61),new Frame(x,1.68,-5.87,.75,.72));
            b.end(DRIVE,x,1.68,-6.51,.58,.58);
            b.end(VENT,x,1.68,-.18,.4,.45);
            jets.plume(EXHAUST,x,1.68,-6.5,.66);
            // Projecting wing outriggers with a forward running light.
            b.loft(MAROON,IVORY,SPAR,new Frame(s*4,1.68,-3.83,.29,.27),
                    new Frame(s*4,1.94,.88,.23,.25),new Frame(s*4,2.02,2.15,.15,.18));
            b.box(STEEL,s*4,2,3.06,.18,.2,1.9);
            b.end(TEAL,s*4,2,4.02,.075,.075);
            leg(GEAR,s*1.83,-2.96,1.14);
        }
        leg(GEAR,0,3.1,.9);
        return new Hull(b,jets,-6.5);
    }

    private static void leg(Mesh m,double x,double z,double size) {
        m.box(SPAR,x,.09,z,.51,.18,1.24*size);
        m.box(STEEL,x,.25,z,.4,.17,.76*size);
        m.box(STEEL,x,.77,z,.23,1.07,.36);
        m.box(COPPER,x,.49,z,.29,.16,.42);
    }

    private static Hull cruiser(boolean detailed) {
        Mesh b=new Mesh(85),jets=new Mesh(85);
        // Deep armored stern, two separated bows and a suspended control citadel.
        b.loft(COBALT,SILVER,TRENCH,new Frame(0,0,-122,32,13),new Frame(0,0,-98,48,19),
                new Frame(0,-2,-58,56,20),new Frame(0,-1,-9,50,17),new Frame(0,0,22,34,12),
                new Frame(0,1,41,17,6));
        b.loft(NAVY,STEEL,SPAR,new Frame(0,-11,-103,22,8),new Frame(0,-15,-54,26,14),
                new Frame(0,-13,-13,19,12),new Frame(0,-7,27,12,4));
        int crown=b.faces.size();
        b.loft(COBALT,NAVY,SPAR,new Frame(0,14,-118,12,4),new Frame(0,17,-83,23,9),
                new Frame(0,16,-39,18,6),new Frame(0,11,4,13,5));
        b.loft(SILVER,COBALT,STRIP,new Frame(0,23,-93,10,4),new Frame(0,24,-76,18,6),
                new Frame(0,23,-59,14,4));
        b.end(SPAR,0,22,-58.9,9,2.4);
        b.end(HOT,0,22,-58.7,7.1,.65);
        // A raked crown and overhanging, amber-lit visor above the split bows.
        b.box(NAVY,0,28,-79.5,16,8,31);
        b.loft(COBALT,NAVY,STRIP,new Frame(0,37,-102,7,3),new Frame(0,36,-86,13,5),
                new Frame(0,34,-70,11,3));
        b.end(RED_EYE,0,34,-69.8,9.3,1.1);
        b.box(VENT,0,40.95,-86,10,1.3,9);
        if(!detailed) fragment(b,crown,p(0,22,-69),p(.36,3.2,-1.1),2.7f,-3.4f);
        b.box(SPAR,0,20.4,-34,14,3.7,15);
        b.box(STRIP,0,22.5,-34,12,1.86,13);
        b.end(SPAR,0,1,41.1,11,3.4);
        b.end(HOT,0,1,41.3,8,.55);
        for(int s:new int[]{-1,1}) {
            // Shoulder cutouts expose the hull's window trench and work lights.
            b.slab(COBALT,STEEL,39*s,1,-112,14,23,65*s,0,-92,-39,9);
            b.slab(SILVER,STEEL,44*s,3,-100,2,19,63*s,1,-90,-46,10);
            b.slab(NAVY,DEEP,47*s,6,-95,-60,16,62*s,1,-88,-72,12);
            b.slab(HOT,HOT,65*s,.4,-82,-61,1,65.25*s,0,-82,-61,.65);
            int fork=b.faces.size();
            b.loft(COBALT,SILVER,TRENCH,new Frame(s*30,2,-39,22,15),new Frame(s*38,1,-6,21,15),
                    new Frame(s*38,0,37,19,14),new Frame(s*31,0,87,14,11),
                    new Frame(s*22,1,123,10,9),new Frame(s*18,1,140,6,5));
            b.loft(SILVER,NAVY,STEEL,new Frame(s*29,12,-56,12,5),new Frame(s*34,12,-5,12,8),
                    new Frame(s*35,11,35,9,6),new Frame(s*31,9,82,6,5),
                    new Frame(s*21,8,120,3,2));
            b.loft(STEEL,SPAR,NAVY,new Frame(s*36,-9,2,12,6),
                    new Frame(s*31,-9,76,11,6),new Frame(s*22,-3,124,6,5));
            b.end(DEEP,s*18,1,140.1,4.9,3);
            b.end(HOT,s*18,1,140.3,4.15,1.42);
            b.end(GOLD,s*18,1,140.5,2.7,.59);
            if(!detailed) fragment(b,fork,p(s*31,1,40),p(s*3.8,s*1.35,2.25),s*1.18f,s*2.4f);
            // Canted radiator fins, swept back from the armoured shoulders.
            b.slab(NAVY,DEEP,s*46,6,-84,-21,7,s*64,32,-117,-92,2);
            b.slab(SILVER,COBALT,s*46,9,-83,-20,3,s*64,33.5,-117,-92,1.55);
            b.slab(HOT,HOT,s*48,12,-44,-40,.9,s*64,34.4,-107,-104,.51);
            b.slab(NAVY,DEEP,s*36,-11,-93,-34,10,s*47,-32,-117,-89,3);
            b.slab(RED_EYE,HOT,s*36,-16.1,-77,-71,.7,s*47,-33.63,-111,-104,.45);
            // Running strips on the inboard walls remain legible from head-on.
            b.face(RED_EYE,1,p(s*18.9,.8,37),p(s*16.9,.8,87),p(s*16.9,-.8,87),p(s*18.9,-.8,37));
            b.face(RED_EYE,1,p(s*16.9,.8,87),p(s*11.9,1.8,123),p(s*11.9,.2,123),p(s*16.9,-.8,87));
            if(detailed) cruiserBanks(b,s);
            int engines=b.faces.size();
            // Six drives staggered vertically, flanked by their thermal jackets.
            for(int j=0;j<3;j++) {
                double x=s*(9.8+16*j),y=j==0?2:j==1?-1:-3,r=10.4-1.6*j;
                double end=-140+j*5;
                if(detailed) {
                    b.loft(STEEL,SPAR,DEEP,new Frame(x,y,end,r,r), new Frame(x,y,end+5,r*1.11,r*1.11),
                            new Frame(x,y,end+17,r,r),new Frame(x,y,-96,r*1.48,r*1.48));
                } else b.box(SPAR,x,y,(end-96)*.5,r*2,r*2,-96-end);
                b.end(INFERNO,x,y,end-.18,r*.93,r*.93);
                b.end(GOLD,x,y,end-.32,r*.24,r*.24);
                jets.plume(BURN,x,y,end-.5,r);
            }
            if(!detailed) fragment(b,engines,p(s*25,0,-117),p(s*2.1,-2.4,-3.6),4,s*-5.1f);
        }
        return new Hull(b,jets,-140);
    }

    private static void cruiserBanks(Mesh b,int s) {
        b.box(VENT,s*35,18.35,23,9,1.32,17);
        b.box(HOT,s*35,19.08,21,1,.25,13);
        b.box(NAVY,s*33,19.65,-10,11,2.8,14);
        b.box(HATCH,s*33,21.1,-10,8,.7,8);
        // Lit cell banks drift along both sides of the central channel.
        for(int i=0;i<5;i++) {
            double z=-94+i*24;
            b.box(SPAR,s*26,14.8,z,7,6,13);
            b.box(VENT,s*26,17.94,z,6,.48,10);
            b.box(COBALT,s*26,18.11,z,6.3,.5,1.38);
            b.box(HOT,s*23,16.6,z,.46,1.2,8);
        }
        for(int i=0;i<3;i++) {
            double z=-103+i*21;
            b.box(SILVER,s*35,13.6,z,10,6,13);
            b.box(NAVY,s*35,17.3,z,8,2,9);
            b.box(STRIP,s*35,18.44,z,6,.52,6);
        }
    }

    /** Lancer escort. A low, tapered keel supports a stepped command island and twin drive pods. */
    private static Hull escort(boolean detailed) {
        Mesh b=new Mesh(72),jets=new Mesh(72);
        b.loft(IVORY,IVORY,CABINS,
                new Frame(0,0,-116,42,14),new Frame(0,0,-91,59,18),
                new Frame(0,0,-35,51,16),new Frame(0,0,70,24,9),
                new Frame(0,0,128,9,6),new Frame(0,.4,141,4,3.8));
        // The red stripe wraps under the prow so an escort can be recognised from below.
        b.loft(MAROON,MAROON,SPAR,
                new Frame(0,13,-116,10,4),new Frame(0,17,-91,14,4),
                new Frame(0,15,-35,11,3),new Frame(0,8,70,6,2.6),
                new Frame(0,5,128,4,2),new Frame(0,3,141,3,1.5));
        b.loft(MAROON,MAROON,SPAR,
                new Frame(0,-12,-116,12,5),new Frame(0,-15,-80,19,8),
                new Frame(0,-13,-35,13,7),new Frame(0,-7,70,7,5),new Frame(0,-4,134,4,2));
        b.end(TEAL,0,0,141.2,3.4,.76);
        // The bridge is cantilevered over a dark neck with exposed lateral glazing.
        b.loft(IVORY,STEEL,CABINS,new Frame(0,19,-105,10,4),
                new Frame(0,21,-76,16,7),new Frame(0,17,-34,10,3.5));
        b.box(SPAR,0,29,-79,15,9,18);
        b.loft(MAROON,IVORY,WINDOW,new Frame(0,36,-97,13,3),new Frame(0,35,-83,22,5),
                new Frame(0,34,-69,18,4),new Frame(0,33,-63,11,2));
        b.end(TEAL,0,33,-62.9,10,.76);
        b.end(CABINS,0,36,-97.1,11,2.2);
        b.box(VENT,0,40,-85,9,1.6,11);
        for(int s=-1;s<=1;s+=2) {
            // The aft skirt flares out around a recess for the outboard drives.
            b.slab(IVORY,STEEL,s*34,0,-115,32,25,s*69,0,-119,-68,7);
            b.slab(MAROON,SPAR,s*38,.4,-108,20,23.4,s*69.17,.4,-108,-68,7.2);
            b.slab(IVORY,SPAR,s*40,.9,-98,14,22,s*69.34,.7,-98,-75,7.2);
            b.box(TEAL,s*69.35,0,-92,.45,.8,15);
            b.face(CABINS,1,p(s*34.2,4.2,32),p(s*68.85,1.52,-66.9),
                    p(s*68.85,-1.52,-66.9),p(s*34.2,-4.2,32));
            b.face(MAROON,.85,p(s*34.2,-6.7,32),p(s*68.85,-2.25,-66.9),
                    p(s*68.85,-2.96,-66.9),p(s*34.2,-9,32));
            b.face(DECK,1,p(0,18.05,-34),p(s*6,18.05,-34),
                    p(s*3,10.77,68),p(0,10.77,68));
            // Armour around the main drives projects beyond the hull. Inner and outer
            // rings share the same exhaust plane so thrust animates from the nozzles.
            for(int j=0;j<2;j++) {
                double x=s*(15+j*30),y=j==0?-1:0,r=j==0?12:9;
                if(detailed) {
                    b.loft(IVORY,STEEL,SPAR,new Frame(x,y,-134,r,r),
                            new Frame(x,y,-123,1.25*r,1.22*r),new Frame(x,y,-93,1.32*r,1.31*r));
                    b.loft(MAROON,MAROON,SPAR,new Frame(x,y,-130,r*1.11,r*1.11),
                            new Frame(x,y,-125,r*1.25,r*1.23));
                } else b.box(STEEL,x,y,-114,2*r,2*r,40);
                b.end(DRIVE,x,y,-134.2,r*.94,r*.94);
                jets.plume(EXHAUST,x,y,-134.3,r);
            }
            // Dorsal fins silhouette the aft edge against a lit planet.
            b.slab(IVORY,STEEL,s*36,10,-112,-68,9,s*47,23,-124,-107,2);
            b.slab(MAROON,MAROON,s*44,20,-121,-96,4,s*47,23.3,-124,-107,2.3);
            b.slab(IVORY,STEEL,s*35,-9,-113,-67,8,s*43,-21,-121,-103,2);
            b.box(s<0?HOT:TEAL,s*47,24.48,-120,.9,.54,2.3);
            if(detailed) escortDetails(b,s);
        }
        return new Hull(b,jets,-134.3);
    }

    private static void escortDetails(Mesh b,int s) {
        // Cascading side galleries terminate in a red prow pinstripe.
        b.slab(MAROON,SPAR,s*31,13,-46,-34,5.6,s*15,8,58,67,2.3);
        b.slab(IVORY,STEEL,s*18,17,-104,-68,2.1,s*33,17,-104,-68,2.3);
        b.box(CREST,s*25,18.36,-82,12,.58,12);
        b.box(VENT,s*25,18.42,-96,11,.62,9);
        b.box(COPPER,s*14,39.57,-83,4,.92,8);
        b.box(TEAL,s*20.5,35,-82,1,1.4,3);
        b.box(CABINS,s*9.1,24.6,-62,4,1.8,9);
        // Stepped greebles along the upper deck. A lit slit sits in each forward face.
        for(int i=0;i<3;i++) {
            double x=s*(28-i*1.8),y=16.35-i*.65,z=-54+i*21;
            b.box(STEEL,x,y,z,11,3.7,13);
            b.box(IVORY,x,y+2.2,z,8,2,8);
            b.end(TEAL,x,y+2.1,z+4.04,2.8,.44);
            b.box(VENT,x,y+3.22,z,4,.18,6);
        }
        b.face(TEAL,1,p(s*6.5,17.3,-24),p(s*7.1,17.3,-24),
                p(s*3.7,11.15,62),p(s*3.1,11.15,62));
        b.box(VENT,s*8,-22.4,-77,8,1.4,27);
        b.box(STEEL,s*5,-19,-102,6,3,16);
        b.end(CABINS,s*5,-19,-110.1,2.5,1);
    }

    // At a distance preserve the planform, canopy and lights but omit the small trim.
    private static Hull smallCraft(boolean ally) {
        Mesh b=new Mesh(9),jets=new Mesh(9);
        if(ally) {
            b.loft(MAROON,IVORY,STEEL,new Frame(0,1.58,-5.45,1,.56),
                    new Frame(0,1.92,-1,1.38,1.2),new Frame(0,1.42,6.5,.22,.2));
            b.box(WINDOW,0,2.75,.16,1.77,1.3,2.4);
            for(int s=-1;s<=1;s+=2) {
                b.slab(IVORY,STEEL,s*.85,1.59,-4.5,3.75,.7,s*5.5,1.28,-3.88,-.88,.3);
                b.slab(MAROON,MAROON,s*1.8,2,-5.24,-.62,.7,s*3.26,3.53,-5.6,-3.63,.18);
                b.box(IVORY,s*1.89,1.68,-3.42,1.45,1.5,6.16);
                b.end(DRIVE,s*1.89,1.68,-6.51,.65,.65);
                jets.plume(EXHAUST,s*1.89,1.68,-6.5,.81);
                b.slab(MAROON,SPAR,s*5.33,1.28,-3.84,-.82,.25,s*6.09,2.02,-4.3,-2.31,.14);
                b.slab(MAROON,SPAR,s*.94,1.64,-3.81,2.28,.67,s*5.5,1.31,-3.14,-1.41,.26);
                b.box(STEEL,s*4,1.85,.81,.35,.34,6.4);
                b.end(TEAL,s*4,1.85,4.03,.18,.17);
            }
        } else {
            b.loft(COBALT,SILVER,NAVY,new Frame(0,0,-3.6,1.1,.83),
                    new Frame(0,0,-1.3,1.91,1.25),new Frame(0,-.29,2.45,.84,.6));
            b.end(HOT,0,-.28,2.5,.79,.32);
            for(int s=-1;s<=1;s+=2) {
                b.slab(STEEL,SPAR,s*1.1,.15,-2.79,.23,.83,s*4.64,.67,-2.52,.16,.51);
                b.loft(COBALT,NAVY,SPAR,new Frame(s*3.89,.38,-3.91,.49,.65),
                        new Frame(s*4.03,.37,-1.13,.98,1.54),new Frame(s*2.52,-.81,5.14,.25,.28));
                b.slab(SILVER,STEEL,s*3.4,1.1,-2.12,2.38,.7,s*5.27,2.16,-3.89,-2.26,.18);
                b.end(RED_EYE,s*.56,0,-3.63,.5,.53);
                jets.plume(BURN,s*.56,0,-3.6,.63);
            }
        }
        return new Hull(b,jets,ally?-6.5:-3.6);
    }

    private static Hull drone() {
        Mesh b=new Mesh(9),jets=new Mesh(9);
        // Glowing optical slit between two hooked, forward-swept foils.
        b.loft(COBALT,SILVER,DEEP,new Frame(0,0,-3.56,1.15,.83),
                new Frame(0,0,-1.32,1.9,1.27),new Frame(0,0,1.19,1.56,1.07),
                new Frame(0,-.29,2.45,.75,.49));
        b.end(DEEP,0,-.28,2.49,.63,.36);
        b.end(HOT,0,-.28,2.52,.58,.15);
        b.end(GOLD,0,-.28,2.55,.15,.17);
        b.box(SPAR,0,1.23,-1.1,1.17,.32,1.6);
        b.box(HOT,0,1.38,-.92,.41,.07,1.11);
        for(int s:new int[]{-1,1}) {
            b.slab(STEEL,SPAR,s*1.1,.15,-2.79,.23,.83,s*4.72,.67,-2.52,.16,.51);
            b.loft(COBALT,NAVY,SPAR,new Frame(s*3.81,.38,-3.91,.41,.57),
                    new Frame(s*4.03,.37,-1.55,.98,1.59),
                    new Frame(s*3.7,.22,2.38,.68,.95),new Frame(s*2.52,-.81,5.14,.22,.25));
            b.slab(SILVER,STEEL,s*3.42,1.19,-2.19,2.39,.56,s*4.59,1.74,-1.95,-.66,.37);
            b.slab(SILVER,STEEL,s*3.64,-.34,-2.27,2.37,.54,s*4.5,-1.26,-2.67,.46,.27);
            b.slab(COBALT,NAVY,s*4.11,1.03,-2.42,1.66,.52,s*5.27,2.16,-3.89,-2.26,.14);
            b.slab(HOT,HOT,s*4.12,1.39,-2.41,-1.94,.12,s*5.27,2.27,-3.89,-3.69,.13);
            b.end(HOT,s*2.52,-.81,5.17,.18,.16);
            b.end(RED_EYE,s*.56,0,-3.6,.31,.43);
            jets.plume(BURN,s*.56,0,-3.6,.49);
        }
        return new Hull(b,jets,-3.6);
    }

    public static void render(int kind, PoseStack ps, MultiBufferSource buffers, float time, float throttle) {
        render(kind,ps,buffers,time,throttle,0);
    }

    public static void render(int kind, PoseStack ps, MultiBufferSource buffers, float time, float throttle,
                              double cameraDistanceSquared) {
        Hull hull = switch (kind) {
            case INTERCEPTOR -> cameraDistanceSquared>250*250 ? FAR_KITE : KITE;
            case DRONE -> cameraDistanceSquared>250*250 ? FAR_SCARAB : SCARAB;
            case CRUISER -> cameraDistanceSquared>950*950 ? FAR_FORK : FORK;
            case ESCORT -> cameraDistanceSquared>950*950 ? FAR_LANCER : LANCER;
            default -> null;
        };
        if (hull==null) return;
        boolean parked = throttle<0;
        ps.pushPose();
        if (kind==INTERCEPTOR && !parked) ps.translate(0,-1.55,0);
        VertexConsumer out=buffers.getBuffer(VenatorHull.Skin.SOLID);
        hull.body.draw(ps.last().pose(),out,255);
        if (parked) {
            if (kind==INTERCEPTOR) GEAR.draw(ps.last().pose(),out,255);
        } else {
            float thrust=Mth.clamp(throttle*(kind==CRUISER?1.7f:1),0,1);
            ps.translate(0,0,hull.exhaustPlane);
            ps.scale(1,1,.46f+.84f*thrust+.035f*Mth.sin(time*1.3f));
            ps.translate(0,0,-hull.exhaustPlane);
            hull.drive.draw(ps.last().pose(),buffers.getBuffer(RenderType.entityTranslucentEmissive(ATLAS)),
                    (int)(119+102*thrust+14*Mth.sin(time*.81f)));
        }
        ps.popPose();
    }

    public static final class DockRenderer extends EntityRenderer<DockedFighter> {
        public DockRenderer(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius=2.6f;
        }

        @Override public ResourceLocation getTextureLocation(DockedFighter fighter) { return ATLAS; }

        @Override public void render(DockedFighter fighter,float yaw,float partial,PoseStack ps,
                                     MultiBufferSource buffers,int light) {
            if (!fighter.parked()) return;
            FleetModels.render(INTERCEPTOR,ps,buffers,fighter.tickCount+partial,-1);
            super.render(fighter,yaw,partial,ps,buffers,light);
        }

        @Override public boolean shouldRender(DockedFighter fighter, net.minecraft.client.renderer.culling.Frustum frustum,
                                               double x, double y, double z) {
            return fighter.parked() && !DeckView.hiddenHangar(fighter,x,y,z)
                    && super.shouldRender(fighter,frustum,x,y,z);
        }
    }

    private FleetModels() {}
}

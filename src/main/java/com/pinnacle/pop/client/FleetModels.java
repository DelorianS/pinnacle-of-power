package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,
            "textures/entity/venator.png");

    private record Material(int tile, int tint) {}
    private static final Material
            IVORY = new Material(0,0xfffcf4), MAROON = new Material(1,0xdbbfcf),
            STEEL = new Material(2,0xe0edff), SPAR = new Material(3,0xb5c8ec),
            SILVER = new Material(0,0xb3c7f1), COBALT = new Material(0,0x3467bd),
            NAVY = new Material(2,0x558fee), DEEP = new Material(3,0x4c6397),
            COPPER = new Material(0,0xffb844), TRENCH = new Material(4,0xff9886),
            CREST = new Material(7,0xfffcf2), DRIVE = new Material(8,0xffffff),
            EXHAUST = new Material(9,0x5af1ff), BURN = new Material(9,0xff5a29),
            TEAL = new Material(10,0x65fdff), HOT = new Material(10,0xff4518),
            GOLD = new Material(10,0xffcf62), VENT = new Material(11,0xc6dbff),
            WINDOW = new Material(13,0xc3e6ff), RED_EYE = new Material(10,0xff9b41),
            STRIP = new Material(14,0xff976b), HATCH = new Material(15,0xe2f3ff);

    private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float u, float v, float w, float h) {}
    private record Frame(double x, double y, double z, double radius, double height) {
        Vec3[] points() {
            double x0=x-radius, x1=x+radius, y0=y-height, y1=y+height;
            double w=radius*.64,h=height*.54;
            return new Vec3[]{p(x-w,y1,z),p(x+w,y1,z),p(x1,y+h,z),p(x1,y-h,z),
                    p(x+w,y0,z),p(x-w,y0,z),p(x0,y-h,z),p(x0,y+h,z)};
        }
    }

    private static Vec3 p(double x,double y,double z){ return new Vec3(x,y,z); }

    private static final class Mesh {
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

        void plume(Material m,double x,double y,double z,double radius) {
            double r=radius*1.86, a=z+radius*2.2, b=z-radius*6.7;
            end(m,x,y,z-radius*.09,r,r);
            face(m,1,p(x-r,y,a),p(x+r,y,a),p(x+r,y,b),p(x-r,y,b));
            face(m,1,p(x,y-r,a),p(x,y+r,a),p(x,y+r,b),p(x,y-r,b));
        }

        void draw(Matrix4f matrix,VertexConsumer out,int opacity) {
            for (int i=0;i<faces.size();i++) {
                Face q=faces.get(i);
                vertex(out,matrix,q.a,q.rgb,opacity,q.u,q.v);
                vertex(out,matrix,q.b,q.rgb,opacity,q.u+q.w,q.v);
                vertex(out,matrix,q.c,q.rgb,opacity,q.u+q.w,q.v+q.h);
                vertex(out,matrix,q.d,q.rgb,opacity,q.u,q.v+q.h);
            }
        }
        static void vertex(VertexConsumer out,Matrix4f mat,Vec3 p,int color,int opacity,float u,float v) {
            out.vertex(mat,(float)p.x,(float)p.y,(float)p.z).color(color>>16&255,color>>8&255,color&255,opacity)
                    .uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                    .normal(0,1,0).endVertex();
        }
    }

    private record Hull(Mesh body, Mesh drive, double exhaustPlane) {}
    private static final Mesh GEAR = new Mesh(6);
    private static final Hull KITE = interceptor(), FORK = cruiser(), SCARAB = drone();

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
            b.box(s<0?HOT:TEAL,s*5.49,1.32,-1.77,.095,.13,.44);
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

    private static Hull cruiser() {
        Mesh b=new Mesh(85),jets=new Mesh(85);
        // Deep armored stern, two separated bows and a suspended control citadel.
        b.loft(COBALT,SILVER,TRENCH,new Frame(0,0,-122,32,13),new Frame(0,0,-98,48,19),
                new Frame(0,-2,-58,56,20),new Frame(0,-1,-9,50,17),new Frame(0,0,22,34,12),
                new Frame(0,1,41,17,6));
        b.loft(NAVY,STEEL,SPAR,new Frame(0,-11,-103,22,8),new Frame(0,-15,-54,26,14),
                new Frame(0,-13,-13,19,12),new Frame(0,-7,27,12,4));
        b.loft(COBALT,NAVY,SPAR,new Frame(0,14,-118,12,4),new Frame(0,17,-83,23,9),
                new Frame(0,16,-39,18,6),new Frame(0,11,4,13,5));
        b.loft(SILVER,COBALT,STRIP,new Frame(0,23,-93,10,4),new Frame(0,24,-76,18,6),
                new Frame(0,23,-59,14,4));
        b.end(SPAR,0,22,-58.9,9,2.4);
        b.end(HOT,0,22,-58.7,7.1,.65);
        b.box(VENT,0,29.92,-76,14,1.64,9);
        b.end(SPAR,0,1,41.1,11,3.4);
        b.end(HOT,0,1,41.3,8,.55);
        for(int s:new int[]{-1,1}) {
            // Shoulder cutouts expose the hull's window trench and work lights.
            b.slab(COBALT,STEEL,39*s,1,-112,14,23,65*s,0,-92,-39,9);
            b.slab(SILVER,STEEL,44*s,3,-100,2,19,63*s,1,-90,-46,10);
            b.slab(NAVY,DEEP,47*s,6,-95,-60,16,62*s,1,-88,-72,12);
            b.slab(HOT,HOT,65*s,.4,-82,-61,1,65.25*s,0,-82,-61,.65);
            b.loft(COBALT,SILVER,TRENCH,new Frame(s*30,2,-39,22,15),new Frame(s*38,1,-6,21,15),
                    new Frame(s*38,0,37,19,14),new Frame(s*31,0,87,14,11),
                    new Frame(s*22,1,123,10,9),new Frame(s*18,1,140,6,5));
            b.loft(SILVER,NAVY,STEEL,new Frame(s*29,12,-56,12,5),new Frame(s*34,12,-5,12,8),
                    new Frame(s*35,11,35,9,6),new Frame(s*31,9,82,6,5),
                    new Frame(s*21,8,120,3,2));
            b.loft(STEEL,SPAR,NAVY,new Frame(s*36,-9,2,12,6),
                    new Frame(s*31,-9,76,11,6),new Frame(s*22,-3,124,6,5));
            b.end(DEEP,s*18,1,140.1,4.9,3);
            b.end(RED_EYE,s*18,1,140.3,3.65,.72);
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
            // Three drives each side. The middle pair sits higher than the outboard shrouds.
            for(int j=0;j<3;j++) {
                double x=s*(9.8+16*j),y=j==0?2:j==1?-1:-3,r=10.4-1.6*j;
                double end=-140+j*5;
                b.loft(STEEL,SPAR,DEEP,new Frame(x,y,end,r,r), new Frame(x,y,end+5,r*1.11,r*1.11),
                        new Frame(x,y,end+17,r,r),new Frame(x,y,-96,r*1.48,r*1.48));
                b.end(SPAR,x,y,end-.08,r*.85,r*.85);
                b.end(HOT,x,y,end-.21,r*.68,r*.68);
                b.end(RED_EYE,x,y,end-.37,r*.53,r*.53);
                b.end(GOLD,x,y,end-.51,r*.27,r*.27);
                jets.plume(BURN,x,y,end-.5,r);
            }
        }
        return new Hull(b,jets,-140);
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
            b.end(HOT,s*2.52,-.81,5.17,.14,.11);
            b.end(RED_EYE,s*.56,0,-3.6,.31,.43);
            jets.plume(BURN,s*.56,0,-3.6,.49);
        }
        return new Hull(b,jets,-3.6);
    }

    public static void render(int kind, PoseStack ps, MultiBufferSource buffers, float time, float throttle) {
        Hull hull = switch (kind) {
            case INTERCEPTOR -> KITE;
            case CRUISER -> FORK;
            case DRONE -> SCARAB;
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
            float thrust=Mth.clamp(throttle,0,1);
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

package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Local coordinates are in blocks, +Z toward the bow. The static skin, moving
 * shutters and drive wash are cached separately. One material for all opaque
 * parts, including the illuminated strips, so detail doesn't multiply draw calls.
 */
public final class VenatorHull {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/entity/venator.png");
    // Bilinear filtering keeps the panel lines stable while the camera orbits a half-kilometre hull.
    static final class Skin extends RenderType {
        private Skin() {
            super("fleet",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});
        }
        static final RenderType SOLID=create("pop_fleet_hull",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,
                262144,false,false,CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                .setTextureState(new TextureStateShard(ATLAS,true,false)).setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(false));
    }

    private static final int PLATE=0, RED=1, STEEL=2, GRAPHITE=3, CITY=4, GATE=5, DECK=6, CREST=7,
            DRIVE=8, FLARE=9, WHITE=10, GRILLE=11, BAY=12, GLASS=13, WINDOWS=14, HATCH=15;
    private static final int SUN=0xffffff, SILK=0xedeff5, RIM=0xc7cddc, EDGE=0xa0acca,
            SHADE=0x7485a4, UNDER=0x657997, DARK=0x323d55, BLUE=0x66dcff, GOLD=0xffbd67;
    private static final Mesh SKIN = new Mesh(), PORT = new Mesh(), STARBOARD = new Mesh(), PLUME = new Mesh();
    private static final Mesh[] SEQUENCE = { new Mesh(),new Mesh(),new Mesh(),new Mesh() };

    static {
        for (int side : new int[]{-1,1}) {
            SKIN.side = PLUME.side = side;
            for (var lights : SEQUENCE) lights.side = side;
            shell(SKIN);
            flightDeck(SKIN,side == 1 ? PORT : STARBOARD);
            commandIsland(SKIN);
            batteries(SKIN);
            engines(SKIN);
        }
    }

    public static void render(PoseStack ps, MultiBufferSource buffers, float time, float throttle, float open) {
        float thrust = Mth.clamp(throttle,0,1);
        float f = Mth.clamp(open,0,1);
        double slide = 17.85*f*f*(3-2*f);
        VertexConsumer solid = buffers.getBuffer(Skin.SOLID);
        Matrix4f matrix = ps.last().pose();
        SKIN.draw(matrix,solid,255);
        if (f>.015f) SEQUENCE[Mth.floor(time*.32f)&3].draw(matrix,solid,255);
        ps.pushPose();
        ps.translate(slide,0,0);
        PORT.draw(ps.last().pose(),solid,255);
        ps.translate(-2*slide,0,0);
        STARBOARD.draw(ps.last().pose(),solid,255);
        ps.popPose();
        // Length and intensity vary independently. Scale from the nacelle plane.
        ps.pushPose();
        ps.translate(0,0,-250);
        ps.scale(1,1,.45f+.75f*thrust+.023f*Mth.sin(time*.92f));
        ps.translate(0,0,250);
        PLUME.draw(ps.last().pose(),buffers.getBuffer(RenderType.entityTranslucentEmissive(ATLAS)),
                (int)(146+84*thrust+14*Mth.sin(time*.77f)));
        ps.popPose();
    }

    static void distant(Matrix4f matrix, VertexConsumer out, boolean engines) {
        if (engines) PLUME.draw(matrix,out,255);
        else {
            SKIN.draw(matrix,out,255);
            PORT.draw(matrix,out,255);
            STARBOARD.draw(matrix,out,255);
        }
    }

    static void project(PoseStack ps,MultiBufferSource.BufferSource buffers,float time) {
        var type=RenderType.entityTranslucentEmissive(ATLAS);
        var out=buffers.getBuffer(type);
        var matrix=ps.last().pose();
        int alpha=(int)(152+22*Mth.sin(time*.17f));
        SKIN.draw(matrix,out,-alpha);
        PORT.draw(matrix,out,-alpha);
        STARBOARD.draw(matrix,out,-alpha);
        buffers.endBatch(type);
    }

    private record Surface(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca,int cb,int cc,int cd,int tile) {}
    private static final class Mesh {
        final List<Surface> faces = new ArrayList<>();
        int side;
        Vec3 p(double x,double y,double z) { return new Vec3(side*x,y,z); }
        void quad(int tile,int color,Vec3 a,Vec3 b,Vec3 c,Vec3 d) {
            // Establish the outward facing direction even on the mirrored half.
            Vec3 n=c.subtract(a).cross(d.subtract(b)).normalize();
            Vec3 mid=a.add(b).add(c).add(d).scale(.25);
            if (Math.abs(n.y)>.45 ? n.y*(mid.y<0?-1:1)<0
                    : Math.abs(n.x)>.5 ? n.x*side<0 : n.z*(mid.z< -185?-1:1)<0) n=n.reverse();
            double sun=Math.max(0,n.dot(new Vec3(-.72,.58,.38)));
            faces.add(new Surface(a,b,c,d,shade(a,color,tile,sun),shade(b,color,tile,sun),
                    shade(c,color,tile,sun),shade(d,color,tile,sun),tile));
        }
        // Bake cool reflected light, contact shade and a long cast shadow from the command island.
        private int shade(Vec3 p,int color,int tile,double sun) {
            if(tile==WHITE || tile==GLASS || tile==FLARE || tile==DRIVE || tile==WINDOWS) return color;
            double x=Math.abs(p.x), z=p.z;
            double shadow=0;
            if(p.y<32 && p.y>0) {
                double island=Math.max(0,Math.max(x-29,Math.abs(z+126)-68));
                shadow=.43*Math.exp(-island/12);
                if(p.x>0 && z< -85 && z> -213)
                    shadow=Math.max(shadow,.54*Math.exp(-Math.pow((z+146+.44*p.x)/26,2)-x/115));
                if(x<18 && z>=-44 && z<=120 && p.y<21) shadow=.51;
            }
            double light=(.47+.73*sun)*(1-shadow)*(1-.16*(250-z)/500);
            double rim=Math.min(1,x/100);
            int r=(int)Math.min(255,(color>>16&255)*(light+.03*sun));
            int g=(int)Math.min(255,(color>>8&255)*(light+.046));
            int b=(int)Math.min(255,(color&255)*(light+.14+.07*rim));
            return r<<16|g<<8|b;
        }
        void top(int tile,int tint,double xl,double xr,double y,double z0,double z1) {
            quad(tile,tint,p(xl,y,z0),p(xr,y,z0),p(xr,y,z1),p(xl,y,z1));
        }
        void end(int tile,int tint,double xl,double xr,double lo,double hi,double z) {
            quad(tile,tint,p(xl,hi,z),p(xr,hi,z),p(xr,lo,z),p(xl,lo,z));
        }
        void wall(int tile,int tint,double x,double lo,double hi,double z0,double z1) {
            quad(tile,tint,p(x,hi,z0),p(x,hi,z1),p(x,lo,z1),p(x,lo,z0));
        }
        void box(int tile,double x0,double x1,double y0,double y1,double z0,double z1) {
            tier(tile,tile,x0,x1,y0,z0,z1,x0,x1,y1,z0,z1);
        }
        // Lofts two rectangles to form sloped roofs and offset tower pylons.
        void tier(int tile,int sides,double x0,double x1,double y,double z0,double z1,
                  double u0,double u1,double h,double v0,double v1) {
            Vec3 a=p(x0,y,z0),b=p(x1,y,z0),c=p(x1,y,z1),d=p(x0,y,z1);
            Vec3 e=p(u0,h,v0),f=p(u1,h,v0),g=p(u1,h,v1),i=p(u0,h,v1);
            quad(tile,SUN,e,f,g,i);
            quad(tile,UNDER,d,c,b,a);
            quad(sides,RIM,e,f,b,a);
            quad(sides,EDGE,f,g,c,b);
            quad(sides,RIM,i,g,c,d);
            quad(sides,SHADE,e,i,d,a);
        }
        void draw(Matrix4f m,VertexConsumer out,int alpha) {
            for (int i=0,n=faces.size();i<n;i++) {
                Surface q=faces.get(i);
                float u=(q.tile%4)*.25f+.0007f, v=(q.tile/4)*.25f+.0007f;
                vertex(out,m,q.a,q.ca,alpha,u,v);
                vertex(out,m,q.b,q.cb,alpha,u+.2486f,v);
                vertex(out,m,q.c,q.cc,alpha,u+.2486f,v+.2486f);
                vertex(out,m,q.d,q.cd,alpha,u,v+.2486f);
            }
        }
        private static void vertex(VertexConsumer out, Matrix4f m,Vec3 p,int tint,int a,float u,float v) {
            // Lighting is baked into the surface colors to keep the silhouette
            // readable in a dimension with neither sky light nor block light.
            if(a<0) {
                a=-a;
                tint=0x33baff;
                if(Math.floorMod((int)p.z,13)<3)tint=0xb2ffff;
            }
            out.vertex(m,(float)p.x,(float)p.y,(float)p.z)
                    .color(tint>>16&255,tint>>8&255,tint&255,a).uv(u,v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                    .normal(0,1,0).endVertex();
        }
    }

    /** Cross section from crown to keel. The two short steps recess the lit equatorial trench. */
    private record Rib(double z,double beam,double roof) {
        double crown() { return Math.min(18,beam*.55); }
        double ridge() { return Math.min(28,beam*.76); }
        double deck(double x) {
            return roof*(.91-.61*(x-ridge())/(beam-ridge()));
        }
        Vec3[] section(Mesh m) {
            double w=beam, h=roof, k=Math.min(1.9,w*.12);
            return new Vec3[]{
                    m.p(crown(),h,z),m.p(ridge(),h,z),m.p(ridge(),.91*h,z),
                    m.p(Mth.lerp(.78,ridge(),w),.4342*h,z),m.p(w,.30*h,z),
                    m.p(w,.19*h,z),m.p(w-k,.19*h,z),m.p(w-k,-.19*h,z),
                    m.p(w,-.19*h,z),m.p(w,-.29*h,z),m.p(.70*w,-.63*h,z),
                    m.p(.25*w,-.91*h,z),m.p(0,-.91*h,z)};
        }
    }

    private static void shell(Mesh m) {
        Rib[] ribs={
                new Rib(-218,66,14),new Rib(-208,84,18),new Rib(-191,104,21),
                new Rib(-158,111,22),new Rib(-115,118,22),new Rib(-102,115,22),
                new Rib(-96,67,22),new Rib(-62,67,22),new Rib(-55,101,22),
                new Rib(-44,97,22),new Rib(-3,84,22),new Rib(38,70,22),
                new Rib(79,57,22),new Rib(120,43,22),new Rib(152,35,17),
                new Rib(184,26,12),new Rib(224,13,7),new Rib(250,3.4,3)};
        int[] colors={SILK,SHADE,SUN,RIM,SILK,SHADE,SUN,DARK,EDGE,SHADE,UNDER,SHADE};
        int[] materials={PLATE,CITY,PLATE,STEEL,PLATE,GRAPHITE,CITY,GRAPHITE,PLATE,STEEL,PLATE,STEEL};
        for(int j=0;j+1<ribs.length;j++) {
            Rib r=ribs[j], s=ribs[j+1];
            Vec3[] a=r.section(m), b=s.section(m);
            boolean band = j==4 || j==8;
            for(int i=0;i<materials.length;i++) {
                int tile=materials[i];
                if (band && (i==2 || i==3 || i==9 || i==10)) tile=RED;
                if (i==6 && j==6) tile=BAY;
                if (i==2 && (j==1 || j==7 || j==5)) tile=STEEL;
                if (i==11 && (j==9 || j==10 || j==11)) tile=RED;
                m.quad(tile,colors[i],a[i],a[i+1],b[i+1],b[i]);
            }
            // Leave the centreline open from -44 to +120 for the launch channel.
            if (r.z<-44 || r.z>=120) m.quad(r.z>=120 ? GATE : PLATE,SUN,
                    m.p(0,r.roof,r.z),a[0],b[0],m.p(0,s.roof,s.z));
            if (r.z>=120) {
                m.quad(STEEL,EDGE,m.p(0,r.roof+.09,r.z),m.p(.30,r.roof+.09,r.z),
                        m.p(.30,s.roof+.09,s.z),m.p(0,s.roof+.09,s.z));
                m.quad(RED,SILK,m.p(0,r.roof+.21,r.z),m.p(r.crown(),r.roof+.21,r.z),
                        m.p(r.crown(),r.roof+.21,r.z+1),m.p(0,r.roof+.21,r.z+1));
            }
            if (j==0 || j==ribs.length-2) {
                Rib cap=j==0 ? r : s;
                Vec3[] ring=cap.section(m);
                Vec3 middle=m.p(0,0,cap.z);
                m.end(PLATE,EDGE,0,cap.crown(),0,cap.roof,cap.z);
                for(int i=0;i<materials.length;i++)
                    m.quad(i==6 ? CITY : STEEL,EDGE,ring[i],ring[i+1],middle,middle);
            }
            if (j==10 || j==3) {
                // Military roundels following the slope of the armor.
                double x=j==10 ? 34 : 72, w=j==10 ? 24 : 21;
                double start=(s.z-r.z-w)*.5/(s.z-r.z), end=1-start;
                m.quad(j==10 ? CREST : HATCH,SUN,surface(m,r,s,x,start),surface(m,r,s,x+w,start),
                        surface(m,r,s,x+w,end),surface(m,r,s,x,end));
            }
            // Projecting armor teeth, with points of running light at the outer corners.
            if (j>=8 && j<=15 || j>=2 && j<=4) {
                for (int k=0;k<3;k++) {
                    double t0=.15+.30*k, t1=t0+.09;
                    Vec3 start=a[4].lerp(b[4],t0), finish=a[4].lerp(b[4],t1);
                    Vec3 innerA=a[3].lerp(b[3],t0), innerB=a[3].lerp(b[3],t1);
                    m.quad(PLATE,SUN,start.add(m.side*.65,.56,0),finish.add(m.side*.65,.56,0),
                            innerB.add(0,.34,0),innerA.add(0,.34,0));
                    m.quad(PLATE,EDGE,start.add(m.side*.65,.56,0),finish.add(m.side*.65,.56,0),
                            finish.add(m.side*.65,-2,0),start.add(m.side*.65,-2,0));
                    if(k==1) m.quad(WHITE,m.side==1 ? 0xff6b4f : BLUE,
                            start.add(m.side*.68,.5,0),finish.add(m.side*.68,.5,0),
                            finish.add(m.side*.68,-.32,0),start.add(m.side*.68,-.32,0));
                }
            }
            // A narrow cap rail interrupts the line of the gunwales.
            if (r.beam>24) m.quad(PLATE,SILK,
                    a[4].add(0,.12,0),a[4].add(-m.side*1.8,.96,0),
                    b[4].add(-m.side*1.8,.96,0),b[4].add(0,.12,0));
        }

        // Paired lateral bays recessed between the fore and aft wings.
        m.box(STEEL,64,70,4,7.5,-97,-61);
        m.box(GRAPHITE,64,70,-6.8,-4,-97,-61);
        m.wall(WHITE,BLUE,70.1,4.1,4.9,-96,-62);
        m.wall(WHITE,BLUE,70.1,-4.9,-4.1,-96,-62);
        for(int z=-94;z<-62;z+=5) m.top(WHITE,GOLD,66,70,-3.93,z,z+.7);
        m.tier(STEEL,PLATE,0,19,-27,-147,-48,0,32,-15,-172,-19);
        m.top(HATCH,RIM,0,17,-27.1,-135,-58);
        m.tier(STEEL,GRAPHITE,0,15,-23,-9,63,0,23,-18,-22,74);
        m.top(BAY,SUN,0,14,-23.1,-6,60);
        m.top(WHITE,BLUE,14,14.7,-23.15,-6,60);
        for(int i=0;i<5;i++) {
            int z=-140+18*i;
            m.box(GRAPHITE,15,20,-27.5,-22,z,z+11);
            m.top(CITY,SUN,15.1,19.8,-27.65,z+.5,z+10.5);
        }
        for(int i=0;i<6;i++) {
            int z=-189+20*i;
            m.tier(STEEL,GRAPHITE,33,43,-21,z,z+14,31,48,-12,z-2,z+16);
            m.top(GRILLE,SILK,34,42,-21.1,z+1,z+13);
            m.top(WHITE,GOLD,33,34,-21.2,z+4,z+10);
        }
        // Fasteners, ribs and larger service grills on the outer shoulders.
        for(int j : new int[]{2,3,9,11,12}) {
            Rib r=ribs[j],s=ribs[j+1];
            double from = j<5 ? 57 : 30, to = Math.min(from+11,s.beam-4);
            for(int k=0;k<3;k++) {
                double f=.12+k*.23;
                m.quad(GRILLE,EDGE,surface(m,r,s,from,f),surface(m,r,s,to,f),
                        surface(m,r,s,to,f+.16),surface(m,r,s,from,f+.16));
            }
        }
    }

    private static Vec3 surface(Mesh m,Rib r,Rib s,double x,double f) {
        double beam=Mth.lerp(f,r.beam,s.beam);
        double x0=r.ridge()+(x-r.ridge())*(r.beam-r.ridge())/(beam-r.ridge());
        double x1=s.ridge()+(x-s.ridge())*(s.beam-s.ridge())/(beam-s.ridge());
        return m.p(x,Mth.lerp(f,r.deck(x0),s.deck(x1))+.20,Mth.lerp(f,r.z,s.z));
    }

    private static void flightDeck(Mesh m,Mesh shutter) {
        shutter.side=m.side;
        m.end(CITY,EDGE,0,18,4,22,-44);
        m.end(GRAPHITE,EDGE,0,18,4,22,120);
        m.top(WHITE,GOLD,15.6,16.1,4.12,-44,120);
        m.top(WHITE,BLUE,16.9,17.5,4.12,-44,120);
        for(int i=0;i<8;i++) {
            double z=-44+i*20.5;
            if(i%2==0) m.top(DECK,SUN,0,18,4,z,z+41);
            m.wall(CITY,SILK,18,4,22,z,z+20.5);
            m.wall(BAY,SUN,17.82,5,14,z+2,z+18.5);
            m.wall(WHITE,BLUE,17.75,14,14.55,z+2,z+18.5);
            m.box(STEEL,16.6,18.9,4,22.4,z,z+1.5);
            m.top(GRILLE,RIM,19,23,22.12,z+2,z+18);
            m.top(PLATE,SUN,23.6,26,22.2,z+1,z+19.5);
            m.top(WHITE,BLUE,23.7,25.9,22.28,z+5,z+8);
            m.top(WHITE,GOLD,23.7,25.9,22.28,z+12,z+15);
            m.box(STEEL,26.2,27.8,22,22.42,z+.6,z+19.9);
            for(int k=0;k<4;k++) {
                double lane=z+k*5;
                SEQUENCE[k].top(WHITE,SUN,13.9,16.9,4.27,lane+2,lane+4);
            }
            // Each leaf has an inner sill, full underside and visible free edges.
            shutter.box(GRAPHITE,.08,18.4,22.5,23.8,z,z+20.5);
            shutter.top(GATE,SUN,.12,18.27,23.94,z+.13,z+20.37);
            shutter.top(STEEL,RIM,.08,.36,24,z,z+20.5);
            shutter.top(RED,SILK,2,15.7,24.04,z+.36,z+1.24);
            shutter.top(WHITE,GOLD,.37,.83,24.07,z+9,z+12);
        }
    }

    private static void commandIsland(Mesh m) {
        // Stepped armoured citadel, from forward observation deck to the two towers.
        m.tier(PLATE,CITY,0,37,16,-208,-42,0,31,26,-193,-48);
        m.tier(RED,STEEL,0,24,25,-185,-51,0,21,28,-181,-62);
        m.tier(PLATE,WINDOWS,0,26,27,-186,-85,0,23,32,-181,-91);
        m.tier(STEEL,PLATE,0,21,31,-178,-103,0,19,36,-175,-115);
        m.top(GRILLE,SILK,5,18,36.13,-132,-116);
        m.tier(RED,RED,0,7,32,-177,-95,0,5,39,-172,-117);
        m.box(PLATE,2.5,18.5,28,30,-78,-69);
        m.end(GLASS,SUN,3,17,28.4,29.5,-68.9);
        for(int i=0;i<5;i++) {
            int z=-167+i*23;
            m.top(GRILLE,SUN,25.9,29.4,26.11,z,z+16);
        }
        m.top(RED,SUN,30,31,26.15,-183,-56);
        m.tier(PLATE,WINDOWS,8,28,31,-185,-130,10,26,40,-181,-138);
        m.tier(PLATE,PLATE,10,26,40,-181,-138,12,24,64,-174,-152);
        m.quad(RED,SILK,m.p(15,40,-137.8),m.p(21,40,-137.8),m.p(21,64,-151.8),m.p(15,64,-151.8));
        m.quad(GRILLE,SILK,m.p(26.2,40,-177),m.p(26.2,40,-147),m.p(24.2,64,-155),m.p(24.2,64,-171));
        m.tier(PLATE,STEEL,11,25,60,-176,-151,6,30,66,-186,-142);
        m.box(PLATE,6,30,66,68,-186,-142);
        m.box(GLASS,6.5,29.5,68,70,-185.5,-142.5);
        m.tier(RED,RED,5,31,70,-187,-141,7,29,73,-185,-144);
        m.tier(PLATE,STEEL,10,26,73,-181,-147,13,23,75,-176,-153);
        m.top(GRILLE,EDGE,14,22,75.1,-171,-156);
        m.box(STEEL,16.7,19.3,75,78,-176,-172);
        m.box(GRAPHITE,17.65,18.35,78,81.5,-175,-174);
        m.end(WHITE,0xff5155,17.5,18.5,81,82,-173.9);
        m.end(WHITE,0xff5155,17.5,18.5,81,82,-175.1);
        m.box(GRAPHITE,26,27,73,76,-168,-167);
        m.end(WHITE,BLUE,25.7,27.3,75,76.3,-166.9);
        m.top(RED,SUN,6,29,22.1,-191,-187);
    }

    private static void batteries(Mesh m) {
        for(int i=0;i<4;i++) {
            int z=-65-23*i;
            m.tier(GRAPHITE,STEEL,35,57,10,z-11, z+10,37,55,20,z-9,z+8);
            m.box(STEEL,39,53,20,22,z-7,z+7);
            m.tier(PLATE,GRAPHITE,39,53,22,z-7,z+5,41,51,28,z-6,z+3);
            m.top(RED,SILK,44,48,28.15,z-5,z+2);
            for(int k : new int[]{-1,1}) {
                int x=46+3*k;
                m.box(STEEL,x-1.3,x+1.3,23.7,26.3,z+3,z+10);
                m.box(GRAPHITE,x-.84,x+.84,24.16,25.84,z+10,z+19);
                m.end(WHITE,BLUE,x-.55,x+.55,24.45,25.55,z+19.05);
            }
        }
    }

    private static void engines(Mesh m) {
        // Eight drives in staggered pairs; the outer nacelles sit under the aft wings.
        engine(m,14,0,13,-250);
        engine(m,41,0,12,-250);
        engine(m,63,0,8,-234);
        engine(m,81,-1,7,-225);
        m.tier(STEEL,PLATE,4,51,7,-228,-186,9,46,16,-219,-191);
        m.top(GRILLE,SUN,13,41,16.15,-218,-207);
        m.tier(STEEL,RED,53,71,4,-222,-186,55,69,10,-215,-193);
        m.tier(STEEL,PLATE,73,89,3,-214,-185,76,86,8,-211,-191);
    }

    private static void engine(Mesh m,double x,double y,double radius,double end) {
        double[] z={-196,end+radius*1.4,end+radius*1.12,end+radius*.83,end+radius*.15,end};
        double[] profile={1.05,1,.83,.80,.98,1};
        int[] tile={STEEL,PLATE,GRAPHITE,GRILLE,STEEL};
        final int n=12;
        for(int i=0;i<n;i++) {
            double a=(i+.5)*2*Math.PI/n,b=(i+1.5)*2*Math.PI/n;
            int shade=Math.sin((a+b)/2)>.4 ? SUN : Math.sin((a+b)/2)<-.4 ? SHADE : RIM;
            for(int j=0;j<tile.length;j++) {
                double r0=radius*profile[j],r1=radius*profile[j+1];
                m.quad(tile[j],shade,
                        m.p(x+r0*Math.cos(a),y+r0*Math.sin(a),z[j]),
                        m.p(x+r0*Math.cos(b),y+r0*Math.sin(b),z[j]),
                        m.p(x+r1*Math.cos(b),y+r1*Math.sin(b),z[j+1]),
                        m.p(x+r1*Math.cos(a),y+r1*Math.sin(a),z[j+1]));
            }
        }
        double r=radius*.98;
        m.end(DRIVE,SUN,x-r,x+r,y-r,y+r,end+.05);
        // Bloom cards layered on the nozzle, plus crossed planes visible in profile.
        double w=1.9*r;
        PLUME.end(FLARE,0x52c7ff,x-w,x+w,y-w,y+w,end-.17);
        PLUME.quad(FLARE,0x479cff,
                PLUME.p(x-w,y,end+2*r),PLUME.p(x+w,y,end+2*r),
                PLUME.p(x+w,y,end-6*r),PLUME.p(x-w,y,end-6*r));
        PLUME.wall(FLARE,0x74caff,x,y-w,y+w,end+2*r,end-6*r);
        PLUME.wall(FLARE,0xcdffff,x,y-r,y+r,end+1.8*r,end-3.8*r);
    }

    private VenatorHull() {}
}

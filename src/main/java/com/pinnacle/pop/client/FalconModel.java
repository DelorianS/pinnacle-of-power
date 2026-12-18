package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/** A patched-up saucer freighter, built once in Starship's local coordinate system (+Z forward). */
final class FalconModel {
    static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,
            "textures/entity/fillennium_falcon.png");
    // Tiles in tools/gen_falcon.py. The radiators and ribbed conduits share the same atlas as the hull.
    private static final int IVORY=0, PATCH=1, BONE=2, GREY=3, STEEL=4, PIPES=5, RED=6, GLASS=7,
            ENGINE=8, HALO=9, GRATE=10, CHARCOAL=11, FAN=12, AMBER=13, WHITE=14, BLACK=15;
    private static final double Y=1.4, Z=-.91;
    private static final Vec3 UP=new Vec3(0,1,0), FORWARD=new Vec3(0,0,1);
    private static final Mesh hull=new Mesh(), trim=new Mesh(), gear=new Mesh(), drive=new Mesh(),
            lights=new Mesh(), bloom=new Mesh(), canopy=new Mesh();

    static {
        saucer();
        for (int side : new int[]{-1,1}) {
            bow(side);
            airlock(side);
            landingFoot(1.95*side,-2.3);
            landingFoot(1.34*side,2.65);
        }
        // Forward service bay set back between the two cargo forks.
        hull.box(BONE,0,Y,2.28,1.28,1.08,2.72);
        hull.box(PIPES,0,Y,3.65,1.21,.67,.07);
        trim.box(GRATE,0,Y+.57,2.85,.64,.08,1.15);
        trim.box(CHARCOAL,0,Y,3.7,.88,.24,.08);
        belly();
        ventDeck();
        cockpit();
        receiver();
    }

    private record Panel(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 normal,float u,float v) {}

    private static final class Mesh {
        private final ArrayList<Panel> panels=new ArrayList<>();

        // The inside point disambiguates the outward normal on mirrored and tapered parts.
        void face(int tile,Vec3 inside,Vec3 a,Vec3 b,Vec3 c,Vec3 d) {
            Vec3 n=c.subtract(a).cross(d.subtract(b)).normalize();
            if (n.dot(a.subtract(inside))<0) n=n.reverse();
            panels.add(new Panel(a,b,c,d,n,tile%4*.25f+.0014f,tile/4*.25f+.0014f));
        }

        void box(int tile,double x,double y,double z,double w,double h,double length) {
            Vec3 o=new Vec3(x,y,z);
            Vec3 a=o.add(-w/2,h/2,-length/2), b=a.add(w,0,0), c=b.add(0,0,length), d=a.add(0,0,length);
            Vec3 e=a.add(0,-h,0), f=b.add(0,-h,0), g=c.add(0,-h,0), k=d.add(0,-h,0);
            face(tile,o,a,b,c,d);
            face(tile,o,e,f,g,k);
            face(tile,o,a,b,f,e);
            face(tile,o,b,c,g,f);
            face(tile,o,c,d,k,g);
            face(tile,o,d,a,e,k);
        }

        /** Cones, collars and recessed lenses. A zero radius collapses the end to a point. */
        void sleeve(int tile,Vec3 from,double r0,Vec3 to,double r1,int sides) {
            Vec3 axis=to.subtract(from).normalize();
            Vec3 u=axis.cross(Math.abs(axis.y)>.9 ? FORWARD : UP).normalize();
            Vec3 v=axis.cross(u), center=from.add(to).scale(.5);
            Vec3 a=from.add(u.scale(r0)), b=to.add(u.scale(r1));
            for (int i=1;i<=sides;i++) {
                double phi=i*2*Math.PI/sides;
                Vec3 dir=u.scale(Math.cos(phi)).add(v.scale(Math.sin(phi)));
                Vec3 c=to.add(dir.scale(r1)), d=from.add(dir.scale(r0));
                face(tile,center,a,d,c,b);
                a=d;
                b=c;
            }
        }

        void draw(VertexConsumer out,PoseStack.Pose pose,int light,float value,float alpha) {
            for (int i=0;i<panels.size();i++) {
                var q=panels.get(i);
                vertex(out,pose,q.a,q.normal,light,value,alpha,q.u,q.v);
                vertex(out,pose,q.b,q.normal,light,value,alpha,q.u+.2472f,q.v);
                vertex(out,pose,q.c,q.normal,light,value,alpha,q.u+.2472f,q.v+.2472f);
                vertex(out,pose,q.d,q.normal,light,value,alpha,q.u,q.v+.2472f);
            }
        }
    }

    private static void vertex(VertexConsumer out,PoseStack.Pose pose,Vec3 p,Vec3 n,int light,float tint,float alpha,float u,float v) {
        out.vertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z).color(tint,tint,tint,alpha).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
    }

    private static Vec3 radial(double angle,double radius,double height) {
        return new Vec3(Math.sin(angle)*radius,Y+height,Z-Math.cos(angle)*radius);
    }

    private static void strip(Mesh mesh,int tile,double a,double b,double r0,double y0,double r1,double y1) {
        mesh.face(tile,new Vec3(0,Y,Z),radial(a,r0,y0),radial(b,r0,y0),radial(b,r1,y1),radial(a,r1,y1));
    }

    private static void saucer() {
        final int segments=40;
        for (int i=-segments/2;i<segments/2;i++) {
            double a=2*Math.PI*i/segments, b=2*Math.PI*(i+1)/segments;
            boolean stern=i>=-6 && i<6;
            int rim=switch (i) {
                case -18,-11,5,9,10,17 -> PATCH;
                case -9,-6,4,13 -> GREY;
                case -14,-3,1,7,14 -> BONE;
                default -> IVORY;
            };
            strip(hull,i%5==0 ? GREY : BONE,a,b,1,.99,2.35,.77);
            strip(hull,rim,a,b,2.35,.77,4.22,.42);
            strip(hull,STEEL,a,b,4.22,.42,4.22,.255);
            strip(hull,stern ? BLACK : PIPES,a,b,4.12,.255,4.12,-.255);
            strip(hull,GREY,a,b,4.22,-.255,4.22,-.42);
            strip(hull,i%3==0 ? GREY : BONE,a,b,4.22,-.42,1,-.92);
            strip(hull,STEEL,a,b,1,-.92,0,-.96);
            // Armoured flanges above and below the recessed machinery trench.
            for (int sign : new int[]{-1,1})
                strip(hull,STEEL,a,b,4.22,sign*.255,4.12,sign*.255);
            if (stern) {
                strip(drive,ENGINE,a,b,4.135,.23,4.135,-.23);
                strip(bloom,HALO,a,b,4.26,.72,4.26,-.72);
                strip(bloom,HALO,a,b,4.4,.37,4.4,-.37);
            }
            if (i%3==0) strip(trim,STEEL,a,a+.017,2.36,.786,4.21,.436);
        }
        Vec3 base=new Vec3(0,Y+.94,Z);
        hull.sleeve(PIPES,base,1.02,base.add(0,.2,0),1.02,20);
        hull.sleeve(IVORY,base.add(0,.2,0),1.02,base.add(0,.29,0),.74,20);
        hull.sleeve(STEEL,base.add(0,.29,0),.74,base.add(0,.31,0),0,20);
        // Recessed dorsal hatch with a ring of dark radial panes.
        trim.sleeve(CHARCOAL,base.add(0,.28,0),.51,base.add(0,.37,0),.39,16);
        trim.sleeve(GLASS,base.add(0,.37,0),.39,base.add(0,.39,0),0,16);
        trim.box(IVORY,0,Y+1.345,Z,.78,.04,.045);
        trim.box(IVORY,0,Y+1.345,Z,.045,.04,.78);
    }

    private static Vec3 fork(int side,double z,boolean outer,double h) {
        double t=(z-.5)/5.7;
        return new Vec3(side*(outer ? 4.04-2.29*t : .59),Y+h*(.69-.31*t),z);
    }

    private static void bow(int side) {
        Vec3 core=new Vec3(side*1.15,Y,3.5);
        double[] cuts={.5,2.85,4.48,5.84,6.2};
        for (int i=0;i<cuts.length-1;i++) {
            double a=cuts[i], b=cuts[i+1];
            for (int sign : new int[]{1,-1}) {
                int plate=sign<0 ? GREY : i==1 && side>0 ? PATCH : i%2==0 ? IVORY : BONE;
                hull.face(plate,core,fork(side,a,false,sign),fork(side,a,true,sign),
                        fork(side,b,true,sign),fork(side,b,false,sign));
                for (boolean outer : new boolean[]{true,false})
                    hull.face(GREY,core,fork(side,a,outer,sign),fork(side,b,outer,sign),
                            fork(side,b,outer,sign*.59),fork(side,a,outer,sign*.59));
            }
            for (boolean outer : new boolean[]{true,false})
                hull.face(PIPES,core,fork(side,a,outer,.59),fork(side,b,outer,.59),
                        fork(side,b,outer,-.59),fork(side,a,outer,-.59));
        }
        for (double z : new double[]{.5,6.2})
            hull.face(PIPES,core,fork(side,z,false,1),fork(side,z,true,1),fork(side,z,true,-1),fork(side,z,false,-1));
        for (double h : new double[]{-.29,.29}) trim.box(BONE,side*1.17,Y+h,6.21,1.16,.13,.06);
        trim.box(BLACK,side*1.17,Y,6.22,.93,.2,.06);
        lights.box(side==1 ? AMBER : WHITE,side*1.43,Y,6.26,.16,.1,.025);

        // Two sunken circular service hatches per fork and a raised cable run on the inner lip.
        for (double z : new double[]{3.57,5.17}) {
            Vec3 center=fork(side,z,false,1).add(side*.57,.03,0);
            double r=z>4 ? .335 : .455;
            trim.sleeve(STEEL,center.add(0,-.08,0),r,center.add(0,.027,0),r,12);
            trim.sleeve(PIPES,center.add(0,.027,0),r,center.add(0,.012,0),0,12);
        }
        trim.sleeve(STEEL,fork(side,2.95,false,1),.04,fork(side,6.2,false,1),.04,6);
    }

    private static void airlock(int side) {
        // Tapered transverse corridors and docking collars.
        Vec3 axis=new Vec3(side,0,0), end=new Vec3(side*4.35,Y,Z);
        hull.sleeve(BONE,end.add(axis.scale(-3.4)),.96,end,.62,12);
        hull.sleeve(STEEL,end,.62,end.add(axis.scale(.18)),.51,12);
        hull.sleeve(CHARCOAL,end.add(axis.scale(.18)),.51,end.add(axis.scale(.2)),0,12);
        trim.sleeve(PIPES,end.add(axis.scale(.204)),.36,end.add(axis.scale(.21)),0,12);
        trim.box(GRATE,side*4.575,Y,Z,.04,.38,.36);
        trim.box(RED,side*3.9,Y+.61,Z,.29,.075,.55);
        lights.box(AMBER,side*4.58,Y-.35,Z,.028,.062,.18);
    }

    private static void belly() {
        // The underside is in full view when a freighter passes a landing pad.
        Vec3 keel=new Vec3(0,Y-.89,Z), hatch=keel.add(0,-.17,0);
        trim.sleeve(STEEL,keel,1.12,hatch,.92,16);
        trim.sleeve(PIPES,hatch,.92,hatch.add(0,-.045,0),.73,16);
        trim.sleeve(CHARCOAL,hatch.add(0,-.045,0),.73,hatch.add(0,-.06,0),0,16);
        trim.box(GRATE,0,.265,Z,.88,.042,.92);
        for (int side : new int[]{-1,1}) {
            for (double z : new double[]{-2.8,1.47}) {
                double x=side*2.48;
                trim.box(CHARCOAL,x,.86,z,.49,.28,.38);
                lights.box(WHITE,x,.71,z,.25,.035,.17);
            }
            for (int j=0;j<4;j++) {
                double angle=side*(.12+.21*j);
                strip(trim,GRATE,angle-.076,angle+.076,2.7,-.684,3.8,-.52);
            }
            trim.box(STEEL,side*.57,.281,Z,.116,.14,.98);
        }
    }

    private static void ventDeck() {
        for (int side : new int[]{-1,1}) {
            for (int index=0;index<3;index++) {
                double a=side*(index+.5)*.34, r=3.13;
                Vec3 center=radial(a,r,.699);
                Vec3 tangent=new Vec3(Math.cos(a),0,Math.sin(a));
                Vec3 slope=new Vec3(Math.sin(a),-.187,-Math.cos(a)).normalize();
                Vec3 axis=tangent.cross(slope);
                hull.sleeve(STEEL,center.subtract(axis.scale(.128)),.455,center,.426,12);
                // Project the fan texture over the entire circle, without stretching it across triangles.
                Vec3 u=tangent.scale(.421), v=slope.scale(.421);
                hull.face(FAN,center.subtract(axis),center.subtract(u).subtract(v),center.add(u).subtract(v),
                        center.add(u).add(v),center.subtract(u).add(v));
                Vec3 inlet=radial(a,2.26,.8);
                trim.sleeve(PIPES,inlet,.24,inlet.add(0,.055,0),.21,8);
                trim.sleeve(BLACK,inlet.add(0,.055,0),.21,inlet.add(0,.063,0),0,8);
                strip(trim,GRATE,a-.058,a+.058,3.62,.569,4.11,.469);
            }
            // Red running lights and an armoured waist seam at the drive's outer tips.
            Vec3 rim=radial(side*.98,4.17,0);
            lights.box(AMBER,rim.x,rim.y,rim.z,.13,.11,.13);
        }
    }

    private static void cockpit() {
        Vec3 neck=new Vec3(-1.64,1.6,.16), elbow=new Vec3(-3.4,1.62,1.47);
        hull.sleeve(IVORY,neck,.84,elbow,.76,14);
        hull.sleeve(BONE,elbow.add(0,0,-.49),.68,elbow.add(0,0,1.41),.76,14);
        hull.sleeve(BONE,elbow.add(0,0,-.49),.68,elbow.add(0,0,-.72),0,14);
        Vec3 glass=elbow.add(0,0,1.41), nose=glass.add(0,0,1.4);
        // The glass is its own mesh, so a crew member looking out in first person sees through it.
        canopy.sleeve(GLASS,glass,.76,nose,.414,16);
        hull.sleeve(BONE,nose,.414,nose.add(0,0,.09),.368,16);
        canopy.sleeve(GLASS,nose.add(0,0,.09),.368,nose.add(0,0,.10),0,16);
        for (double offset : new double[]{-.12,.62}) {
            double radius=.78-.247*Math.max(0,offset);
            trim.sleeve(offset<0 ? STEEL : IVORY,glass.add(0,0,offset),radius,glass.add(0,0,offset+.1),radius-.01,16);
        }
        for (int i=0;i<8;i++) {
            double a=(i+.5)*Math.PI/4;
            Vec3 axis=new Vec3(Math.cos(a),Math.sin(a),0);
            hull.sleeve(BONE,glass.add(axis.scale(.76)),.042,nose.add(axis.scale(.414)),.026,4);
        }
        trim.box(RED,elbow.x,elbow.y+.734,elbow.z+.73,.21,.034,.51);
        trim.box(IVORY,nose.x,nose.y,nose.z+.11,.707,.04,.03);
        trim.box(IVORY,nose.x,nose.y,nose.z+.11,.04,.706,.03);
    }

    private static void receiver() {
        Vec3 center=new Vec3(2.44,2.73,.41), axis=new Vec3(.14,.58,.8).normalize();
        Vec3 edge=center.add(axis.scale(.2)), focus=center.add(axis.scale(.53));
        hull.sleeve(STEEL,center.add(0,-.79,0),.19,center,.12,8);
        hull.sleeve(BONE,center.add(axis.scale(-.08)),.04,edge,.86,16);
        // Inside the bowl, normals point towards the focus.
        Vec3 u=axis.cross(UP).normalize(),v=axis.cross(u);
        for (int i=0;i<16;i++) {
            double a=i*Math.PI/8,b=(i+1)*Math.PI/8;
            Vec3 p=u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            Vec3 q=u.scale(Math.cos(b)).add(v.scale(Math.sin(b)));
            hull.face(i%4==1 ? GREY : IVORY,center.subtract(axis),
                    center.add(p.scale(.16)),center.add(q.scale(.16)),edge.add(q.scale(.86)),edge.add(p.scale(.86)));
            if (i%4==0) trim.sleeve(STEEL,edge.add(p.scale(.8)),.022,focus,.016,4);
        }
        hull.sleeve(CHARCOAL,center.add(axis.scale(-.09)),.19,focus,.065,8);
        hull.sleeve(RED,focus,.078,focus.add(axis.scale(.09)),0,8);
    }

    private static void landingFoot(double x,double z) {
        gear.box(CHARCOAL,x,.06,z,.63,.12,.87);
        gear.box(STEEL,x,.17,z,.39,.11,.65);
        for (int s : new int[]{-1,1})
            gear.sleeve(GREY,new Vec3(x,.2,z+s*.19),.072,new Vec3(x,.88,z+s*.34),.094,6);
    }

    static void draw(Starship ship,PoseStack stack,MultiBufferSource buffers,int light,float wear,float pulse,boolean aboard) {
        PoseStack.Pose pose=stack.last();
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS));
        hull.draw(out,pose,light,wear,1);
        if (!aboard) canopy.draw(out,pose,light,wear,1);
        boolean nearby=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(ship.position())<48*48;
        if (nearby) trim.draw(out,pose,light,wear,1);
        if (ship.onGround() || ship.power<.24f) gear.draw(out,pose,light,wear,1);
        lights.draw(out,pose,LightTexture.FULL_BRIGHT,1,1);
        drive.draw(out,pose,LightTexture.FULL_BRIGHT,.46f+.54f*pulse,1);
        if (nearby && pulse>.04f)
            bloom.draw(buffers.getBuffer(RenderType.entityTranslucentEmissive(ATLAS)),pose,
                    LightTexture.FULL_BRIGHT,1,.35f*pulse);
    }

    private FalconModel() {}
}

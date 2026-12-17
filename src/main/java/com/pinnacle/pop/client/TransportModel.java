package com.pinnacle.pop.client;

import com.pinnacle.pop.client.FleetModels.Frame;
import com.pinnacle.pop.client.FleetModels.Material;
import com.pinnacle.pop.client.FleetModels.Mesh;
import net.minecraft.world.phys.Vec3;

/** Baked in block units, nose towards local +Z. The open cabin has real depth on both sides. */
final class TransportModel {
    private static final Material SHELL = new Material(0,0xfffbf4), ASH = new Material(0,0xb2bed0),
            WINE = new Material(1,0xc894b5), RIM = new Material(2,0xd6e3f5), DARK = new Material(3,0xebefff),
            JOINT = new Material(3,0x8999b0), VENT = new Material(11,0xdfedff), BADGE = new Material(7,0xfffbf4),
            BLUE = new Material(0,0x627bb6), GLINT = new Material(0,0xbddeff), ORANGE = new Material(0,0xe26829),
            RUNWAY = new Material(6,0xc4d3ef), SERVICE = new Material(15,0xfefdf6),
            LIGHT = new Material(10,0xb4f6ff), WARN = new Material(10,0xffad52),
            PORT = new Material(10,0xff5049), STARBOARD = new Material(10,0x47ffc2),
            ENGINE = new Material(8,0xfdffff), WAKE = new Material(9,0x5fdfff);

    final Mesh hull = new Mesh(3.6), lights = new Mesh(2), plume = new Mesh(2),
            forwardDoor = new Mesh(3.8), aftDoor = new Mesh(3.8);
    final Mesh[] steps = {new Mesh(3),new Mesh(3)};

    TransportModel() {
        // Recessed non-slip deck, undertray, roof and offset interior spine.
        hull.loft(RUNWAY,ASH,DARK,new Frame(0,.44,-5.32,1.05,.16),
                new Frame(0,.16,-3.2,1.69,.16),new Frame(0,.16,2.15,1.69,.16),
                new Frame(0,.44,4.71,.92,.19));
        hull.box(DARK,0,.16,-.18,3.17,.34,4.85);
        hull.box(RUNWAY,0,.34,-.18,1.84,.05,4.78);
        hull.loft(SHELL,ASH,RIM,new Frame(0,2.06,-5.13,1.08,.34),
                new Frame(0,3.03,-3.18,1.73,.62),new Frame(0,3.04,1.15,1.74,.6),
                new Frame(0,2.85,2.56,1.47,.43));
        hull.box(JOINT,0,2.46,-.13,2.99,.17,4.81);
        hull.box(RIM,0,1.33,-.22,.19,1.94,.18);
        hull.box(VENT,0,1.14,-.22,.28,.72,.26);
        hull.box(DARK,0,.74,-.29,.47,.49,4.08);

        // Broad rear sponsons and an inclined, double-deck cockpit.
        hull.loft(WINE,SHELL,SHELL,new Frame(0,1.53,-5.31,1.08,1.13),
                new Frame(0,1.72,-3.71,1.61,1.55),new Frame(0,1.64,-2.43,1.62,1.5));
        hull.end(SERVICE,0,1.53,-5.33,.76,.72);
        hull.loft(WINE,SHELL,SHELL,new Frame(0,1.72,1.99,1.62,1.53),
                new Frame(0,1.69,3.12,1.53,1.46),new Frame(0,1.61,4.58,1.3,1.18),
                new Frame(0,1.53,5.57,.79,.76));
        hull.loft(WINE,WINE,WINE,new Frame(0,3.01,1.32,1.11,.69),
                new Frame(0,2.91,2.85,.89,.57),new Frame(0,2.65,4.3,.75,.51),
                new Frame(0,2.27,5.57,.63,.3));
        canopy(2.66,3.3,.76);
        canopy(4.46,2.88,.66);
        hull.end(JOINT,0,1.5,5.59,.52,.36);
        hull.end(VENT,0,1.5,5.605,.42,.24);
        lights.end(LIGHT,0,1.96,5.602,.25,.043);
        for (int side : new int[]{-1,1}) {
            cabin(side);
            wing(side);
            engine(side);
            observationPod(side);
        }
    }

    private void canopy(double z,double y,double r) {
        hull.loft(BLUE,BLUE,DARK, new Frame(0,y,z-.91,r*.7,.23),
                new Frame(0,y+.16,z-.31,r,.51),new Frame(0,y+.12,z+.22,r*.98,.48),
                new Frame(0,y-.17,z+.79,.45,.23));
        hull.loft(RIM,DARK,DARK,new Frame(0,y+.16,z-.34,r+.012,.521),
                new Frame(0,y+.16,z-.26,r+.012,.521));
        // Reflected strip bending down across the forward canopy.
        hull.loft(GLINT,BLUE,DARK,new Frame(0,y+.119,z+.215,r*.991,.491),
                new Frame(0,y+.092,z+.28,r*.956,.464));
        hull.box(GLINT,0,y+.657,z-.14,.49,.025,.09);
    }

    private void cabin(int s) {
        hull.box(RIM,s*1.58,.31,-.22,.18,.14,4.58);
        hull.box(DARK,s*1.65,2.46,-.22,.21,.17,4.8);
        hull.box(RIM,s*.68,2.28,-.22,.065,.065,4.5);
        for (double z : new double[]{-2.31,-.21,1.91}) {
            hull.box(RIM,s*.68,2.34,z,.074,.24,.068);
            lights.box(LIGHT,s*1.26,2.357,z,.34,.035,.085);
        }
        for (double z : new double[]{-2.39,1.95}) {
            hull.box(RIM,s*1.54,1.4,z,.21,2.21,.21);
            hull.box(JOINT,s*1.644,1.48,z,.06,1.52,.18);
            lights.box(WARN,s*1.682,1.94,z,.023,.29,.11);
        }
        // Twin tracked doors clear the opening by sliding along the outer armor.
        door(forwardDoor,s,.88,true);
        door(aftDoor,s,-1.32,false);
        Mesh ramp=steps[s>0?1:0];
        ramp.box(ASH,s*.61,0,0,1.22,.105,4.22);
        ramp.box(VENT,s*.6,.053,0,1.01,.035,4.05);
        ramp.box(ORANGE,s*1.16,.057,0,.075,.02,4.17);

        // Pulled-back tail vanes with three inclined coolers.
        hull.slab(SHELL,RIM,s*1.28,1.51,-5.55,-2.52,2.46,s*1.71,1.45,-5.16,-2.59,2.14);
        for(int i=0;i<3;i++) {
            double z=-4.92+.67*i;
            hull.face(VENT,.82,p(s*1.722,.91,z),p(s*1.722,1.93,z+.43),
                    p(s*1.722,1.93,z+.66),p(s*1.722,.91,z+.23));
        }
        hull.box(WINE,s*1.721,2.27,-3.68,.045,.27,1.73);
        // Protect the engine bank with an angled aft fairing.
        hull.slab(ASH,RIM,s*1.27,1.66,-5.93,-5.18,1.98,s*1.67,1.71,-5.58,-5.11,1.58);
        hull.slab(WINE,DARK,s*1.27,2.58,-5.93,-5.18,.18,s*1.67,2.43,-5.58,-5.11,.18);
        hull.box(VENT,s*1.694,1.62,-5.37,.061,.66,.25);
        lights.box(WARN,s*1.721,1.49,-5.16,.087,.12,.11);
        hull.box(RIM,s*1.04,.09,-3.22,.16,.23,1.72);
        hull.box(JOINT,s*.97,.06,1.65,.27,.18,1.3);
        lights.box(LIGHT,s*1.04,-.033,-3.23,.132,.023,.96);
        lights.box(LIGHT,s*.97,-.037,1.65,.13,.026,.82);
    }

    private static void door(Mesh mesh,int s,double z,boolean forward) {
        mesh.box(SHELL,s*1.757,1.397,z,.124,2.025,2.19);
        mesh.box(WINE,s*1.824,.78,z,.035,.42,2.18);
        mesh.box(RIM,s*1.823,2.29,z,.027,.099,2.19);
        mesh.box(DARK,s*1.822,1.414,z+(forward?-1:1),.033,1.91,.061);
        if(forward) {
            double x=s*1.83;
            mesh.face(BADGE,.92,p(x,2.21,z-.51),p(x,2.21,z+.51),p(x,1.19,z+.51),p(x,1.19,z-.51));
        } else mesh.box(VENT,s*1.829,1.62,z,.029,.46,.78);
    }

    private void wing(int s) {
        // Drooping swept foils, with separate flaps and a running light in the wing tip.
        hull.slab(SHELL,DARK,s*1.02,3.18,-3.52,1.68,.68,s*5.88,2.05,-4.35,-2.14,.22);
        hull.slab(WINE,WINE,s*1.71,3.09,.61,1.23,.56,s*5.89,2.07,-2.57,-2.11,.245);
        hull.slab(ASH,JOINT,s*1.82,2.94,-3.73,-3.32,.34,s*5.74,2.07,-4.55,-4.1,.16);
        hull.slab(WINE,DARK,s*5.55,2.14,-4.39,-1.93,.33,s*5.94,2.06,-4.46,-2.11,.29);
        lights.box(s>0 ? PORT : STARBOARD,s*5.96,2.08,-2.43,.087,.105,.52);
        hull.slab(RIM,DARK,s*2.03,3.06,-2.91,-2.68,.565,s*5.33,2.24,-3.68,-3.54,.31);
        hull.box(DARK,s*3.62,2.37,-2.3,.31,.58,1.56);
        hull.box(RIM,s*3.62,2.12,-2.3,.43,.19,1.36);
        lights.box(LIGHT,s*3.62,2.013,-2.32,.25,.052,.67);
    }

    private void engine(int s) {
        double x=s*1.49;
        hull.box(DARK,x,3.49,-1.49,.92,.55,4.17);
        // Segmented paired nacelles with red collars, recessed intakes and a glowing bell.
        hull.loft(DARK,RIM,VENT,new Frame(x,3.85,-4.87,.45,.44),new Frame(x,3.99,-3.48,.61,.62));
        hull.loft(WINE,WINE,WINE,new Frame(x,3.9,-4.42,.56,.54),new Frame(x,3.98,-3.65,.645,.65));
        hull.loft(SHELL,SHELL,ASH,new Frame(x,3.98,-3.65,.645,.65),new Frame(x,4.06,-.54,.603,.585));
        hull.loft(WINE,WINE,WINE,new Frame(x,4.06,-.54,.609,.586),new Frame(x,4.09,.37,.55,.535));
        hull.loft(SHELL,ASH,RIM,new Frame(x,4.09,.37,.55,.535),new Frame(x,4.17,2.23,.331,.322));
        hull.loft(RIM,RIM,DARK,new Frame(x,4.17,2.23,.36,.34),new Frame(x,4.18,2.38,.36,.34));
        hull.end(JOINT,x,4.18,2.389,.253,.245);
        hull.end(VENT,x,4.18,2.394,.175,.175);
        lights.end(ENGINE,x,3.85,-4.886,.397,.397);
        plume.plume(WAKE,x,3.85,-4.89,.32);
    }

    private void observationPod(int s) {
        // The observation blister sits clear of the door track on an outboard yoke.
        hull.slab(ASH,DARK,s*1.27,2.51,2.03,2.55,.36,s*2.51,1.75,2.11,2.56,.33);
        hull.box(RIM,s*2.13,1.75,2.38,.75,.23,.44);
        double x=s*2.63, y=1.58, z=2.36, r=.734;
        int segments=12;
        for(int i=0;i<segments;i++) {
            double a=i*Math.PI/6, b=(i+1)*Math.PI/6;
            for(int k=-3;k<3;k++) {
                double v=k*Math.PI/6,w=(k+1)*Math.PI/6;
                Material m=i%3==0 || k==2 || k==-3 ? RIM : k==1 ? GLINT : BLUE;
                hull.face(m,.78+.2*Math.sin((v+w)*.5),sphere(x,y,z,r,a,v),sphere(x,y,z,r,b,v),
                        sphere(x,y,z,r,b,w),sphere(x,y,z,r,a,w));
            }
        }
        hull.box(DARK,x,y,z,1.48,.095,.102);
        hull.box(GLINT,x,y+.36,z+.625,.31,.073,.076);
        hull.box(RIM,x,y,z,.104,.105,1.5);
        hull.box(DARK,x,y,z,.104,1.49,.1);
        hull.box(DARK,x+s*.738,y,z,.09,.36,.36);
        lights.box(WARN,x+s*.79,y,z,.043,.163,.15);
        // Forward corner fairing sits below the canopy.
        hull.loft(WINE,RIM,ORANGE,new Frame(s*1.04,1.04,4.12,.37,.45),
                new Frame(s*.91,1.08,5.22,.42,.4),new Frame(s*.8,1.09,5.62,.285,.273));
        hull.end(DARK,s*.8,1.09,5.64,.201,.2);
        lights.end(WARN,s*.8,1.09,5.647,.093,.093);
    }

    private static Vec3 p(double x,double y,double z) { return new Vec3(x,y,z); }

    private static Vec3 sphere(double x,double y,double z,double r,double a,double v) {
        double d=r*Math.cos(v);
        return p(x+d*Math.cos(a),y+r*Math.sin(v),z+d*Math.sin(a));
    }
}

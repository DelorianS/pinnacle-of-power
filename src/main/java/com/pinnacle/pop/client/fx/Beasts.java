package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.WildSky;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Bodies of the three giants. Each is lofted along a moving spine, so flesh bends instead of hinging.
 * Atlases come from tools/gen_wild.py and their UV layout must match the constants here. */
final class Beasts {
    private static final RenderType BELDON=skin("beldon"), AIWHA=skin("aiwha"), KRAYT=skin("krayt");
    private static final RenderType BELDON_GLOW=RenderType.entityTranslucentEmissive(texture("beldon_glow"));
    private static final int SKY=LightTexture.pack(0,15);
    // Kamino never sees the sun. A little extra keeps the pod legible against the storm.
    private static final int STORM=LightTexture.pack(7,15);
    private static final Loft loft=new Loft();

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/entity/"+name+".png");
    }
    private static RenderType skin(String name) { return RenderType.entityCutoutNoCull(texture(name)); }

    static void flush(MultiBufferSource.BufferSource buffers) {
        buffers.endBatch(BELDON);
        buffers.endBatch(BELDON_GLOW);
        buffers.endBatch(AIWHA);
        buffers.endBatch(KRAYT);
    }

    /** Smooth interpolation through evenly spaced keys. */
    private static float key(float[] keys,float t) {
        float at=Mth.clamp(t,0,1)*(keys.length-1);
        int i=Math.min(keys.length-2,(int)at);
        return Mth.catmullrom(at-i,keys[Math.max(0,i-1)],keys[i],keys[i+1],keys[Math.min(keys.length-1,i+2)]);
    }

    // ---------------------------------------------------------------- beldon

    // Crown to lip, then up under the skirt and down the pendulous gas sac.
    private static final float[] BELL_R={0,6.2f,10.9f,14f,15.3f,15.1f,13.5f,10.9f,8.3f,7.4f,8.3f,8.5f,6.9f,4.2f,0};
    private static final float[] BELL_Y={14,13.2f,10.7f,7,2.5f,-1.8f,-5.2f,-6.9f,-6.6f,-8.2f,-11.2f,-14.6f,-18,-20.5f,-21.6f};

    static void beldon(PoseStack pose,MultiBufferSource buffers,WildSky.Drifter beast,double time) {
        // Calves beat faster than the bull.
        double beat=time*.034/Math.sqrt(beast.scale())+beast.phase();
        float squeeze=(float)Math.pow(.5+.5*Math.sin(beat),2);
        int rows=30, cols=41;
        loft.begin(rows,cols,true);
        for (int r=0;r<rows;r++) {
            float t=r/(rows-1f), radius=Math.max(0,key(BELL_R,t)), y=key(BELL_Y,t);
            // Ridged like a pumpkin over the bell, smooth at the crown and on the sac.
            float ridge=.075f*Mth.sin(Mth.PI*Mth.clamp(t/.62f,0,1));
            // The contraction starts at the crown and rolls down to the lip.
            float wave=(float)Math.sin(beat-t*2.6), skirt=Mth.clamp(1-Math.abs(t-.42f)*4,0,1);
            radius*=1+.03f*wave-.10f*squeeze*skirt;
            for (int c=0;c<cols;c++) {
                double a=c*Math.PI*2/(cols-1);
                double lobe=radius*(1+ridge*Math.cos(10*a));
                double hem=skirt*(.9*Math.cos(10*a)+.6*Math.sin(3*a+beat*.7));
                loft.set(r,c,lobe*Math.cos(a),y-hem+squeeze*skirt*1.1,lobe*Math.sin(a));
            }
        }
        loft.smooth();
        var at=pose.last();
        loft.draw(buffers.getBuffer(BELDON),at,0,0,1,.75f,SKY);
        // Light ripples from crown to lip, the way a cuttlefish talks.
        loft.draw(buffers.getBuffer(BELDON_GLOW),at,0,0,1,.75f,LightTexture.FULL_BRIGHT,
                row->.42f+.58f*(float)Math.pow(.5+.5*Math.sin(time*.052+beast.phase()-row*.42),3));

        var out=buffers.getBuffer(BELDON);
        for (int i=0;i<16;i++) {
            double a=i*Math.PI/8+.19, length=24+9*Math.sin(i*5.3+beast.phase());
            tendril(9.4*Math.cos(a),-6.2,9.4*Math.sin(a),a,length,.52,time,i*1.9+beast.phase());
            loft.draw(out,at,0,.76f,.24f,.995f,SKY);
        }
        for (int i=0;i<5;i++) {
            double a=i*Math.PI*.4+.6;
            frill(4.4*Math.cos(a),-17.5,4.4*Math.sin(a),a,19+2*(i%3),time,i*2.4+beast.phase());
            loft.draw(out,at,.26f,.76f,.995f,.995f,SKY);
        }
    }

    // Each point trails the one above it, so a sway travels down the limb and grows towards the tip.
    private static double sway(double s,double time,double phase) {
        return s*s*(4.6*Math.sin(time*.021+phase-s*3.1)+1.5*Math.sin(time*.047+phase*2-s*6));
    }

    private static void tendril(double x,double y,double z,double bearing,double length,double thick,double time,double phase) {
        int rows=15, cols=5;
        loft.begin(rows,cols,true);
        for (int r=0;r<rows;r++) {
            double s=r/(rows-1d), radius=thick*(1-.84*s)*(1+.24*Math.sin(s*31));
            double out=2.6*Math.sin(s*Math.PI*.8)+sway(s,time,phase)*.6, side=sway(s,time,phase+1.9);
            // The herd drifts forward and leaves its tentacles a little behind.
            double px=x+out*Math.cos(bearing)-side*Math.sin(bearing), pz=z+out*Math.sin(bearing)+side*Math.cos(bearing)-6*s*s;
            for (int c=0;c<cols;c++) {
                double a=c*Math.PI/2;
                loft.set(r,c,px+radius*Math.cos(a),y-length*s,pz+radius*Math.sin(a));
            }
        }
        loft.smooth();
    }

    private static void frill(double x,double y,double z,double bearing,double length,double time,double phase) {
        int rows=18, cols=5;
        loft.begin(rows,cols,false);
        for (int r=0;r<rows;r++) {
            double s=r/(rows-1d), width=2.5*Math.sin(Math.PI*Math.pow(s*.93+.05,.6));
            double lean=sway(s,time,phase)*.75, twist=bearing+1.3*s*Math.sin(time*.012+phase);
            for (int c=0;c<cols;c++) {
                double u=c/(cols-1d)*2-1, ruffle=u*u*.8*Math.sin(s*27-time*.075+phase+u);
                loft.set(r,c,x+lean*Math.cos(phase)+u*width*Math.cos(twist)-ruffle*Math.sin(twist),y-length*s,
                        z+lean*Math.sin(phase)+u*width*Math.sin(twist)+ruffle*Math.cos(twist)-3*s*s);
            }
        }
        loft.smooth();
    }

    // ---------------------------------------------------------------- aiwha: nose towards +Z, 17 long, 20 across

    private static final float[] WHALE_W={.25f,1.35f,1.95f,2.15f,2.3f,2.35f,2.05f,1.5f,.95f,.58f,.38f,.3f,.16f};
    private static final float[] WHALE_H={.18f,.75f,1.15f,1.42f,1.6f,1.62f,1.42f,1.08f,.74f,.5f,.36f,.27f,.12f};

    static void aiwha(PoseStack pose,MultiBufferSource buffers,double time,float phase,float effort) {
        var out=buffers.getBuffer(AIWHA);
        var at=pose.last();
        double beat=time*(.085+.05*effort)+phase;
        float reach=.30f+.38f*effort;
        // The chest rises as the wings press down.
        double heave=-.55*reach*Math.sin(beat);
        int rows=25, cols=17;
        loft.begin(rows,cols,true);
        for (int r=0;r<rows;r++) {
            float t=r/(rows-1f), w=Math.max(.02f,key(WHALE_W,t)), h=Math.max(.02f,key(WHALE_H,t));
            double z=8.3-17*t, y=spineY(t,beat,reach)+heave*(1-t);
            for (int c=0;c<cols;c++) {
                double a=c*Math.PI*2/(cols-1);
                double sin=Math.sin(a), cos=Math.cos(a);
                // Column 0 is the back. A low keel and a flatter belly keep it from reading as a tube.
                double crest=cos>0 ? 1+.16*Math.pow(cos,8) : .84;
                loft.set(r,c,w*sin,y+h*cos*crest,z);
            }
        }
        loft.smooth().draw(out,at,0,0,1,.5f,STORM);
        for (int side=-1;side<=1;side+=2) {
            wing(side,beat,reach,heave);
            loft.draw(out,at,0,.5f,1,.84f,STORM);
            fluke(side,beat,reach);
            loft.draw(out,at,0,.85f,.5f,1,STORM);
            fin(side,heave);
            loft.draw(out,at,.5f,.85f,1,1,STORM);
        }
    }

    private static double spineY(double t,double beat,double reach) {
        return 1.9*reach*t*t*Math.sin(beat-1.2-t*2.2);
    }

    private static void wing(int side,double beat,double reach,double heave) {
        int rows=13, cols=11;
        loft.begin(rows,cols,true);
        double x=1.3, y=heave*.75, step=9.2/(rows-1);
        for (int r=0;r<rows;r++) {
            double s=r/(rows-1d);
            // The wrist lags the shoulder and the tip lags the wrist, so each stroke rolls outward.
            double bend=reach*(1.15*Math.sin(beat-s*1.45)+.12);
            if (r>0) { x+=step*Math.cos(bend); y+=step*Math.sin(bend); }
            double chord=5.4*Math.pow(1-s,.62)+.35, lead=3.9-3.6*s*s-1.3*s;
            double pitch=.42*reach*Math.cos(beat-s*1.45)*s;
            for (int c=0;c<cols;c++) {
                // A closed aerofoil: over the top to the trailing edge and back underneath.
                double k=c/(cols-1d)*2, back=k<=1 ? k : 2-k;
                double thick=(k<=1 ? .36 : -.17)*(1-s*.85)*Math.sin(Math.PI*Math.pow(back,.6));
                double z=lead-chord*back;
                loft.set(r,c,side*(x-Math.sin(bend)*thick),y+thick*Math.cos(bend)+pitch*(back-.3)*chord,z);
            }
        }
        loft.smooth();
    }

    private static void fluke(int side,double beat,double reach) {
        int rows=7, cols=7;
        loft.begin(rows,cols,true);
        double root=spineY(.97,beat,reach), tilt=reach*Math.cos(beat-3.3);
        for (int r=0;r<rows;r++) {
            double s=r/(rows-1d), chord=2.1*(1-s*.86), lead=-7.2-2.3*s*s-.5*s;
            for (int c=0;c<cols;c++) {
                double k=c/(cols-1d)*2, back=k<=1 ? k : 2-k, thick=(k<=1 ? .15 : -.15)*(1-s*.8)*Math.sin(Math.PI*back);
                loft.set(r,c,side*(.05+3.3*s),root+thick+tilt*(back*chord*.5+s*.5),lead-chord*back);
            }
        }
        loft.smooth();
    }

    private static void fin(int side,double heave) {
        int rows=5, cols=7;
        loft.begin(rows,cols,true);
        for (int r=0;r<rows;r++) {
            double s=r/(rows-1d), chord=1.7*(1-s*.8);
            for (int c=0;c<cols;c++) {
                double k=c/(cols-1d)*2, back=k<=1 ? k : 2-k, thick=(k<=1 ? .1 : -.1)*(1-s)*Math.sin(Math.PI*back);
                loft.set(r,c,side*(1.75+1.9*s),heave*.9-.3-.5*s+thick,5.6-1.5*s-chord*back);
            }
        }
        loft.smooth();
    }

    // ---------------------------------------------------------------- krayt dragon

    // Snout to tail tip along the neck, chest and whip of the tail.
    private static final float[] KRAYT_R={1.6f,1.75f,2.0f,2.5f,3.05f,3.4f,3.5f,3.4f,3.1f,2.65f,2.1f,1.55f,1.05f,.6f,.12f};
    private static final double HEAD=6.2;

    private record Joint(Vec3 at,Vec3 forward,Vec3 up,Vec3 side) {
        Vec3 off(double right,double high,double ahead) {
            return at.add(side.scale(right)).add(up.scale(high)).add(forward.scale(ahead));
        }
    }

    private static Joint joint(double arc,double age) {
        Vec3 a=slither(arc-.3,age), b=slither(arc+.3,age);
        Vec3 forward=b.subtract(a).normalize(), side=new Vec3(0,0,1);
        side=side.subtract(forward.scale(side.dot(forward))).normalize();
        return new Joint(a.add(b).scale(.5),forward,side.cross(forward),side);
    }

    private static Vec3 slither(double arc,double age) {
        return WildSky.arch(arc).add(0,0,1.7*Math.sin(arc*.115-age*.022));
    }

    /** The pose starts at the point where the snout breaks the sand, with +X along the heading. */
    static void krayt(PoseStack pose,MultiBufferSource buffers,double age) {
        var out=buffers.getBuffer(KRAYT);
        var at=pose.last();
        double nose=WildSky.snout(age), neck=nose-HEAD, body=WildSky.KRAYT_LENGTH-HEAD;
        int rows=44, cols=17;
        loft.begin(rows,cols,true);
        for (int r=0;r<rows;r++) {
            float t=r/(rows-1f);
            var j=joint(neck-body*t,age);
            double radius=Math.max(.05,key(KRAYT_R,t))*(1+.02*Math.sin(age*.13-t*9));
            for (int c=0;c<cols;c++) {
                double a=c*Math.PI*2/(cols-1), cos=Math.cos(a);
                var p=j.off(radius*1.08*Math.sin(a),radius*(cos>0 ? cos*(1+.13*Math.pow(cos,6)) : cos*.82),0);
                loft.set(r,c,p.x,p.y,p.z);
            }
        }
        loft.smooth().draw(out,at,0,0,1,.625f,SKY);
        // Paired dorsal plates, tallest over the shoulders.
        for (int i=0;i<30;i++) {
            float t=.025f+i*.0315f;
            var j=joint(neck-body*t,age);
            double radius=key(KRAYT_R,t), tall=(1.2+1.5*Math.sin(Math.PI*Math.min(1,t*1.5+.12)))*(1-.55*t);
            for (int side=-1;side<=1;side+=2) {
                double lean=side*(i%2==0 ? .40 : .22);
                spike(j.off(radius*Math.sin(lean),radius*Math.cos(lean)*.97,0),
                        j.off((radius+tall)*Math.sin(lean*1.25),radius+tall*(i%2==0 ? .8 : 1),-tall*.75),j.forward.scale(.62),.34,1);
                loft.draw(out,at,.76f,.64f,.99f,.99f,SKY);
            }
        }
        head(out,at,neck,age);
    }

    /** Half-widths of the upper and lower jaw from hinge to tip, and how long each runs. */
    private static final float[] MUZZLE={1.9f,2.35f,2.45f,2.1f,1.7f,1.45f,1.2f,.75f}, CHIN={1.7f,2.1f,2.05f,1.75f,1.45f,1.2f,.95f,.55f};
    private static final double UPPER=6.9, LOWER=6.3;

    private static void head(VertexConsumer out,PoseStack.Pose at,double neck,double age) {
        var base=joint(neck,age);
        // The jaw opens as it clears the sand, holds through the roar and snaps shut for the dive.
        double gape=.10+.62*Mth.smoothstep(Mth.clamp((age-14)/16,0,1))*Mth.smoothstep(Mth.clamp((66-age)/13,0,1));
        gape+=gape>.4 ? .03*Math.sin(age*1.7) : 0;
        double lift=.34*gape;
        // Upper skull: broad at the cheeks, a heavy brow, then a long blunt muzzle.
        jaw(base,.35+lift*.2,lift,MUZZLE,new float[]{1.6f,1.85f,1.95f,1.5f,1.05f,.92f,.8f,.45f},.42,UPPER);
        loft.draw(out,at,0,.64f,.37f,.99f,SKY);
        jaw(base,-.55,-gape,CHIN,new float[]{.95f,1.05f,1f,.85f,.72f,.62f,.52f,.3f},1,LOWER);
        loft.draw(out,at,.38f,.64f,.75f,.99f,SKY);
        for (int side=-1;side<=1;side+=2) {
            for (int i=0;i<7;i++) {
                // Rooted just inside the lip, following each jaw as it narrows to the tip.
                double t=.44+.078*i;
                tooth(base,side*.9*key(MUZZLE,(float)t),.35+lift*.2,-.7+UPPER*t,lift,-(1.2-.28*(i%2)));
                loft.draw(out,at,.76f,.64f,.99f,.80f,SKY);
                t-=.03;
                tooth(base,side*.88*key(CHIN,(float)t),-.55,-.7+LOWER*t,-gape,1.05-.24*(i%2));
                loft.draw(out,at,.76f,.64f,.99f,.80f,SKY);
            }
            // A crown of horns swept back from brow and cheek.
            for (int i=0;i<4;i++) {
                double a=side*(.32+.52*i), length=4.3-.62*i;
                var root=base.off(2.1*Math.sin(a),2.0*Math.cos(a)+.3,.9-.25*i);
                var tip=base.off((2.1+length*.55)*Math.sin(a),(2.0+length*.5)*Math.cos(a)+.6,.6-length);
                spike(root,tip,base.forward.scale(.5),.46,3);
                loft.draw(out,at,.76f,.64f,.99f,.99f,SKY);
            }
        }
    }

    private static Vec3 hinge(Joint base,double right,double high,double ahead,double drop,double angle) {
        double c=Math.cos(angle), s=Math.sin(angle);
        return base.off(right,drop+high*c+ahead*s,ahead*c-high*s);
    }

    /** One half of the mouth. The flat side faces the other jaw. */
    private static void jaw(Joint base,double drop,double angle,float[] wide,float[] tall,double under,double length) {
        int rows=13, cols=13;
        boolean lower=angle<0;
        loft.begin(rows,cols,true);
        for (int r=0;r<rows;r++) {
            float t=r/(rows-1f), w=r==rows-1 ? .05f : key(wide,t), h=r==rows-1 ? .05f : key(tall,t);
            for (int c=0;c<cols;c++) {
                double a=c*Math.PI*2/(cols-1), cos=Math.cos(a);
                double high=lower ? (cos>0 ? cos*.16 : cos) : (cos>0 ? cos : cos*under*.3);
                var p=hinge(base,w*Math.sin(a),h*high,-.7+length*t,drop,angle);
                loft.set(r,c,p.x,p.y,p.z);
            }
        }
        loft.smooth();
    }

    private static void tooth(Joint base,double right,double drop,double ahead,double angle,double length) {
        spike(hinge(base,right,0,ahead,drop,angle),hinge(base,right*.96,length,ahead-.12,drop,angle),base.forward.scale(.2),.17,1);
    }

    /** A tapered horn from root to tip. Longer horns curl as they go. */
    private static void spike(Vec3 root,Vec3 tip,Vec3 along,double thick,int bends) {
        int rows=bends+1, cols=5;
        loft.begin(rows,cols,true);
        Vec3 axis=tip.subtract(root), across=axis.cross(along).normalize().scale(thick);
        for (int r=0;r<rows;r++) {
            double s=r/(double)bends, k=Math.max(.02,1-s);
            var p=root.add(axis.scale(s)).add(along.scale(bends>1 ? 2.2*Math.sin(s*Math.PI)*.5 : 0));
            for (int c=0;c<cols;c++) {
                double a=c*Math.PI/2;
                var q=p.add(across.scale(k*Math.cos(a))).add(along.scale(k*Math.sin(a)));
                loft.set(r,c,q.x,q.y,q.z);
            }
        }
        loft.smooth();
    }

    private Beasts() {}
}

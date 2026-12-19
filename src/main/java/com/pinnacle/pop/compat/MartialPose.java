package com.pinnacle.pop.compat;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.MartialStrike.Move;
import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Footwork uses the hip as pivot. The primary wrist has a separate path in rig space. */
final class MartialPose {
    private MartialPose() {}

    static void sample(LivingEntityPatch<?> patch,Pose pose,Move move,float time) {
        float t=Mth.clamp(time,0,move.duration);
        float settle=1-ease(t,move.recovery,move.duration);
        float weight=ease(t,0,.105f)*settle;
        boolean paired=SaberItem.lit(patch.getOriginal().getOffhandItem());
        boolean staff=patch.getOriginal().getMainHandItem().getItem() instanceof SaberItem item && item.design==Design.VESPER;
        if (move==Move.SPIN) {
            spin(patch,pose,t,weight,staff,paired);
            return;
        }

        boolean heel=move==Move.HEEL, snap=move==Move.SNAP;
        String leg=snap?"_L":"_R", planted=snap?"_R":"_L";
        float side=snap?-1:1;
        float chamber=ease(t,0,move.start*.71f);
        float extend=ease(t,move.start*.62f,move.start+.025f);
        float retract=ease(t,move.end-.025f,move.recovery+.02f);
        float raised=chamber*(1-ease(t,move.end,move.duration-.035f));
        float bent=raised*(1-extend)+raised*retract;
        float drive=extend*(1-retract);
        float sweep=heel?ease(t,.09f,.41f):0;
        float hip=heel?(.82f*chamber-1.68f*sweep)*settle:side*(.27f*bent-.32f*drive);
        float lean=drive*(snap?.16f:heel?.41f:.33f);
        // Load the supporting knee, open the hips and snap the lower leg out last.
        rotate(pose,"Root",0,hip,side*(heel?.28f:.095f)*raised);
        rotate(pose,"Thigh"+planted,-.30f*raised,-hip*.67f,-side*.19f*raised);
        rotate(pose,"Leg"+planted,.46f*raised,0,0);
        rotate(pose,"Thigh"+leg,-1.93f*bent-(heel?1.90f:1.71f)*drive,
                -hip*.36f,side*(heel?.64f:.12f)*raised);
        rotate(pose,"Leg"+leg,1.85f*bent+.055f*drive,0,0);
        rotate(pose,"Torso",-lean,-hip*.49f,side*.12f*raised);
        rotate(pose,"Chest",-.14f*drive,side*.36f*(bent-drive),-side*.11f*raised);
        rotate(pose,"Head",lean*.8f,hip*-.48f-side*.31f*(bent-drive),-side*.18f*raised);
        // Draw the emitter outside the kicking leg, counterbalance with the free hand.
        counter(patch,pose,paired,weight,drive);
        wrist(patch,pose,.38f+.18f*drive,-.33f+.17f*bent,-.15f+.29f*drive,
                1.07f+1.26f*drive,(staff?.34f:1.06f)-.47f*drive,.39f*raised,weight);
    }

    // Time, lateral position, height, depth, yaw, unwrapped pitch, wrist roll.
    // The first wheel turns in the outside plane. Drop the pommel past the hip,
    // lift the tip along the spine, lead with the elbow, then carve across the front.
    private static final float[][] ORBIT={
        {0,    .21f,-.28f,-.31f,  .53f, 1.04f, .08f},
        {.10f, .48f,-.24f,-.24f,  .20f, 2.27f, .41f},
        {.19f, .55f,-.18f,-.07f, -.12f, 4.12f, .84f},
        {.28f, .53f,-.30f,-.12f,  .27f, 6.27f, .24f},
        {.36f, .39f,-.42f, .20f, 1.37f, 8.27f,-.46f},
        {.45f, .08f,-.36f, .34f, 1.67f, 8.44f,-.94f},
        {.52f, .34f,-.21f, .31f, 1.58f, 7.51f,-.65f},
        {.60f, .67f,-.12f, .02f, 1.76f, 6.56f, .08f},
        {.66f, .14f,-.10f,-.53f,  .16f, 6.33f, .42f},
        {.73f,-.22f,-.25f,-.30f,-1.31f, 6.07f, .92f},
        {.84f,-.19f,-.35f,-.26f,-1.53f, 5.82f, .72f},
        {1.04f,.16f,-.28f,-.37f, -.28f, 7.12f, .12f}
    };

    private static void spin(LivingEntityPatch<?> patch,Pose pose,float t,float w,boolean staff,boolean paired) {
        float wind=ease(t,.06f,.48f), slash=ease(t,.53f,.75f), settle=1-ease(t,.79f,1.04f);
        float pivot=(wind-1.86f*slash)*settle;
        float dip=Mth.sin(wind*Mth.PI)*.46f+.56f*Mth.sin(slash*Mth.PI);
        float step=Mth.sin(Mth.PI*ease(t,.41f,.68f));
        rotate(pose,"Root",0,-.56f*pivot,0);
        rotate(pose,"Thigh_L",-.21f*w-.62f*step,.32f*pivot,.17f*w);
        rotate(pose,"Leg_L",.29f*w+.76f*step,0,0);
        rotate(pose,"Thigh_R",-.29f*w+.46f*slash*settle,.39f*pivot,-.21f*w);
        rotate(pose,"Leg_R",.47f*w,0,0);
        rotate(pose,"Torso",.35f*dip,-.28f*pivot,-.13f*pivot);
        rotate(pose,"Chest",.19f*dip,-.32f*pivot,.17f*pivot);
        rotate(pose,"Head",-.36f*dip,1.04f*pivot,.08f*w);
        counter(patch,pose,paired,w,wind*(1-slash));
        int i=0;
        while (i<ORBIT.length-2 && ORBIT[i+1][0]<t) i++;
        float u=(t-ORBIT[i][0])/(ORBIT[i+1][0]-ORBIT[i][0]);
        float x=curve(i,u,1), y=curve(i,u,2), z=curve(i,u,3);
        // Leave clearance for the lower emitter on the return from behind the shoulder.
        if (staff) {
            x+=.16f*(1-wind+step);
            z+=.10f*wind*(1-slash);
            y+=.12f*w;
        }
        wrist(patch,pose,x,y,z,curve(i,u,4),curve(i,u,5),curve(i,u,6),w);
    }

    private static float curve(int i,float u,int k) {
        float[] a=ORBIT[Math.max(0,i-1)], b=ORBIT[i], c=ORBIT[i+1], d=ORBIT[Math.min(i+2,ORBIT.length-1)];
        float h=c[0]-b[0], v=1-u;
        float left=(c[k]-a[k])*h/(c[0]-a[0]), right=(d[k]-b[k])*h/(d[0]-b[0]);
        return (1+2*u)*v*v*b[k]+u*v*v*left+(1+2*v)*u*u*c[k]-u*u*v*right;
    }

    private static void counter(LivingEntityPatch<?> patch,Pose pose,boolean paired,float weight,float open) {
        var hand=new Vector3f(-.21f-.35f*open,-.15f-.17f*open,-.38f+.17f*open);
        var axis=new Quaternionf().rotateY(1.14f+.85f*open).rotateX(paired?.68f-.86f*open:1.12f);
        GripSolver.arm(patch.getArmature(),pose,-1,hand,axis,weight);
    }

    private static void wrist(LivingEntityPatch<?> patch,Pose pose,float x,float y,float z,
                              float yaw,float pitch,float roll,float w) {
        if (w<=0) return;
        var axis=new Quaternionf().rotateY(-yaw).rotateX(pitch).rotateZ(roll);
        GripSolver.arm(patch.getArmature(),pose,1,new Vector3f(x,y,z),axis,w);
    }

    private static float ease(float t,float a,float b) {
        float u=Mth.clamp((t-a)/(b-a),0,1);
        return u*u*(3-2*u);
    }
}

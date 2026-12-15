package com.pinnacle.pop.compat;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

/** Grip paths in rig space. The strike's native phase controls the crossing, not the render clock. */
public final class Meridian {
    private record Key(float x,float y,float z,float yaw,float pitch,float roll) {
        Key to(Key k,float f) {
            return new Key(Mth.lerp(f,x,k.x),Mth.lerp(f,y,k.y),Mth.lerp(f,z,k.z),
                    Mth.lerp(f,yaw,k.yaw),Mth.lerp(f,pitch,k.pitch),Mth.lerp(f,roll,k.roll));
        }
    }
    private static final Key READY=new Key(.07f,-.27f,-.38f,-.54f,.93f,-.24f);
    enum Cut {
        SLOPE(new Key(.32f,.12f,-.22f,1.32f,1.24f,.55f),
                new Key(-.23f,-.42f,-.32f,-1.46f,-.43f,-.78f),.36f,-.15f),
        ASCENT(new Key(-.26f,-.46f,-.19f,-1.56f,-.91f,-.78f),
                new Key(.22f,.12f,-.28f,1.24f,1.20f,.53f),-.38f,.18f),
        HORIZON(new Key(.32f,-.13f,-.26f,1.82f,.26f,.88f),
                new Key(-.31f,-.22f,-.24f,-1.78f,.08f,-.98f),.5f,-.08f),
        THRUST(new Key(-.12f,-.31f,-.08f,-.29f,.12f,-.61f),
                new Key(.035f,-.12f,-.56f,.02f,.04f,.06f),-.21f,-.16f),
        SUNDOWN(new Key(.04f,.33f,-.12f,.12f,2.34f,.12f),
                new Key(-.03f,-.47f,-.34f,-.05f,-.9f,-.12f),.14f,-.39f);

        final Key start,finish;
        final float twist,lean;
        Cut(Key start,Key finish,float twist,float lean) {
            this.start=start; this.finish=finish; this.twist=twist; this.lean=lean;
        }
    }

    public static void ready(LivingEntityPatch<?> patch,Pose pose,float breath) {
        grip(patch,pose,new Key(READY.x,READY.y+.012f*breath,READY.z,READY.yaw+.05f*breath,READY.pitch,READY.roll));
    }

    static void strike(LivingEntityPatch<?> patch, Pose pose,Cut cut,float load,float drive,float reset) {
        float unwind=drive*(1-reset),coil=load*(1-drive);
        float turn=cut.twist*(coil-unwind), lean=cut.lean*(unwind-.52f*coil);
        float settle=Mth.sin(reset*Mth.PI);
        rotate(pose,"Torso",lean*.37f,turn*.4f,-turn*.12f);
        rotate(pose,"Chest",lean,turn,turn*.45f);
        rotate(pose,"Head",-lean*.86f,-turn*.88f,-turn*.25f);
        rotate(pose,"Thigh_R",-.19f*unwind,.08f*coil,.05f*unwind);
        rotate(pose,"Leg_R",.26f*unwind,0,0);
        Key k=READY.to(cut.start,load).to(cut.finish,drive).to(READY,reset);
        grip(patch,pose,new Key(k.x,k.y+.038f*settle,k.z-.095f*Mth.sin(drive*Mth.PI),
                k.yaw,k.pitch,k.roll+.37f*settle));
    }

    private static void grip(LivingEntityPatch<?> patch,Pose pose,Key k) {
        var p=patch.getOriginal();
        if(!(p.getMainHandItem().getItem() instanceof SaberItem item)) return;
        var rig=patch.getArmature();
        var axis=new Quaternionf().rotateY(-k.yaw).rotateX(k.pitch).rotateZ(k.roll);
        float separation=switch(item.design) {case SOLSTICE->.248f; case CINDERWAKE->.265f; case VESPER->.227f;};
        var offset=axis.transform(new Vector3f(0,0,separation));
        var hand=new Vector3f(k.x,k.y,k.z);
        if(item.design==Design.VESPER) hand.fma(-.5f,offset);
        if(p.getOffhandItem().isEmpty()) {
            var chest=rig.getBoundTransformFor(pose,rig.searchJointByName("Chest"));
            var right=GripSolver.shoulder(rig,pose,chest,"Arm_R");
            var left=GripSolver.shoulder(rig,pose,chest,"Arm_L").sub(offset);
            for(int i=0;i<5;i++) {
                GripSolver.constrain(hand,right);
                GripSolver.constrain(hand,left);
            }
            GripSolver.arm(rig,pose,-1,new Vector3f(hand).add(offset),axis,1);
        }
        GripSolver.arm(rig,pose,1,hand,axis,1);
    }

    private Meridian() {}
}

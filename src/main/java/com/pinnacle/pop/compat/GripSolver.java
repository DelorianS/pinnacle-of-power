package com.pinnacle.pop.compat;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

/** Shared by server hit poses and client hand placement. */
public final class GripSolver {
    private GripSolver() {}

    public static Vector3f shoulder(Armature rig,Pose pose,OpenMatrix4f chest,String name) {
        var joint = rig.getBoundTransformFor(pose,rig.searchJointByName(name));
        return new Vector3f(joint.m30-chest.m30,joint.m31-chest.m31-.29f,joint.m32-chest.m32);
    }

    public static void constrain(Vector3f hand,Vector3f center) {
        float distance = hand.distance(center);
        if (distance>.56f) hand.lerp(center,1-.56f/distance);
    }

    // Solve Epic Fight's 0.30 + 0.273 block arm with an outward, lowered elbow.
    public static void arm(Armature rig, Pose pose, int side, Vector3f target, Quaternionf axis, float weight) {
        String suffix=side>0?"_R":"_L";
        String upper="Arm"+suffix, fore="Hand"+suffix, wrist="Tool"+suffix;
        var shoulder=rig.getBoundTransformFor(pose,rig.searchJointByName(upper));
        var chest=rig.getBoundTransformFor(pose,rig.searchJointByName("Chest"));
        var reach = new Vector3f(target).add(chest.m30,chest.m31+.29f,chest.m32)
                .sub(shoulder.m30,shoulder.m31,shoulder.m32);
        float length=Mth.clamp(reach.length(),.14f,.569f);
        if (reach.lengthSquared()<.0001f) return;
        reach.normalize();
        var pole=new Vector3f(.53f*side,-1,.26f);
        pole.fma(-pole.dot(reach),reach);
        if (pole.lengthSquared()<.0001f) pole.set(0,0,1).cross(reach);
        float along=(.30f*.30f-.273f*.273f+length*length)/(2*length);
        var elbow=new Vector3f(reach).mul(along).fma(Mth.sqrt(.09f-along*along),pole.normalize());
        var lower=reach.mul(length).sub(elbow).normalize();
        var upperRot=direction(elbow.normalize());
        var lowerRot=direction(lower);
        var base=shoulder.toQuaternion().normalize().conjugate().mul(pose.orElseEmpty(upper).rotation());
        orient(pose,upper,base,upperRot,weight);
        orient(pose,fore,new Quaternionf(upperRot).mul(rig.searchJointByName(fore).getLocalTransform().toQuaternion().conjugate()),
                lowerRot,weight);
        orient(pose,wrist,new Quaternionf(lowerRot).mul(rig.searchJointByName(wrist).getLocalTransform().toQuaternion().conjugate()),
                axis,weight);
    }

    private static Quaternionf direction(Vector3f dir) {
        return new Quaternionf().rotationTo(0,-1,0,dir.x,dir.y,dir.z).rotateX(Mth.PI);
    }

    private static void orient(Pose pose,String joint,Quaternionf base,Quaternionf desired,float weight) {
        // Epic Fight stores joint quaternions conjugate to JOML column-vector rotations.
        var rotation=JointTransform.rotation(base.invert().mul(desired).normalize().conjugate());
        pose.putJointData(joint,weight>=1 ? rotation : JointTransform.interpolate(pose.orElseEmpty(joint),rotation,weight));
    }
}

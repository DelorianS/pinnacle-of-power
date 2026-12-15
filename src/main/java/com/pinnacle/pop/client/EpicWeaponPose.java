package com.pinnacle.pop.client;

import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.JointTransform;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Target hands in the player's view plane, leaving Epic Fight's locomotion intact. */
public final class EpicWeaponPose {
    private EpicWeaponPose() {}

    public static void apply(Object animator, Object composed, float partial) {
        if (!(((ClientAnimator)animator).getOwner() instanceof PlayerPatch<?> patch)) return;
        Player p = patch.getOriginal();
        var m = WeaponMotion.get(p);
        if (m==null || !p.isAlive() || p.isSwimming() || p.isFallFlying() || p.isSleeping()
                || patch.getEntityState().hurt() || patch.getEntityState().inaction()) return;
        var main = p.getMainHandItem();
        boolean off = !(main.getItem() instanceof BlasterItem) && p.getOffhandItem().getItem() instanceof BlasterItem;
        var item = off ? p.getOffhandItem().getItem() : main.getItem();
        boolean block = SaberItem.lit(main) && m.guard(partial)>0;
        if (!block && (!(item instanceof BlasterItem) || main.getItem() instanceof SaberItem)) return;
        var rig = patch.getArmature();
        if (!rig.hasJoint("Tool_R") || !rig.hasJoint("Tool_L") || !rig.hasJoint("Arm_R") || !rig.hasJoint("Arm_L")
                || !rig.hasJoint("Chest") || !rig.hasJoint("Hand_R") || !rig.hasJoint("Hand_L")) return;
        Pose pose = (Pose)composed;
        // Remove the interpolated body yaw, including Epic Fight lock-on and strafing twist.
        var world = new OpenMatrix4f().rotateDeg(180, Vec3f.Y_AXIS).mulBack(patch.getModelMatrix(partial));
        var view = world.toQuaternion().normalize()
                .rotateY(Mth.PI-p.getViewYRot(partial)*Mth.DEG_TO_RAD)
                .rotateX(-p.getViewXRot(partial)*Mth.DEG_TO_RAD);
        float age = p.tickCount+partial;
        if (block) {
            guard(rig,pose,p,view,m,partial,age);
        } else if (!p.swinging && (!p.isUsingItem() || p.getUseItem().getItem() instanceof BlasterItem)) {
            blaster(rig,pose,p,view,m,partial,age,off,(BlasterItem)item);
        }
    }

    private static void blaster(Armature rig, Pose pose, Player player, Quaternionf view, WeaponMotion.Motion m,
                                float frame, float age, boolean off, BlasterItem gun) {
        float a = m.aim(frame);
        a = a*a*(3-2*a);
        float kick = m.kick(age);
        int side = off?-1:1;
        boolean brace = gun.charged && !off && player.getOffhandItem().isEmpty();
        float breath = .009f*Mth.sin(age*.121f);
        // A bent carry while moving, then level with the eyes for a shot.
        var carry = new Vector3f(.345f*side,-.32f+breath,-.27f);
        var grip = view.transform(new Vector3f((brace?.205f:.30f)*side,-.075f+kick*.048f,
                (brace?-.39f:-.54f)+kick*.096f));
        grip.lerp(carry,1-a);
        var axis = new Quaternionf().rotationXYZ(-.61f+breath,-.12f*side,-.18f*side)
                .slerp(new Quaternionf(view).rotateX(.115f*kick).rotateZ(-.035f*side*kick),a);
        // Default Epic Fight item transform points model +Y along the Tool joint's -Z.
        var tool = new Quaternionf(axis).rotateX(Mth.HALF_PI);
        float weight = player.isSprinting() ? .48f+.52f*a : 1;
        arm(rig,pose,side,grip,tool,weight);
        if (brace) {
            var support = axis.transform(new Vector3f(-.125f,.065f,-.23f)).add(grip);
            arm(rig,pose,-1,support,tool,weight);
        }
    }

    private static void guard(Armature rig, Pose pose, Player p, Quaternionf view, WeaponMotion.Motion m,
                              float frame, float age) {
        float x=Mth.lerp(frame,m.oldX,m.horizontal), y=Mth.lerp(frame,m.oldY,m.vertical);
        float roll=Mth.lerp(frame,m.oldRoll,m.angle);
        float t=Mth.clamp((age-m.hitAt)/7,0,1);
        float recoil=Mth.sin(Mth.PI*t)*(1-t);
        float breath=.012f*Mth.sin(age*.13f);
        float weight=m.guard(frame);
        var design=((SaberItem)p.getMainHandItem().getItem()).design;
        boolean paired=design==Design.SOLSTICE && SaberItem.lit(p.getOffhandItem());
        boolean staff=design==Design.VESPER;
        float angle = (m.precise ? roll : staff ? -1.05f : -.60f) + recoil*.36f;
        var axis = new Quaternionf(view).rotateZ(-angle).rotateX(1.32f+breath+recoil*.18f);
        var hand = view.transform(new Vector3f((paired?.305f:staff?.075f:.17f)+x*.285f,
                (staff?-.09f:-.24f)+y*.315f+breath,-.40f+recoil*.2f));
        if (design!=Design.SOLSTICE) {
            // Fit one rigid hilt into both arms' reach. Clamping the wrists independently
            // makes the support hand float off the pommel during heavy stance twists.
            var spacing = axis.transform(new Vector3f(0,0,staff?-.21f:.19f));
            var chest = rig.getBoundTransformFor(pose,rig.searchJointByName("Chest"));
            var right = shoulder(rig,pose,chest,"Arm_R");
            var left = shoulder(rig,pose,chest,"Arm_L").sub(spacing);
            for (int i=0;i<3;i++) {
                constrain(hand,right);
                constrain(hand,left);
            }
            arm(rig,pose,-1,new Vector3f(hand).add(spacing),axis,weight);
        }
        arm(rig,pose,1,hand,axis,weight);
        if (paired) {
            var left = view.transform(new Vector3f(-.32f+x*.22f,-.21f+y*.27f,-.32f+recoil*.16f));
            arm(rig,pose,-1,left,new Quaternionf(view).rotateZ(angle).rotateX(1.15f-breath),weight);
        }
    }

    private static Vector3f shoulder(Armature rig,Pose pose,OpenMatrix4f chest,String name) {
        var joint = rig.getBoundTransformFor(pose,rig.searchJointByName(name));
        return new Vector3f(joint.m30-chest.m30,joint.m31-chest.m31-.29f,joint.m32-chest.m32);
    }

    private static void constrain(Vector3f hand,Vector3f center) {
        float distance = hand.distance(center);
        if (distance>.56f) hand.lerp(center,1-.56f/distance);
    }

    // Solve Epic Fight's 0.30 + 0.273 block arm with an outward, lowered elbow.
    private static void arm(Armature rig, Pose pose, int side, Vector3f target, Quaternionf axis, float weight) {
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

package com.pinnacle.pop.client;

import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.combat.BladeForm;
import com.pinnacle.pop.compat.Footing;
import com.pinnacle.pop.compat.Meridian;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static com.pinnacle.pop.compat.GripSolver.*;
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
        var owner = ((ClientAnimator) animator).getOwner();
        if (owner != null) {
            var entity = owner.getOriginal();
            if (entity != null && entity.isAlive()
                    && com.pinnacle.pop.client.fx.ForceVisuals.isChoked(entity.getId())) {
                EpicChokePose.apply(owner, (Pose) composed, partial);
                return;
            }
        }
        if (owner != null && owner.getOriginal() instanceof com.pinnacle.pop.entity.SaberDuelist) {
            if (!owner.getEntityState().hurt()) EpicFlourish.apply(owner, (Pose) composed, partial);
            return;
        }
        if (!(owner instanceof PlayerPatch<?> patch)) return;
        Player p = patch.getOriginal();
        if (p.isAlive() && !patch.getEntityState().hurt()) {
            com.pinnacle.pop.client.jetpack.EpicJetpackPose.apply(patch, (Pose) composed, partial);
        }
        if (p.isAlive() && !patch.getEntityState().hurt()
                && !com.pinnacle.pop.jetpack.JetpackFlight.equipped(p).isEmpty()) {
            var jp = com.pinnacle.pop.client.jetpack.JetpackClientState.get(p.getId());
            if (jp != null) {
                float since = (p.tickCount + partial) - jp.launchTick;
                if (since >= 0f && since <= 11f) {
                    float t = since / 11f;
                    float hunch = Mth.sin(t * Mth.PI) * (1f - t * 0.4f);
                    Pose pose = (Pose) composed;
                    var rig = patch.getArmature();
                    if (rig.hasJoint("Torso")) {
                        var tr = pose.orElseEmpty("Torso").copy();
                        tr.rotation().rotateX(0.16f * hunch);
                        pose.putJointData("Torso", tr);
                    }
                    if (rig.hasJoint("Chest")) {
                        var ch = pose.orElseEmpty("Chest").copy();
                        ch.rotation().rotateX(0.12f * hunch);
                        pose.putJointData("Chest", ch);
                    }
                }
            }
        }
        if (p.isAlive() && Meridian.striking(patch)) {
            Meridian.couple(patch,(Pose)composed);
            return;
        }
        var m = WeaponMotion.get(p);
        if (!p.isAlive() || p.isSwimming() || p.isFallFlying() || p.isSleeping()
                || patch.getEntityState().hurt() || patch.getEntityState().inaction()) return;
        var draw=SaberDraw.pose(p,partial);
        if(draw!=null && patch.isEpicFightMode() && patch.getArmature().hasJoint("Root")) {
            var rig=patch.getArmature();
            Pose pose=(Pose)composed;
            var hip=rig.getBoundTransformFor(pose,rig.searchJointByName("Root"));
            var chest=rig.getBoundTransformFor(pose,rig.searchJointByName("Chest"));

            var target=new Vector3f(draw.x(),draw.y(),draw.z()).rotate(hip.toQuaternion().normalize())
                    .add(hip.m30-chest.m30,hip.m31-chest.m31-.29f,hip.m32-chest.m32);
            var axis=new Quaternionf().rotateX(1.18f);
            arm(rig,pose,draw.side(),target,axis,draw.weight());
            if(draw.pass()>0)
                arm(rig,pose,-draw.side(),new Vector3f(target).add(-draw.side()*.09f,.04f,0),
                        axis,draw.weight()*draw.pass());
            return;
        }
        var main = p.getMainHandItem();
        boolean off = !(main.getItem() instanceof BlasterItem) && p.getOffhandItem().getItem() instanceof BlasterItem;
        var item = off ? p.getOffhandItem().getItem() : main.getItem();
        boolean block = m!=null && SaberItem.lit(main) && m.guard(partial)>0;
        if (block) DuelFlourish.stop(p);
        else if (patch.isEpicFightMode() && SaberItem.lit(main) && EpicFlourish.apply(patch,(Pose)composed,partial)) return;
        boolean throwing = m!=null && (m.thrown || p.tickCount-m.catchAt<6 && SaberItem.lit(main));
        boolean brace = item instanceof SaberItem saber && (saber.form==SaberForm.MERIDIAN || Meridian.dominion(saber))
                && SaberItem.lit(main) && patch.isEpicFightMode() && p.getOffhandItem().isEmpty()
                && !p.isUsingItem() && !p.swinging
                && !(ClientState.channelingSent && p==net.minecraft.client.Minecraft.getInstance().player);
        if (!throwing && !block && !brace && (m==null || !(item instanceof BlasterItem) || main.getItem() instanceof SaberItem)) return;
        var rig = patch.getArmature();
        if (!rig.hasJoint("Tool_R") || !rig.hasJoint("Tool_L") || !rig.hasJoint("Arm_R") || !rig.hasJoint("Arm_L")
                || !rig.hasJoint("Chest") || !rig.hasJoint("Hand_R") || !rig.hasJoint("Hand_L")) return;
        Pose pose = (Pose)composed;
        // Locomotion layers can move the shoulders after the stance has been sampled.
        if (brace && !throwing && !block) {
            Meridian.settle(patch,pose,Mth.sin((p.tickCount+partial)*.087f),partial);
            return;
        }
        // Remove the interpolated body yaw, including Epic Fight lock-on and strafing twist.
        var world = new OpenMatrix4f().rotateDeg(180, Vec3f.Y_AXIS).mulBack(patch.getModelMatrix(partial));
        var view = world.toQuaternion().normalize()
                .rotateY(Mth.PI-p.getViewYRot(partial)*Mth.DEG_TO_RAD)
                .rotateX(-p.getViewXRot(partial)*Mth.DEG_TO_RAD);
        float age = p.tickCount+partial;
        if (throwing) {
            float launch=Mth.clamp((age-m.releaseAt)/5,0,1);
            float catchTime=m.thrown?0:Mth.clamp((age-m.catchAt)/6,0,1);
            float recoil=Mth.sin(catchTime*Mth.PI);
            float whip=Mth.sin(launch*Mth.PI);
            var hand=view.transform(new Vector3f(.17f+.23f*(1-launch)-.16f*whip,
                    -.1f+.18f*whip-.19f*recoil,-.53f+.24f*(1-launch)+.25f*recoil));
            var axis=new Quaternionf(view).rotateZ(.47f-.92f*whip).rotateX(.8f+.62f*recoil);
            arm(rig,pose,1,hand,axis,1-catchTime*catchTime);
            if(p.getOffhandItem().isEmpty())
                arm(rig,pose,-1,view.transform(new Vector3f(-.42f,-.49f,.12f*whip)),axis,1-catchTime);
        } else if (block) {
            guard(rig,pose,p,view,m,partial,age);
        } else if (!p.swinging && (!p.isUsingItem() || p.getUseItem().getItem() instanceof BlasterItem)) {
            blaster(rig,pose,p,view,m,partial,age,off,(BlasterItem)item);
        }
    }

    private static void blaster(Armature rig, Pose pose, Player player, Quaternionf view, WeaponMotion.Motion m,
                                float frame, float age, boolean off, BlasterItem gun) {
        float a = m.aim(frame);
        a = a*a*(3-2*a);
        boolean dual = BlasterItem.isDualWielding(player);
        if (dual) {
            float breath = .009f*Mth.sin(age*.121f);
            float weight = player.isSprinting() ? .56f+.44f*a : 1f;
            for (int side : new int[]{1, -1}) {
                float kick = m.kick(age, side);
                var carry = new Vector3f(.355f*side, -.31f + breath, -.29f);
                var grip = view.transform(new Vector3f(.285f*side, -.085f + kick*.052f, -.52f + kick*.098f));
                grip.lerp(carry, 1-a);
                var axis = new Quaternionf().rotationXYZ(-.58f + breath, -.10f*side, -.14f*side)
                        .slerp(new Quaternionf(view).rotateX(.135f*kick).rotateZ(-.04f*side*kick), a);
                var tool = new Quaternionf(axis).rotateX(Mth.HALF_PI);
                arm(rig, pose, side, grip, tool, weight);
            }
            return;
        }
        float kick = m.kick(age, off ? -1 : 1);
        int side = off?-1:1;
        boolean brace = gun.twoHanded && !off && player.getOffhandItem().isEmpty();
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

    private static float ease(float t) { return (float)Mth.smoothstep(Mth.clamp(t,0,1)); }

    private static void absorb(Armature rig, Pose pose, String joint, int offset, float ticks, float strength, float side) {
        if (!rig.hasJoint(joint)) return;
        var transform = pose.orElseEmpty(joint).copy();
        transform.rotation().rotateXYZ(strength * GuardClip.sample(ticks, offset),
                strength * side * GuardClip.sample(ticks, offset+1),
                strength * side * GuardClip.sample(ticks, offset+2));
        pose.putJointData(joint, transform);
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
        boolean paired=design.oneHanded() && SaberItem.lit(p.getOffhandItem());
        boolean staff=design==Design.VESPER;
        // Meet the incoming line, hold the bind for a moment, then come back to guard.
        BladeForm catchForm = m.beat==0 ? null : BladeForm.of(m.beat);
        float since = age-m.braceAt, life = catchForm==BladeForm.HIGH || catchForm==BladeForm.LOW ? 11 : 9;
        float brace = catchForm==null || since<0 || since>=life ? 0
                : Math.min(ease((since+.7f)/1.5f), 1-ease((since-life+4.5f)/4.5f));
        // Let a passive deflection return straight to the paired stance, without passing through an X.
        boolean split = SaberItem.pairedSolstice(p);
        float held = split ? m.held(frame) : weight;
        if (split) weight = Math.max(held, brace);
        float give = brace<=0 ? 0 : (1-since/life)*(1-since/life);
        float side = catchForm!=null && catchForm.side<0 ? -1 : 1;
        // Move the shoulders before solving both grips against the hilt.
        SaberForm form = ((SaberItem)p.getMainHandItem().getItem()).form;
        float elapsed = age - Math.max(m.braceAt, m.hitAt);
        float time = elapsed * (form == SaberForm.STILLWATER ? 1.35f : 1f);
        float direction = m.precise ? (x < 0 ? -1 : 1) : side;
        if (time >= 0 && time < 10) {
            float strength = weight * switch (form) {
                case DOMINION -> .42f;
                case STILLWATER -> .55f;
                case MERIDIAN -> .73f;
                default -> .65f;
            };
            absorb(rig,pose,"Torso",0,time,strength,direction);
            absorb(rig,pose,"Chest",3,time,strength,direction);
            absorb(rig,pose,"Head",6,time,strength,direction);
        }
        // A fencing stance under a held guard. A catch steps into its own footing while standing still.
        if (p.onGround() && !p.isCrouching() && !p.isPassenger() && rig.hasJoint("Thigh_R") && rig.hasJoint("Leg_R")) {
            float still = weight*(1-Mth.clamp(p.walkAnimation.speed(frame)*1.8f,0,1));
            Footing.lunge(pose,.40f,1,still);
            if (brace>0) Footing.lunge(pose,catchForm.knee*(.7f+.3f*give),catchForm.lead,still*brace);
        }
        if (brace>0) Footing.shoulders(pose,catchForm,brace*(.45f+.55f*give),0);
        float angle = (m.precise ? roll : staff ? -1.05f : -.60f) + recoil*.36f;
        var axis = new Quaternionf(view).rotateZ(-angle).rotateX(1.32f+breath+recoil*.18f);
        var hand = view.transform(new Vector3f((paired?.305f:staff?.075f:.17f)+x*.285f,
                (staff?-.09f:-.24f)+y*.315f+breath,-.40f+recoil*.2f));
        if (brace>0 && !m.precise) {
            float bx=catchForm.x, by=catchForm.y, tilt=catchForm.tilt, tip=1.30f-.16f*give;
            if (catchForm==BladeForm.WRAP) {
                float circle=2*Mth.PI*ease(since/(life*.62f));
                bx+=.13f*Mth.sin(circle);
                by+=.13f*(Mth.cos(circle)-1);
                tilt+=.62f*Mth.sin(circle);
                tip=.92f+.52f*Mth.cos(circle);
            }
            float meet = split ? brace / weight : brace;
            hand.lerp(view.transform(new Vector3f(bx+(paired?.08f:0),by-.04f*give,catchForm.z+.13f*give)),meet);
            axis.slerp(new Quaternionf(view).rotateZ(tilt).rotateX(tip),meet);
        }
        if (!design.oneHanded() || !paired && p.getOffhandItem().isEmpty()
                && (form==SaberForm.MERIDIAN || form==SaberForm.DOMINION)) {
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
        // Overhead and hanging catches sweep across the support side. Carry that hilt low and wide.
        if (split && brace > 0 && (catchForm == BladeForm.HIGH || catchForm == BladeForm.HANG)) {
            var low = view.transform(new Vector3f(-.47f, -.44f, -.12f));
            var out = new Quaternionf(view).rotateY(1.08f).rotateX(catchForm == BladeForm.HANG ? -.57f : -.24f);
            arm(rig, pose, -1, low, out, brace * (1 - held));
        }
        if (paired && held > 0) {
            var left = view.transform(new Vector3f(-.32f+x*.22f,-.21f+y*.27f,-.32f+recoil*.16f));
            arm(rig,pose,-1,left,new Quaternionf(view).rotateZ(angle).rotateX(1.15f-breath),held);
        }
    }
}

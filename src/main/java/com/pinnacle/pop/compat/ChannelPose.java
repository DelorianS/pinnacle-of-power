package com.pinnacle.pop.compat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import static com.pinnacle.pop.compat.SaberStance.rotate;

public final class ChannelPose extends StaticAnimation {
    static AnimationAccessor<ChannelPose> lightning, choke, sling;
    private final boolean grip, lifting;

    ChannelPose(AnimationAccessor<ChannelPose> id, boolean grip) {
        this(id, grip, false);
    }

    ChannelPose(AnimationAccessor<ChannelPose> id, boolean grip, boolean lifting) {
        super(.13f, true, id, Armatures.BIPED);
        this.grip = grip;
        this.lifting = lifting;
    }

    // Follow the already synchronized effect lifetime. An action can take precedence
    // without permanently displacing the gesture when the player changes weapons.
    public static void update(Entity actor, boolean choking, boolean active) {
        update(actor, choking ? choke : lightning, active);
    }

    public static void lift(Entity actor, boolean active) {
        update(actor, sling, active);
    }

    private static void update(Entity actor, AnimationAccessor<ChannelPose> clip, boolean active) {
        if (!(actor instanceof Player p)) return;
        var patch = EpicFightCapabilities.getEntityPatch(p, PlayerPatch.class);
        if (patch == null) return;
        var layer = patch.getClientAnimator().getCompositeLayer(Layer.Priority.HIGHEST);
        boolean ours = layer.animationPlayer.getAnimation().get().getRealAnimation() == clip;
        if (!active || !patch.isEpicFightMode() || patch.getEntityState().inaction() || patch.getEntityState().hurt()) {
            if (ours) layer.off(patch);
        } else if (!ours && layer.isOff()) {
            layer.playAnimationInstantly(clip, patch);
        }
    }

    @Override public Layer.LayerType getLayerType() { return Layer.LayerType.COMPOSITE_LAYER; }
    @Override public Layer.Priority getPriority() { return Layer.Priority.HIGHEST; }

    @Override public void loadAnimation() { animationClip = Animations.BIPED_IDLE.get().getAnimationClip(); }

    @Override public void modifyPose(DynamicAnimation animation, Pose pose, LivingEntityPatch<?> patch, float time, float partial) {
        super.modifyPose(animation, pose, patch, time, partial);
        LivingEntity p = patch.getOriginal();
        boolean left = !p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty();
        String cast = left ? "_L" : "_R", guard = left ? "_R" : "_L";
        float sign = left ? -1 : 1;
        float pitch = Mth.clamp(p.getViewXRot(partial) * Mth.DEG_TO_RAD, -1.05f, 1.05f);
        float pulse = Mth.sin((p.tickCount + partial) * (grip ? .62832f : 1.92f));
        if (lifting) {
            float floatArm = Mth.sin((p.tickCount + partial)*.22f);
            rotate(pose, "Torso", -.04f, .29f * sign, .06f * sign);
            rotate(pose, "Head", .04f, -.25f * sign, -.05f * sign);
            rotate(pose, "Arm" + cast, -.98f + pitch * .6f + .07f * floatArm, -.3f * sign, -.5f * sign);
            rotate(pose, "Hand" + cast, -1.06f + .11f * floatArm, .22f * sign, .54f * sign);
            rotate(pose, "Tool" + cast, 1.54f, 0, 0);
            rotate(pose, "Arm" + guard, .36f, 0, -.42f * sign);
            rotate(pose, "Tool" + guard, -.85f, -.48f * sign, 0);
            return;
        }
        rotate(pose, "Torso", grip ? -.05f : .06f, -.36f, 0);
        rotate(pose, "Head", 0, .36f, 0);
        rotate(pose, "Arm" + cast, (grip ? -1.25f : -1.70f) + pitch + .036f * pulse, 0, 0);
        rotate(pose, "Hand" + cast, grip ? -.84f + .15f * pulse : -.12f, 0, -.12f * sign);
        rotate(pose, "Tool" + cast, 1.57f, 0, 0);
        rotate(pose, "Arm" + guard, .06f, 0, -.33f * sign);
        rotate(pose, "Tool" + guard, -.42f, -.62f * sign, 0);
    }
}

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
    static AnimationAccessor<ChannelPose> lightning, choke;
    private final boolean grip;

    ChannelPose(AnimationAccessor<ChannelPose> id, boolean grip) {
        super(.13f, true, id, Armatures.BIPED);
        this.grip = grip;
    }

    // Follow the already synchronized effect lifetime. An action can take precedence
    // without permanently displacing the gesture when the player changes weapons.
    public static void update(Entity actor, boolean choking, boolean active) {
        if (!(actor instanceof Player p)) return;
        var patch = EpicFightCapabilities.getEntityPatch(p, PlayerPatch.class);
        if (patch == null) return;
        var layer = patch.getClientAnimator().getCompositeLayer(Layer.Priority.HIGHEST);
        var clip = choking ? choke : lightning;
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
        rotate(pose, "Torso", grip ? -.05f : .06f, -.36f, 0);
        rotate(pose, "Head", 0, .36f, 0);
        rotate(pose, "Arm" + cast, (grip ? -1.25f : -1.70f) + pitch + .036f * pulse, 0, 0);
        rotate(pose, "Hand" + cast, grip ? -.84f + .15f * pulse : -.12f, 0, -.12f * sign);
        rotate(pose, "Tool" + cast, 1.57f, 0, 0);
        rotate(pose, "Arm" + guard, .06f, 0, -.33f * sign);
        rotate(pose, "Tool" + guard, -.42f, -.62f * sign, 0);
    }
}

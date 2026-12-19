package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.EpicWeaponPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Apply after layer composition so held items, trails and body all sample the same wrists. */
@Pseudo
@Mixin(targets="yesman.epicfight.api.client.animation.ClientAnimator", remap=false)
abstract class CombatPoseMixin {
    @Inject(method="getPose(FZ)Lyesman/epicfight/api/animation/Pose;",at=@At("RETURN"),remap=false)
    private void pinnacle$hands(float partial, boolean preview, CallbackInfoReturnable<?> result) {
        EpicWeaponPose.apply(this,result.getReturnValue(),partial);
    }
}

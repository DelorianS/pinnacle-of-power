package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.ChokePose;
import com.pinnacle.pop.client.DualBlasterClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes vanilla HumanoidModel mobs and players clutch their throat when Force Choked. */
@Mixin(HumanoidModel.class)
abstract class HumanoidChokeMixin {
    // Ship without a refmap: match both dev official and Forge 1.20.1 SRG names.
    @Inject(method = {
            "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"
    }, at = @At("TAIL"), remap = false, require = 1)
    private void pinnacle$chokePose(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                    float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if(entity instanceof net.minecraft.world.entity.player.Player player) {
            com.pinnacle.pop.client.SaberDraw.vanilla(player,model,ageInTicks-player.tickCount);
            // PlayerRenderer resets visibility before each player, including the inventory preview.
            if (model instanceof PlayerModel<?> body) {
                if (DualBlasterClient.replacesBodyHand(player, HumanoidArm.LEFT))
                    body.leftArm.visible = body.leftSleeve.visible = false;
                if (DualBlasterClient.replacesBodyHand(player, HumanoidArm.RIGHT))
                    body.rightArm.visible = body.rightSleeve.visible = false;
            }
        }
        com.pinnacle.pop.client.DuelPose.apply(entity,model,ageInTicks-entity.tickCount);
        ChokePose.applyHumanoid(entity, ageInTicks, model.head, model.hat,
                model.rightArm, model.leftArm, model.rightLeg, model.leftLeg);
    }
}

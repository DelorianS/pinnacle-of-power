package com.pinnacle.pop.mixin;

import com.pinnacle.pop.client.ChokePose;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.world.entity.monster.AbstractIllager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes Pillagers, Vindicators, Evokers, and Illusioners uncross their arms to clutch their throat when choked. */
@Mixin(IllagerModel.class)
abstract class IllagerChokeMixin {
    @Inject(method = {
            "setupAnim(Lnet/minecraft/world/entity/monster/AbstractIllager;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/monster/AbstractIllager;FFFFF)V"
    }, at = @At("TAIL"), remap = false, require = 1)
    private void pinnacle$illagerChokePose(AbstractIllager entity, float limbSwing, float limbSwingAmount,
                                           float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        IllagerModel<?> model = (IllagerModel<?>) (Object) this;
        ChokePose.applyIllager(entity, ageInTicks, model.root());
    }
}

package com.pinnacle.pop.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.SaberDraw;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class SaberHandMixin {
    @Inject(method={"renderItem","m_269530_"},at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void pinnacle$transfer(LivingEntity entity, ItemStack item, ItemDisplayContext view, boolean left,
                                   PoseStack ps, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if(entity instanceof Player p && view==(p.getMainArm()==HumanoidArm.RIGHT
                ?ItemDisplayContext.THIRD_PERSON_RIGHT_HAND:ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                && SaberDraw.replacesHand(p)) ci.cancel();
    }
}

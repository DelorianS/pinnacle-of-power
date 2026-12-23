package com.pinnacle.pop.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.SaberDraw;
import com.pinnacle.pop.client.compat.FirstPersonCompat;
import com.pinnacle.pop.item.BlasterItem;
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
        if (!(entity instanceof Player p)) return;
        // Both vanilla and Epic Fight use the third-person contexts during the
        // local body pass. DualBlasterClient already draws these guns in camera
        // space, but doesn't own a lone offhand blaster.
        if ((view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                && item.getItem() instanceof BlasterItem && p.getMainHandItem().getItem() instanceof BlasterItem
                && FirstPersonCompat.shouldHideInFirstPerson(p)) {
            ci.cancel();
            return;
        }
        if(view==(p.getMainArm()==HumanoidArm.RIGHT
                ?ItemDisplayContext.THIRD_PERSON_RIGHT_HAND:ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                && SaberDraw.replacesHand(p)) ci.cancel();
    }
}

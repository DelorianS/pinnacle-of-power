package com.pinnacle.pop.client;

import com.mojang.math.Axis;
import com.pinnacle.pop.item.BlasterItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;

public final class BlasterView {
    static float recoil, prev;

    public static void shot(float power) {
        recoil = .57f + power * .65f;
        ClientState.fovPunch = Math.max(ClientState.fovPunch, recoil * .032f);
    }

    static void tick() { prev = recoil; recoil *= .59f; }

    static void render(RenderHandEvent event, LocalPlayer p, ItemStack stack, BlasterItem gun) {
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        float partial = event.getPartialTick();
        float equip = event.getEquipProgress();
        HumanoidArm arm = event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                ? p.getMainArm() : p.getMainArm().getOpposite();
        pose.pushPose();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float snap = Mth.lerp(partial, prev, recoil);
        float focus = p.getUseItem() == stack && gun.charged
                ? BlasterItem.charge(p.getTicksUsingItem()) : 0;
        float sway = Mth.sin((p.tickCount + partial) * .095f);
        pose.translate(side * (.39 - .18 * focus), -.34 + sway * .009 + .07 * focus - equip * .055 + snap * .04,
                -.82 + .16 * snap - .06 * focus);
        pose.mulPose(Axis.YP.rotationDegrees(side * (10 - 4 * focus)));
        pose.mulPose(Axis.XP.rotationDegrees(5 + 12 * snap + focus * Mth.sin(p.tickCount * 1.7f) * .35f));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (-4 + 4 * focus - 6 * snap)));
        var display = side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        Minecraft.getInstance().getItemRenderer().renderStatic(p, stack, display, side < 0, pose, buffers,
                p.level(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, p.getId());
        if (!p.isInvisible()) {
            var grip = new Matrix4f(pose.last().pose()).translate(0, -.16f, .06f);
            new SaberGauntlet(buffers.getBuffer(SaberRenderer.Layers.SOLID), grip,
                    new SaberStyle(gun.charged ? 1 : 6, gun.charged ? 2 : 1, 0, 0), Design.SOLSTICE, side > 0, focus);
        }
        pose.popPose();
        event.setCanceled(true);
    }
}

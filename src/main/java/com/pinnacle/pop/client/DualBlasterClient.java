package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Renders the paired offhand pistol in first-person when holding Dual WESTAR-34 Blasters
 * and applies per-hand alternating recoil kick for dual-wielding.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class DualBlasterClient {
    private static ItemStack pairedStack;

    private DualBlasterClient() {}

    public static ItemStack pairedOffhandStack() {
        if (pairedStack == null || pairedStack.isEmpty()) {
            pairedStack = new ItemStack(Arsenal.WESTAR34_BLASTER.get());
        }
        return pairedStack;
    }

    @SubscribeEvent
    public static void renderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || event.getItemStack().isEmpty()) return;
        if (!(event.getItemStack().getItem() instanceof BlasterItem gun)) return;
        if (!BlasterItem.isDualWielding(p)) return;

        float age = p.tickCount + event.getPartialTick();
        boolean mainLeft = p.getMainArm() == HumanoidArm.LEFT;
        int mainSign = mainLeft ? -1 : 1;
        PoseStack ps = event.getPoseStack();

        if (event.getHand() == InteractionHand.MAIN_HAND) {
            // If using the unified Dual WESTAR-34 item, synthesize the offhand twin pistol viewmodel cleanly.
            if (gun.dual && p.getOffhandItem().isEmpty()) {
                float offKick = WeaponMotion.kick(p, age, -1);
                ps.pushPose();
                ps.translate(-0.56f * mainSign, -0.52f + offKick * 0.045f, -0.72f + offKick * 0.11f);
                ps.mulPose(Axis.XP.rotationDegrees(offKick * 10.5f));
                mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
                        p,
                        pairedOffhandStack(),
                        mainLeft ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        !mainLeft,
                        ps,
                        event.getMultiBufferSource(),
                        event.getPackedLight()
                );
                ps.popPose();
            }
            float mainKick = WeaponMotion.kick(p, age, 1);
            if (mainKick > 0.001f) {
                ps.translate(0f, mainKick * 0.045f, mainKick * 0.11f);
                ps.mulPose(Axis.XP.rotationDegrees(mainKick * 10.5f));
            }
        } else if (event.getHand() == InteractionHand.OFF_HAND) {
            float offKick = WeaponMotion.kick(p, age, -1);
            if (offKick > 0.001f) {
                ps.translate(0f, offKick * 0.045f, offKick * 0.11f);
                ps.mulPose(Axis.XP.rotationDegrees(offKick * 10.5f));
            }
        }
    }
}

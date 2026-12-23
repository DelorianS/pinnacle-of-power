package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keep the weapon in camera space, independent of third-person skeleton and shoulder pose. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class DualBlasterClient {
    private static ItemStack pairedStack;

    private DualBlasterClient() {}

    /** RenderHandEvent owns the sights. Keep the body and any unrelated offhand visible. */
    public static boolean replacesBodyHand(Player player, HumanoidArm arm) {
        return player.getMainHandItem().getItem() instanceof BlasterItem
                && (arm == player.getMainArm() || player.getOffhandItem().isEmpty()
                    || player.getOffhandItem().getItem() instanceof BlasterItem)
                && com.pinnacle.pop.client.compat.FirstPersonCompat.shouldHideInFirstPerson(player);
    }

    public static ItemStack pairedOffhandStack() {
        if (pairedStack == null || pairedStack.isEmpty()) {
            pairedStack = new ItemStack(Arsenal.WESTAR34_BLASTER.get());
        }
        return pairedStack;
    }

    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGH)
    public static void renderHand(RenderHandEvent e) {
        var p=Minecraft.getInstance().player;
        if (p==null || !(p.getMainHandItem().getItem() instanceof BlasterItem gun)
                || !(e.getItemStack().getItem() instanceof BlasterItem)) return;
        boolean paired=BlasterItem.isDualWielding(p);
        e.setCanceled(true);
        boolean main=e.getHand()==InteractionHand.MAIN_HAND;
        if (main && gun.dual && paired) draw(e,p,pairedOffhandStack(),-1,true);
        draw(e,p,e.getItemStack(),main?1:-1,paired);
    }

    private static void draw(RenderHandEvent e,Player p,ItemStack stack,int hand,boolean paired) {
        PoseStack pose=e.getPoseStack();
        int side=p.getMainArm()==HumanoidArm.RIGHT?hand:-hand;
        float partial=e.getPartialTick(),time=p.tickCount+partial;
        float kick=WeaponMotion.kick(p,time,hand);
        float aim=BlasterSight.focus(partial);
        float sway=(1-aim)*.009f*Mth.sin(time*.14f);
        var vent=BlasterItem.venting(p);
        float tilt=vent.isEmpty()?0:Mth.sin(Mth.PI*
                (BlasterItem.ventAge(vent,p.level())+partial)/BlasterItem.ventLength(vent));
        var gun=(BlasterItem)stack.getItem();
        float depth=gun.twoHanded?.87f:.65f;
        float height=switch(gun.profile) {
            case DL44, LAST_WORD -> .18f;
            case WESTAR34, DUAL_WESTAR34 -> .15f;
            default -> .32f;
        };
        float carry=paired?.34f:.38f;
        float center=paired?.255f:.015f;
        pose.pushPose();
        pose.translate(side*(carry+(center-carry)*aim+.055*tilt+sway),
                -height-.105*(1-aim)+kick*.035-.075*tilt-.5*e.getEquipProgress(),
                -depth+.085*kick+.055*aim);
        pose.mulPose(Axis.YP.rotationDegrees(side*(paired?7:10*(1-aim))));
        pose.mulPose(Axis.XP.rotationDegrees(kick*(8-4*aim)+2*(1-aim)));
        pose.mulPose(Axis.ZP.rotationDegrees(side*(tilt*33-kick*1.6f-4*(1-aim))));
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p,stack,
                side<0?ItemDisplayContext.FIRST_PERSON_LEFT_HAND:ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                side<0,pose,e.getMultiBufferSource(),e.getPackedLight());
        pose.popPose();
    }
}

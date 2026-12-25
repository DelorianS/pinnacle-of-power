package com.pinnacle.pop.client;

import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Forge fallback for players in vanilla rendering mode. */
public final class VanillaWeaponPose {
    private VanillaWeaponPose() {}

    public static ArmPose pose(LivingEntity living, InteractionHand hand, ItemStack stack) {
        if (!(living instanceof Player p) || p.isSwimming() || p.isFallFlying()) return null;
        var m = WeaponMotion.get(p);
        if (m == null) return null;
        if (BlasterItem.isDualWielding(p) && (m.aim > 0 || m.oldAim > 0)) {
            return ArmPose.BOW_AND_ARROW;
        }
        if (stack.getItem() instanceof BlasterItem gun && (m.aim>0 || m.oldAim>0))
            return gun.twoHanded && hand==InteractionHand.MAIN_HAND && p.getOffhandItem().isEmpty() ? ArmPose.CROSSBOW_HOLD : ArmPose.BOW_AND_ARROW;
        if (SaberItem.pairedSolstice(p)) return m.held > 0 || m.oldHeld > 0 ? ArmPose.BLOCK : null;
        return SaberItem.lit(stack) && (m.guard>0 || m.oldGuard>0) ? ArmPose.BLOCK : null;
    }
}

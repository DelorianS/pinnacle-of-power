package com.pinnacle.pop.compat;

import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.StunType;

/** Only loaded through {@link Compat} after confirming Epic Fight is present. */
final class EpicFightCompat {
    static void restoreStamina(net.minecraft.server.level.ServerPlayer player, float fraction) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch != null) {
            float max = patch.getMaxStamina();
            patch.setStamina(Math.min(max, patch.getStamina() + max * fraction));
        }
    }

    @SuppressWarnings({"rawtypes"})
    static void stun(LivingEntity e, Compat.Stun stun, float seconds) {
        LivingEntityPatch patch = EpicFightCapabilities.getEntityPatch(e, LivingEntityPatch.class);
        if (patch == null) return;
        StunType type = switch (stun) {
            case SHORT -> StunType.SHORT;
            case LONG -> StunType.LONG;
            case KNOCKDOWN -> StunType.KNOCKDOWN;
        };
        patch.applyStun(type, seconds);
    }

    private EpicFightCompat() {}
}

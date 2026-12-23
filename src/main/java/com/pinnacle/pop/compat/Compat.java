package com.pinnacle.pop.compat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

/** Soft-dependency gate. Never touches Epic Fight classes unless the mod is loaded. */
public final class Compat {
    public enum Stun { SHORT, LONG, KNOCKDOWN }

    private static Boolean epicFight;
    private static boolean staminaAvailable = true;

    public static void restoreStamina(net.minecraft.server.level.ServerPlayer player, float fraction) {
        if (!epicFight() || !staminaAvailable) return;
        try {
            EpicFightCompat.restoreStamina(player, fraction);
        } catch (LinkageError | RuntimeException ex) {
            staminaAvailable = false;
            org.slf4j.LoggerFactory.getLogger("pinnacleofpower").warn("Epic Fight stamina integration disabled", ex);
        }
    }

    public static boolean epicFight() {
        if (epicFight == null) epicFight = ModList.get().isLoaded("epicfight");
        return epicFight;
    }

    /** Applies an Epic Fight stun (hit reaction / knockdown). No-op without Epic Fight. */
    public static void stun(LivingEntity e, Stun stun, float seconds) {
        if (e.level().isClientSide) return;
        com.pinnacle.pop.combat.BladeDuel.daze(e, Math.round(seconds * 20));
        if (!epicFight()) return;
        try {
            EpicFightCompat.stun(e, stun, seconds);
        } catch (Throwable t) {
            // Never let an API drift in Epic Fight crash a power.
            epicFight = false;
            org.slf4j.LoggerFactory.getLogger("pinnacleofpower").warn("Epic Fight stun integration disabled", t);
        }
    }

    private Compat() {}
}

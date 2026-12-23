package com.pinnacle.pop.combat;

import net.minecraft.world.entity.LivingEntity;
import java.util.WeakHashMap;

/** Contact types and timing shared by the server, the Epic Fight pose and the HUD. */
public final class BladeLock {
    public static final int CANCEL = -1, GUARD = 0, PARRY = 1, REBOUND = 2, LOCK = 3,
            BREAK = 4, SCISSOR = 5, PLUNGE = 6;
    /** A guard beaten open. 7 and 8 belong to the duel camera. */
    public static final int STAGGER = 9;
    public static final int DURATION = 28, BEAT = 18, WINDOW = 3;
    public static final int REVERSAL_TICKS = 16;
    // Each logical side owns a separate clock. Never pause the server, camera, input or lock scoring.
    private static final WeakHashMap<LivingEntity,Integer> server = new WeakHashMap<>(), client = new WeakHashMap<>();
    public static void impact(LivingEntity fighter, int kind) {
        if (kind == CANCEL || kind == BREAK) return;
        int ticks = kind == GUARD ? 1 : 2;
        (fighter.level().isClientSide ? client : server).put(fighter,fighter.tickCount+ticks);
    }
    public static float speed(LivingEntity fighter) {
        Integer until = (fighter.level().isClientSide ? client : server).get(fighter);
        return until!=null && fighter.tickCount<until ? .075f : 1;
    }
    private BladeLock() {}
}

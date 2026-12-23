package com.pinnacle.pop.combat;

import net.minecraft.world.entity.LivingEntity;
import com.google.common.collect.MapMaker;
import java.util.Map;

/** Contact types and timing shared by the server, the Epic Fight pose and the HUD. */
public final class BladeLock {
    public static final int CANCEL = -1, GUARD = 0, PARRY = 1, REBOUND = 2, LOCK = 3,
            BREAK = 4, SCISSOR = 5, PLUNGE = 6;
    /** A guard beaten open. 7 and 8 belong to the duel camera. */
    public static final int STAGGER = 9;
    public static final int DURATION = 28, BEAT = 18, WINDOW = 3;
    public static final int REVERSAL_TICKS = 16;
    // Entity.equals compares network IDs, which respawns reuse with a fresh tickCount.
    // MapMaker weak keys use object identity, isolating each lifetime and logical side.
    private static final Map<LivingEntity, Integer> pauses = new MapMaker().weakKeys().makeMap();

    public static void impact(LivingEntity fighter, int kind) {
        if (kind == CANCEL || kind == BREAK) return;
        int ticks = kind == GUARD ? 1 : 2;
        pauses.put(fighter,fighter.tickCount+ticks);
    }
    public static float speed(LivingEntity fighter) {
        Integer until = pauses.get(fighter);
        return until!=null && fighter.tickCount<until ? .075f : 1;
    }
    private BladeLock() {}
}

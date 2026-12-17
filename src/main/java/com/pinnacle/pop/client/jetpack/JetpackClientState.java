package com.pinnacle.pop.client.jetpack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side cache of synced jetpack fuel, dorsal missile cooldown, and active thruster states
 * per entity ID for rendering flames, missile warhead presence, audio, and HUD gauges.
 */
public final class JetpackClientState {
    public static final class Entry {
        public int fuel;
        public int maxFuel = 1;
        public int missileCd;
        public int maxMissileCd = 1;
        public int launchTick = -1000;
        public boolean thrusting;
        public boolean hovering;
    }

    private static final Map<Integer, Entry> ENTRIES = new ConcurrentHashMap<>();

    private JetpackClientState() {}

    public static void update(int entityId, int fuel, int maxFuel, int missileCd, boolean thrusting, boolean hovering) {
        Entry e = ENTRIES.computeIfAbsent(entityId, k -> new Entry());
        if (e.missileCd == 0 && missileCd > 0) {
            e.maxMissileCd = Math.max(1, missileCd);
        }
        e.fuel = fuel;
        e.maxFuel = Math.max(1, maxFuel);
        e.missileCd = missileCd;
        e.thrusting = thrusting;
        e.hovering = hovering;
    }

    public static void recordLaunch(int entityId, int entityTick) {
        Entry e = ENTRIES.computeIfAbsent(entityId, k -> new Entry());
        e.launchTick = entityTick;
    }

    public static Entry get(int entityId) {
        return ENTRIES.get(entityId);
    }

    public static void clear() {
        ENTRIES.clear();
    }
}

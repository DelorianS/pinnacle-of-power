package com.pinnacle.pop.util;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Server-tick scheduler for wind-ups, delayed impacts and sustained fields. */
public class Scheduler {
    private static final List<BooleanSupplier> TASKS = new ArrayList<>();
    private static final List<BooleanSupplier> PENDING = new ArrayList<>();

    /** Runs every tick until the supplier returns true. */
    public static void repeat(BooleanSupplier task) { PENDING.add(task); }

    public static void later(int ticks, Runnable r) {
        int[] left = {ticks};
        repeat(() -> {
            if (--left[0] <= 0) { r.run(); return true; }
            return false;
        });
    }

    /** Runs {@code body} each tick (given the tick index) for {@code duration} ticks, then {@code end}. */
    public static void during(int duration, java.util.function.IntConsumer body, Runnable end) {
        int[] t = {0};
        repeat(() -> {
            if (t[0] >= duration) { end.run(); return true; }
            body.accept(t[0]++);
            return false;
        });
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        TASKS.addAll(PENDING);
        PENDING.clear();
        TASKS.removeIf(t -> {
            try { return t.getAsBoolean(); }
            catch (Exception ex) { ex.printStackTrace(); return true; }
        });
    }
}

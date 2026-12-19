package com.pinnacle.pop.client.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Client-side tick tasks for effects that evolve over time (trails, embers, telegraphs). */
public final class ClientTasks {
    private static final List<IntPredicate> TASKS = new ArrayList<>();
    private static final List<IntPredicate> PENDING = new ArrayList<>();
    private static final List<int[]> AGES = new ArrayList<>();

    /** {@code task.test(tick)} runs every client tick; return true to stop. */
    public static void repeat(IntPredicate task) { PENDING.add(task); }

    static void after(net.minecraft.client.multiplayer.ClientLevel level, int ticks, Runnable body) {
        repeat(age -> {
            if (net.minecraft.client.Minecraft.getInstance().level != level) return true;
            if (age < ticks) return false;
            body.run();
            return true;
        });
    }

    /** Runs {@code body} for {@code ticks} ticks. */
    public static void during(int ticks, java.util.function.IntConsumer body) {
        repeat(t -> { if (t >= ticks) return true; body.accept(t); return false; });
    }

    static void tick() {
        for (IntPredicate p : PENDING) { TASKS.add(p); AGES.add(new int[]{0}); }
        PENDING.clear();
        for (int i = TASKS.size() - 1; i >= 0; i--) {
            boolean done;
            try { done = TASKS.get(i).test(AGES.get(i)[0]++); }
            catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger("pinnacleofpower").error("Effect task failed", e);
                done = true;
            }
            if (done) { TASKS.remove(i); AGES.remove(i); }
        }
    }

    static void clear() { TASKS.clear(); PENDING.clear(); AGES.clear(); }

    private ClientTasks() {}
}

package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerPlayer;

import java.util.WeakHashMap;
import java.util.function.IntConsumer;

/** Pending work shares a token until Cease severs it. Old spells stay cancelled after the silence expires. */
final class SorceryCast {
    private static final WeakHashMap<ServerPlayer, SorceryCast> CURRENT = new WeakHashMap<>();
    private boolean broken;

    static SorceryCast of(ServerPlayer caster) {
        return CURRENT.computeIfAbsent(caster, ignored -> new SorceryCast());
    }

    static void interrupt(ServerPlayer caster) {
        SorceryCast cast = CURRENT.remove(caster);
        if (cast != null) cast.broken = true;
    }

    boolean broken() { return broken; }

    void later(int ticks, Runnable action) {
        Scheduler.later(ticks, () -> { if (!broken) action.run(); });
    }

    void later(int ticks, Runnable action, Runnable interrupt) {
        during(ticks - 1, t -> {}, action, interrupt);
    }

    void during(int duration, IntConsumer body, Runnable finish, Runnable interrupt) {
        int[] age = {0};
        Scheduler.repeat(() -> {
            if (broken) { interrupt.run(); return true; }
            if (age[0] >= duration) { finish.run(); return true; }
            body.accept(age[0]++);
            return false;
        });
    }
}

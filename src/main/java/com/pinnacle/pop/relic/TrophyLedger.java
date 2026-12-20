package com.pinnacle.pop.relic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** One sequence per equipment type across every dimension in this save. */
final class TrophyLedger extends SavedData {
    private final CompoundTag counters;
    TrophyLedger(CompoundTag counters) { this.counters=counters.copy(); }

    static void stamp(ServerPlayer winner,ItemStack stack,Relic relic) {
        if (!relic.numbered) return;
        var ledger=winner.server.overworld().getDataStorage().computeIfAbsent(TrophyLedger::new,
                ()->new TrophyLedger(new CompoundTag()),"pinnacle_trophy_ledger");
        String key=relic.name();
        long serial=ledger.counters.getLong(key)+1;
        ledger.counters.putLong(key,serial);
        ledger.setDirty();
        var mark=stack.getOrCreateTagElement("PopTrophy");
        mark.putLong("Serial",serial);
        mark.putString("Finder",winner.getGameProfile().getName());
    }

    @Override public CompoundTag save(CompoundTag into) { return into.merge(counters); }
}

package com.pinnacle.pop.law;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;

import static net.minecraft.ChatFormatting.*;

/** One alarm clock for the whole block. Neither the instigator nor the chunks need to stay online. */
final class PrisonAlert extends SavedData {
    enum Phase { QUIET, RIOT, LOCKDOWN }
    private static final int RIOT=20*20, SEAL=10*20, COOLDOWN=45*20;
    private long lockAt,previousLock;

    static PrisonAlert get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(PrisonAlert::load,PrisonAlert::new,"pop_coruscant_lockdown");
    }

    static PrisonAlert load(CompoundTag tag) {
        var alert=new PrisonAlert();
        alert.lockAt=tag.getLong("LockAt");
        alert.previousLock=tag.getLong("PreviousLock");
        return alert;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putLong("LockAt",lockAt);
        tag.putLong("PreviousLock",previousLock);
        return tag;
    }

    Phase phase(long now) {
        if (lockAt==0 || now>=lockAt+SEAL) return Phase.QUIET;
        return now<lockAt ? Phase.RIOT : Phase.LOCKDOWN;
    }

    static Phase phase(ServerLevel level) { return get(level).phase(level.getGameTime()); }

    int display(long now) {
        return switch (phase(now)) {
            case QUIET -> 0;
            case RIOT -> WatchUpdate.alert(seconds(lockAt-now),false);
            case LOCKDOWN -> WatchUpdate.alert(seconds(lockAt+SEAL-now),true);
        };
    }

    private static int seconds(long ticks) { return (int)((ticks+19)/20); }

    static int waitSeconds(ServerLevel level) {
        long lock=get(level).lockAt;
        return lock==0 ? 0 : seconds(Math.max(0,lock+SEAL+COOLDOWN-level.getGameTime()));
    }

    /** A missed lockdown still invalidates a run if the player logs out in the vent. */
    boolean sealed(long now,CompoundTag s) {
        long lastSeal=now>=lockAt ? lockAt : previousLock;
        return s.getLong("ventStart")<lastSeal;
    }

    static int signal(ServerPlayer p,boolean trays) {
        var level=p.serverLevel();
        if (!Police.eligible(p) || !Police.detained(p) || !Police.record(p).contains("prison")
                || !Prison.inside(p.blockPosition()) || !Prison.present(level)) {
            Prison.say(p,"Only inmates inside Republic Prison can start a riot.",RED);
            return 0;
        }
        var s=Police.record(p).getCompound("prison");
        var alarm=get(level);
        long now=level.getGameTime();
        if (!trays && !Breakout.planned(s)) {
            Prison.say(p,"Recruit a friend to pass the signal, or sneak + use the north mess to bang the trays yourself.",GOLD);
        } else if (s.getBoolean("incited")) {
            Prison.say(p,"The guards recognize your signal. One riot per sentence.",GOLD);
        } else if (waitSeconds(level)>0) {
            Prison.say(p,"The block is on alert. Try again in "+waitSeconds(level)+"s.",GOLD);
        } else {
            s.putBoolean("incited",true);
            alarm.previousLock=alarm.lockAt;
            alarm.lockAt=now+RIOT;
            alarm.setDirty();
            announce(level,"Riot in the yard! Scanners down for 20s. Reach the grate before lockdown!",GOLD,SoundEvents.BELL_BLOCK);
            return 1;
        }
        return 0;
    }

    static void tick(ServerLevel level) {
        long lock=get(level).lockAt;
        if (lock==0) return;
        long now=level.getGameTime();
        if (now==lock-100) announce(level,"Officer Rill  •  Five seconds! Seal the laundry and recall every inmate!",RED,SoundEvents.BELL_BLOCK);
        if (now==lock) announce(level,"Officer Tarn  •  Lockdown! All inmates back in cells for 10s. Visitors may use /law leave.",RED,SoundEvents.IRON_DOOR_CLOSE);
        if (now==lock+SEAL) announce(level,"Officer Tarn  •  All clear. Resume duties.",AQUA,SoundEvents.IRON_DOOR_OPEN);
    }

    private static void announce(ServerLevel level,String text,ChatFormatting color,SoundEvent sound) {
        for (var player:level.players()) {
            if (!Prison.inside(player.blockPosition())) continue;
            Prison.say(player,text,color);
            player.playNotifySound(sound,SoundSource.BLOCKS,.9f,.7f);
            if (Police.detained(player) && Police.record(player).contains("prison")) Prison.update(player,Police.record(player));
        }
    }
}

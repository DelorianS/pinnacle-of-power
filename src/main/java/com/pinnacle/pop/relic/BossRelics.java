package com.pinnacle.pop.relic;

import com.pinnacle.pop.exile.BaneSpirit;
import com.pinnacle.pop.geonosis.Acklay;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import com.pinnacle.pop.space.Credits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

import static com.pinnacle.pop.relic.ForceRelic.*;

final class BossRelics {
    private static final ForceRelic[] ORDINARY={WATCH,DAWN,WIND};

    static ForceRelic signature(LivingEntity boss) {
        if (boss instanceof BaneSpirit) return BANE;
        if (boss instanceof MandaloreSpirit) return MANDO;
        if (boss instanceof Acklay) return ACKLAY;
        return null;
    }

    static int draw(RandomSource random, ForceRelic special, int owned) {
        int result=random.nextInt(100)<7 ? special.bit() : 0;
        if (random.nextInt(100)>=60) return result;
        int missing=0;
        for (var r:ORDINARY) if (!r.in(owned)) missing++;
        int index=random.nextInt(missing==0?ORDINARY.length:missing);
        for (var r:ORDINARY) if ((missing==0 || !r.in(owned)) && index--==0) return result|r.bit();
        throw new IllegalStateException("Empty ordinary relic pool");
    }

    static void roll(ServerPlayer p, LivingEntity boss, RandomSource random) {
        var special=signature(boss);
        if (special==null || Attunement.get(p).testing) return;
        var data=Attunement.saved(p);
        if (!data.contains("drops")) data.put("drops",new CompoundTag());
        var drops=data.getCompound("drops");
        int owned=0;
        for (var r:ORDINARY) if (drops.getBoolean(r.name())) owned|=r.bit();
        int result=draw(random,special,owned);
        for (var r:ALL) if (r.in(result)) {
            boolean duplicate=drops.getBoolean(r.name());
            drops.putBoolean(r.name(),true);
            String reward=duplicate?"Duplicate   +"+Credits.add(p,r==special?250:50)+" credits":"Added to /forcerelics";
            p.sendSystemMessage(Component.literal((r==special?"§6✦ Signature relic":"§b✦ Force relic")+"   §f"+r.title+"   §7"+reward));
            p.playNotifySound(r==special?SoundEvents.PLAYER_LEVELUP:SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS,.7f,1.25f);
        }
    }

    private BossRelics() {}
}

package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.net.FxPacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.WeakHashMap;

/** A fixed-length Jedi focus. Only the ordinary recovery timer persists across sessions. */
public final class OnlyTheForce extends Power {
    public static final int DURATION = 20 * 20;
    private final Map<ServerPlayer,Long> expires = new WeakHashMap<>();

    public OnlyTheForce() { super("force_only_the_force",40,90*20,0xFF53B9FF); }

    public boolean active(LivingEntity actor) {
        return actor instanceof ServerPlayer p && expires.getOrDefault(p,0L)>p.level().getGameTime()
                && p.isAlive() && !p.isSpectator() && SkillTree.isUnlocked(p,this);
    }

    public static int third(int ticks) {
        return ticks<=0 ? 0 : Math.max(1,Math.round(ticks/3f));
    }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        if (p.level()!=level || !p.isAlive() || p.isSpectator() || !SkillTree.isUnlocked(p,this)
                || active(p) || PowerData.cooldownLeft(p,this)>0) return false;

        // Compress remaining time once, not the original duration or every tick of the buff.
        for (Power other : Powers.all()) {
            if (other==this) continue;
            int left=PowerData.cooldownLeft(p,other);
            if (left>0) PowerData.setCooldown(p,other,third(left));
        }
        expires.put(p,level.getGameTime()+DURATION);
        broadcast(p,DURATION);
        Fx.sound(level,p.position(),SoundEvents.BEACON_ACTIVATE,1.1f,1.5f);
        Fx.sound(level,p.position(),SoundEvents.TRIDENT_THUNDER,.35f,1.75f);
        return true;
    }

    public void tick(ServerPlayer p) {
        Long end=expires.get(p);
        if (end==null) return;
        if (!active(p)) {
            finish(p);
            return;
        }
        // A sparse refresh includes new observers and dimension changes without replaying the burst.
        int left=(int)(end-p.level().getGameTime());
        if (left<DURATION && left%20==0) broadcast(p,left);
        if (left==20) Fx.sound(p.serverLevel(),p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.9f,.65f);
    }

    public void finish(ServerPlayer p) {
        if (expires.remove(p)!=null) broadcast(p,0);
    }

    private static void broadcast(ServerPlayer p,int ticks) {
        Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new FxPacket(FxKind.ONLY_THE_FORCE,p.getId(),ticks));
    }
}

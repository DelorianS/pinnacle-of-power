package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.net.CombatCue;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Eight seconds of speed, strength and 25% lifesteal on all damage dealt (see PowerManager#onHurt). */
public class VampiricSurge extends Power {
    public static final int DURATION = 160;

    public VampiricSurge() { super("vampiric_surge", 35, 360, 0xFFC1121F); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        PowerData.setSurgeUntil(p, level.getGameTime() + DURATION);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, DURATION, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, DURATION, 0, false, false));
        Fx.sound(level, p.position(), SoundEvents.WITHER_SPAWN, 0.5f, 1.8f);
        Fx.sound(level, p.position(), SoundEvents.ELDER_GUARDIAN_CURSE, 0.8f, 1.2f);
        CombatCue.SURGE.on(p);
        Fx.impact(level, p.position(), 12, 0.3f, 8, 0.1f);

        return true;
    }
}

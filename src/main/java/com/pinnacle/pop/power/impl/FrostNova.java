package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** An expanding wave of frost: enemies are damaged, frozen and slowed as the ring reaches them. */
public class FrostNova extends Power {
    private static final double RADIUS = 8;

    public FrostNova() { super("frost_nova", 25, 140, 0xFF9AE3FF); }

    @Override
    public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 c = p.position();
        Set<LivingEntity> done = new HashSet<>();
        Fx.sound(level, c, SoundEvents.GLASS_BREAK, 1f, 0.6f);
        Fx.sound(level, c, SoundEvents.PLAYER_HURT_FREEZE, 1f, 0.8f);

        Scheduler.during(10, t -> {
            double r = RADIUS * (t + 1) / 10.0;
            Fx.ring(level, ParticleTypes.SNOWFLAKE, c, r, (int) (r * 10), 0.3);
            Fx.ring(level, ParticleTypes.CLOUD, c, r, (int) (r * 4), 0.1);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r + 1, 2, r + 1), x -> x != p)) {
                if (done.contains(e) || e.position().distanceTo(c) > r) continue;
                done.add(e);
                hurtMagic(p, e, 6);
                e.setTicksFrozen(e.getTicksRequiredToFreeze() + 100);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
                knockFrom(c, e, 0.5, 0.25);
                level.sendParticles(ParticleTypes.ITEM_SNOWBALL, e.getX(), e.getY(0.5), e.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
            }
        }, () -> Fx.sound(level, c, SoundEvents.POWDER_SNOW_BREAK, 1f, 0.7f));

        Fx.impact(level, c, 24, 0.35f, 8, 0.05f);
        return true;
    }
}

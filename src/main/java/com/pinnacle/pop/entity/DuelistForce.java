package com.pinnacle.pop.entity;

import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.impl.ForceHurl;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One committed cast at a time. The cooldown starts on commitment, even on a miss or interrupt. */
final class DuelistForce {
    private enum Move {
        PUSH(12, .2f, .75f, 1), PULL(16, .2f, .75f, 1),
        RESTRAIN(16, 1, .78f, .2f), EMERALD(20, .1f, 1, .45f),
        HURL(20, 1, .67f, .3f), CHOKE(16, 1, .08f, .15f), LIGHTNING(20, .65f, .38f, 1);

        final int ticks;
        final DustParticleOptions dust;
        Move(int ticks, float r, float g, float b) {
            this.ticks = ticks;
            dust = new DustParticleOptions(new Vector3f(r, g, b), .85f);
        }
    }

    private ForceHurl.Volley volley;
    private Move move;
    private Vec3 aim;
    private int remaining, nextCast;

    boolean casting() { return remaining > 0; }
    void cancel() {
        if (volley != null) volley.shatter();
        volley = null;
        remaining = 0;
    }

    boolean begin(SaberDuelist mob, LivingEntity target, double distanceSq, DuelFootwork feet) {
        if (mob.tickCount < nextCast || distanceSq > 169 || distanceSq < 4) return false;
        if (mob.knight()) move = distanceSq > 36 ? Move.PULL : Move.PUSH;
        else if (mob.master()) move = distanceSq > 49 ? Move.EMERALD : Move.RESTRAIN;
        else if (mob.lord()) move = distanceSq > 36 ? Move.LIGHTNING : Move.CHOKE;
        else return false;
        if (distanceSq >= 100 && (mob.master() || mob.lord())) {
            volley = ForceHurl.prepare(mob, target);
            if (volley != null) move = Move.HURL;
        }
        aim = feet.aim(target.position(), move.ticks * .75);
        remaining = move.ticks;
        nextCast = mob.tickCount + (mob.knight() ? 132 : 108);
        mob.getNavigation().stop();
        Fx.soundVar((ServerLevel) mob.level(), mob.position(), ForceSounds.START.get(), .72f, mob.lord() ? .74f : 1.26f);
        return true;
    }

    void tick(SaberDuelist mob, LivingEntity target) {
        var level = (ServerLevel) mob.level();
        Vec3 hand = mob.getEyePosition().add(mob.getLookAngle().scale(.7)).add(0, -.35, 0);
        if (remaining % 3 == 0) {
            Fx.ring(level, move.dust, aim, 1.25, 14, .08);
            Fx.ring(level, move.dust, hand, .32 * remaining / move.ticks, 7, 0);
        }
        if (volley != null) volley.lift(move.ticks);
        if (--remaining > 0) return;
        mob.swing(InteractionHand.OFF_HAND);
        if (volley != null) {
            volley.throwAt(aim.add(0, target.getBbHeight() * .5, 0));
            volley = null;
            return;
        }
        if (target.position().distanceToSqr(aim) > 1.25 * 1.25 || mob.distanceToSqr(target) > 196
                || target.isBlocking() && target.getLookAngle().dot(mob.position().subtract(target.position())) > 0) {
            Fx.soundVar(level, aim, ForceSounds.HISS.get(), .45f, 1.5f);
            return;
        }
        Vec3 center = target.getBoundingBox().getCenter();
        switch (move) {
            case PUSH, PULL -> {
                boolean push = move == Move.PUSH;
                Vec3 dir = target.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
                target.setDeltaMovement(dir.scale(push ? .93 : -1.12).add(0, push ? .29 : .19, 0));
                target.hurtMarked = true;
                Fx.line(level, move.dust, hand, center, .28);
                Fx.soundVar(level, center, (push ? ForceSounds.PUSH : ForceSounds.PULL).get(), .85f, 1.1f);
            }
            case RESTRAIN -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 32, 6, false, false));
                Fx.send(level, center, 48, FxKind.RESTRAIN, mob.getId(), target.getId(), 32);
                Fx.soundVar(level, center, ForceSounds.BIND.get(), .75f, 1.22f);
            }
            case CHOKE -> {
                if (target.hurt(mob.damageSources().indirectMagic(mob, mob), 3)) {
                    target.setDeltaMovement(0, .38, 0);
                    target.hurtMarked = true;
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 21, 3, false, false));
                }
                Fx.ring(level, move.dust, target.getEyePosition(), .36, 16, -.2);
                Fx.soundVar(level, center, ForceSounds.CHOKE.get(), .8f, .84f);
            }
            case LIGHTNING, EMERALD -> {
                boolean healing = move == Move.EMERALD;
                Fx.send(level, hand, 64, FxKind.FORCE_LIGHTNING_STATE, mob.getId(), healing ? 2 : 1,
                        .88, 1, center.x, center.y, center.z);
                if (target.hurt(mob.damageSources().indirectMagic(mob, mob), healing ? 4 : 6) && healing)
                    mob.heal(3);
            }
        }
    }
}

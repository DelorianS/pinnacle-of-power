package com.pinnacle.pop.compat;

import com.pinnacle.pop.combat.Momentum;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

import java.util.WeakHashMap;

/** Resolve overlapping contact windows before body damage, including cuts that would pass by each other. */
public final class SaberClash {
    private record Bind(int opponent, long until) {}
    private static final WeakHashMap<LivingEntity, Bind> binds = new WeakHashMap<>();

    static void swing(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event) {
        LivingEntity a = event.getEntity();
        if (!(a.level() instanceof ServerLevel level) || !(a.getMainHandItem().getItem() instanceof SaberItem)
                || !a.isAlive() || a.isSpectator() || recovering(a) || !cutting(a)) return;
        for (var b : level.getEntitiesOfClass(LivingEntity.class, a.getBoundingBox().inflate(3.25),
                e -> e != a && e.getMainHandItem().getItem() instanceof SaberItem)) {
            if (a.distanceToSqr(b) > 10.56 || !b.isAlive() || b.isSpectator() || a.isAlliedTo(b)
                    || a instanceof ServerPlayer p && b instanceof ServerPlayer other && !p.canHarmPlayer(other)
                    || recovering(b) || !cutting(b)) continue;
            if (bind(a, b)) break;
        }
    }

    private static boolean recovering(LivingEntity e) {
        var bind = binds.get(e);
        return bind != null && bind.until > e.level().getGameTime();
    }

    static void crossing(LivingAttackEvent event) {
        LivingEntity defender = event.getEntity();
        if (!(defender.level() instanceof ServerLevel level) || event.getAmount() <= 0
                || !(event.getSource() instanceof EpicFightDamageSource)
                || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker)
                || !blades(attacker, defender)) return;
        Bind bind = binds.get(defender);
        if (bind != null && bind.opponent == attacker.getId() && bind.until > level.getGameTime()) {
            event.setCanceled(true);
            return;
        }
        if (!recovering(defender) && !recovering(attacker) && cutting(defender) && bind(attacker, defender))
            event.setCanceled(true);
    }

    private static boolean bind(LivingEntity attacker, LivingEntity defender) {
        Vec3 line = attacker.position().subtract(defender.position()).normalize();
        if (line.dot(defender.getLookAngle()) < .25 || line.dot(attacker.getLookAngle()) > -.05
                || !defender.hasLineOfSight(attacker)) return false;
        touch(attacker, defender, 2);
        recoil(attacker, defender, line);
        recoil(defender, attacker, line.reverse());
        return true;
    }

    private static boolean cutting(LivingEntity entity) {
        var patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null || patch.getEntityState().hurt()) return false;
        var player = patch.getAnimator().getPlayerFor(null);
        if (!(player.getAnimation().get() instanceof AttackAnimation clip)) return false;
        float t = player.getElapsedTime();
        var phase = clip.getPhaseByTime(t);
        return phase != null && t >= phase.preDelay - .115f && t <= phase.contact + .055f;
    }

    private static boolean blades(LivingEntity a, LivingEntity b) {
        return a != b && a.distanceToSqr(b) <= 18 && a.isAlive() && b.isAlive()
                && a.getMainHandItem().getItem() instanceof SaberItem && b.getMainHandItem().getItem() instanceof SaberItem;
    }

    private static void recoil(LivingEntity fighter, LivingEntity opponent, Vec3 direction) {
        var level = fighter.level();
        binds.put(fighter, new Bind(opponent.getId(), level.getGameTime() + 5));
        if (fighter instanceof ServerPlayer p) Momentum.clash(p);
        // Replace the animation after Epic Fight finishes iterating this tick's contact list.
        Scheduler.later(1, () -> {
            if (fighter.isRemoved() || !fighter.isAlive() || fighter.level() != level) return;
            var patch = EpicFightCapabilities.getEntityPatch(fighter, LivingEntityPatch.class);
            if (patch != null && !patch.getEntityState().hurt()) {
                boolean twin = fighter.getOffhandItem().getItem() instanceof SaberItem;
                patch.playAnimationSynchronized(twin ? ClashRebound.paired : ClashRebound.single, 0);
            }
            fighter.push(direction.x * .39, .105, direction.z * .39);
            fighter.hurtMarked = true;
        });
    }

    public static boolean guarded(LivingEntity defender, DamageSource source, boolean perfect) {
        if (!(source.getDirectEntity() instanceof LivingEntity attacker) || !blades(attacker, defender)) return false;
        touch(attacker, defender, perfect ? 1 : 0);
        return true;
    }

    private static int color(LivingEntity e) {
        var stack = e.getMainHandItem();
        return SaberStyle.read(stack).color(((SaberItem) stack.getItem()).design);
    }

    private static void touch(LivingEntity a, LivingEntity b, int kind) {
        ServerLevel level = (ServerLevel) b.level();
        Vec3 at = a.getEyePosition().lerp(b.getEyePosition(), .5).add(0, -.34, 0);
        Vec3 axis = a.position().subtract(b.position()).normalize();
        Fx.send(level, at, 56, FxKind.BLADE_CLASH, a.getId(), b.getId(), color(a), color(b), kind,
                at.x, at.y, at.z, axis.x, axis.y, axis.z);
        var sound = kind == 2 ? ForceSounds.BIND : kind == 1 ? ForceSounds.REPEL : ForceSounds.CONTACT;
        Fx.soundVar(level, at, sound.get(), kind == 2 ? 1.24f : .96f, 1);
    }

    private SaberClash() {}
}

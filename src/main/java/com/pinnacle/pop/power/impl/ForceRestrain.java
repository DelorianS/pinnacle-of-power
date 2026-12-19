package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.ForcePose;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.util.Fx;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Ground a threat without lifting it, disabling AI or overwriting any existing potion effects. */
public final class ForceRestrain extends Power {
    private static final int REACH = 18;
    private static final AttributeModifier ROOT = new AttributeModifier(
            UUID.fromString("94f84221-71d8-4084-aac4-2138233fafa1"), "Force Restrain", -1,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private record Bind(ServerPlayer caster, ServerLevel level, long until) {}
    private final Map<LivingEntity, Bind> binds = new HashMap<>();

    public ForceRestrain() { super("force_restrain", 24, 200, 0xFFFFE292); }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        Vec3 eye = p.getEyePosition(), end = p.pick(REACH, 1, false).getLocation();
        var target = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye,end).inflate(1),
                e -> isForceThreat(p,e) && !e.isPassenger() && p.hasLineOfSight(e)
                        && p.distanceToSqr(e) <= REACH * REACH
                        && e.getBoundingBox().inflate(.28).clip(eye,end).isPresent())
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (target == null || binds.containsKey(target)) {
            p.displayClientMessage(Component.translatable("force.pinnacleofpower.restrain_aim"), true);
            return false;
        }
        int duration = 60 + 10 * (SkillTree.rank(p,this) - 1);
        if (target instanceof Player) duration /= 2;
        binds.put(target, new Bind(p,level,level.getGameTime()+duration));
        var speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(ROOT)) speed.addTransientModifier(ROOT);
        pin(target);
        if (Compat.epicFight()) ForcePose.cast(p, ForceArt.Move.AEGIS);
        Fx.send(level, target.position(), 64, FxKind.RESTRAIN, p.getId(), target.getId(), duration);
        Fx.soundVar(level, target.position(), ForceSounds.BIND.get(), .74f, 1.42f);
        if (target instanceof Player player)
            player.displayClientMessage(Component.translatable("force.pinnacleofpower.restrained"),true);
        return true;
    }

    private static void pin(LivingEntity target) {
        if (target instanceof Mob mob) mob.getNavigation().stop();
        Vec3 motion = target.getDeltaMovement();
        if (motion.horizontalDistanceSqr() > 1e-6) {
            target.setDeltaMovement(0, motion.y, 0);
            target.hurtMarked = true;
        }
    }

    // Melee is sealed, but a bound player can guard, use ranged attacks or cast a power.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void melee(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) return;
        var source = event.getSource();
        if (source.getDirectEntity() instanceof LivingEntity attacker && binds.containsKey(attacker)
                && (source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.PLAYER_ATTACK))) event.setCanceled(true);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void breakOnDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0) return;
        var bind = binds.remove(event.getEntity());
        if (bind != null) release(event.getEntity(),bind);
    }

    @SubscribeEvent public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || binds.isEmpty()) return;
        binds.entrySet().removeIf(entry -> {
            var target = entry.getKey();
            var bind = entry.getValue();
            var p = bind.caster;
            if (bind.level.getGameTime() >= bind.until || p.level() != bind.level || target.level() != bind.level
                    || !p.isAlive() || p.hasDisconnected() || p.isSpectator() || Police.detained(p)
                    || !SkillTree.isUnlocked(p,this) || !isForceThreat(p,target) || target.isPassenger()
                    || p.distanceToSqr(target) > 24*24 || !p.hasLineOfSight(target)) {
                release(target,bind);
                return true;
            }
            pin(target);
            return false;
        });
    }

    private static void release(LivingEntity target, Bind bind) {
        unpin(target);
        if (target.level() != bind.level) return;
        Fx.send(bind.level, target.position(), 64, FxKind.RESTRAIN, bind.caster.getId(), target.getId(), 0);
        Fx.soundVar(bind.level, target.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .74f, 1.18f);
    }

    private static void unpin(LivingEntity target) {
        var speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(ROOT);
    }

    @SubscribeEvent public void stopped(ServerStoppedEvent event) {
        binds.keySet().forEach(ForceRestrain::unpin);
        binds.clear();
    }
}

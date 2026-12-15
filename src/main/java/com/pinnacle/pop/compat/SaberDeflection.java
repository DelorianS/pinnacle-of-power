package com.pinnacle.pop.compat;

import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import yesman.epicfight.api.data.reloader.SkillManager;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.skill.SkillDataKeys;
import yesman.epicfight.skill.guard.ParryingSkill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.entity.eventlistener.TakeDamageEvent;

final class SaberDeflection {
    private SaberDeflection() {}

    // Intercept before vanilla bounces arrows, shatters potions or detonates fireballs.
    static void impact(ProjectileImpactEvent event) {
        if (event.getImpactResult() != ProjectileImpactEvent.ImpactResult.DEFAULT
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player)
                || !SaberItem.lit(player.getMainHandItem()) || !(player.getMainHandItem().getItem() instanceof SaberItem saber)) return;
        Projectile shot = event.getProjectile();
        if (!(shot instanceof Arrow || shot instanceof SpectralArrow || shot instanceof Fireball
                || shot instanceof WitherSkull || shot instanceof ThrownPotion || shot instanceof Snowball
                || shot instanceof LlamaSpit || shot instanceof com.pinnacle.pop.entity.PlasmaBolt)) return;
        if (!(shot.getOwner() instanceof LivingEntity shooter) || !shooter.isAlive() || shooter == player
                || player.isAlliedTo(shooter) || shooter instanceof Player other && !player.canHarmPlayer(other)) return;

        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch == null || !(patch.getHoldingSkill() instanceof ParryingSkill parry)) return;
        var slot = patch.getSkill(parry);
        if (slot == null || !slot.isActivated()) return;
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1);
        if (shot.position().subtract(player.position()).dot(forward) <= 0) return;

        // A late guard must run through normal damage processing exactly once. Read the
        // active datapack window before invoking Epic Fight's stateful guard method.
        int start = slot.getDataManager().getDataValue(SkillDataKeys.LAST_ACTIVE.get());
        if (start <= 0 || start > player.tickCount || player.tickCount - start >= window(parry)) return;
        var level = player.serverLevel();
        var source = shot instanceof AbstractArrow arrow ? level.damageSources().arrow(arrow, shooter)
                : level.damageSources().thrown(shot, shooter);
        var attack = new TakeDamageEvent.Attack(patch, source, 1f);
        parry.guard(slot, patch.getHoldingItemCapability(InteractionHand.MAIN_HAND), attack, .25f, .5f, false);
        if (!attack.isParried() || attack.getResult() != AttackResult.ResultType.BLOCKED) return;

        // Relaunch from contact on a fresh tick. The incoming tick still holds its old
        // collision segment, which would otherwise skip close targets on the way back.
        event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
        // Some projectile ray traces only supply the entity's feet as the hit point.
        Vec3 contact = player.getBoundingBox().inflate(.3)
                .clip(shot.position(), shot.position().add(shot.getDeltaMovement())).orElse(hit.getLocation());
        Vec3 direction = launch(player, shooter, shot, contact);
        shot.discard();
        Fx.send(level, contact, 48, FxKind.SABER_GUARD, saber.design.ordinal(),
                contact.x, contact.y, contact.z, direction.x, direction.y, direction.z, 2,
                SaberStyle.read(player.getMainHandItem()).packed(), player.getId());
        Fx.soundVar(level, contact, Sabers.RICOCHET.get(), 1.05f, saber.design.pitch);
        SaberCombat.parry(player, saber);
    }

    private static int window(ParryingSkill skill) {
        for (var tag : SkillManager.getSkillParams()) {
            if (skill.getRegistryName().toString().equals(tag.getString("id"))) {
                int ticks = tag.getInt("parry_window");
                if (ticks > 0) return ticks;
            }
        }
        return 8; // Epic Fight 20.15 fallback
    }

    private static Vec3 launch(ServerPlayer player, LivingEntity shooter, Projectile shot, Vec3 contact) {
        double speed = Mth.clamp(shot.getDeltaMovement().length() * 1.35, 2.4, 3.7);
        Vec3 target = shooter.getBoundingBox().getCenter().subtract(contact);
        double ticks = target.length() / speed;
        double gravity = shot.isNoGravity() || shot instanceof AbstractHurtingProjectile ? 0
                : shot instanceof Snowball || shot instanceof LlamaSpit ? .03 : .05;
        Vec3 aim = target.add(shooter.getDeltaMovement().multiply(1, 0, 1).scale(Math.min(8, ticks)))
                .add(0, gravity * ticks * Math.max(0, ticks - 1) / 2, 0).normalize();

        if (!(shot.getType().create(player.serverLevel()) instanceof Projectile returned)) return aim;
        CompoundTag data = shot.saveWithoutId(new CompoundTag());
        data.remove("UUID");
        data.remove("Owner");
        data.remove("LeftOwner");
        returned.load(data);
        returned.setOwner(player);
        if (returned instanceof AbstractArrow arrow) arrow.pickup = ((AbstractArrow) shot).pickup;
        returned.setPos(contact);
        returned.shoot(aim.x, aim.y, aim.z, (float) speed, 0);
        if (returned instanceof AbstractHurtingProjectile fire) {
            fire.xPower = aim.x * .1;
            fire.yPower = aim.y * .1;
            fire.zPower = aim.z * .1;
        }
        player.serverLevel().addFreshEntity(returned);
        return aim;
    }
}

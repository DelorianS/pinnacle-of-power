package com.pinnacle.pop.entity;

import com.pinnacle.pop.item.JetpackItem;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dorsal concussion missile launched from a Mandalorian jetpack. Flies fast and flat, leaves a fiery smoke
 * trail, and detonates cleanly with concussion damage and knockback without destroying builds.
 */
public final class JetpackMissile extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(
            JetpackMissile.class, EntityDataSerializers.INT);

    public JetpackMissile(EntityType<? extends JetpackMissile> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static JetpackMissile fire(LivingEntity owner, JetpackItem.Variant variant) {
        ServerLevel level = (ServerLevel) owner.level();
        JetpackMissile missile = new JetpackMissile(ModEntities.JETPACK_MISSILE.get(), level);
        missile.setOwner(owner);
        missile.entityData.set(VARIANT, variant.ordinal());
        Vec3 look = owner.getLookAngle().normalize();
        Vec3 start = owner.getEyePosition().add(look.scale(0.65)).add(0, 0.25, 0);
        missile.setPos(start);
        missile.shoot(look.x, look.y, look.z, 1.85f, 0.02f);
        level.addFreshEntity(missile);
        level.playSound(null, start.x, start.y, start.z, Arsenal.JETPACK_MISSILE.get(), SoundSource.PLAYERS, 1.15f, 1.0f);
        return missile;
    }

    public JetpackItem.Variant variant() {
        return JetpackItem.Variant.byOrdinal(entityData.get(VARIANT));
    }

    @Override protected void defineSynchedData() {
        entityData.define(VARIANT, 0);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", variant().ordinal());
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(VARIANT, tag.getInt("Variant"));
    }

    @Override public void tick() {
        super.tick();
        if (tickCount > 80) {
            if (!level().isClientSide) discard();
            return;
        }
        Vec3 v = getDeltaMovement();
        double spd = v.length();
        if (spd > 0.05 && spd < 2.10) {
            setDeltaMovement(v.scale(1.03));
        }
        if (level().isClientSide) {
            Vec3 tail = position().subtract(v.normalize().scale(0.35));
            level().addParticle(ParticleTypes.FLAME, tail.x, tail.y, tail.z, -v.x * 0.15, -v.y * 0.15, -v.z * 0.15);
            level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, tail.x, tail.y, tail.z, 0, 0.02, 0);
            if (tickCount % 2 == 0) {
                level().addParticle(ParticleTypes.END_ROD, tail.x, tail.y, tail.z, 0, 0, 0);
            }
        }
    }

    @Override protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && target != owner
                && (owner == null || !owner.isAlliedTo(target))
                && !(owner instanceof Player a && target instanceof Player b && !a.canHarmPlayer(b));
    }

    @Override protected void onHit(HitResult result) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        JetpackItem.Variant v = variant();
        Vec3 at = result.getLocation();

        Entity directTarget = null;
        if (result instanceof EntityHitResult ehr) {
            directTarget = ehr.getEntity();
            directTarget.hurt(damageSources().explosion(this, getOwner()), v.missileDamage);
        }

        // Concussion blast radius without terrain destruction
        double rad = v.missileRadius;
        AABB box = new AABB(at.x - rad, at.y - rad, at.z - rad, at.x + rad, at.y + rad, at.z + rad);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (target == directTarget || !canHitEntity(target)) continue;
            double dist = target.position().add(0, target.getBbHeight() * 0.5, 0).distanceTo(at);
            if (dist > rad) continue;
            double factor = Math.max(0.35, 1.0 - dist / rad);
            float splashDmg = (float) (v.missileDamage * 0.85 * factor);
            target.hurt(damageSources().explosion(this, getOwner()), splashDmg);
            Vec3 push = target.position().subtract(at);
            if (push.lengthSqr() < 1e-4) push = new Vec3(0, 1, 0);
            push = new Vec3(push.x, Math.max(0.45, push.y + 0.45), push.z).normalize().scale(0.9 + 0.6 * factor);
            target.setDeltaMovement(target.getDeltaMovement().add(push));
            target.hurtMarked = true;
        }

        level.playSound(null, at.x, at.y, at.z, Arsenal.JETPACK_EXPLODE.get(), SoundSource.PLAYERS, 2.0f, 0.96f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 32, 0.8, 0.6, 0.8, 0.14);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 22, 0.9, 0.6, 0.9, 0.08);
        discard();
    }

    @Override public boolean isPickable() { return false; }
}

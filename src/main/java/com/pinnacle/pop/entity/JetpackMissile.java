package com.pinnacle.pop.entity;

import com.pinnacle.pop.item.JetpackItem;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Two-stage dorsal concussion missile launched from a Mandalorian jetpack. Stage 0 pops clear
 * of the dorsal launch tube while stabilizing fins deploy; Stage 1 ignites the main thruster
 * motor, steers onto the owner's aimed target point, and detonates with non-destructive concussion force.
 */
public final class JetpackMissile extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(
            JetpackMissile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(
            JetpackMissile.class, EntityDataSerializers.INT);

    private Vec3 targetPoint;

    public JetpackMissile(EntityType<? extends JetpackMissile> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static JetpackMissile fire(LivingEntity owner, JetpackItem.Variant variant) {
        ServerLevel level = (ServerLevel) owner.level();
        JetpackMissile missile = new JetpackMissile(ModEntities.JETPACK_MISSILE.get(), level);
        missile.setOwner(owner);
        missile.entityData.set(VARIANT, variant.ordinal());
        missile.entityData.set(STAGE, 0);

        Vec3 look = owner.getLookAngle().normalize();
        Vec3 eye = owner.getEyePosition();
        missile.targetPoint = resolveAimPoint(level, owner, eye, look, 48.0);

        Vec3 start = eye.add(look.scale(0.35)).add(0, 0.28, 0);
        missile.setPos(start);
        Vec3 ejectDir = look.add(0, 0.04, 0).normalize();
        missile.shoot(ejectDir.x, ejectDir.y, ejectDir.z, 0.80f, 0.01f);
        level.addFreshEntity(missile);

        level.playSound(null, start.x, start.y, start.z, Arsenal.JETPACK_MISSILE.get(), SoundSource.PLAYERS, 1.15f, 1.0f);
        Fx.send(level, start, 80, FxKind.JETPACK_MISSILE_LAUNCH,
                owner.getId(), start.x, start.y, start.z, ejectDir.x, ejectDir.y, ejectDir.z, 0);
        return missile;
    }

    private static Vec3 resolveAimPoint(ServerLevel level, LivingEntity owner, Vec3 eye, Vec3 look, double range) {
        Vec3 end = eye.add(look.scale(range));
        HitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        double maxDistSqr = blockHit.getType() != HitResult.Type.MISS
                ? blockHit.getLocation().distanceToSqr(eye)
                : range * range;
        Vec3 searchEnd = eye.add(look.scale(Math.sqrt(maxDistSqr)));
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level,
                owner,
                eye,
                searchEnd,
                owner.getBoundingBox().expandTowards(look.scale(range)).inflate(1.25),
                e -> e instanceof LivingEntity && e.isPickable() && e != owner && !owner.isAlliedTo(e),
                0.35f
        );
        if (entityHit != null && entityHit.getLocation().distanceToSqr(eye) <= maxDistSqr) {
            return entityHit.getEntity().getBoundingBox().getCenter();
        }
        return blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : eye.add(look.scale(36.0));
    }

    public JetpackItem.Variant variant() {
        return JetpackItem.Variant.byOrdinal(entityData.get(VARIANT));
    }

    public int stage() {
        return entityData.get(STAGE);
    }

    public float finDeploy(float partialTicks) {
        return Mth.clamp((tickCount + partialTicks) / 4.0f, 0f, 1f);
    }

    @Override protected void defineSynchedData() {
        entityData.define(VARIANT, 0);
        entityData.define(STAGE, 0);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", variant().ordinal());
        tag.putInt("Stage", stage());
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(VARIANT, tag.getInt("Variant"));
        entityData.set(STAGE, tag.getInt("Stage"));
    }

    @Override public void tick() {
        super.tick();
        if (tickCount > 80) {
            if (!level().isClientSide) discard();
            return;
        }

        if (!level().isClientSide && level() instanceof ServerLevel sLevel) {
            if (tickCount == 4 && stage() == 0) {
                entityData.set(STAGE, 1);
                Vec3 pos = position();
                Vec3 dir = getDeltaMovement().lengthSqr() > 1e-6 ? getDeltaMovement().normalize() : new Vec3(0, 0, 1);
                if (targetPoint != null && pos.distanceToSqr(targetPoint) > 1.5) {
                    dir = targetPoint.subtract(pos).normalize();
                }
                setDeltaMovement(dir.scale(1.45));
                hurtMarked = true;
                Entity owner = getOwner();
                int ownerId = owner != null ? owner.getId() : -1;
                sLevel.playSound(null, pos.x, pos.y, pos.z, Arsenal.JETPACK_IGNITE.get(), SoundSource.PLAYERS, 0.95f, 1.28f);
                Fx.send(sLevel, pos, 96, FxKind.JETPACK_MISSILE_LAUNCH,
                        ownerId, pos.x, pos.y, pos.z, dir.x, dir.y, dir.z, 1);
            } else if (stage() == 1) {
                Vec3 v = getDeltaMovement();
                double spd = v.length();
                if (spd > 0.05) {
                    Vec3 dir = v.scale(1.0 / spd);
                    if (tickCount <= 10 && targetPoint != null && position().distanceToSqr(targetPoint) > 2.25) {
                        Vec3 toTarget = targetPoint.subtract(position()).normalize();
                        if (dir.dot(toTarget) > 0.4) {
                            dir = dir.scale(0.65).add(toTarget.scale(0.35)).normalize();
                        }
                    }
                    double nextSpd = Math.min(2.35, spd * 1.10);
                    setDeltaMovement(dir.scale(nextSpd));
                }
            }
        } else if (level().isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.pinnacle.pop.client.fx.JetpackFx.trail(this));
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
        Fx.send(level, at, 110, FxKind.JETPACK_MISSILE_IMPACT, at.x, at.y, at.z, v.missileRadius, v.ordinal());
        discard();
    }

    @Override public boolean isPickable() { return false; }
}

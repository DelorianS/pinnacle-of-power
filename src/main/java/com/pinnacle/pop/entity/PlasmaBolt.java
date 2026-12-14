package com.pinnacle.pop.entity;

import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class PlasmaBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(PlasmaBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(PlasmaBolt.class, EntityDataSerializers.FLOAT);
    public static final int AMBER = 0xFF792A, ICE = 0x43E7FF, SCARLET = 0xFF3048;

    public PlasmaBolt(EntityType<? extends PlasmaBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static PlasmaBolt fire(LivingEntity owner, Vec3 aim, float power) {
        ServerLevel level = (ServerLevel) owner.level();
        PlasmaBolt bolt = new PlasmaBolt(ModEntities.BOLT.get(), level);
        boolean npc = !(owner instanceof Player);
        bolt.setOwner(owner);
        bolt.entityData.set(POWER, power);
        bolt.entityData.set(COLOR, npc ? SCARLET : power > 0 ? ICE : AMBER);
        Vec3 start = owner.getEyePosition().add(0, -.14, 0);
        bolt.setPos(start);
        bolt.shoot(aim.x, aim.y, aim.z, npc ? 1.24f : 2.25f + power * .9f, npc ? .65f : .08f);
        level.addFreshEntity(bolt);
        Fx.soundVar(level, start, power > 0 ? Arsenal.LANCE.get() : Arsenal.PULSE.get(), .95f,
                npc ? .8f : 1.06f - power * .29f);
        Fx.send(level, start, 64, FxKind.PLASMA, start.x, start.y, start.z, aim.x, aim.y, aim.z,
                bolt.color(), power, owner.getId());
        return bolt;
    }

    public int color() { return entityData.get(COLOR); }
    public float power() { return entityData.get(POWER); }

    @Override protected void defineSynchedData() {
        entityData.define(COLOR, AMBER);
        entityData.define(POWER, 0f);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Spectrum", color());
        tag.putFloat("Plasma", power());
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(COLOR, tag.getInt("Spectrum"));
        entityData.set(POWER, tag.getFloat("Plasma"));
    }

    @Override protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && target != owner && (owner == null || !owner.isAlliedTo(target))
                && !(owner instanceof Player a && target instanceof Player b && !a.canHarmPlayer(b));
    }

    @Override protected void onHit(HitResult result) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        Vec3 at = result.getLocation();
        Vec3 dir = getDeltaMovement().normalize();
        if (result instanceof EntityHitResult hit) {
            var victim = hit.getEntity();
            float damage = color() == SCARLET ? (getOwner() instanceof Player ? 15 : 6)
                    : power() > 0 ? 8 + power() * 21 : 9;
            if (victim.hurt(damageSources().thrown(this, getOwner()), damage) && power() > .75) {
                victim.push(dir.x * .84, .23, dir.z * .84);
                victim.hurtMarked = true;
            }
        } else if (result instanceof BlockHitResult block) {
            dir = Vec3.atLowerCornerOf(block.getDirection().getNormal()).reverse();
        }
        Fx.send(level, at, 56, FxKind.PLASMA, at.x, at.y, at.z, dir.x, dir.y, dir.z, color(), power(), -1);
        Fx.soundVar(level, at, Arsenal.BURST.get(), .65f + power() * .32f, 1.17f - .4f * power());
        discard();
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide && !isRemoved()) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.pinnacle.pop.client.BoltRenderer.trail(this));
        }
        if (tickCount > 50) discard();
    }
}

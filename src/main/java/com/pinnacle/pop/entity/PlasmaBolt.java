package com.pinnacle.pop.entity;

import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.law.Constable;
import com.pinnacle.pop.bounty.Assassin;
import net.minecraft.server.level.ServerPlayer;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.fleet.GroundBattle;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class PlasmaBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(PlasmaBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(PlasmaBolt.class, EntityDataSerializers.FLOAT);
    public static final int RED = 0xFF101C, GREEN = 0x18FF54, SCARLET = 0xFF3048;

    private float customDamage = -1f, customKnockback = 0f;

    public PlasmaBolt(EntityType<? extends PlasmaBolt> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static PlasmaBolt fire(LivingEntity owner, Vec3 aim, float power) {
        boolean npc = !(owner instanceof Player);
        return fire(owner, aim, power,
                npc ? SCARLET : power > 0 ? GREEN : RED,
                -1f,
                npc ? 1.24f : 2.25f + power * .9f,
                npc ? .65f : .08f,
                power > 0 ? Arsenal.LANCE.get() : Arsenal.PULSE.get(),
                0f);
    }

    public static PlasmaBolt fire(LivingEntity owner, Vec3 aim, float power, int color, float damage,
                                  float speed, float spread, SoundEvent shotSound, float knockback) {
        return fire(owner, aim, power, color, damage, speed, spread, shotSound, knockback, 0, 1.0f);
    }

    public static PlasmaBolt fire(LivingEntity owner, Vec3 aim, float power, int color, float damage,
                                  float speed, float spread, SoundEvent shotSound, float knockback,
                                  int handSide, float pitchBias) {
        ServerLevel level = (ServerLevel) owner.level();
        PlasmaBolt bolt = new PlasmaBolt(ModEntities.BOLT.get(), level);
        boolean npc = !(owner instanceof Player);
        bolt.setOwner(owner);
        if (owner instanceof com.pinnacle.pop.bounty.BountyActor) bolt.getPersistentData().putBoolean("MarkShot",true);
        if (owner instanceof Assassin) bolt.getPersistentData().putBoolean("HunterShot",true);
        if (owner instanceof Constable) bolt.getPersistentData().putBoolean("WatchStun",true);
        bolt.customDamage = damage;
        bolt.customKnockback = knockback;
        bolt.entityData.set(POWER, power);
        bolt.entityData.set(COLOR, color);
        Vec3 start = owner.getEyePosition().add(0, -.14, 0);
        if (handSide != 0) {
            Vec3 right = aim.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 1.0E-4) right = new Vec3(1, 0, 0);
            start = start.add(right.normalize().scale(handSide * 0.28));
        }
        bolt.setPos(start);
        bolt.shoot(aim.x, aim.y, aim.z, speed, spread);
        level.addFreshEntity(bolt);
        Fx.soundVar(level, start, shotSound, .95f, pitchBias * (npc ? .8f : 1.04f - power * .22f));
        Fx.send(level, start, 64, FxKind.PLASMA, start.x, start.y, start.z, aim.x, aim.y, aim.z,
                bolt.color(), power, owner.getId(), handSide);
        return bolt;
    }

    public int color() { return entityData.get(COLOR); }
    public float power() { return entityData.get(POWER); }

    @Override protected void defineSynchedData() {
        entityData.define(COLOR, RED);
        entityData.define(POWER, 0f);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Spectrum", color());
        tag.putFloat("Plasma", power());
        if (customDamage > 0) tag.putFloat("CustomDmg", customDamage);
        if (customKnockback > 0) tag.putFloat("CustomKb", customKnockback);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(COLOR, tag.getInt("Spectrum"));
        entityData.set(POWER, tag.getFloat("Plasma"));
        customDamage = tag.contains("CustomDmg") ? tag.getFloat("CustomDmg") : -1f;
        customKnockback = tag.getFloat("CustomKb");
    }

    @Override protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        if (getPersistentData().getBoolean("HunterShot")) {
            return super.canHitEntity(target) && (owner instanceof Assassin hunter && hunter.getTarget()==target
                    || owner instanceof Player && target instanceof Assassin);
        }
        if (getPersistentData().getBoolean("MarkShot")) {
            return super.canHitEntity(target) && (owner instanceof com.pinnacle.pop.bounty.BountyActor actor
                    && target instanceof Player p && actor.ownedBy(p) || owner instanceof Player hunter
                    && target instanceof com.pinnacle.pop.bounty.BountyActor mark && mark.ownedBy(hunter));
        }
        if (getPersistentData().getBoolean("WatchStun")) {
            // Even if the shooter unloads or a saber reflects the bolt, it cannot hit a bystander.
            return super.canHitEntity(target) && (owner instanceof Constable guard && target instanceof ServerPlayer p && guard.canStun(p)
                    || owner instanceof Player && target instanceof Constable);
        }
        if(owner instanceof FieldClone && (!(target instanceof BattleDroid)
                || !target.getPersistentData().getBoolean(GroundBattle.UNIT))) return false;
        return super.canHitEntity(target) && target != owner && (owner == null || !owner.isAlliedTo(target))
                && !(owner instanceof Player a && target instanceof Player b && !a.canHarmPlayer(b));
    }

    public void armRicochet() { getPersistentData().putBoolean("LastWord",true); }

    // Only from the struck face, never through the wall. The new bolt still has normal entity collisions.
    boolean bankShot(ServerLevel world,BlockHitResult wall) {
        if (!getPersistentData().getBoolean("LastWord") || !(getOwner() instanceof ServerPlayer shooter)) return false;
        getPersistentData().remove("LastWord");
        Vec3 start=wall.getLocation().add(Vec3.atLowerCornerOf(wall.getDirection().getNormal()).scale(.17));
        var target=com.pinnacle.pop.relic.RelicArts.nearest(world,shooter,start,9);
        if (target==null) return false;
        var next=new PlasmaBolt(ModEntities.BOLT.get(),world);
        next.setOwner(shooter);
        next.setPos(start);
        next.customDamage=customDamage;
        next.customKnockback=customKnockback;
        next.entityData.set(COLOR,color());
        Vec3 aim=target.getBoundingBox().getCenter().subtract(start).normalize();
        next.shoot(aim.x,aim.y,aim.z,3,0);
        if (!world.addFreshEntity(next)) return false;
        world.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,start.x,start.y,start.z,18,.08,.08,.08,.19);
        Fx.soundVar(world,start,net.minecraft.sounds.SoundEvents.TRIDENT_HIT_GROUND,.9f,1.8f);
        return true;
    }

    @Override protected void onHit(HitResult result) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        Vec3 at = result.getLocation();
        Vec3 dir = getDeltaMovement().normalize();
        if (result instanceof EntityHitResult hit) {
            var victim = hit.getEntity();
            float damage = customDamage > 0 ? customDamage
                    : color() == SCARLET ? (getOwner() instanceof Player ? 15 : 6)
                    : power() > 0 ? 8 + power() * 21 : 9;
            float push = customDamage > 0 ? customKnockback : (power() > .75 ? .84f : 0f);
            if (getPersistentData().getBoolean("VenomDart") && getOwner() instanceof Assassin hunter
                    && victim instanceof ServerPlayer mark) {
                if (mark.hurt(damageSources().thrown(this,hunter),damage)) hunter.dartHit(mark);
            } else if (getPersistentData().getBoolean("WatchStun")) {
                if (getOwner() instanceof Constable guard && victim instanceof ServerPlayer p)
                    guard.hit(p);
                else if (getOwner() instanceof Player && victim instanceof Constable)
                    victim.hurt(damageSources().thrown(this,getOwner()),6);
            } else if (victim.hurt(damageSources().thrown(this, getOwner()), damage) && push > 0) {
                victim.push(dir.x * push, .16 + push * .08, dir.z * push);
                victim.hurtMarked = true;
            }
        } else if (result instanceof BlockHitResult block) {
            bankShot(level,block);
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

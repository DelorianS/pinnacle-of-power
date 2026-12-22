package com.pinnacle.pop.entity;

import com.pinnacle.pop.compat.AdAstraCompat;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.power.impl.ForceSling;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;

/**
 * Trade Federation Droideka (Destroyer Droid): curls into a fast rolling bronze wheel while moving,
 * unfolds onto its tripod to raise a personal spherical deflector shield and unleash rapid alternating
 * twin red laser bolts. While shielded, all melee and blaster/projectile attacks are completely blocked;
 * the shield only drops when moving/rolling or disrupted by the Force.
 */
public final class Droideka extends Monster implements GeoEntity {
    public static final int DEPLOY_TICKS = 14;
    private static final RawAnimation DEPLOYED_ANIM = RawAnimation.begin().thenLoop("animation.droideka.deployed");
    private static final RawAnimation LOCK_ANIM = RawAnimation.begin().thenLoop("animation.droideka.lock");
    private static final RawAnimation ROLL_ANIM = RawAnimation.begin().thenLoop("animation.droideka.roll");

    private static final EntityDataAccessor<Boolean> ROLLING = SynchedEntityData.defineId(Droideka.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHIELD_UP = SynchedEntityData.defineId(Droideka.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SHIELD_HIT_TICK = SynchedEntityData.defineId(Droideka.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIRE_TICK = SynchedEntityData.defineId(Droideka.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIRE_SIDE = SynchedEntityData.defineId(Droideka.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private int deployTicks = DEPLOY_TICKS;
    private int shieldDisruptTicks;
    private int nextSide = 1;

    // Client-side smoothed animation fields
    public float clientWheelAngle, prevClientWheelAngle;
    public float clientShieldAlpha, prevClientShieldAlpha;

    public Droideka(EntityType<? extends Droideka> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 36.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.65);
    }

    public static boolean canSpawn(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        if (AdAstraCompat.offWorld(level.getLevel())) {
            return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
        }
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLLING, false);
        entityData.define(SHIELD_UP, false);
        entityData.define(SHIELD_HIT_TICK, -100);
        entityData.define(FIRE_TICK, -100);
        entityData.define(FIRE_SIDE, 1);
    }

    public boolean isRolling() { return entityData.get(ROLLING); }
    public boolean isShieldUp() { return entityData.get(SHIELD_UP); }
    public int shieldHitTick() { return entityData.get(SHIELD_HIT_TICK); }
    public int fireTick() { return entityData.get(FIRE_TICK); }
    public int fireSide() { return entityData.get(FIRE_SIDE); }
    public int shieldDisruptTicks() { return shieldDisruptTicks; }

    public void setRolling(boolean rolling) {
        if (isRolling() != rolling) {
            entityData.set(ROLLING, rolling);
            if (rolling) {
                deployTicks = 0;
                setShieldUp(false);
            }
        }
    }

    private void setShieldUp(boolean up) {
        boolean prev = isShieldUp();
        if (prev != up) {
            entityData.set(SHIELD_UP, up);
            if (up && !level().isClientSide) {
                playSound(Arsenal.SHIELD.get(), 0.72f, 1.18f);
            }
        }
    }

    /** Immediately collapses the personal deflector shield (called on any Force power hit/push/pull/choke/crush). */
    public void disruptShield(int lockoutTicks) {
        boolean wasUp = isShieldUp();
        shieldDisruptTicks = Math.max(shieldDisruptTicks, lockoutTicks);
        setShieldUp(false);
        if (wasUp && level() instanceof ServerLevel sLevel) {
            Vec3 center = position().add(0, 1.05, 0);
            sLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 26, 0.75, 0.75, 0.75, 0.35);
            sLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 12, 0.65, 0.65, 0.65, 0.08);
            playSound(SoundEvents.GLASS_BREAK, 0.9f, 1.45f);
            playSound(Arsenal.SHIELD.get(), 0.85f, 0.58f);
        }
    }

    public static boolean isForceDamage(DamageSource source) {
        return source.is(DamageTypes.INDIRECT_MAGIC)
                || source.is(DamageTypes.MAGIC)
                || source.is(ForceSling.DAMAGE);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new DestroyerCombatGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.15));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new HurtByTargetGoal(this, Droideka.class, BattleDroid.class).setAlertOthers(Droideka.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, FieldClone.class, true));
    }

    @Override public boolean canBreatheUnderwater() { return true; }

    @Override public boolean canBeAffected(MobEffectInstance effect) {
        var type = effect.getEffect();
        return type != MobEffects.POISON && type != MobEffects.REGENERATION && type != MobEffects.WITHER
                && type != MobEffects.HUNGER && type != MobEffects.CONFUSION && super.canBeAffected(effect);
    }

    @Override public void aiStep() {
        super.aiStep();
        double horizSpeed = getDeltaMovement().horizontalDistance();
        boolean moving = !navigation.isDone() || horizSpeed > 0.08;

        if (!level().isClientSide) {
            if (shieldDisruptTicks > 0) shieldDisruptTicks--;

            // When strolling or moving without combat target, curl into rolling wheel mode
            if (getTarget() == null) {
                setRolling(moving);
            }

            if (isRolling() || moving) {
                // Shield ALWAYS goes down whenever the Droideka is moving or rolling
                if (isRolling()) deployTicks = 0;
                setShieldUp(false);
            } else {
                if (deployTicks < DEPLOY_TICKS) deployTicks++;
                boolean wantShield = deployTicks >= DEPLOY_TICKS && shieldDisruptTicks <= 0
                        && (getTarget() != null || isAggressive());
                setShieldUp(wantShield);
            }

            if (isRolling() && onGround() && horizSpeed > 0.06 && tickCount % 4 == 0 && level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.12, getZ(), 1, 0.18, 0.04, 0.18, 0.01);
            }
            if (level() instanceof ServerLevel sl && isAlive() && getHealth() < getMaxHealth() * 0.35f && random.nextInt(14) == 0) {
                Vec3 at = getEyePosition();
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.16, 0.16, 0.16, 0.22);
            }
        } else {
            prevClientWheelAngle = clientWheelAngle;
            prevClientShieldAlpha = clientShieldAlpha;
            if (isRolling()) {
                double dx = getX() - xo;
                double dz = getZ() - zo;
                float dist = (float) Math.hypot(dx, dz);
                clientWheelAngle += Math.max(dist * 2.1f, 0.28f);
            } else {
                clientWheelAngle = 0f;
            }
            clientShieldAlpha = Mth.approach(clientShieldAlpha, isShieldUp() ? 1f : 0f, isShieldUp() ? 0.16f : 0.24f);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }

        if (isForceDamage(source)) {
            // Force attacks break the deflector shield and pass right through!
            if (isShieldUp()) {
                disruptShield(120);
            }
            return applyDroidDamage(source, amount);
        }

        if (isShieldUp()) {
            // Deflector shield completely blocks all melee, lightsaber, blaster, and projectile damage!
            entityData.set(SHIELD_HIT_TICK, tickCount);
            if (level() instanceof ServerLevel sLevel) {
                Vec3 hitPos = source.getSourcePosition() != null
                        ? position().add(0, 1.05, 0).add(source.getSourcePosition().subtract(position().add(0, 1.05, 0)).normalize().scale(1.15))
                        : position().add(0, 1.05, 0);
                sLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, hitPos.x, hitPos.y, hitPos.z, 10, 0.22, 0.22, 0.22, 0.25);
                sLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hitPos.x, hitPos.y, hitPos.z, 4, 0.15, 0.15, 0.15, 0.04);
                playSound(Arsenal.SHIELD.get(), 0.70f, 1.50f + random.nextFloat() * 0.20f);
            }
            return false;
        }

        return applyDroidDamage(source, amount);
    }

    private boolean applyDroidDamage(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && level() instanceof ServerLevel sLevel) {
            Vec3 at = getBoundingBox().getCenter().add(0, 0.25, 0);
            sLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.22, 0.30, 0.22, 0.35);
            if (getHealth() <= 0) {
                sLevel.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 0.30, 0.45, 0.30, 0.04);
                playSound(SoundEvents.ITEM_BREAK, 1.0f, 0.55f);
            }
        }
        return hit;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Rolling", isRolling());
        tag.putInt("ShieldDisrupt", shieldDisruptTicks);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setRolling(tag.getBoolean("Rolling"));
        shieldDisruptTicks = tag.getInt("ShieldDisrupt");
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
    @Override public float getVoicePitch() { return 0.92f + (random.nextFloat() - 0.5f) * 0.14f; }
    @Override protected float getSoundVolume() { return 0.72f; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        if (isRolling()) {
            playSound(SoundEvents.MINECART_RIDING, 0.22f, 1.45f);
        } else {
            playSound(SoundEvents.CHAIN_STEP, 0.38f, 1.35f);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "state", 6, state ->
                state.setAndContinue(isRolling() ? ROLL_ANIM : isAggressive() ? LOCK_ANIM : DEPLOYED_ANIM)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    /**
     * Droideka AI: rolls quickly into optimal combat range (5–15 blocks with LOS), deploys tripod,
     * activates spherical deflector shield, and fires rapid alternating twin red laser volleys.
     */
    private final class DestroyerCombatGoal extends Goal {
        private int burstLeft;
        private int fireTimer;
        private int losLostTicks;

        DestroyerCombatGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && canAttack(getTarget()); }
        @Override public boolean canContinueToUse() { return canUse(); }

        @Override public void start() {
            setAggressive(true);
            burstLeft = 4;
            fireTimer = 14;
            losLostTicks = 0;
        }

        @Override public void stop() {
            setAggressive(false);
            navigation.stop();
        }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;

            double distSqr = distanceToSqr(target);
            boolean visible = getSensing().hasLineOfSight(target);
            getLookControl().setLookAt(target, 32f, 32f);

            if (visible) losLostTicks = 0;
            else losLostTicks++;

            // Roll rapidly when target is far away (> 14b when rolling / > 19b when deployed) or hidden behind cover
            boolean wantRoll = isRolling()
                    ? (!visible || distSqr > 13.0 * 13.0)
                    : (losLostTicks > 24 || distSqr > 19.5 * 19.5);

            if (wantRoll) {
                setRolling(true);
                if (tickCount % 6 == 0) {
                    navigation.moveTo(target, 1.38);
                }
                fireTimer = Math.max(fireTimer, 10);
                return;
            }

            // Plant tripod, unfold, raise deflector shield, and unleash alternating twin laser cannons
            setRolling(false);
            navigation.stop();
            setYBodyRot(Mth.rotLerp(0.28f, yBodyRot, getYHeadRot()));

            if (deployTicks < DEPLOY_TICKS) return;
            if (--fireTimer > 0) return;

            if (level() instanceof ServerLevel) {
                int side = nextSide;
                nextSide = -nextSide;
                Vec3 toTarget = target.getBoundingBox().getCenter().subtract(position().add(0, 1.05, 0));
                if (toTarget.lengthSqr() < 1e-4) toTarget = getLookAngle();
                Vec3 aim = toTarget.normalize()
                        .add(random.triangle(0, 0.038), random.triangle(0, 0.028), random.triangle(0, 0.038))
                        .normalize();

                // Twin parallel barrels on the active arm fire together as a tight scarlet bolt pair
                PlasmaBolt.fire(Droideka.this, aim, 0f, PlasmaBolt.SCARLET, 5.5f, 1.75f, 0.14f,
                        Arsenal.PULSE.get(), 0.08f);
                entityData.set(FIRE_SIDE, side);
                entityData.set(FIRE_TICK, tickCount);
            }

            if (--burstLeft > 0) {
                fireTimer = 4; // Crisp rapid alternating left-right destroyer cadence!
            } else {
                burstLeft = 4 + random.nextInt(3);
                fireTimer = 18 + random.nextInt(10);
            }
        }
    }
}

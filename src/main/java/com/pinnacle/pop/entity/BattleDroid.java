package com.pinnacle.pop.entity;

import com.pinnacle.pop.compat.AdAstraCompat;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * B1 battle droid: a fragile, cheap ranged trooper that spawns in squads and lays down
 * inaccurate scarlet bolts. Bolts use the shared {@link PlasmaBolt}, so sabers can deflect them.
 */
public class BattleDroid extends Monster {
    public BattleDroid(EntityType<? extends BattleDroid> type, Level level) {
        super(type, level);
        xpReward = 6;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.ARMOR, 2)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.ATTACK_DAMAGE, 2)
                .add(Attributes.MOVEMENT_SPEED, .24).add(Attributes.KNOCKBACK_RESISTANCE, .1);
    }

    /** Droids spawn in darkness like other monsters, but at any light level on Ad Astra worlds. */
    public static boolean canSpawn(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        if (AdAstraCompat.offWorld(level.getLevel()))
            return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                                  SpawnGroupData data, net.minecraft.nbt.CompoundTag tag) {
        var result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        if (this instanceof SuperBattleDroid) return result;
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Arsenal.KESTREL.get()));
        setDropChance(EquipmentSlot.MAINHAND, .04f);
        return result;
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new Volley());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, BattleDroid.class).setAlertOthers(BattleDroid.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    /** Director opts in only B1s deployed for a ground incursion. */
    public void selectFieldTargets() {
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,FieldClone.class,true));
    }

    // Droids are machines: no breath, no poison, no healing potions.
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        var type = effect.getEffect();
        return type != MobEffects.POISON && type != MobEffects.REGENERATION && type != MobEffects.WITHER
                && type != MobEffects.HUNGER && type != MobEffects.CONFUSION && super.canBeAffected(effect);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && level() instanceof ServerLevel level) {
            Vec3 at = getBoundingBox().getCenter().add(0, .35, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 7, .18, .3, .18, .35);
            if (getHealth() <= 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 6, .2, .4, .2, .02);
                playSound(SoundEvents.ITEM_BREAK, .9f, .6f);
            }
        }
        return hit;
    }

    @Override public void aiStep() {
        super.aiStep();
        // Damaged droids crackle.
        if (level() instanceof ServerLevel level && isAlive() && getHealth() < getMaxHealth() * .35f && random.nextInt(14) == 0) {
            Vec3 at = getEyePosition();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, .12, .12, .12, .2);
        }
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
    @Override public float getVoicePitch() { return 1.75f + (random.nextFloat() - .5f) * .2f; }
    @Override protected float getSoundVolume() { return .55f; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.CHAIN_STEP, .35f, 1.5f); }

    /** Holds range, sidesteps and fires single or double bolts with a wide spread. */
    private final class Volley extends Goal {
        private int timer, shots;

        Volley() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive() && canAttack(getTarget()); }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void start() {
            setAggressive(true);
            if (BattleDroid.this instanceof SuperBattleDroid) { shots=0; timer=28; }
            else timer = 20 + random.nextInt(20);
        }
        @Override public void stop() { setAggressive(false); navigation.stop(); }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            double distance = distanceToSqr(target);
            getLookControl().setLookAt(target, 30, 30);
            boolean visible = getSensing().hasLineOfSight(target);
            if (!visible || distance > 324) {
                if (tickCount % 10 == 0) navigation.moveTo(target, 1);
                if (BattleDroid.this instanceof SuperBattleDroid) shots=0;
                timer = Math.max(timer, 12);
                return;
            }
            navigation.stop();
            setYBodyRot(getYHeadRot());
            if (BattleDroid.this instanceof SuperBattleDroid heavy) {
                if (--timer>0) return;
                heavy.discharge(target);
                if (++shots==3) { shots=0; timer=52; }
                else timer=6;
                return;
            }
            getMoveControl().strafe(distance < 36 ? -.5f : 0, (tickCount / 50) % 2 == 0 ? .4f : -.4f);
            if (--timer > 0) return;
            Vec3 aim = target.getBoundingBox().getCenter().subtract(getEyePosition().add(0, -.14, 0)).normalize()
                    .add(random.triangle(0, .07), random.triangle(0, .05), random.triangle(0, .07)).normalize();
            PlasmaBolt.fire(BattleDroid.this, aim, 0);
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if (shots == 0 && random.nextInt(3) == 0) { shots = 1; timer = 7; }
            else { shots = 0; timer = 34 + random.nextInt(22); }
        }
    }
}

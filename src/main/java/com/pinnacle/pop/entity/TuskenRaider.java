package com.pinnacle.pop.entity;

import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;

public final class TuskenRaider extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation STRIDE = RawAnimation.begin().thenLoop("stride");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int nextCry, nextAttack;

    public TuskenRaider(EntityType<? extends TuskenRaider> type, Level level) {
        super(type, level);
        xpReward = 7;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ARMOR, 3)
                .add(Attributes.MOVEMENT_SPEED, .29).add(Attributes.FOLLOW_RANGE, 22)
                .add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ATTACK_KNOCKBACK, 1);
    }

    public void guard(BlockPos home) { restrictTo(home, 28); }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasRestriction()) tag.putLong("TuskenCamp", getRestrictCenter().asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TuskenCamp")) guard(BlockPos.of(tag.getLong("TuskenCamp")));
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new StaffFight());
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .7));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<TuskenRaider>(this, "staff", 1,
                state -> state.setAndContinue(state.isMoving() ? STRIDE : IDLE))
                .triggerableAnim("rally", RawAnimation.begin().thenPlay("rally"))
                .triggerableAnim("smash", RawAnimation.begin().thenPlay("smash")));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private boolean hunting() {
        return level().isNight() && level().dimension().location().equals(com.pinnacle.pop.planet.TatooineTowns.WORLD);
    }

    private final class StaffFight extends Goal {
        private LivingEntity quarry;
        private int cry, swing;
        private Vec3 aim;

        StaffFight() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public boolean canUse() {
            return getTarget() != null && canAttack(getTarget()) && isWithinRestriction(getTarget().blockPosition());
        }
        @Override public boolean canContinueToUse() { return getTarget() == quarry && canUse(); }

        @Override public void start() {
            quarry = getTarget();
            swing = cry = 0;
            if (tickCount >= nextCry && distanceToSqr(quarry) > 16 && hasLineOfSight(quarry)) {
                cry = 22;
                nextCry = tickCount + 200;
                triggerAnim("staff", "rally");
                for (var ally : level().getEntitiesOfClass(TuskenRaider.class, getBoundingBox().inflate(hunting()?26:16))) {
                    if (ally.getTarget() == null && ally.canAttack(quarry) && ally.isWithinRestriction(quarry.blockPosition())) {
                        ally.nextCry = ally.tickCount + 200;
                        ally.setTarget(quarry);
                    }
                }
            }
        }

        @Override public void stop() {
            getNavigation().stop();
            quarry = null;
        }

        @Override public void tick() {
            if (swing == 0) getLookControl().setLookAt(quarry, 35, 30);
            if (cry > 0) {
                getNavigation().stop();
                if (cry == 19) playSound(Arsenal.TUSKEN_RALLY.get(), 1.4f, .96f + random.nextFloat()*.08f);
                cry--;
                return;
            }
            if (swing > 0) {
                if (--swing==15 && hunting() && onGround() && distanceToSqr(quarry)>5 && hasLineOfSight(quarry))
                    setDeltaMovement(aim.scale(.42).add(0,.16,0));
                if (swing == 10) impact();
                return;
            }
            if (distanceToSqr(quarry) > (hunting()?12.25:5.76) || !hasLineOfSight(quarry)) {
                if (tickCount % 5 == 0) getNavigation().moveTo(quarry, hunting()?1.28:1.1);
                return;
            }
            getNavigation().stop();
            if (tickCount >= nextAttack) {
                aim = direction();
                swing = 20;
                nextAttack = tickCount + (hunting()?24:32);
                triggerAnim("staff", "smash");
                playSound(SoundEvents.TRIDENT_THROW, .65f, .7f);
            }
        }

        private Vec3 direction() {
            return quarry.position().subtract(position()).multiply(1, 0, 1).normalize();
        }

        // Commit to the windup direction. A sidestep or a retreat can still evade the blow.
        private void impact() {
            Vec3 point = position().add(aim.scale(1.6));
            ((ServerLevel)level()).sendParticles(ParticleTypes.POOF, point.x, point.y+.25, point.z, 7, .22,.12,.22,.03);
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, .75f);
            if (distanceToSqr(quarry) <= 7.84 && aim.dot(direction()) > .5 && hasLineOfSight(quarry))
                doHurtTarget(quarry);
        }
    }
}

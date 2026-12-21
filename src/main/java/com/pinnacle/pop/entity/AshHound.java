package com.pinnacle.pop.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class AshHound extends Monster implements GeoEntity {
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation RUN=RawAnimation.begin().thenLoop("stride");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);

    public AshHound(EntityType<? extends AshHound> type,Level level) {
        super(type,level);
        xpReward=10;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,36).add(Attributes.ARMOR,5)
                .add(Attributes.MOVEMENT_SPEED,.335).add(Attributes.FOLLOW_RANGE,34)
                .add(Attributes.ATTACK_DAMAGE,8).add(Attributes.ATTACK_KNOCKBACK,.6);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new LeapAtTargetGoal(this,.42f));
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1.12,false));
        goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,.74));
        goalSelector.addGoal(4,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }

    @Override public boolean doHurtTarget(Entity victim) {
        triggerAnim("hunt","snap");
        playSound(SoundEvents.WOLF_GROWL,1,.65f);
        return super.doHurtTarget(victim);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.WOLF_GROWL; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WOLF_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WOLF_DEATH; }
    @Override public float getVoicePitch() { return .62f+random.nextFloat()*.1f; }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<AshHound>(this,"hunt",2,
                s->s.setAndContinue(s.isMoving()?RUN:IDLE))
                .triggerableAnim("snap",RawAnimation.begin().thenPlay("snap")));
    }
}

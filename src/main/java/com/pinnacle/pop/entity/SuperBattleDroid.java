package com.pinnacle.pop.entity;

import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Heavy section support. Three distinct server shots, then a long cooling window. */
public final class SuperBattleDroid extends BattleDroid implements GeoEntity {
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("animation.b2.idle");
    private static final RawAnimation BRACE=RawAnimation.begin().thenLoop("animation.b2.brace");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private static final byte DISCHARGE=75;
    private int lastShot=-100;

    public SuperBattleDroid(EntityType<? extends SuperBattleDroid> type, Level level) {
        super(type,level);
        xpReward=14;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,42).add(Attributes.ARMOR,10)
                .add(Attributes.FOLLOW_RANGE,32).add(Attributes.ATTACK_DAMAGE,5)
                .add(Attributes.MOVEMENT_SPEED,.19).add(Attributes.KNOCKBACK_RESISTANCE,.72);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"stance",7,state->
                state.setAndContinue(isAggressive() ? BRACE : IDLE)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public float getVoicePitch() { return .72f; }
    @Override protected void playStepSound(net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP,.48f,.73f);
    }

    public Vec3 muzzle(Vec3 aim) {
        Vec3 right=aim.cross(new Vec3(0,1,0)).normalize();
        Vec3 eye=getEyePosition();
        Vec3 tip=eye.add(right.scale(.74)).add(0,-.37,0).add(aim.scale(1.32));
        return level().clip(new ClipContext(eye,tip,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this))
                .getType()==HitResult.Type.MISS ? tip : eye;
    }

    void discharge(LivingEntity target) {
        Vec3 center=target.getBoundingBox().getCenter();
        Vec3 origin=muzzle(center.subtract(getEyePosition()).normalize());
        Vec3 aim=center.subtract(origin).normalize();
        PlasmaBolt.fire(this,aim,0,PlasmaBolt.SCARLET,7,1.48f,1.5f,Arsenal.PULSE.get(),.25f,0,.74f);
        level().broadcastEntityEvent(this,DISCHARGE);
    }

    @Override public void handleEntityEvent(byte id) {
        if (id==DISCHARGE) lastShot=tickCount;
        else super.handleEntityEvent(id);
    }

    public float sinceShot(float partial) { return tickCount-lastShot+partial; }
}

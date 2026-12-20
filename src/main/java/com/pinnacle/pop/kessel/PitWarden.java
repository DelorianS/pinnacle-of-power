package com.pinnacle.pop.kessel;

import com.pinnacle.pop.entity.PlasmaBolt;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Two masked sentries hold the adit. Their charge-up is audible before a deflectable shot. */
public final class PitWarden extends Monster implements GeoEntity {
    private static final RawAnimation AIM = RawAnimation.begin().thenLoop("aim");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int charge;

    public PitWarden(EntityType<? extends PitWarden> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.ARMOR, 3)
                .add(Attributes.KNOCKBACK_RESISTANCE, .6);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "watch", 2, state -> state.setAndContinue(AIM)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public boolean canChangeDimensions() { return false; }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel world) || !isAlive() || isNoAi()) return;
        var target = world.players().stream().filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                        && distanceToSqr(p) < 23*23 && PrisonBreak.escorting(p) && hasLineOfSight(p))
                .min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (target == null) { charge = 0; return; }
        lookAt(target, 28, 30);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        if (++charge == 15) playSound(SoundEvents.CROSSBOW_LOADING_END, .8f, .75f);
        if (charge >= 15 && charge % 3 == 0)
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY()+1.55, getZ(), 2, .35,.1,.35,.04);
        if (charge == 30) {
            PlasmaBolt.fire(this, target.getBoundingBox().getCenter().subtract(getEyePosition()).normalize(), 0);
            charge = -14;
        }
    }
}

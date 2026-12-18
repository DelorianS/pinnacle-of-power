package com.pinnacle.pop.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Animated Bith Cantina Band musician (Figrin D'an and the Modal Nodes).
 * Plays Kloo Horn (0), Fanfar Flute (1), or Bandfill Bass (2) on the Mos Eisley Cantina stage.
 */
public final class CantinaMusician extends PathfinderMob implements GeoEntity {
    public static final int KLOO_HORN = 0;
    public static final int FANFAR = 1;
    public static final int BANDFILL = 2;

    private static final EntityDataAccessor<Integer> INSTRUMENT =
            SynchedEntityData.defineId(CantinaMusician.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PLAYING =
            SynchedEntityData.defineId(CantinaMusician.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation ANIM_KLOO = RawAnimation.begin().thenLoop("animation.cantina_musician.play_kloo");
    private static final RawAnimation ANIM_FANFAR = RawAnimation.begin().thenLoop("animation.cantina_musician.play_fanfar");
    private static final RawAnimation ANIM_BANDFILL = RawAnimation.begin().thenLoop("animation.cantina_musician.play_bandfill");
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.cantina_musician.idle");

    private static final String[] QUIPS = {
            "Play that same song! Alright, same song, here we go.",
            "Keep your blaster holstered—Wuher doesn't pay us for broken Kloo Horns.",
            "Bith hearing picks up a flat note from across the spaceport.",
            "Put a disc in the stage jukebox if you want to give our lungs a breather.",
            "Five sets a night and not a single tip from the smuggling booths."
    };

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private boolean stageResident;
    private float stageFacing;
    private int quipIndex;

    public CantinaMusician(EntityType<? extends CantinaMusician> type, Level level) {
        super(type, level);
        setNoAi(false);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(INSTRUMENT, KLOO_HORN);
        entityData.define(PLAYING, true);
    }

    public int instrument() { return Mth.clamp(entityData.get(INSTRUMENT), 0, 2); }
    public void setInstrument(int kind) { entityData.set(INSTRUMENT, Mth.clamp(kind, 0, 2)); }

    public boolean isPlaying() { return entityData.get(PLAYING); }
    public void setPlaying(boolean playing) { entityData.set(PLAYING, playing); }

    public void markStageResident(float facing) {
        this.stageResident = true;
        this.stageFacing = facing;
        setYRot(facing);
        setYBodyRot(facing);
        setYHeadRot(facing);
    }

    public boolean isStageResident() { return stageResident; }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (stageResident) {
                setDeltaMovement(0, getDeltaMovement().y, 0);
                setYRot(stageFacing);
                setYBodyRot(stageFacing);
                setYHeadRot(stageFacing);
                if (tickCount % 40 == 0 && !level().hasNearbyAlivePlayer(getX(), getY(), getZ(), 80)) {
                    discard();
                }
            }
        } else if (isPlaying() && isAlive() && (tickCount + getId() * 7) % 26 == 0) {
            float rad = yBodyRot * Mth.DEG_TO_RAD;
            double fwdX = -Mth.sin(rad) * 0.48;
            double fwdZ = Mth.cos(rad) * 0.48;
            double color = ((tickCount / 13 + getId() * 3) % 12) / 24.0;
            level().addParticle(ParticleTypes.NOTE,
                    getX() + fwdX + (random.nextDouble() - 0.5) * 0.16,
                    getY() + 1.38 + random.nextDouble() * 0.2,
                    getZ() + fwdZ + (random.nextDouble() - 0.5) * 0.16,
                    color, 0.0, 0.0);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && hand == InteractionHand.MAIN_HAND) {
            String title = hasCustomName() ? getCustomName().getString() : "Modal Node";
            String line = QUIPS[Math.floorMod(quipIndex++ + Math.abs(getUUID().hashCode()), QUIPS.length)];
            player.displayClientMessage(Component.literal(title + "  ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(line).withStyle(ChatFormatting.GRAY)), false);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (stageResident && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override public boolean isPushable() { return !stageResident && super.isPushable(); }
    @Override public boolean shouldBeSaved() { return !stageResident && super.shouldBeSaved(); }
    @Override public boolean canChangeDimensions() { return !stageResident && super.canChangeDimensions(); }
    @Override protected boolean shouldDropLoot() { return !stageResident && super.shouldDropLoot(); }
    @Override public boolean removeWhenFarAway(double distance) { return !stageResident; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Instrument", instrument());
        tag.putBoolean("Playing", isPlaying());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Instrument")) setInstrument(tag.getInt("Instrument"));
        if (tag.contains("Playing")) setPlaying(tag.getBoolean("Playing"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "band", 5, state -> {
            if (!isPlaying()) return state.setAndContinue(ANIM_IDLE);
            return switch (instrument()) {
                case FANFAR -> state.setAndContinue(ANIM_FANFAR);
                case BANDFILL -> state.setAndContinue(ANIM_BANDFILL);
                default -> state.setAndContinue(ANIM_KLOO);
            };
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}

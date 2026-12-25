package com.pinnacle.pop.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Wild and ridden attacks use the same server clock and lock their bearing on windup. */
public final class Rancor extends TamableAnimal implements GeoEntity {
    public enum Attack {
        NONE(0, 0), REACH(10, 24), STOMP(14, 32);

        public final int impact, duration;
        Attack(int impact, int duration) {
            this.impact = impact;
            this.duration = duration;
        }
    }

    private static final Attack[] ATTACKS = Attack.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Rancor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> BEARING = SynchedEntityData.defineId(Rancor.class, EntityDataSerializers.FLOAT);
    private static final int MEALS = 3;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation REACH = RawAnimation.begin().thenPlay("reach");
    private static final RawAnimation STOMP = RawAnimation.begin().thenPlay("stomp");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int meals;
    private long started;

    public Rancor(EntityType<? extends Rancor> type, Level level) {
        super(type, level);
        setMaxUpStep(1.2f);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, .85).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, .16).add(Attributes.FOLLOW_RANGE, 30);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, .9, true) {
            @Override public void tick() {
                if (!isTame() && attack() == Attack.NONE) super.tick();
            }

            @Override protected void checkAndPerformAttack(LivingEntity target, double distanceSqr) {
                if (distanceSqr > 4.5 * 4.5 || !hasLineOfSight(target)) return;
                Vec3 delta = target.position().subtract(position());
                float yaw = (float)(Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
                begin(distanceSqr < 9 && grounded(Rancor.this) && stompTarget(target) ? Attack.STOMP : Attack.REACH, yaw);
            }
        });
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .55) {
            @Override public boolean canUse() { return !isTame() && attack() == Attack.NONE && super.canUse(); }
        });
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() { return !isTame() && super.canUse(); }
        });
        targetSelector.addGoal(2, new NonTameRandomTargetGoal<>(this, Player.class, true, null));
    }

    @Override public boolean removeWhenFarAway(double distance) { return !isTame(); }
    @Override protected boolean shouldDespawnInPeaceful() { return !isTame(); }
    @Override public boolean canBeLeashed(Player player) { return isOwnedBy(player) && super.canBeLeashed(player); }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
    @Override public boolean isFood(ItemStack stack) {
        return stack.is(Items.BEEF) || stack.is(Items.PORKCHOP) || stack.is(Items.MUTTON);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!isTame()) tag.putInt("RancorMeals", meals);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        meals = Mth.clamp(tag.getInt("RancorMeals"), 0, MEALS - 1);
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isSpectator() || isVehicle() || isTame() && !isOwnedBy(player)) return InteractionResult.PASS;
        ItemStack food = player.getItemInHand(hand);
        if (isFood(food) && (!isTame() || getHealth() < getMaxHealth())) {
            if (!level().isClientSide) {
                if (!player.getAbilities().instabuild) food.shrink(1);
                playSound(SoundEvents.GENERIC_EAT, 1.2f, .6f);
                if (isTame()) heal(12);
                else if (++meals < MEALS) {
                    player.displayClientMessage(Component.translatable("message.pinnacleofpower.rancor.fed", meals, MEALS), true);
                } else if (ForgeEventFactory.onAnimalTame(this, player)) {
                    meals = MEALS - 1;
                    level().broadcastEntityEvent(this, (byte)6);
                } else {
                    tame(player);
                    level().broadcastEntityEvent(this, (byte)7);
                    player.displayClientMessage(Component.translatable("message.pinnacleofpower.rancor.tamed"), true);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!food.isEmpty() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!isTame()) {
            if (!level().isClientSide)
                player.displayClientMessage(Component.translatable("message.pinnacleofpower.rancor.hungry"), true);
            return InteractionResult.PASS;
        }
        if (!level().isClientSide && !player.startRiding(this)) return InteractionResult.FAIL;
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public void tame(Player player) {
        super.tame(player);
        entityData.set(ACTION, Attack.NONE.ordinal());
        setTarget(null);
        setLastHurtByMob(null);
        getNavigation().stop();
        setAggressive(false);
    }

    @Override protected boolean canAddPassenger(Entity passenger) {
        return isTame() && passenger instanceof Player p && isOwnedBy(p) && !p.isSpectator() && super.canAddPassenger(p);
    }

    @Override public Player getControllingPassenger() {
        return isTame() && getFirstPassenger() instanceof Player p && isOwnedBy(p) ? p : null;
    }

    @Override public double getPassengersRidingOffset() { return 3.63; }

    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        // Seat the hips on the flat withers, forward enough to look over the brow.
        Vec3 seat = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(.32));
        move.accept(passenger, seat.x, seat.y + getPassengersRidingOffset() + passenger.getMyRidingOffset(), seat.z);
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // Vanilla's default would drop the rider four blocks through the middle of the beast.
        for (var offset : DismountHelper.offsetsForDirection(getDirection())) {
            var pos = blockPosition().offset(offset[0] * 2, 0, offset[1] * 2);
            for (int dy : new int[]{0, 1, -1}) {
                var safe = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), pos.above(dy), true);
                if (safe != null && !passenger.getDimensions(Pose.STANDING).makeBoundingBox(safe).intersects(getBoundingBox()))
                    return safe;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        if (attack() == Attack.NONE) face(rider.getYRot());
    }

    @Override protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        if (attack() != Attack.NONE) return Vec3.ZERO;
        return new Vec3(rider.xxa * .6, 0, rider.zza < 0 ? rider.zza * .45 : rider.zza);
    }

    @Override protected float getRiddenSpeed(Player player) {
        return (float)getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, Attack.NONE.ordinal());
        entityData.define(BEARING, 0f);
    }

    // As with the Acklay, send move and elapsed ticks together. Client world time can
    // drift many ticks ahead of the server during chunk generation or a lag spike.
    public Attack attack() { return ATTACKS[entityData.get(ACTION) >>> 8]; }
    public int elapsed() { return entityData.get(ACTION) & 255; }

    public boolean riderAttack(ServerPlayer player, Attack move) {
        if (player != getControllingPassenger() || !player.isAlive() || player.isSpectator()
                || !isAlive() || move == Attack.NONE || attack() != Attack.NONE
                || move == Attack.STOMP && !grounded(this)) return false;
        begin(move, player.getYRot());
        return true;
    }

    private static boolean grounded(LivingEntity entity) {
        // Vehicle packets omit the ground flag, and immobile mobs may never set it.
        if (entity.onGround()) return true;
        var box = entity.getBoundingBox();
        var feet = box.setMaxY(box.minY).expandTowards(0, -.05, 0);
        return entity.level().getBlockCollisions(entity, feet).iterator().hasNext();
    }

    private boolean stompTarget(LivingEntity target) {
        return Math.abs(target.getY() - getY()) <= 1.1 && grounded(target);
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private void begin(Attack move, float yaw) {
        getNavigation().stop();
        entityData.set(BEARING, yaw);
        started = level().getGameTime();
        entityData.set(ACTION, move.ordinal() << 8);
        face(yaw);
        playSound(SoundEvents.RAVAGER_ATTACK, 1.2f, move == Attack.STOMP ? .56f : .78f);
    }

    @Override public void tick() {
        super.tick();
        Attack move = attack();
        if (move == Attack.NONE) return;
        face(entityData.get(BEARING));
        if (!(level() instanceof ServerLevel server)) return;
        int age = (int)(server.getGameTime() - started);
        // Dismounting cancels a pending hit. Once it lands, remounting cannot skip recovery.
        boolean interrupted = age <= move.impact && isTame() && getControllingPassenger() == null;
        if (!isAlive() || age >= move.duration || interrupted) {
            entityData.set(ACTION, Attack.NONE.ordinal());
        } else {
            entityData.set(ACTION, move.ordinal() << 8 | age);
            if (age == move.impact && (move != Attack.STOMP || grounded(this))) strike(server, move);
        }
    }

    private void strike(ServerLevel level, Attack move) {
        boolean stomp = move == Attack.STOMP;
        Vec3 forward = Vec3.directionFromRotation(0, entityData.get(BEARING));
        if (stomp) {
            playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 2, .67f);
            BlockState floor = level.getBlockState(getOnPos());
            if (!floor.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor),
                    getX(), getY() + .12, getZ(), 70, 1.45, .12, 1.45, .17);
        } else {
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, .54f);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + forward.x * 3.6, getY() + 1.3,
                    getZ() + forward.z * 3.6, 2, .35, .12, .35, 0);
        }
        double radius = stomp ? 4 : 5.25;
        float damage = (float)getAttributeValue(Attributes.ATTACK_DAMAGE) + (stomp ? 3 : 0);
        // Keep the rancor as the point of contact, but credit its rider for kills, warrants and PvP.
        Player rider = getControllingPassenger();
        DamageSource source = damageSources().mobAttack(this);
        if (rider != null) source = new DamageSource(source.typeHolder(), this, rider);
        for (var victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 1, radius))) {
            Vec3 delta = victim.position().subtract(position());
            if (delta.horizontalDistanceSqr() > radius * radius) continue;
            if (stomp) {
                if (!stompTarget(victim)) continue;
            } else if (delta.y > 3 || delta.y < -1 || delta.dot(forward) < .6 * delta.horizontalDistance()) continue;
            if (victim == this || hasPassenger(victim) || !canAttack(victim) || isAlliedTo(victim)
                    || !hasLineOfSight(victim)) continue;
            if (rider != null && victim instanceof OwnableEntity pet && rider.getUUID().equals(pet.getOwnerUUID())) continue;
            if (rider != null && victim instanceof Player p && !rider.canHarmPlayer(p)) continue;
            if (victim.hurt(source, damage))
                victim.knockback(stomp ? 1.4 : .9, -delta.x, -delta.z);
        }
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
    @Override public float getVoicePitch() { return .6f + random.nextFloat() * .1f; }
    @Override protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(SoundEvents.RAVAGER_STEP, 1, .7f);
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Rancor>(this, "body", 0, state -> {
            Attack move = attack();
            // One full stride covers four blocks. Never scale the windup or recovery.
            double distance = Math.hypot(getX() - xo, getZ() - zo);
            state.getController().setAnimationSpeed(move == Attack.NONE && state.isMoving()
                    ? Mth.clamp(distance * 5, .55, 1.9) : 1);
            state.getController().transitionLength(move == Attack.NONE ? 3 : 0);
            return state.setAndContinue(switch (move) {
                case REACH -> REACH;
                case STOMP -> STOMP;
                case NONE -> state.isMoving() ? WALK : IDLE;
            });
        }) {
            @Override protected double adjustTick(double tick) {
                double time = super.adjustTick(tick);
                if (attack() == Attack.NONE || getAnimationState() != State.RUNNING) return time;
                // Allow smooth sub-tick motion, but don't play through contact while the server stalls.
                double bounded = Mth.clamp(time, (double)elapsed(), elapsed() + .999);
                tickOffset += time - bounded;
                return bounded;
            }
        });
    }
}

package com.pinnacle.pop.mandalore;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Locale;

/** One challenger, one life. Every windup fixes the heading used by both the renderer and the hit test. */
public final class MandaloreSpirit extends Monster implements GeoEntity {
    public enum Move {
        RISE(36), HUNT(12), AIM(19), LUNGE(12), CLEAVE(16), GUARD(35), COUNTER(10),
        LIFT(25), WAVE(20), VOLLEY(34), EXPOSED(36), RECOVER(18), FURY(32);
        public final int ticks;
        Move(int ticks) { this.ticks = ticks; }
    }

    private static final Move[] MOVES = Move.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MandaloreSpirit.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(MandaloreSpirit.class, EntityDataSerializers.FLOAT);
    public static final double RANGE = 4.6, ARC = Math.PI*.48, STEP = .93, WIDTH = 1.15, WAVE_SPEED = .6;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(getName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    private ServerPlayer challenger;
    private int sequence;
    private boolean fury, hit;

    public MandaloreSpirit(EntityType<? extends MandaloreSpirit> type, Level world) {
        super(type,world);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,180).add(Attributes.ARMOR,10)
                .add(Attributes.MOVEMENT_SPEED,.36).add(Attributes.KNOCKBACK_RESISTANCE,1)
                .add(Attributes.ATTACK_DAMAGE,11).add(Attributes.FOLLOW_RANGE,48);
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canChangeDimensions() { return false; }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION,0);
        entityData.define(YAW,0f);
    }

    public Move action() { return MOVES[entityData.get(ACTION) >>> 8]; }
    public int elapsed() { return entityData.get(ACTION) & 255; }
    void setAction(Move move, int age) {
        entityData.set(ACTION,(move.ordinal()<<8) | age);
    }
    public Vec3 forward() { return Vec3.directionFromRotation(0,entityData.get(YAW)); }
    private Vec3 offset() { return challenger.position().subtract(position()).multiply(1,0,1); }

    void summon(ServerPlayer p) {
        challenger = p;
        bar.addPlayer(p);
        face();
        begin(Move.RISE);
        ((ServerLevel)level()).sendParticles(ParticleTypes.SOUL,getX(),getY()+1,getZ(),48,.55,1,.55,.05);
    }

    void face() {
        Vec3 v = offset();
        if (v.lengthSqr() > .001) entityData.set(YAW,(float)(Mth.atan2(v.z,v.x)*Mth.RAD_TO_DEG)-90);
        lockYaw();
    }

    private void lockYaw() {
        float yaw = entityData.get(YAW);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    void begin(Move move) {
        getNavigation().stop();
        setDeltaMovement(0,getDeltaMovement().y,0);
        setZza(0);
        hit = false;
        setAction(move,0);
        bar.setName(Component.translatable("boss.pinnacleofpower.mandalore."+move.name().toLowerCase(Locale.ROOT)));
        bar.setColor(move==Move.EXPOSED ? BossEvent.BossBarColor.BLUE :
                fury ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        switch (move) {
            case RISE, FURY -> {
                playSound(SoundEvents.WARDEN_ROAR,1.2f,1.6f);
                playSound(SoundEvents.BEACON_POWER_SELECT,1,.65f);
            }
            case GUARD -> playSound(SoundEvents.ARMOR_EQUIP_NETHERITE,2,.8f);
            case COUNTER -> playSound(SoundEvents.SHIELD_BLOCK,1.6f,.75f);
            case AIM, CLEAVE -> playSound(SoundEvents.TRIDENT_THROW,1.4f,move==Move.AIM ? .6f : 1.3f);
            case LUNGE -> playSound(SoundEvents.TRIDENT_RIPTIDE_2,1,.95f);
            case LIFT -> playSound(SoundEvents.WARDEN_SONIC_CHARGE,1.4f,1.5f);
            case WAVE -> playSound(SoundEvents.WARDEN_SONIC_BOOM,1,.8f);
            case VOLLEY -> playSound(SoundEvents.CROSSBOW_LOADING_END,1.6f,1.2f);
            case EXPOSED -> playSound(SoundEvents.SHIELD_BREAK,1,.8f);
            default -> {}
        }
    }

    private boolean valid() {
        return challenger != null && !challenger.isRemoved() && !challenger.hasDisconnected()
                && challenger.level()==level() && Mandalore.inside(challenger);
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (!valid() || source.getEntity()!=challenger || action()==Move.RISE || damage<=0) return false;
        if (action()==Move.GUARD) {
            if (offset().dot(forward()) > 0) {
                begin(Move.COUNTER);
                return false;
            }
            begin(Move.EXPOSED);
        }
        return super.hurt(source,Math.min(30,damage)*(action()==Move.EXPOSED ? 1.6f : 1));
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel world) {
            bar.removeAllPlayers();
            world.sendParticles(ParticleTypes.SOUL,getX(),getY()+1,getZ(),68,.55,.9,.55,.08);
            playSound(SoundEvents.BEACON_DEACTIVATE,1,.85f);
            if (valid() && source.getEntity()==challenger) Mandalore.victory(challenger);
            challenger = null;
        }
    }

    @Override public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    private void strike(float damage, double push) {
        if (hit || !hasLineOfSight(challenger)) return;
        hit = true;
        if (challenger.hurt(damageSources().mobAttack(this),damage+(fury ? 2 : 0)))
            challenger.knockback(push,getX()-challenger.getX(),getZ()-challenger.getZ());
    }

    private boolean inLane(double length) {
        Vec3 v = offset();
        double along = v.dot(forward());
        return along >= -.25 && along <= length && v.lengthSqr()-along*along <= WIDTH*WIDTH;
    }

    private void choose() {
        face();
        double distance = offset().length();
        sequence++;
        if (distance>12 || Math.abs(challenger.getY()-getY())>2.5) begin(Move.VOLLEY);
        else if (sequence%4==0) begin(Move.LIFT);
        else if (distance>4) begin(Move.AIM);
        else if (sequence%3==0) begin(Move.GUARD);
        else begin(Move.CLEAVE);
    }

    @Override public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (level().isClientSide) {
            if (tickCount%2==0) level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    getRandomX(.7),getY()+random.nextDouble()*.65,getRandomZ(.7),0,.04,0);
            return;
        }
        if (isNoAi()) return;
        if (!valid()) {
            if (challenger != null && challenger.isAlive() && !challenger.hasDisconnected())
                challenger.sendSystemMessage(Component.literal("You left the oath court. Return to the heart seal for a rematch."));
            discard();
            return;
        }
        if (position().subtract(Mandalore.HEART).horizontalDistanceSqr()>18*18 || Math.abs(getY()-81)>4) {
            moveTo(.5,81,-7.5,0,0);
            begin(Move.HUNT);
        }
        bar.setProgress(getHealth()/getMaxHealth());
        if (!fury && getHealth()<=getMaxHealth()*.5f) {
            fury = true;
            face();
            begin(Move.FURY);
        }
        lockYaw();
        Move move = action();
        int age = elapsed()+1;
        setAction(move,age);
        boolean end = age>=move.ticks;
        switch (move) {
            case RISE -> { if (end) choose(); }
            case FURY -> { if (end) begin(Move.LIFT); }
            case HUNT -> {
                face();
                if (offset().lengthSqr()>8) move(MoverType.SELF,forward().scale(fury ? .31 : .23));
                if (end) choose();
            }
            case AIM -> { if (end) begin(Move.LUNGE); }
            case LUNGE -> {
                boolean stop = position().add(forward().scale(STEP)).subtract(Mandalore.HEART).horizontalDistance()>17;
                if (!stop) move(MoverType.SELF,forward().scale(STEP));
                if (inLane(1.7) && Math.abs(challenger.getY()-getY())<2.2) strike(14,1.1);
                if (end || stop || horizontalCollision || hit) {
                    if (fury) { face(); begin(Move.CLEAVE); }
                    else begin(Move.RECOVER);
                }
            }
            case GUARD -> { if (end) begin(Move.EXPOSED); }
            case CLEAVE, COUNTER -> {
                if (end) {
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP,1.8f,.72f);
                    Vec3 v = offset();
                    if (v.length()<=RANGE && v.dot(forward())>=v.length()*Math.cos(ARC)
                            && Math.abs(challenger.getY()-getY())<2.4)
                        strike(move==Move.COUNTER ? 16 : 11,.8);
                    begin(Move.RECOVER);
                }
            }
            case LIFT -> { if (end) begin(Move.WAVE); }
            case WAVE -> {
                if (Math.abs(offset().length()-WAVE_SPEED*age)<.65 && challenger.getY()-getY()<.6) strike(13,1.1);
                if (end) begin(Move.RECOVER);
            }
            case VOLLEY -> {
                // Two aimed shots, each with a fresh laser sight and a full sidestep window.
                if (age==17 || end) {
                    playSound(SoundEvents.FIREWORK_ROCKET_BLAST,1.2f,1.5f);
                    if (inLane(36)) strike(9,.3);
                    if (end) begin(Move.RECOVER);
                } else if (age==18) {
                    hit = false;
                    face();
                }
            }
            case RECOVER, EXPOSED -> {
                if (end || (fury && move==Move.RECOVER && age>=9)) begin(Move.HUNT);
            }
        }
    }
}

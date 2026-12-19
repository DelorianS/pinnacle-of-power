package com.pinnacle.pop.geonosis;

import com.pinnacle.pop.util.Reward;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Petranaki's six-legged predator. Windups lock direction before the warning appears.
 * The server resolves the hits. Each client draws the same shapes from the attack clock. */
public final class Acklay extends Monster implements GeoEntity {
    public enum Move {
        STALK(0), ROAR(34), RAKE(20), BRACE(27), RUSH(19), REAR(29), WAVE(22), STUN(65), RECOVER(22);
        public final int ticks;
        Move(int ticks) { this.ticks = ticks; }
    }
    private static final Move[] MOVES = Move.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Acklay.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(Acklay.class, EntityDataSerializers.FLOAT);
    public static final double REACH = 5.8, ARC = Math.PI * .36, STEP = 1.05;
    private static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1,.54f,.055f),1.3f);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1,.11f,.035f),1.45f);
    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(.18f,.85f,1),1.3f);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(getName(), BossEvent.BossBarColor.GREEN,
            BossEvent.BossBarOverlay.NOTCHED_10);
    private final Set<UUID> hit = new HashSet<>();
    private int alone, nextCharge, nextSlam, swings;
    private boolean furious;
    public float stride, previousStride, speed, previousSpeed;

    public Acklay(EntityType<? extends Acklay> type, Level world) {
        super(type, world);
        xpReward = 90;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240)
                .add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, .34).add(Attributes.FOLLOW_RANGE, 70)
                .add(Attributes.ATTACK_DAMAGE, 10);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, 0);
        entityData.define(HEADING, 0f);
    }

    public Move action() { return MOVES[entityData.get(ACTION) >>> 8]; }
    public int elapsed() { return entityData.get(ACTION) & 255; }
    @Override public boolean isPushable() { return false; }
    @Override protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(Geonosis.STEP.get(), .48f, .82f+random.nextFloat()*.22f);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }

    @Override public boolean hurt(DamageSource damage, float amount) {
        if (damage.getEntity() instanceof ServerPlayer p && !Petranaki.fighter(p)) return false;
        return super.hurt(damage, action() == Move.STUN ? amount * 1.75f : amount);
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel world) {
            Petranaki.get(world).defeated(world.getGameTime());
            for (var p : bar.getPlayers()) Reward.VICTORY.send(p,"Acklay slain",Component.translatable("message.pinnacleofpower.acklay.slain"));
            bar.removeAllPlayers();
        }
    }

    @Override public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
    }

    void face(ServerPlayer target) {
        var v = target.position().subtract(position());
        float yaw = (float)(Mth.atan2(v.z,v.x)*Mth.RAD_TO_DEG)-90;
        entityData.set(HEADING, yaw);
        lockYaw();
    }

    private void lockYaw() {
        float yaw = entityData.get(HEADING);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    public Vec3 forward() { return Vec3.directionFromRotation(0, entityData.get(HEADING)); }

    void begin(Move move) {
        getNavigation().stop();
        setZza(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        entityData.set(ACTION, move.ordinal() << 8);
        hit.clear();
        String label = move == Move.ROAR && furious ? "fury" : move.name().toLowerCase(Locale.ROOT);
        bar.setName(Component.translatable("boss.pinnacleofpower.acklay." + label));
        bar.setColor(move == Move.STUN ? BossEvent.BossBarColor.BLUE :
                furious ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
        switch (move) {
            case ROAR -> {
                playSound(Geonosis.CRY.get(), 2, furious ? 1.18f : .94f);
                playSound(Geonosis.RATTLE.get(), .75f, .74f);
            }
            case RAKE -> playSound(Geonosis.RATTLE.get(), 1.3f, 1.32f);
            case BRACE -> playSound(Geonosis.RATTLE.get(), 1.5f, .65f);
            case RUSH -> playSound(Geonosis.CRY.get(), 1.5f, 1.55f);
            case REAR -> playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.4f, 1.45f);
            case WAVE, STUN -> {
                playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 2, .75f);
                playSound(SoundEvents.STONE_BREAK, 2, .6f);
                ((ServerLevel)level()).sendParticles(ParticleTypes.POOF, getX(),getY()+.4,getZ(),38,1.6,.3,1.6,.18);
            }
            default -> {}
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            previousStride = stride;
            previousSpeed = speed;
            float distance = (float)Math.hypot(getX()-xo, getZ()-zo);
            stride += Math.min(.68f, distance) / 2.7f;
            speed += .36f*(Math.min(1, distance*4)-speed);
            if (isAlive()) warnings();
        } else if (isAlive() && !isNoAi()) {
            fight((ServerLevel)level());
        }
    }

    private void fight(ServerLevel world) {
        if (!Petranaki.inside(this)) { discard(); return; }
        var players = world.getPlayers(Petranaki::fighter);
        for (var p : List.copyOf(bar.getPlayers())) if (!players.contains(p)) bar.removePlayer(p);
        ServerPlayer prey = null;
        double nearest = Double.MAX_VALUE;
        for (var p : players) {
            if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
            double d = distanceToSqr(p);
            if (d < nearest) { prey = p; nearest = d; }
        }
        bar.setProgress(Mth.clamp(getHealth()/getMaxHealth(), 0, 1));
        if (prey == null) {
            if (alone++ == 0) begin(Move.STALK);
            if (alone >= 300) discard();
            return;
        }
        alone = 0;
        if (action() == Move.STALK) {
            if (!furious && getHealth() <= getMaxHealth()*.5f) {
                furious = true;
                face(prey);
                begin(Move.ROAR);
                return;
            }
            if (nearest > 49 && nearest < 24*24 && tickCount >= nextCharge && hasLineOfSight(prey)) {
                face(prey);
                nextCharge = tickCount + (furious ? 105 : 150);
                begin(Move.BRACE);
            } else if (nearest < 7*7 && tickCount >= nextSlam && (swings >= 2 || players.size() > 1)) {
                face(prey);
                swings = 0;
                nextSlam = tickCount + 100;
                begin(Move.REAR);
            } else if (nearest < 4.8*4.8 && hasLineOfSight(prey)) {
                face(prey);
                swings++;
                begin(Move.RAKE);
            } else {
                getLookControl().setLookAt(prey, 35, 20);
                if (tickCount%8 == 0 || getNavigation().isDone()) getNavigation().moveTo(prey, furious ? 1.35 : 1.08);
            }
            return;
        }
        lockYaw();
        int age = elapsed()+1;
        Move move = action();
        entityData.set(ACTION, (move.ordinal()<<8) | age);
        switch (move) {
            case ROAR -> {
                if (age >= move.ticks) begin(furious ? Move.REAR : Move.STALK);
            }
            case RAKE -> {
                if (age >= move.ticks) {
                    playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, .6f);
                    for (var p : players) if (inArc(p)) strike(p, 10, .95);
                    begin(Move.RECOVER);
                }
            }
            case BRACE -> { if (age >= move.ticks) begin(Move.RUSH); }
            case RUSH -> {
                var before = position();
                move(MoverType.SELF, forward().scale(STEP));
                for (var p : players) if (getBoundingBox().inflate(.3).intersects(p.getBoundingBox())) strike(p, 15, 1.6);
                if (position().subtract(before).horizontalDistance() < STEP-.05) begin(Move.STUN);
                else if (age >= move.ticks) begin(Move.RECOVER);
            }
            case REAR -> { if (age >= move.ticks) begin(Move.WAVE); }
            case WAVE -> {
                for (var p : players) {
                    double d = p.position().subtract(position()).horizontalDistance();
                    if (Math.abs(d-age*.5) <= .62 && p.getY()-getY() < .55) strike(p, 12, 1.1);
                }
                if (age >= move.ticks) begin(Move.RECOVER);
            }
            case STUN, RECOVER -> {
                if (age >= (furious && move == Move.RECOVER ? 11 : move.ticks)) begin(Move.STALK);
            }
            default -> {}
        }
    }

    boolean inArc(ServerPlayer p) {
        Vec3 offset = p.position().subtract(position()).multiply(1,0,1);
        return offset.lengthSqr() <= REACH*REACH && Math.abs(p.getY()-getY()) < 3.8
                && offset.dot(forward()) >= offset.length()*Math.cos(ARC);
    }

    private void strike(ServerPlayer p, float damage, double push) {
        if (!hasLineOfSight(p) || !hit.add(p.getUUID())) return;
        if (p.hurt(damageSources().mobAttack(this), damage + (furious ? 2 : 0)))
            p.knockback(push, getX()-p.getX(), getZ()-p.getZ());
    }

    private void mote(DustParticleOptions color, double x, double y, double z) {
        level().addParticle(color, getX()+x, getY()+y, getZ()+z, 0,0,0);
    }

    private void warnings() {
        int age = elapsed();
        if (action() == Move.STUN) {
            for (int i=0; i<3; i++) mote(CYAN, Math.cos(age*.22+i*2.094),3.25,Math.sin(age*.22+i*2.094));
        } else if (action() == Move.WAVE || action() == Move.REAR && age%3 == 0) {
            double r = action() == Move.WAVE ? age*.5 : 11;
            for (int i=0; i<18; i++) {
                double a = (i+age*.25)*Math.PI/9;
                mote(action() == Move.WAVE ? RED : AMBER, r*Math.sin(a),.18,r*Math.cos(a));
            }
        } else if (action() == Move.BRACE && age%3 == 0) {
            var f = forward();
            for (int s : new int[]{-1,1}) for (int i=1; i<=22; i+=3)
                mote(age >= 18 ? RED : AMBER, i*f.x + s*2.2*f.z,.16,i*f.z - s*2.2*f.x);
        } else if (action() == Move.RAKE && age%2 == 0) {
            double yaw = -entityData.get(HEADING)*Mth.DEG_TO_RAD;
            for (int i=-14; i<=14; i+=2) {
                double a = yaw + i*ARC/14;
                mote(age>=13 ? RED : AMBER, REACH*Math.sin(a),.16,REACH*Math.cos(a));
            }
        }
    }
}

package com.pinnacle.pop.exile;

import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.util.Reward;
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

import static com.pinnacle.pop.exile.BaneSpirit.Move.*;

/** All attacks commit to a position or heading at the start of the tell, including chained casts. */
public final class BaneSpirit extends Monster implements GeoEntity {
    public enum Move {
        RISE(56), VEIL(20), REAVE(26,18), STORM(30,20), BRAND(28,20),
        MASTER(32,25), APPRENTICE(30,23), ASCEND(38), EXPOSED(36), RECOVER(18);

        public final int ticks, impact;
        Move(int ticks) { this(ticks,-1); }
        Move(int ticks, int impact) { this.ticks=ticks; this.impact=impact; }
        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final double REACH=4.5, ARC=Math.PI*.55, WIDTH=1.15, RADIUS=2.25, RING=4;
    private static final Move[] MOVES = Move.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(BaneSpirit.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(BaneSpirit.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> MARK_X = SynchedEntityData.defineId(BaneSpirit.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> MARK_Z = SynchedEntityData.defineId(BaneSpirit.class,EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(getName(),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.NOTCHED_6);
    private ServerPlayer challenger;
    private String voice;
    private int phase=1, sequence, chain, outside;
    private Move afterVeil=REAVE;
    private boolean struck;

    public BaneSpirit(EntityType<? extends BaneSpirit> type, Level level) {
        super(type,level);
        setPersistenceRequired();
        setNoGravity(true);
        xpReward = 100;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,420).add(Attributes.ARMOR,14)
                .add(Attributes.ARMOR_TOUGHNESS,5).add(Attributes.KNOCKBACK_RESISTANCE,1)
                .add(Attributes.ATTACK_DAMAGE,16).add(Attributes.FOLLOW_RANGE,40);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    // The spirit has no footfall. A push during a tell must never slide the hit area under a player.
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION,0);
        entityData.define(HEADING,0f);
        entityData.define(MARK_X,0f);
        entityData.define(MARK_Z,0f);
    }

    public Move action() { return MOVES[entityData.get(ACTION) >>> 8]; }
    public int elapsed() { return entityData.get(ACTION) & 255; }
    public Vec3 forward() { return Vec3.directionFromRotation(0,entityData.get(HEADING)); }
    public Vec3 mark() { return new Vec3(entityData.get(MARK_X),0,entityData.get(MARK_Z)); }
    private Vec3 offset() { return challenger.position().subtract(position()).multiply(1,0,1); }

    void awaken(ServerPlayer player) {
        challenger = player;
        voice = "bane.pinnacleofpower."+Campaign.stage(player).name().toLowerCase(Locale.ROOT)+".";
        bar.addPlayer(player);
        speak("rise");
        begin(RISE);
    }

    private void speak(String beat) {
        Reward.DISCOVERY.send(challenger,"Darth Bane",Component.translatable(voice+beat).withStyle(s -> s.withColor(0xffb782)));
    }

    private void face() {
        Vec3 v = offset();
        if (v.lengthSqr()>.001) entityData.set(HEADING,(float)(Mth.atan2(v.z,v.x)*Mth.RAD_TO_DEG)-90);
        lockYaw();
    }

    private void lockYaw() {
        float yaw = entityData.get(HEADING);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void begin(Move move) {
        face();
        entityData.set(ACTION,move.ordinal()<<8);
        bar.setName(Component.translatable("boss.pinnacleofpower.bane."+move.key(), "I".repeat(phase)));
        bar.setColor(move==EXPOSED ? BossEvent.BossBarColor.BLUE :
                phase==1 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
        switch (move) {
            case RISE, ASCEND -> {
                playSound(SoundEvents.WARDEN_ROAR,1,.62f);
                playSound(SoundEvents.BEACON_ACTIVATE,1.5f,.55f);
                embers();
            }
            case VEIL -> playSound(SoundEvents.SOUL_ESCAPE,1.6f,.65f);
            case REAVE -> playSound(SoundEvents.TRIDENT_THROW,1.5f,.5f);
            case STORM -> playSound(SoundEvents.WARDEN_SONIC_CHARGE,1,1.65f);
            case BRAND -> {
                entityData.set(MARK_X,(float)challenger.getX());
                entityData.set(MARK_Z,(float)challenger.getZ());
                playSound(SoundEvents.EVOKER_PREPARE_ATTACK,1.2f,1.4f);
            }
            case MASTER -> {
                struck=false;
                playSound(SoundEvents.BELL_RESONATE,2,.6f);
            }
            case APPRENTICE -> playSound(SoundEvents.BELL_RESONATE,2,1.1f);
            case EXPOSED -> playSound(SoundEvents.GLASS_BREAK,2,.5f);
            default -> {}
        }
    }

    private void embers() {
        ((ServerLevel)level()).sendParticles(ParticleTypes.FLAME,getX(),getY()+1.3,getZ(),45,.46,.88,.46,.06);
    }

    // Find a clear flank at the local floor height, including the steps of the sarcophagus.
    private void shift() {
        Vec3 old = position();
        Vec3 toward = offset().lengthSqr()>.01 ? offset().normalize().reverse() : forward();
        embers();
        for (int i=0;i<12;i++) {
            float turn = (i+1)*Mth.PI/6*(sequence%2==0 ? 1 : -1);
            Vec3 point = challenger.position().add(toward.yRot(turn).scale(2.95));
            for (double y=81;y<=84;y+=.5) {
                Vec3 next = new Vec3(point.x,y,point.z);
                if (!BaneTomb.CRYPT.contains(next) || !level().noCollision(this,getBoundingBox().move(next.subtract(old)))) continue;
                setPos(next);
                if (hasLineOfSight(challenger)) {
                    face();
                    embers();
                    playSound(SoundEvents.ENDERMAN_TELEPORT,.8f,.65f);
                    return;
                }
                setPos(old);
                break;
            }
        }
    }

    private boolean valid() {
        return challenger!=null && challenger.level()==level() && BaneTomb.inside(challenger);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!valid() || source.getEntity()!=challenger || action()==RISE || action()==ASCEND || action()==VEIL) return false;
        return super.hurt(source,Math.min(32,amount)*(action()==EXPOSED ? 1.75f : 1));
    }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel && challenger!=null) {
            bar.removeAllPlayers();
            if (valid() && source.getEntity()==challenger) {
                speak("fall");
                Campaign.defeatedBane(challenger);
            }
            playSound(SoundEvents.BEACON_DEACTIVATE,1.5f,.65f);
            challenger=null;
        }
    }

    @Override public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    private void strike(Move move) {
        Vec3 v=offset();
        double d=v.length(), along=v.dot(forward());
        boolean hit = switch (move) {
            case REAVE -> d<=REACH && along>=d*Math.cos(ARC) && Math.abs(getY()-challenger.getY())<3;
            case STORM -> along>=0 && d*d-along*along<=WIDTH*WIDTH;
            case BRAND -> challenger.position().subtract(mark()).horizontalDistanceSqr()<=RADIUS*RADIUS;
            case MASTER -> d<RING;
            case APPRENTICE -> d>=RING;
            default -> false;
        };
        playSound(switch (move) {
            case REAVE -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case STORM -> SoundEvents.LIGHTNING_BOLT_IMPACT;
            case BRAND -> SoundEvents.FIRECHARGE_USE;
            default -> SoundEvents.WARDEN_SONIC_BOOM;
        },1.5f,move==MASTER ? .6f : 1.15f);
        // The two seals and the brand erupt from the crypt floor, even behind the bier.
        if (!hit || ((move==REAVE || move==STORM) && !hasLineOfSight(challenger))) return;
        int damage = switch (move) {
            case REAVE -> 16;
            case STORM -> 13;
            case BRAND -> 14;
            default -> 17;
        };
        if (challenger.hurt(damageSources().mobAttack(this),damage+2*(phase-1))) {
            struck=true;
            if (move==REAVE) challenger.knockback(.85,-v.x,-v.z);
            if (move==MASTER || move==APPRENTICE) heal(8);
        }
    }

    private void choose() {
        chain=0;
        sequence++;
        // Start the two rings within a sprint of the safe zone, even against ranged builds.
        afterVeil = sequence%4==0 ? MASTER : REAVE;
        if (sequence%4==0) begin(offset().lengthSqr()>36 ? VEIL : MASTER);
        else if (sequence%4==1) begin(BRAND);
        else if (sequence%4==2 || !hasLineOfSight(challenger)) begin(VEIL);
        else begin(STORM);
    }

    private void follow(Move move) {
        switch (move) {
            case RISE, EXPOSED, RECOVER -> choose();
            case ASCEND -> {
                afterVeil=REAVE;
                begin(VEIL);
            }
            case VEIL -> begin(afterVeil);
            case MASTER -> begin(APPRENTICE);
            case APPRENTICE -> begin(struck ? RECOVER : EXPOSED);
            case REAVE, STORM, BRAND -> {
                if (++chain>=phase) begin(RECOVER);
                else begin(move==BRAND ? STORM : BRAND);
            }
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (!isAlive() || tickCount%2==0) {
                int count = isAlive() ? (action()==VEIL ? 8 : 1) : 10;
                for (int i=0;i<count;i++) level().addParticle(i%2==0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME,
                        getRandomX(.95),getY()+random.nextDouble()*(isAlive() ? .75 : 2.6),getRandomZ(.95),0,.055,0);
            }
            return;
        }
        if (!isAlive() || isNoAi()) return;
        // Getting knocked through the threshold should not cost a full attempt. Pause both ways.
        if (challenger!=null && BaneTomb.inDoorway(challenger) && outside<60) {
            if (outside%10==0) challenger.displayClientMessage(Component.translatable(
                    "bane.pinnacleofpower.return",3-outside/20),true);
            outside++;
            return;
        }
        if (!valid() || !BaneTomb.CRYPT.contains(position())) {
            if (challenger!=null && challenger.isAlive() && !challenger.hasDisconnected())
                challenger.sendSystemMessage(Component.translatable("bane.pinnacleofpower.retreat"));
            discard();
            return;
        }
        if (outside>0) {
            outside=0;
            begin(RECOVER);
        }
        lockYaw();
        bar.setProgress(getHealth()/getMaxHealth());
        if (phase<3 && getHealth()<=getMaxHealth()*(3-phase)/3 && action()!=ASCEND) {
            phase++;
            sequence=3;
            chain=0;
            speak(phase==2 ? "two" : "three");
            begin(ASCEND);
            return;
        }
        Move move=action();
        int tick=elapsed()+1;
        entityData.set(ACTION,(move.ordinal()<<8)|tick);
        if (move==VEIL && tick==10) shift();
        if (tick==move.impact) strike(move);
        if (tick>=move.ticks && valid()) follow(move);
    }
}

package com.pinnacle.pop.entity;

import com.pinnacle.pop.combat.BladeDuel;
import net.minecraft.world.entity.EquipmentSlot;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberTuning.Dial;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.space.Credits;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.items.ItemHandlerHelper;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static com.pinnacle.pop.entity.ExarKun.Move.*;

/** The temple floor is the coordinate system for both the combat test and the projected seals. */
public final class ExarKun extends Monster implements GeoEntity {
    public enum Move {
        IDLE(15,"Guard down  •  Strike now"),
        RISE(40,"The fallen Jedi awakens"),
        SWEEP(34,"Twin cuts  •  Parry or retreat"),
        RUSH(32,"Phantom lance  •  Sidestep"),
        STORM(42,"Temple storm  •  Leave the seals"),
        NOVA(42,"Soul drain  •  Enter the blue eye"),
        ASCEND(36,"The dead lend him strength"),
        FALL(20,"The binding breaks");

        public final int ticks;
        final String cue;
        Move(int ticks, String cue) { this.ticks=ticks; this.cue=cue; }
    }

    public static final double COURT=19.5, REACH=3.8, ARC=Math.PI*.61, WIDTH=1.32;
    public static final double SEAL=2.1, EYE=2.55, DRAIN=9;
    public static final int CUT=11, RETURN=22, DASH=14, STOP=20, BOLT=26, SLAM=24;
    private static final Move[] MOVES=Move.values();
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(ExarKun.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(ExarKun.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> YAW=SynchedEntityData.defineId(ExarKun.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> X=SynchedEntityData.defineId(ExarKun.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> Z=SynchedEntityData.defineId(ExarKun.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LENGTH=SynchedEntityData.defineId(ExarKun.class, EntityDataSerializers.FLOAT);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar=new ServerBossEvent(getName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
    private final Set<UUID> contributors=new HashSet<>(), pierced=new HashSet<>();
    private Vec3 home;
    private int turn, emptyTicks;
    private boolean paid;
    private float healthFloor;

    public ExarKun(EntityType<? extends ExarKun> type, Level world) {
        super(type,world);
        setPersistenceRequired();
        setNoGravity(true);
        xpReward=175;
        setDropChance(EquipmentSlot.MAINHAND,-2);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,720).add(Attributes.ARMOR,16)
                .add(Attributes.ARMOR_TOUGHNESS,7).add(Attributes.KNOCKBACK_RESISTANCE,1)
                .add(Attributes.ATTACK_DAMAGE,18).add(Attributes.FOLLOW_RANGE,48);
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions size) { return 2.13f; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public void travel(Vec3 intent) { setDeltaMovement(Vec3.ZERO); }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar entries) {} // DuelClips samples ACTION directly.
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION,RISE.ordinal()<<8);
        entityData.define(PHASE,1);
        entityData.define(YAW,0f);
        entityData.define(X,0f);
        entityData.define(Z,0f);
        entityData.define(LENGTH,0f);
    }

    public Move move() { return MOVES[entityData.get(ACTION)>>>8]; }
    public int frame() { return entityData.get(ACTION)&255; }
    public int phase() { return entityData.get(PHASE); }
    public void setAction(Move move, int tick) {
        entityData.set(ACTION,move.ordinal()<<8 | Mth.clamp(tick,0,move.ticks));
        // The rig draws the staff throughout. Only a committed blade can meet a cut.
        boolean guarding=(move==SWEEP && tick<=RETURN) || (move==RUSH && tick<=STOP);
        if (!level().isClientSide && guarding==getMainHandItem().isEmpty())
            setItemSlot(EquipmentSlot.MAINHAND,guarding ? legacy() : ItemStack.EMPTY);
    }
    public Vec3 forward() { return Vec3.directionFromRotation(0,entityData.get(YAW)); }
    public double lane() { return entityData.get(LENGTH); }
    public Vec3 origin() { return new Vec3(entityData.get(X),getY(),entityData.get(Z)); }
    public Set<UUID> participants() { return Set.copyOf(contributors); }

    public boolean inside(ServerPlayer p) {
        return home!=null && p.level()==level() && p.isAlive() && !p.isSpectator() && !p.isCreative()
                && !p.isPassenger() && !(p instanceof FakePlayer) && !p.hasDisconnected()
                && Math.abs(p.getY()-home.y)<=6 && p.position().subtract(home).horizontalDistanceSqr()<=COURT*COURT;
    }

    // Mark the ground, never the player's future location. Later phases add perpendicular pairs.
    public Vec3 seal(int index) {
        if (index==0) return origin();
        Vec3 ray=forward();
        if (index<=2) ray=new Vec3(ray.z,0,-ray.x);
        return origin().add(ray.scale(index%2==1 ? 4.8 : -4.8));
    }

    private void lockYaw() {
        float yaw=entityData.get(YAW);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private void face(ServerPlayer target) {
        Vec3 v=target.position().subtract(position());
        if (v.horizontalDistanceSqr()>.001) entityData.set(YAW,(float)(Mth.atan2(v.z,v.x)*Mth.RAD_TO_DEG)-90);
        lockYaw();
    }

    void begin(Move next, ServerPlayer target) {
        face(target);
        setAction(next,0);
        var cue=Component.translatableWithFallback("boss.pinnacleofpower.exar_kun."+next.name().toLowerCase(Locale.ROOT),
                "Exar Kun  ◆  "+next.cue);
        bar.setName(cue);
        bar.setColor(next==IDLE ? BossEvent.BossBarColor.BLUE : phase()==3 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
        Vec3 mark=next==STORM ? target.position() : position();
        entityData.set(X,(float)mark.x);
        entityData.set(Z,(float)mark.z);
        switch (next) {
            case RISE, ASCEND -> {
                playSound(SoundEvents.WARDEN_ROAR,1.25f,.67f);
                playSound(SoundEvents.BEACON_ACTIVATE,1,.61f);
                String voice=switch (phase()) {
                    case 1 -> "My Jedi teachers called this place a tomb. I made it a throne.";
                    case 2 -> "Hear them? Every voice beneath these stones answers to me.";
                    default -> "Four thousand years in darkness. I will not be buried again.";
                };
                for (ServerPlayer p:bar.getPlayers()) Reward.DISCOVERY.send(p,"Exar Kun",voice);
            }
            case SWEEP -> playSound(SoundEvents.TRIDENT_THROW,1.2f,.55f);
            case STORM -> playSound(SoundEvents.EVOKER_PREPARE_ATTACK,1.4f,.8f);
            case NOVA -> playSound(SoundEvents.WARDEN_SONIC_CHARGE,1.2f,1.3f);
            case RUSH -> {
                pierced.clear();
                // Stop short of the arena rim, and never project a path through a pillar.
                float length=0;
                Vec3 f=forward();
                double limit=Math.min(15,position().subtract(target.position()).horizontalDistance()+2);
                while (length+.25<=limit) {
                    Vec3 delta=f.scale(length+.25);
                    if (position().add(delta).subtract(home).horizontalDistanceSqr()>18*18
                            || !level().noCollision(this,getBoundingBox().move(delta))) break;
                    length+=.25f;
                }
                entityData.set(LENGTH,length);
                playSound(SoundEvents.TRIDENT_RIPTIDE_1,1.4f,.7f);
            }
            case IDLE -> playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1.4f,.7f);
            default -> {}
        }
    }

    @Override public boolean hurt(DamageSource source,float damage) {
        if (source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source,damage);
        if (!(source.getEntity() instanceof ServerPlayer p) || !inside(p) || damage<=0
                || move()==RISE || move()==ASCEND || move()==FALL || !hasLineOfSight(p)) return false;
        // A missed burst creates a deliberate opening for charged weapons.
        // Apply phase gates after armor, enchants and Forge damage multipliers. Do not
        // constrain world setup, /kill or the initial attribute assignment in the constructor.
        float previous=healthFloor;
        healthFloor=getMaxHealth()*(3-phase())/3;
        try {
            if (getHealth()<=healthFloor) return false;
            boolean taken=super.hurt(source,Math.min(damage,36)*(move()==IDLE?1.55f:1));
            if (taken) contributors.add(p.getUUID());
            return taken;
        } finally {
            healthFloor=previous;
        }
    }

    @Override public void setHealth(float value) {
        super.setHealth(Math.max(healthFloor,value));
    }

    private void strike(ServerPlayer p,float base,double force) {
        // Ground effects keep the boss as their owner without counting as direct blade contact.
        var source=move()==STORM || move()==NOVA
                ? new DamageSource(damageSources().mobAttack(this).typeHolder(),null,this)
                : damageSources().mobAttack(this);
        if (!p.hurt(source,base+2*(phase()-1))) return;
        if (force>0) p.knockback(force,getX()-p.getX(),getZ()-p.getZ());
        if (move()==NOVA) heal(6 + 4*phase());
    }

    private void attack(Move move,int t,List<ServerPlayer> party) {
        if (move==SWEEP && (t==CUT || t==RETURN)) {
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP,1.6f,t==CUT?.65f:1.28f);
            for (var p:party) {
                Vec3 v=p.position().subtract(position());
                double d=v.horizontalDistance();
                if (d<=REACH && (t==RETURN || v.dot(forward())>=d*Math.cos(ARC))
                        && Math.abs(v.y)<2.9 && hasLineOfSight(p)) strike(p,t==CUT?14:16,t==CUT?.12:.86);
            }
        } else if (move==RUSH && t>=DASH && t<=STOP) {
            if (t==DASH) playSound(SoundEvents.TRIDENT_RIPTIDE_3,1.5f,1.4f);
            Vec3 start=position(), f=forward();
            move(MoverType.SELF,f.scale(lane()/(STOP-DASH+1)));
            double distance=position().subtract(start).dot(f);
            for (var p:party) {
                Vec3 v=p.position().subtract(start);
                double along=v.dot(f);
                if (along>=0 && along<=distance && v.horizontalDistanceSqr()-along*along<=WIDTH*WIDTH
                        && Math.abs(v.y)<2.9 && hasLineOfSight(p) && pierced.add(p.getUUID())) strike(p,18,.62);
            }
        } else if (move==STORM && t==BOLT) {
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT,1.6f,.85f);
            for (var p:party) {
                for (int i=0;i<phase()*2-1;i++) {
                    if (p.position().subtract(seal(i)).horizontalDistanceSqr()>SEAL*SEAL) continue;
                    strike(p,17,0);
                    break;
                }
            }
        } else if (move==NOVA && t==SLAM) {
            playSound(SoundEvents.WARDEN_SONIC_BOOM,1.4f,.83f);
            for (var p:party) {
                double d=p.position().subtract(position()).horizontalDistance();
                if (d>=EYE && d<=DRAIN) strike(p,19,.75);
            }
        }
    }

    private void choose(ServerPlayer target) {
        double d=position().subtract(target.position()).horizontalDistance();
        int beat=turn++%5;
        if (!hasLineOfSight(target) || Math.abs(target.getY()-getY())>2.5 || beat==2) begin(STORM,target);
        else if (phase()>1 && (beat==1 || beat==4) && d<DRAIN+1) begin(NOVA,target);
        else if (d>REACH-.25) begin(RUSH,target);
        else begin(SWEEP,target);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive() || isNoAi()) return;
        boolean firstTick=home==null;
        if (firstTick) home=position();
        var party=((ServerLevel)level()).getPlayers(this::inside);
        for (var old:List.copyOf(bar.getPlayers())) if (!party.contains(old)) bar.removePlayer(old);
        for (var p:party) bar.addPlayer(p);
        if (party.isEmpty()) {
            if (++emptyTicks>=100) discard();
            return;
        }
        ServerPlayer target=party.stream().min(Comparator.comparingDouble(p->distanceToSqr(p))).orElseThrow();
        bar.setProgress(getHealth()/getMaxHealth());
        if (firstTick || emptyTicks>0) {
            emptyTicks=0;
            begin(RISE,target);
            return;
        }
        lockYaw();
        if (phase()<3 && getHealth()<=getMaxHealth()*(3-phase())/3 && move()!=ASCEND) {
            entityData.set(PHASE,phase()+1);
            turn=2;
            begin(ASCEND,target);
            return;
        }
        var m=move();
        int t=frame()+1;
        setAction(m,t);
        if (m==ASCEND) {
            // The wisps mark the return point before the spirit crosses the court.
            var level=(ServerLevel)level();
            for (int side=-1;side<=1;side+=2) {
                double r=.25+Math.abs(18-t)*.11, angle=t*.32;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,home.x+side*r*Math.cos(angle),
                        home.y+.15+.07*t,home.z+side*r*Math.sin(angle),1,.045,.04,.045,.004);
            }
            if (t==18 && level.noCollision(this,getBoundingBox().move(home.subtract(position())))) {
                level.sendParticles(ParticleTypes.SOUL,getX(),getY()+1,getZ(),16,.36,.7,.36,.04);
                teleportTo(home.x,home.y,home.z);
                face(target);
                playSound(SoundEvents.ENDERMAN_TELEPORT,1,.7f);
            }
        }
        attack(m,t,party);
        // Resolve simultaneous contacts for the whole party before interrupting the combo.
        if ((m==SWEEP && (t==CUT || t==RETURN) || m==RUSH && t>=DASH && t<=STOP)
                && party.stream().anyMatch(p->BladeDuel.opening(this,p)>0)) {
            begin(IDLE,target);
            return;
        }
        if (t>=m.ticks || m==IDLE && t>=IDLE.ticks-(phase()-1)*5) {
            if (m==RISE || m==ASCEND || m==IDLE) choose(target);
            // Later spells lead into a telegraphed melee attack. A successful
            // parry above still interrupts the sequence and guarantees recovery.
            else if (hasLineOfSight(target) && Math.abs(target.getY()-getY())<=2.5
                    && ((m==STORM && phase()>=2) || (m==NOVA && phase()==3))) {
                double distance=position().subtract(target.position()).horizontalDistance();
                begin(distance>REACH-.25 ? RUSH : SWEEP,target);
            } else begin(IDLE,target);
        }
    }

    @Override public void die(DamageSource source) {
        if (paid) return;
        super.die(source);
        if (!dead || !(level() instanceof ServerLevel world)) return;
        paid=true;
        bar.removeAllPlayers();
        setAction(FALL,0);
        playSound(SoundEvents.BEACON_DEACTIVATE,1.6f,.54f);
        world.sendParticles(ParticleTypes.SOUL,getX(),getY()+1,getZ(),64,.54,.91,.54,.08);
        if (!(source.getEntity() instanceof ServerPlayer killer) || !inside(killer)) return;
        contributors.add(killer.getUUID());
        for (var p:world.getPlayers(this::inside)) {
            if (!contributors.contains(p.getUUID())) continue;
            boolean first=Yavin.recordVictory(p);
            int credits=Credits.add(p,first?2500:600);
            var rank=GalacticLevel.at(GalacticLevel.total(p));
            GalacticLevel.award(p,first?Math.max(500,rank.required()/3):125);
            if (first) ItemHandlerHelper.giveItemToPlayer(p,legacy());
            Reward.VICTORY.send(p,"Exar Kun",Reward.paid(credits).append(first?"   •   The Last Echo":"   •   Spirit banished"));
        }
    }

    private static ItemStack legacy() {
        var staff=new ItemStack(Sabers.Design.VESPER.variant(SaberForm.DOMINION).get());
        new SaberStyle(2,1,2,3).with(Dial.ACCENT,42).with(Dial.BANDS,7)
                .with(Dial.RED,62).with(Dial.GREEN,184).with(Dial.BLUE,255)
                .with(Dial.EDGE_RED,34).with(Dial.EDGE_GREEN,91).with(Dial.EDGE_BLUE,255)
                .with(Dial.COLLAR,3).with(Dial.POMMEL,2).apply(staff);
        staff.setHoverName(Component.literal("The Last Echo").withStyle(s->s.withItalic(false).withColor(0x8fe7ff)));
        return staff;
    }

    @Override public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }
}

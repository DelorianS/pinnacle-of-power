package com.pinnacle.pop.bounty;

import com.pinnacle.pop.entity.DuelFootwork;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Short-lived projection of one player's saved contract, or a fixed public broker. */
public class BountyActor extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE=SynchedEntityData.defineId(BountyActor.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RESTRAINED=SynchedEntityData.defineId(BountyActor.class,EntityDataSerializers.BOOLEAN);
    private static final Contract[] JOBS=Contract.values();
    public static final int GINGAR=-1, JABBA=-2;
    private UUID owner;
    private int nextFire, nextPath, nextParry, nextRush, burst;
    private final DuelFootwork feet = new DuelFootwork();
    private int nextFlank;
    private boolean followUp;
    private Vec3 sightLine;
    private Vec3 post, lastSeen;

    public BountyActor(EntityType<? extends BountyActor> type,Level level) { super(type,level); }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH,22).add(Attributes.MOVEMENT_SPEED,.28)
                .add(Attributes.FOLLOW_RANGE,36).add(Attributes.KNOCKBACK_RESISTANCE,.15);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLE,GINGAR);
        entityData.define(RESTRAINED,false);
    }
    @Override protected void registerGoals() { goalSelector.addGoal(0,new FloatGoal(this)); }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean isPushable() { return !broker() && super.isPushable(); }
    @Override public boolean canChangeDimensions() { return false; }

    public int role() { return entityData.get(ROLE); }
    public boolean restrained() { return entityData.get(RESTRAINED); }
    public boolean broker() { return role()<0; }
    public boolean palace() { return role()==JABBA; }
    public Contract job() { return JOBS[role()]; }
    public Species species() { return broker() ? palace() ? Species.ORRI_BROKER : Species.SELN_SURVEYOR : job().species; }
    public int skin() { return broker() ? palace() ? 4 : 1 : job().skin; }
    public boolean ownedBy(Player p) { return p.getUUID().equals(owner); }

    public void portrait(int role) { entityData.set(ROLE,role); }

    void place(int role,Vec3 at,ServerPlayer hunter,float health) {
        portrait(role);
        post=lastSeen=at;
        moveTo(at.x,at.y,at.z,palace() ? 0 : broker() ? -90 : random.nextInt(360),0);
        setYHeadRot(getYRot());
        setYBodyRot(getYRot());
        setCustomName(Component.literal(broker() ? palace() ? "Jabba the Hutt" : "Gingar  |  Bounties" : job().name));
        setCustomNameVisible(!palace());
        if (broker()) {
            setInvulnerable(true);
            return;
        }
        owner=hunter.getUUID();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(job().jedi() ? 92 : job().legendary() ? 80 : job().hard ? 44 : 22);
        getAttribute(Attributes.ARMOR).setBaseValue(job().heavy() ? 16 : job().legendary() ? 10 : job().hard ? 6 : 1);
        setHealth(health>0 ? health : getMaxHealth());
        if (job().armed) {
            var weapon=job().jedi() || job()==Contract.TEL ? BountyGear.reward(job()) :
                    new ItemStack(job().heavy() ? Arsenal.E11_BLASTER.get() :
                            job().legendary() ? Arsenal.DLT19X_SNIPER.get() : Arsenal.DL44_BLASTER.get());
            setItemSlot(EquipmentSlot.MAINHAND,weapon);
            setDropChance(EquipmentSlot.MAINHAND,0);
        }
    }

    protected void greet() { playSound(species().speech(random.nextInt(3)),.75f,1.06f); }

    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand) {
        if (hand!=InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            if (broker()) {
                greet();
                Bounties.desk(p,this);
            } else Bounties.bind(p,this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        if (broker() || source.getEntity() instanceof Player other && !ownedBy(other)) return false;
        if (job().jedi() && !restrained() && tickCount>=nextParry
                && source.getEntity() instanceof ServerPlayer hunter
                && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile
                && hasLineOfSight(hunter) && getLookAngle().dot(hunter.position().subtract(position()))>0) {
            nextParry=tickCount+38;
            Bounties.alert(hunter,this);
            swing(InteractionHand.MAIN_HAND);
            playSound(Sabers.RICOCHET.get(),1,1);
            ((ServerLevel)level()).sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getEyeY(),getZ(),12,.3,.3,.3,.1);
            return false;
        }
        boolean hit=super.hurt(source,amount);
        if (hit && isAlive() && source.getEntity() instanceof ServerPlayer hunter) {
            Bounties.alert(hunter,this);
        }
        return hit;
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive() || post==null) return;
        if (broker()) {
            if (!palace()) {
                Player visitor=level.getNearestPlayer(this,12);
                if (visitor!=null) getLookControl().setLookAt(visitor,35,25);
            }
            if (tickCount%40==0 && (distanceToSqr(post)>4 || !level.hasNearbyAlivePlayer(getX(),getY(),getZ(),75))) discard();
            return;
        }
        if (!(level.getPlayerByUUID(owner) instanceof ServerPlayer p) || !Bounties.matches(p,this)) {
            discard();
            return;
        }
        Bounties.watch(p,this);
    }

    void react(ServerPlayer p,boolean alert,boolean restrained) {
        entityData.set(RESTRAINED,restrained);
        if (restrained || !alert) {
            feet.observe(null);
            followUp=false;
        }
        if (restrained) {
            sightLine=null;
            burst=0;
            getNavigation().stop();
            setAggressive(false);
            if (tickCount%4==0) ((ServerLevel)level()).sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    getX(),getY()+1,getZ(),4,.28,.15,.28,.025);
            return;
        }
        if (!alert) {
            // A slow sweep leaves a readable blind side regardless of the approach direction.
            float yaw=(getId()*47+tickCount*(job().hard ? 1.55f : 1.08f))%360;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            return;
        }
        boolean fire=job().armed && (getHealth()>getMaxHealth()*.23 || job().hard);
        double distance=distanceToSqr(p);
        boolean visible=hasLineOfSight(p);
        setAggressive(fire && visible);
        if (visible) lastSeen=p.position();
        if (job().jedi()) {
            duel(p,distance,visible);
            return;
        }
        if (fire) {
            getLookControl().setLookAt(lastSeen.x,lastSeen.y+p.getEyeHeight(),lastSeen.z,50,40);
            if (job().legendary()) {
                legendaryFire(p,visible && distance<36*36);
            } else if (tickCount>=nextFire && distance<26*26 && visible) {
                if (nextFire!=0) {
                    var aim=p.getBoundingBox().getCenter().subtract(getEyePosition().add(0,-.14,0)).normalize();
                    swing(InteractionHand.MAIN_HAND);
                    PlasmaBolt.fire(this,aim,0,0xFF683F,job().hard ? 6 : 3,1.42f,job().hard ? 1.6f : 3.2f,Arsenal.PULSE.get(),0);
                }
                nextFire=tickCount+(job().hard ? 22 : 37);
            }
        }
        if (tickCount<nextPath) return;
        nextPath=tickCount+14;
        if (distanceToSqr(post)>26*26) getNavigation().moveTo(post.x,post.y,post.z,1.1);
        else if (!fire || distance<5*5) {
            var escape=DefaultRandomPos.getPosAway(this,10,4,lastSeen);
            if (escape!=null) getNavigation().moveTo(escape.x,escape.y,escape.z,job().hard ? 1.27 : 1.1);
        } else if (!visible || distance>14*14) getNavigation().moveTo(lastSeen.x,lastSeen.y,lastSeen.z,1);
        else getNavigation().stop();
    }

    private void duel(ServerPlayer hunter,double distance,boolean visible) {
        feet.observe(visible ? hunter : null);
        if (!visible || distance>16) followUp=false;
        getLookControl().setLookAt(lastSeen.x,lastSeen.y+hunter.getEyeHeight(),lastSeen.z,60,40);
        if (tickCount>=nextPath) {
            nextPath=tickCount+7;
            Vec3 goal=distanceToSqr(post)>32*32 ? post : lastSeen;
            getNavigation().moveTo(goal.x,goal.y,goal.z,1.38);
        }
        if (!visible) return;
        if (distance>16 && distance<12*12 && onGround() && tickCount>=nextRush) {
            Vec3 step=feet.aim(hunter.position(),6).subtract(position()).multiply(1,0,1).normalize();
            nextRush=tickCount+8;
            if (!DuelFootwork.clearRun(this,step,5)) return;
            nextRush=tickCount+55;
            push(step.x*.86,.24,step.z*.86);
            playSound(Sabers.SURGE.get(),.75f,1);
        }
        // A clean opener lets the second cut start seven ticks early until contact breaks.
        boolean second=followUp && tickCount<nextFire;
        if (distance<=3*3 && tickCount>=nextFire-(second ? 7 : 0)) {
            if (hunter.isBlocking() && tickCount>=nextFlank && feet.flank(this,hunter)) {
                nextFlank=tickCount+50;
                followUp=false;
                nextPath=nextFire=tickCount+5;
                playSound(Sabers.SURGE.get(),.65f,1.3f);
                return;
            }
            followUp=false;
            nextFire=tickCount+(second ? 25 : 21);
            swing(InteractionHand.MAIN_HAND);
            playSound(Sabers.CLASH.get(),.7f,1);
            if (hunter.hurt(damageSources().mobAttack(this),10)) {
                followUp=!second;
                if (job()==Contract.KIVA) hunter.setSecondsOnFire(2);
                else hunter.knockback(.65,getX()-hunter.getX(),getZ()-hunter.getZ());
            }
        }
    }

    // Sharpshooters lock onto a position before firing. Sidestep the tracer or break sight.
    private void legendaryFire(ServerPlayer hunter,boolean visible) {
        if (!visible) {
            sightLine=null;
            burst=0;
            return;
        }
        Vec3 origin=getEyePosition().add(0,-.14,0);
        if (job().heavy()) {
            if (tickCount<nextFire) return;
            if (burst==0) {
                burst=3;
                nextFire=tickCount+10;
                playSound(Arsenal.CHARGE.get(),.8f,.8f);
                return;
            }
            swing(InteractionHand.MAIN_HAND);
            PlasmaBolt.fire(this,hunter.getBoundingBox().getCenter().subtract(origin).normalize(),0,
                    PlasmaBolt.RED,7,1.85f,1.2f,Arsenal.E11_SHOT.get(),.2f);
            nextFire=tickCount+(--burst==0 ? 23 : 6);
        } else if (sightLine==null) {
            if (tickCount<nextFire) return;
            sightLine=hunter.getBoundingBox().getCenter();
            nextFire=tickCount+15;
            playSound(Arsenal.CHARGE.get(),1,1.4f);
        } else if (tickCount<nextFire) {
            if (tickCount%3==0) for (int i=1;i<=12;i++) {
                Vec3 point=origin.lerp(sightLine,i/12.0);
                ((ServerLevel)level()).sendParticles(ParticleTypes.FLAME,point.x,point.y,point.z,1,0,0,0,0);
            }
        } else {
            swing(InteractionHand.MAIN_HAND);
            PlasmaBolt.fire(this,sightLine.subtract(origin).normalize(),.45f,0xFF9831,14,3.3f,.02f,
                    Arsenal.DLT19X_SHOT.get(),.5f);
            sightLine=null;
            nextFire=tickCount+20;
        }
    }
}

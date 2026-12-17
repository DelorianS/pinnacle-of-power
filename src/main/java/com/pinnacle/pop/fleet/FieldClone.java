package com.pinnacle.pop.fleet;

import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/** An expeditionary trooper. Movement orders and short-lived fire priorities are independent. */
public final class FieldClone extends PathfinderMob {
    private static final EntityDataAccessor<Optional<UUID>> COMMANDER =
            SynchedEntityData.defineId(FieldClone.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> SLOT =
            SynchedEntityData.defineId(FieldClone.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FOLLOW =
            SynchedEntityData.defineId(FieldClone.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FOCUS =
            SynchedEntityData.defineId(FieldClone.class, EntityDataSerializers.BOOLEAN);

    private BlockPos post = BlockPos.ZERO;
    private BattleDroid priority;
    private int focusUntil;

    public FieldClone(EntityType<? extends FieldClone> type, Level level) {
        super(type,level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.ARMOR,7)
                .add(Attributes.MOVEMENT_SPEED,.29).add(Attributes.FOLLOW_RANGE,40)
                .add(Attributes.KNOCKBACK_RESISTANCE,.16);
    }

    public static FieldClone deploy(ServerLevel level, BlockPos feet, UUID commander, int index) {
        if(index<0 || index>=4 || !level.hasChunkAt(feet) || !level.getWorldBorder().isWithinBounds(feet)) return null;
        var clone=ModEntities.FIELD_CLONE.get().create(level);
        if(clone==null) return null;
        clone.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        if(!level.noCollision(clone) || !level.getFluidState(feet).isEmpty()
                || level.getBlockState(feet.below()).getCollisionShape(level,feet.below()).isEmpty()) return null;
        clone.entityData.set(COMMANDER, Optional.of(commander));
        clone.entityData.set(SLOT,index);
        clone.setCustomName(Component.literal(clone.callSign()).withStyle(style->
                style.withColor(index<2 ? 0x80D6FF : 0xFFCB71)));
        clone.post=feet.immutable();
        return level.addFreshEntity(clone) ? clone : null;
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(COMMANDER,Optional.empty());
        entityData.define(SLOT,0);
        entityData.define(FOLLOW,false);
        entityData.define(FOCUS,false);
    }

    public UUID commander() { return entityData.get(COMMANDER).orElse(null); }
    public int slot() { return entityData.get(SLOT); }
    public boolean following() { return entityData.get(FOLLOW); }
    public boolean focusing() { return entityData.get(FOCUS); }
    public String callSign() { return (slot()<2 ? "Blue " : "Gold ")+(slot()%2+1); }

    @Override public boolean isAlliedTo(Entity other) {
        return other instanceof FieldClone || other instanceof Player || super.isAlliedTo(other);
    }

    @Override protected boolean shouldDropLoot() { return false; }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if(!level().isClientSide && !player.getUUID().equals(commander()))
            player.displayClientMessage(Component.literal(callSign()+" is assigned to another commander."),true);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    void positionOrder(BlockPos at, boolean follow) {
        post=at.immutable();
        entityData.set(FOLLOW,follow);
        focus(null);
        getNavigation().stop();
    }

    void focus(BattleDroid droid) {
        priority=droid;
        focusUntil=tickCount+200;
        entityData.set(FOCUS,droid!=null);
        setTarget(droid);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Patrol());
    }

    private final class Patrol extends Goal {
        private int nextShot;
        Patrol() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() { return true; }
        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void tick() {
            if(priority!=null && (!priority.isAlive() || priority.level()!=level() || tickCount>=focusUntil))
                focus(null);
            if((tickCount+getId())%10==0) {
                regroup();
                if(priority==null) {
                    var target=level().getEntitiesOfClass(BattleDroid.class,getBoundingBox().inflate(28),
                            d->d.isAlive() && d.getPersistentData().getBoolean(GroundBattle.UNIT)
                                    && distanceToSqr(d)<=28*28 && getSensing().hasLineOfSight(d))
                            .stream().min(Comparator.comparingDouble(FieldClone.this::distanceToSqr)).orElse(null);
                    setTarget(target);
                }
            }
            var target=getTarget();
            boolean firing=target!=null && target.isAlive() && distanceToSqr(target)<=36*36
                    && getSensing().hasLineOfSight(target);
            setAggressive(firing);
            if(!firing) return;
            getLookControl().setLookAt(target,45,35);
            if(tickCount<nextShot) return;
            nextShot=tickCount+24+random.nextInt(10);
            Vec3 aim=target.getBoundingBox().getCenter().subtract(getEyePosition().add(0,-.14,0)).normalize();
            PlasmaBolt.fire(FieldClone.this,aim,0,0x49BAFF,4.5f,1.8f,1.45f,Arsenal.PULSE.get(),0);
            swing(InteractionHand.MAIN_HAND);
        }

        private void regroup() {
            Player leader=following() && commander()!=null ? level().getPlayerByUUID(commander()) : null;
            boolean escort=leader!=null && leader.isAlive() && !leader.isSpectator() && distanceToSqr(leader)<=96*96;
            var site=GroundBattle.Site.at(level().dimension().location());
            if(escort && site!=null && !leader.blockPosition().closerThan(site.port,48)) escort=false;
            if(escort) {
                // Each pair trails the commander's facing with its own lateral separation.
                Vec3 forward=Vec3.directionFromRotation(0,leader.getYRot());
                double side=slot()%2==0 ? -1.65 : 1.65;
                Vec3 point=leader.position().subtract(forward.scale(slot()<2 ? 2.5 : 4.7))
                        .add(forward.z*side,0,-forward.x*side);
                post=BlockPos.containing(point);
            } else if(following()) {
                entityData.set(FOLLOW,false);
                post=blockPosition();
            }
            Vec3 destination=Vec3.atBottomCenterOf(post);
            if(distanceToSqr(destination)<(escort ? 2.25 : .55)) {
                getNavigation().stop();
            } else if(level().hasChunkAt(post) && level().getWorldBorder().isWithinBounds(post)) {
                boolean moving=getNavigation().moveTo(destination.x,destination.y,destination.z,escort ? 1.18 : 1.05);
                if(!moving && escort) getNavigation().moveTo(leader,1.18);
            }
        }
    }
}

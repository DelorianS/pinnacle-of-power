package com.pinnacle.pop.law;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.HomePlan;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/** A public patrol can answer one dispatch at a time. No persistent mobs, chunk tickets or loot. */
public final class Constable extends PathfinderMob {
    private UUID warrant;
    private Vec3 lastSeen;
    private int searchUntil, readyAt, lastDuty;

    public Constable(EntityType<? extends Constable> type,Level level) {
        super(type,level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH,26).add(Attributes.ARMOR,6)
                .add(Attributes.MOVEMENT_SPEED,.3).add(Attributes.FOLLOW_RANGE,40)
                .add(Attributes.KNOCKBACK_RESISTANCE,.15);
    }

    public boolean cloneGuard() { return getType()==ModEntities.CORUSCANT_GUARD.get(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Pursue());
        goalSelector.addGoal(4,new WaterAvoidingRandomStrollGoal(this,.76));
        goalSelector.addGoal(5,new LookAtPlayerGoal(this,Player.class,8));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }

    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean isPushable() { return !PrisonCrew.member(this) && super.isPushable(); }
    @Override public boolean removeWhenFarAway(double distance) { return true; }

    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand) {
        if (!player.getItemInHand(hand).isEmpty()) return super.mobInteract(player,hand);
        if (player instanceof ServerPlayer p && distanceToSqr(p)<=25 && hasLineOfSight(p)) {
            if (Police.wanted(p)) Police.surrender(p);
            else p.displayClientMessage(Component.literal(cloneGuard() ? "Coruscant Guard   •   Chain code clear."
                    : "Royal Naboo Security   •   Safe travels.").withStyle(ChatFormatting.AQUA),true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private boolean assigned(ServerPlayer p) { return p.getUUID().equals(warrant); }

    /** In the lower streets an inspector holds the checkpoint instead of giving chase. */
    private boolean canInspect(ServerPlayer p) {
        return distanceToSqr(p)<=5*5 && hasLineOfSight(p);
    }

    private void assign(ServerPlayer p) {
        warrant=p.getUUID();
        lastSeen=p.position();
        searchUntil=tickCount+200;
        readyAt=tickCount+45+random.nextInt(16);
        lastDuty=tickCount;
    }

    private void standDown() {
        warrant=null;
        setTarget(null);
        setAggressive(false);
        getNavigation().stop();
    }

    @Override public boolean shouldBeSaved() {
        return !PrisonCrew.member(this) && !getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA) && super.shouldBeSaved();
    }

    @Override public void aiStep() {
        if (warrant==null && getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA)
                && com.pinnacle.pop.holonet.StreetLife.retire(this)) return;
        super.aiStep();
        if (!(level() instanceof ServerLevel) || !isAlive() || PrisonCrew.member(this)) return;
        if (warrant!=null && tickCount%5==0) {
            if (!(level().getPlayerByUUID(warrant) instanceof ServerPlayer p) || distanceToSqr(p)>64*64
                    || tickCount>searchUntil) standDown();
        }
        if (tickCount%40==0 && (tickCount-lastDuty>1200 && warrant==null
                || !level().hasNearbyAlivePlayer(getX(),getY(),getZ(),72))) discard();
    }

    private final class Pursue extends Goal {
        Pursue() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() { return warrant!=null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { setTarget(null); setAggressive(false); getNavigation().stop(); }

        @Override public void tick() {
            if (warrant==null || !(level().getPlayerByUUID(warrant) instanceof ServerPlayer p)) return;
            if (!Police.identifiable(p)) { standDown(); return; }
            double distance=distanceToSqr(p);
            boolean lower=Police.underworld(p);
            boolean sight=lower ? canInspect(p) : distance<=36*36 && getSensing().hasLineOfSight(p);
            if (lower && !sight) { standDown(); return; }
            if (sight) {
                lastSeen=p.position();
                searchUntil=tickCount+200;
                lastDuty=tickCount;
                getLookControl().setLookAt(p,45,40);
            } else getLookControl().setLookAt(lastSeen.x,lastSeen.y+1.5,lastSeen.z);
            if (getTarget()!=(sight ? p : null)) setTarget(sight ? p : null);
            if (sight && (lower || distance<=5)) getNavigation().stop();
            else if ((tickCount+getId())%12==0)
                getNavigation().moveTo(lastSeen.x,lastSeen.y,lastSeen.z,1.15);
            setAggressive(sight && distance<=22*22);
            if (!isAggressive() || tickCount<readyAt) return;
            readyAt=tickCount+32+random.nextInt(14);
            swing(InteractionHand.MAIN_HAND);
            if (distance<2.4*2.4) {
                Police.stun(p);
                return;
            }
            Vec3 aim=p.getBoundingBox().getCenter().subtract(getEyePosition().add(0,-.14,0)).normalize();
            PlasmaBolt.fire(Constable.this,aim,0,cloneGuard() ? 0x55CFFF : 0xA980FF,0,1.5f,2.35f,
                    Arsenal.PULSE.get(),0);
        }
    }

    public boolean canStun(ServerPlayer p) {
        return isAlive() && level()==p.level() && assigned(p) && Police.identifiable(p)
                && (!Police.underworld(p) || canInspect(p));
    }

    public void hit(ServerPlayer p) {
        if (canStun(p)) Police.stun(p);
    }

    // The royal escort must stay with its procession. Night Line inspectors are on active duty.
    private boolean availableForDispatch() {
        return isAlive() && !PrisonCrew.member(this)
                && (cloneGuard() || !getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA));
    }

    static void peacePatrol(ServerPlayer p) {
        var level=p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        var port=Police.capital(level) ? Coruscant.PORT : Naboo.PORT;
        if (!p.blockPosition().closerThan(port,84) || Math.abs(p.getY()-port.getY())>7) return;
        if (level.getEntitiesOfClass(Constable.class,p.getBoundingBox().inflate(42),Constable::availableForDispatch).size()<2) spawn(p,false);
    }

    /** Once sight is broken the patrol searches its last sighting, with no new reinforcements
     * until the suspect is spotted again or files a new incident. */
    static boolean dispatch(ServerPlayer p,int rank,CompoundTag r,long now) {
        var level=p.serverLevel();
        var nearby=level.getEntitiesOfClass(Constable.class,p.getBoundingBox().inflate(64),Constable::availableForDispatch);
        boolean lower=Police.underworld(p);
        int cap=lower ? 1 : rank+1;
        int count=0;
        boolean contact=false;
        for (var guard:nearby) {
            if (guard.assigned(p)) {
                boolean sight=lower ? guard.canInspect(p) : guard.distanceToSqr(p)<=36*36 && guard.hasLineOfSight(p);
                if (lower && (!sight || count>=cap)) {
                    guard.standDown();
                    continue;
                }
                count++;
                if (sight) contact=true;
            }
        }
        for (var guard:nearby) {
            if (count>=cap) break;
            if (guard.warrant==null && (lower ? guard.canInspect(p)
                    : guard.distanceToSqr(p)<24*24 && guard.hasLineOfSight(p))) {
                guard.assign(p);
                count++;
                contact=true;
            }
        }
        if (contact) r.putBoolean("located",true);
        if (!lower && count<cap && nearby.size()<12 && now>=r.getLong("dispatch")
                && (contact || !r.getBoolean("located"))) {
            var unit=spawn(p,true);
            if (unit!=null) {
                unit.assign(p);
                r.putLong("dispatch",now+60);
            } else r.putLong("dispatch",now+30);
        }
        return contact;
    }

    @javax.annotation.Nullable
    static Constable spawn(ServerPlayer p,boolean pursuit) {
        var level=p.serverLevel();
        boolean city=Police.capital(level);
        var type=city ? ModEntities.CORUSCANT_GUARD.get() : ModEntities.NABOO_SECURITY.get();
        double start=level.random.nextDouble()*Math.PI*2;
        for (int n=0;n<18;n++) {
            double angle=start+n*2.4;
            double radius=(pursuit ? 10 : 16)+level.random.nextInt(10);
            var column=p.blockPosition().offset((int)(radius*Math.cos(angle)),0,(int)(radius*Math.sin(angle)));
            if (!level.isPositionEntityTicking(column) ||
                    !level.hasChunksAt(column.offset(-2,0,-2),column.offset(2,0,2))) continue;
            for (int dy : new int[]{0,-1,1,-2,2,-3,3}) {
                var at=column.above(dy);
                if (!level.getWorldBorder().isWithinBounds(at) || level.isOutsideBuildHeight(at)
                        || city && HomePlan.roomAt(at.getX(),at.getY(),at.getZ())!=null) continue;
                var floor=level.getBlockState(at.below());
                if (!floor.isFaceSturdy(level,at.below(),Direction.UP) || !floor.getFluidState().isEmpty()
                        || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS)
                        || !level.isEmptyBlock(at) || !level.isEmptyBlock(at.above())
                        || level.hasNearbyAlivePlayer(at.getX(),at.getY(),at.getZ(),6)) continue;
                Vec3 pos=Vec3.atBottomCenterOf(at);
                var box=type.getDimensions().makeBoundingBox(pos);
                if (!level.noCollision(box) || !level.getEntities(null,box).isEmpty()) continue;
                var guard=type.create(level);
                if (guard==null) return null;
                guard.moveTo(pos.x,pos.y,pos.z,0,0);
                if (level.addFreshEntity(guard)) return guard;
            }
        }
        return null;
    }
}

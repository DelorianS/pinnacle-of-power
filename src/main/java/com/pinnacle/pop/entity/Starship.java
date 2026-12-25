package com.pinnacle.pop.entity;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.trials.TrialGenerator;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.smuggling.FalconCabin;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.ShipSounds;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Aerobatics;
import com.pinnacle.pop.space.FlightAttitude;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.space.ArrivalChunks;
import com.pinnacle.pop.net.FlightTransit;
import com.pinnacle.pop.net.SurfaceScan;
import com.pinnacle.pop.space.OrbitalTerrain;
import com.pinnacle.pop.space.IonDrive;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.fleet.Starport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;

import java.util.List;
import java.util.UUID;

/**
 * The Wayfarer: a three-seat courier with an arch drive. The pilot's client flies it, as with boats, and the server
 * owns boarding, hull damage, the jump countdown and the trip between worlds.
 */
public final class Starship extends Entity {
    public static final int JUMP_TICKS = 70;
    private static final float HULL = 50;
    public enum Hull {
        WAYFARER, FALCON, TERN,
        XWING("star_wars_expansion:x_wing_item","X-Wing",4.2f,2.8f,1.7,1.05),
        TIE("star_wars_expansion:tie_fighter_item","TIE-Fighter",4.7f,5.7f,2.85,.3),
        SNOWSPEEDER("star_wars_expansion:snowspeeder_item","Snowspeeder",3.6f,1.7f,1.28,.45),
        // Flight collision width, full height, eye level, engine outlet, pad half-extents, then seats from bow to stern.
        Y_WING("y_wing","BTL Y-wing",7.2f,2.5f,1.85,new Vec3(3.38,1.37,-7.61),4.26,7.61,4.05),
        N1("n1_starfighter","Naboo N-1 Starfighter",7.2f,2.2f,1.85,new Vec3(4.45,1.28,-2.5),5.11,6.8,.6),
        UMBARAN("umbaran_starfighter","Umbaran Starfighter",9f,9.4f,6.3,new Vec3(.6,6.38,-2.69),6.34,4.4,2.4),
        ARC_170("arc_170","ARC-170 Starfighter",8.8f,3.1f,2.2,new Vec3(2.097,1.533,-4.46),8.72,6.09,1.7,0,-2.8),
        DELTA_7B("delta_7b","Delta-7B Jedi Starfighter",9f,9.4f,5.23,new Vec3(4.82,4.68,-1.86),5.85,4.3,-1.64),
        Z95("z95_headhunter","Clone Z-95 Headhunter",8f,2.33f,1.85,new Vec3(1.897,1.289,-6.31),7.25,6.63,-1.3);

        public final ResourceLocation item;
        public final String label;
        final EntityDimensions size;
        final Vec3[] seats;
        final double center;
        final Vec3 engine;
        final double halfSpan, halfLength;

        Hull() {
            item=null; label=null; size=null; seats=null; center=0;
            engine=null; halfSpan=halfLength=0;
        }
        Hull(String id,String label,float width,float height,double center,double z) {
            this(id,label,width,height,center,null,width/2,width/2,z);
        }
        Hull(String id,String label,float width,float height,double center,Vec3 engine,
             double halfSpan,double halfLength,double... stations) {
            this.item=id.contains(":") ? ResourceLocation.parse(id) : ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,id);
            this.label=label;
            this.size=EntityDimensions.fixed(width,height);
            this.center=center;
            this.engine=engine;
            this.halfSpan=halfSpan;
            this.halfLength=halfLength;
            this.seats=new Vec3[stations.length];
            for (int i=0;i<stations.length;i++) seats[i]=new Vec3(0,center-EYE,stations[i]);
        }
        public boolean nativeFighter() {
            return item!=null && item.getNamespace().equals(PinnacleOfPower.MODID);
        }
        public static Hull forItem(ItemStack stack) {
            if (stack.isEmpty()) return null;
            var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
            for (var hull:MODELS) if (hull.item!=null && hull.item.equals(id)) return hull;
            return null;
        }
        public boolean available() {
            return item==null || net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(item);
        }
    }
    private static final Hull[] MODELS=Hull.values();
    public Hull model() { return MODELS[entityData.get(MODEL)]; }
    public boolean fighter() { return model().item!=null; }
    private static final EntityDataAccessor<Integer> MODEL = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Quaternionf> ATTITUDE = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.QUATERNION);
    // Zero means assisted flight. The identity quaternion is a valid manual orientation.
    private static final Quaternionf ASSISTED = new Quaternionf(0,0,0,0);
    private Quaternionf attitude, previousAttitude;
    private static final EntityDimensions SHUTTLE = EntityDimensions.fixed(5.8f, 3.6f);
    private static final EntityDimensions FREIGHTER = EntityDimensions.fixed(13.2f,5.4f);
    private static final EntityDataAccessor<Integer> JUMP = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Integer> DRIVE = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.INT);
    private final IonDrive drive = new IonDrive();
    private int boostUntil;
    public boolean requestingBoost;
    public float burn, burnO;
    public int driveStatus() { return entityData.get(DRIVE); }
    public void requestBoost(boolean held) { boostUntil = held && jumpTicks()==0 ? tickCount+12 : 0; }

    private ResourceLocation course;
    private BlockPos storyFix;
    private UUID storyPilot;

    /** The server journal supplies the fix, including story-only systems absent from the shop chart. */
    public boolean storyJump(ServerPlayer pilot, ResourceLocation id, BlockPos fix) {
        var target=Galaxy.level(pilot.server,id);
        if (getControllingPassenger()!=pilot || jumpTicks()>0 || target==null || target==level()
                || !target.getWorldBorder().isWithinBounds(fix)) return false;
        if (level().getHeight(Heightmap.Types.MOTION_BLOCKING,getBlockX(),getBlockZ())+6>getY()) {
            pilot.displayClientMessage(Component.literal("Climb six blocks above the roofline, then /story fly"),true);
            return false;
        }
        course=id;
        storyFix=fix;
        storyPilot=pilot.getUUID();
        ArrivalChunks.approach(target,level().dimension().location(),fix);
        entityData.set(JUMP,JUMP_TICKS);
        return true;
    }
    private UUID owner, vesselId;
    private boolean jumping;
    private double sampledAltitude=Double.NaN;
    private int nextScan;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYaw, lerpPitch;
    /** Client visuals: bank angle and engine output. */
    public float roll, rollO, power, powerO;
    /** Client sound instances, owned by ShipControls. Typed loosely so the server never loads client classes. */
    public Object engineSound, chargeSound;
    private int airborne, grounded;
    private CompoundTag fighterItem;

    public Starship(EntityType<? extends Starship> type, Level level) {
        super(type, level);
        blocksBuilding = true;
        // Also tells the vanilla floating-vehicle check that this vehicle is meant to fly.
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {
        entityData.define(MODEL, Hull.WAYFARER.ordinal());
        entityData.define(MOVE, 0);
        entityData.define(ATTITUDE, ASSISTED);
        entityData.define(FIX,BlockPos.ZERO);
        entityData.define(JUMP, 0);
        entityData.define(DRIVE, IonDrive.FULL);
        entityData.define(DAMAGE, 0f);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        drive.save(tag);
        if (fighter()) {
            tag.putString("Fighter",model().name());
            if (fighterItem!=null) tag.put("FighterItem",fighterItem.copy());
        }
        tag.putBoolean("Falcon",isFalcon());
        tag.putBoolean("Tern",isShuttle());
        tag.putFloat("HullDamage", damage());
        if (owner != null) tag.putUUID("Owner", owner);
        if (vesselId != null) tag.putUUID("VesselId", vesselId);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        drive.load(tag);
        entityData.set(DRIVE,drive.status());
        setHull(tag.getBoolean("Falcon") ? Hull.FALCON : tag.getBoolean("Tern") ? Hull.TERN : Hull.WAYFARER);
        for (Hull hull:MODELS) if (hull.item!=null && hull.name().equals(tag.getString("Fighter"))) setHull(hull);
        fighterItem=fighter() && tag.contains("FighterItem") ? tag.getCompound("FighterItem").copy() : null;
        entityData.set(DAMAGE, tag.getFloat("HullDamage"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        vesselId = tag.hasUUID("VesselId") ? tag.getUUID("VesselId") : null;
    }

    public void setHull(Hull hull) { entityData.set(MODEL, hull.ordinal()); }
    public void setFalcon() { setHull(Hull.FALCON); }
    public boolean isFalcon() { return entityData.get(MODEL) == Hull.FALCON.ordinal(); }
    public boolean isShuttle() { return entityData.get(MODEL) == Hull.TERN.ordinal(); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MODEL.equals(key)) refreshDimensions();
    }

    @Override public EntityDimensions getDimensions(Pose pose) {
        if (fighter()) return model().size;
        return isFalcon() ? FREIGHTER : isShuttle() ? SHUTTLE : super.getDimensions(pose);
    }

    /** Clear the wings and nose even when the centred flight collision box is narrower. */
    public AABB deploymentBounds() {
        var hull=model();
        var bounds=getBoundingBox();
        if (!hull.nativeFighter()) return bounds;
        double yaw=Math.toRadians(getYRot());
        double c=Math.abs(Math.cos(yaw)), s=Math.abs(Math.sin(yaw));
        double x=c*hull.halfSpan+s*hull.halfLength;
        double z=s*hull.halfSpan+c*hull.halfLength;
        return bounds.minmax(new AABB(getX()-x,bounds.minY,getZ()-z,getX()+x,bounds.maxY,getZ()+z));
    }

    @Override protected Component getTypeName() {
        if (fighter()) return Component.literal(model().label);
        return isShuttle() ? SpaceRegistry.TERN.get().getDescription() : isFalcon() ? SpaceRegistry.FALCON.get().getDescription() : super.getTypeName();
    }

    private ItemStack hullItem() {
        if (fighter() && !model().available()) return ItemStack.EMPTY;
        var item = new ItemStack(fighter() ? net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(model().item) : isShuttle() ? SpaceRegistry.TERN.get() : isFalcon() ? SpaceRegistry.FALCON.get() : SpaceRegistry.STARSHIP.get());
        if (fighter() && fighterItem!=null) {
            var original=ItemStack.of(fighterItem);
            if (original.is(item.getItem())) item=original.copyWithCount(1);
        }
        if (hasCustomName()) item.setHoverName(getCustomName());
        return item;
    }

    public ItemStack packedHull() {
        var item = hullItem();
        if (item.isEmpty()) return item;
        var state = item.getOrCreateTagElement("Docked");
        drive.save(state);
        state.putFloat("HullDamage",damage());
        return item;
    }

    public void restoreHull(ItemStack item) {
        if (fighter()) {
            var original=item.copyWithCount(1);
            original.removeTagKey("Docked");
            fighterItem=original.save(new CompoundTag());
        }
        var state = item.getTagElement("Docked");
        if (state == null) return;
        drive.load(state);
        entityData.set(DRIVE,drive.status());
        entityData.set(DAMAGE,Mth.clamp(state.getFloat("HullDamage"),0,HULL));
    }

    public UUID owner() { return owner; }
    public UUID vesselId() { return vesselId; }

    public void claim(ServerPlayer player) {
        this.owner = player.getUUID();
        if (this.vesselId == null) this.vesselId = UUID.randomUUID();
        PlayerIdentity.registerShip(player, this);
    }

    /** Ticks left before the jump, or 0 when no jump is charging. */
    public int jumpTicks() { return entityData.get(JUMP); }
    public float damage() { return entityData.get(DAMAGE); }
    public float hull() { return 1 - Mth.clamp(damage() / HULL, 0, 1); }

    // ------------------------------------------------------------------ crew

    @Override public InteractionResult interact(Player p, InteractionHand hand) {
        if (fighter() && !model().available()) {
            p.displayClientMessage(Component.literal("Install Star Wars Expansion to pilot this ship."),true);
            return InteractionResult.FAIL;
        }
        if (isFalcon() && p.isSecondaryUseActive()) {
            if (p instanceof ServerPlayer sp) FalconCabin.enter(sp,this);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (p.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!canAddPassenger(p)) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (level().dimension().location().equals(FleetCommand.DECK)) {
            if (p instanceof ServerPlayer pilot) FleetCommand.launchShuttle(pilot,this);
            return InteractionResult.CONSUME;
        }
        if (!p.startRiding(this)) return InteractionResult.PASS;
        if (owner == null && p instanceof ServerPlayer sp && getControllingPassenger() == sp) claim(sp);
        if (isFalcon()) p.displayClientMessage(Component.translatable("starship.pinnacleofpower.falcon_deck"),true);
        return InteractionResult.CONSUME;
    }

    @Override protected boolean canAddPassenger(Entity e) { return e instanceof Player && getPassengers().size() < seats().length; }
    @Override public LivingEntity getControllingPassenger() { return getFirstPassenger() instanceof Player p ? p : null; }

    /**
     * Crew positions in ship space, pilot first. Wayfarer crew sit low in the cockpit well, with only their upper bodies
     * above the deck, so a body drawn in first person never lies across the hull. Freighter crew sit in its side
     * cockpit tube (the freighter model is drawn at twice ship scale).
     */
    private static final Vec3[] WAYFARER_SEATS = {new Vec3(0, .2, .75), new Vec3(.36, .22, -.7), new Vec3(-.36, .22, -.7)},
            FALCON_SEATS = {new Vec3(-6.8, 2.2, 4.75), new Vec3(-6.3, 2.2, 3.35), new Vec3(-7.3, 2.2, 3.35)};
    private static final Vec3[] TERN_SEATS = {new Vec3(0,.6,2.52),
            new Vec3(1.12,.6,.12), new Vec3(-1.12,.6,.12), new Vec3(1.12,.6,-1.55), new Vec3(-1.12,.6,-1.55)};
    private Vec3[] seats() { return fighter() ? model().seats : isShuttle() ? TERN_SEATS : isFalcon() ? FALCON_SEATS : WAYFARER_SEATS; }
    private static final double EYE = 1.62;

    @Override protected void positionRider(Entity rider, MoveFunction move) {
        int seat = getPassengers().indexOf(rider);
        if (seat < 0 || seat >= seats().length) return;
        // Riders stay upright while the hull pitches. Anchor the eye, not the feet, so the view never swings out of
        // the cockpit and into the seat behind it.
        Vec3 eye = local(seats()[seat].add(0, EYE, 0));
        double feet = eye.y - (rider instanceof LivingEntity living ? living.getEyeHeight(Pose.STANDING) : EYE);
        move.accept(rider, eye.x, feet + rider.getMyRidingOffset() + .35, eye.z);
    }

    public double pivot() { return fighter() ? model().center : isFalcon() ? 2.8 : isShuttle() ? 1.85 : 1.5; }

    public Vec3 seatEye(Entity rider, float partial) {
        int index = getPassengers().indexOf(rider);
        if (index < 0 || index >= seats().length) return rider.getEyePosition(partial);
        Vec3 eye = seats()[index].add(0, EYE, 0);
        if (index == 0 && isShuttle()) eye = eye.subtract(0, 0, Mth.lerp(partial, aisleO, aisle));
        return transform(eye, partial).add(getPosition(partial));
    }

    public boolean manualFlight() { return attitude != null; }
    public boolean acceptsSteering() {
        return jumpTicks() == 0 && entityData.get(FIX).equals(BlockPos.ZERO) && getControllingPassenger() != null;
    }

    /** The pilot predicts locally. The server relays the same orientation to riders and observers. */
    public void setAttitude(Quaternionf value) {
        if (value != null) {
            if (!acceptsSteering() || !value.isFinite() || Math.abs(value.lengthSquared() - 1) > .002f) return;
            value = new Quaternionf(value).normalize();
            if (!level().isClientSide) entityData.set(MOVE, 0);
        }
        attitude = value;
        if (!level().isClientSide) entityData.set(ATTITUDE, value == null ? ASSISTED : value);
    }

    public Quaternionf rotation(float partial) {
        if (manualFlight()) {
            return previousAttitude == null || partial == 1 ? new Quaternionf(attitude)
                    : new Quaternionf(previousAttitude).slerp(attitude, partial);
        }
        return FlightAttitude.of(Mth.rotLerp(partial,yRotO,getYRot()),
                Mth.lerp(partial,xRotO,getXRot()) + loop(partial), bank(partial));
    }

    /** Hull, cabin and eyes rotate about the same point so changing heading never shifts the seat. */
    private Vec3 transform(Vec3 v, float partial) {
        double axis = pivot();
        return FlightAttitude.rotate(rotation(partial), v.subtract(0,axis,0)).add(0,axis,0);
    }

    public Vec3 local(Vec3 v) { return transform(v, 1).add(position()); }

    // One synced integer contains a move id and elapsed ticks. No transient attitude is saved to disk.
    private static final Aerobatics[] MOVES = Aerobatics.values();
    private int previousMove, currentMove;
    public boolean lookingAround;
    /** Client-only inspection camera. The pilot remains strapped in and retains control. */
    public float aisle, aisleO, aisleTarget;
    public Aerobatics maneuver() {
        int frame = entityData.get(MOVE);
        return frame == 0 ? null : MOVES[(frame >> 8) - 1];
    }

    public void startManeuver(Aerobatics move) {
        if (level().isClientSide || manualFlight() || maneuver() != null || jumpTicks() > 0 || bay != null || onGround()
                || getControllingPassenger() == null || !level().noCollision(this, getBoundingBox().move(0, -1, 0))) return;
        entityData.set(MOVE, (move.ordinal() + 1) << 8);
    }

    private void advanceManeuver() {
        Aerobatics move = maneuver();
        if (move == null) return;
        int frame = entityData.get(MOVE);
        boolean stop = getControllingPassenger() == null || jumpTicks() > 0 || bay != null
                || (frame & 255) >= move.duration(isFalcon());
        entityData.set(MOVE, stop ? 0 : frame + 1);
    }

    private float angle(int frame, boolean vertical) {
        if (frame == 0) return 0;
        Aerobatics move = MOVES[(frame >> 8) - 1];
        return move.vertical == vertical ? move.angle(frame & 255, isFalcon()) : 0;
    }

    public float loop(float partial) {
        return Mth.rotLerp(partial, angle(previousMove, true), angle(currentMove, true));
    }

    public float bank(float partial) {
        return Mth.lerp(partial, rollO, roll)
                + Mth.rotLerp(partial, angle(previousMove, false), angle(currentMove, false));
    }

    @Override protected void removePassenger(Entity e) {
        if (e == getControllingPassenger()) {
            setAttitude(null);
            previousAttitude = null;
            boostUntil = 0;
            requestingBoost = lookingAround = false;
            aisle = aisleO = aisleTarget = 0;
            if (!level().isClientSide) entityData.set(MOVE, 0);
        }
        super.removePassenger(e);
        if (jumping || level().isClientSide || onGround() || !(e instanceof ServerPlayer p)) return;
        // Bailing out in flight should not be fatal.
        PowerData.setNoFallUntil(p, level().getGameTime() + 900);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 300, 0, false, false));
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity e) {
        double exit = fighter() ? model().halfSpan+1 : isFalcon() ? 10.6 : isShuttle() ? 4.3 : 2.4;
        for (double side : new double[]{exit, -exit}) {
            Vec3 at = position().add(new Vec3(side, .1, 0).yRot(-getYRot() * Mth.DEG_TO_RAD));
            if (level().noCollision(e, e.getDimensions(Pose.STANDING).makeBoundingBox(at))) return at;
        }
        return new Vec3(getX(), getBoundingBox().maxY + .1, getZ());
    }

    // Vehicle movement belongs to the local pilot. The server assigns and rechecks the
    // actual bay, with a holding fix above it until both the deck and corridor are ready.
    private static final EntityDataAccessor<BlockPos> FIX = SynchedEntityData.defineId(Starship.class, EntityDataSerializers.BLOCK_POS);
    private BlockPos bay;
    private int approachTicks;

    public static int dock(ServerPlayer p, boolean cancel) {
        if (!(p.getVehicle() instanceof Starship ship) || ship.getControllingPassenger()!=p) {
            p.sendSystemMessage(Component.literal("Take the pilot seat first."));
            return 0;
        }
        if (cancel) {
            ship.release();
            p.sendSystemMessage(Component.literal("Manual flight."));
            return 1;
        }
        var port=Starport.get(p.serverLevel());
        if (port==null || ship.jumpTicks()>0 || ship.bay!=null) {
            p.sendSystemMessage(Component.literal("No new approach available. Use /dock cancel for manual flight."));
            return 0;
        }
        var at=port.assign(ship);
        if (at==null || !ship.blockPosition().closerThan(at,165) || ship.getY()<at.getY()+42) {
            p.sendSystemMessage(Component.literal(at==null ? "No clear bays." :
                    "Approach within 165 m and at or above "+at.above(42).toShortString()+"."));
            return 0;
        }
        ship.approach(port,at,p);
        return 1;
    }

    private void approach(Starport port,BlockPos at,ServerPlayer pilot) {
        bay=at;
        approachTicks=0;
        entityData.set(FIX,at.above(46));
        pilot.sendSystemMessage(Component.literal("Automatic landing  •  Bay "+port.number(at)+"  •  /dock cancel for manual flight."));
    }

    private void release() {
        bay=null;
        entityData.set(FIX,BlockPos.ZERO);
    }

    public boolean inbound(BlockPos at) { return at.equals(bay); }

    private void guide(ServerLevel level) {
        if (bay==null) return;
        if (!(getControllingPassenger() instanceof ServerPlayer p) || jumpTicks()>0) {
            release();
            return;
        }
        if (++approachTicks%5!=0) return;
        var port=Starport.get(level);
        boolean clear=port!=null && port.clear(this,bay);
        if (!clear && port!=null && approachTicks<=600 && getY()>=bay.getY()+40) {
            // On a cold arrival the parked entities can load after terrain. Reassign at altitude.
            var alternate=port.assign(this);
            if (alternate!=null) {
                bay=alternate;
                entityData.set(FIX,bay.above(46));
                p.sendSystemMessage(Component.literal("Traffic on the pad. Diverting to bay "+port.number(bay)+"."));
                return;
            }
        }
        if (!clear || approachTicks>600) {
            p.sendSystemMessage(Component.literal("Approach interrupted. Manual flight. Retry with /dock."));
            release();
            return;
        }
        if (approachTicks>=15 && port.ready() && Math.hypot(getX()-bay.getX()-.5,getZ()-bay.getZ()-.5)<.5) {
            entityData.set(FIX,bay);
            if (position().distanceToSqr(Vec3.atBottomCenterOf(bay))<.0001) {
                p.sendSystemMessage(Component.literal("Bay "+port.number(bay)+"  •  Dismount and use /spaceport to reach town."));
                release();
                return;
            }
        }
        if (approachTicks%20==0) p.displayClientMessage(Component.literal("Bay "+port.number(bay)+
                (port.ready()?"   ↓  "+Math.max(0,getBlockY()-bay.getY())+" m":"   •   Preparing pier")),true);
    }

    public static Vec3 guidance(Vec3 position,BlockPos fix) {
        Vec3 delta=Vec3.atBottomCenterOf(fix).subtract(position);
        double horizontal=Math.hypot(delta.x,delta.z);
        double gain=Math.min(.18,1.35/Math.max(.01,horizontal));
        double dy=horizontal>.5 && delta.y<0 ? 0 : Mth.clamp(delta.y*.12,-.82,.8);
        return new Vec3(delta.x*gain,Math.abs(delta.y)<.075 && horizontal<.5 ? delta.y : dy,delta.z*gain);
    }

    private void autopilot() {
        var fix=entityData.get(FIX);
        if (fix.equals(BlockPos.ZERO)) return;
        setXRot(Mth.approach(getXRot(),0,4));
        setYRot(Mth.approachDegrees(getYRot(),180,5));
        setDeltaMovement(guidance(position(),fix));
    }

    // ------------------------------------------------------------------ flight

    @Override public void tick() {
        super.tick();
        previousAttitude = attitude;
        if (!acceptsSteering()) {
            if (manualFlight()) setAttitude(null);
        } else if (level().isClientSide && !isControlledByLocalInstance()) {
            var received = entityData.get(ATTITUDE);
            attitude = received.equals(ASSISTED) ? null : received;
        }
        if (!level().isClientSide) advanceManeuver();
        previousMove = currentMove;
        currentMove = entityData.get(MOVE);
        lerp();
        if (isControlledByLocalInstance()) {
            if (level().isClientSide) {
                boolean manual=entityData.get(FIX).equals(BlockPos.ZERO);
                client(manual);
                if (!manual) autopilot();
            }
            else drift();
            move(MoverType.SELF, getDeltaMovement());
        } else {
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide) client(false);
        }
        checkInsideBlocks();
        if (level() instanceof ServerLevel server) {
            if (jumpTicks()>0 || getControllingPassenger()==null) boostUntil = 0;
            guide(server);
            drive.tick(tickCount < boostUntil);
            int status = drive.status() | (Galaxy.isOrbit(server) ? IonDrive.ORBIT : 0);
            if (tickCount%4==0 || ((driveStatus()^status)&~127)!=0) entityData.set(DRIVE,status);
            if (owner!=null && tickCount%100==0) PlayerIdentity.updateShipLocation(server.getServer(),this);
            if (isFalcon() && tickCount%20==0) FalconCabin.track(this);
            if (damage() > 0 && tickCount % 40 == 0) entityData.set(DAMAGE, Math.max(0, damage() - 1));
            touchdown();
            if (jumpTicks() > 0) charge(server);
            else if (getControllingPassenger() instanceof ServerPlayer pilot && tickCount % 4 == 0) {
                if (tickCount%20==0 || Double.isNaN(sampledAltitude)) {
                    // Client-driven vehicles often report zero server velocity. Sample actual height instead.
                    boolean orbit=Galaxy.isOrbit(server);
                    if (orbit ? getY()<=160 && (Double.isNaN(sampledAltitude) || getY()<sampledAltitude) :
                            getY()>=server.getMaxBuildHeight()-68 && getY()>sampledAltitude) {
                        var ahead=Galaxy.boundary(server,orbit ? 48 : Double.MAX_VALUE);
                        if (ahead!=null && ahead!=server)
                            ArrivalChunks.approach(ahead,server.dimension().location(),blockPosition());
                    }
                    sampledAltitude=getY();
                }
                if (Galaxy.isOrbit(server) && tickCount>=nextScan && getY()>48) {
                    SurfaceScan.survey(this,server);
                    nextScan=tickCount+(getY()>180 ? 100 : tickCount<=4 || getY()<90 ? 16 : 40);
                }
                var destination = Galaxy.boundary(server, getY());
                if (destination != null && destination != server) {
                    travel(destination);
                } else if (tickCount % 40 == 0 && Galaxy.isOrbit(server)) {
                    pilot.displayClientMessage(FleetCommand.beacon(pilot), true);
                } else if (tickCount % 40 == 0 && getY() > server.getMaxBuildHeight() - 80
                        && Galaxy.boundary(server, Double.MAX_VALUE) != null) {
                    pilot.displayClientMessage(Component.translatable("starship.pinnacleofpower.ascent", server.getMaxBuildHeight()+32), true);
                }
            }
        }
    }

    /** A hovering pilot also moves by zero, so test for support under the hull. */
    public boolean resting() {
        return onGround() || !level().noCollision(this, getBoundingBox().move(0, -.2, 0).deflate(.05, 0, .05));
    }

    private void touchdown() {
        if (getControllingPassenger() == null) {
            airborne = grounded = 0;
            return;
        }
        if (resting()) {
            if (airborne > 30) level().playSound(null, this, (isFalcon() ? ShipSounds.FALCON_LANDING : ShipSounds.WAYFARER_LANDING).get(),
                    getSoundSource(), isFalcon() ? 2.2f : 1.5f, .95f + random.nextFloat() * .1f);
            airborne = 0;
            grounded++;
        } else if (++airborne == 4 && grounded > 20) {
            level().playSound(null, this, (isFalcon() ? ShipSounds.FALCON_TAKEOFF : ShipSounds.WAYFARER_TAKEOFF).get(),
                    getSoundSource(), isFalcon() ? 2.2f : 1.5f, .95f + random.nextFloat() * .1f);
            grounded = 0;
        } else if (airborne > 4) grounded = 0;
    }

    private void client(boolean piloting) {
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.pinnacle.pop.client.ShipControls.tick(this, piloting));
    }

    /** An empty ship settles on the ground, or holds position above the void. */
    private void drift() {
        Vec3 v = getDeltaMovement().scale(.9);
        boolean ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) > level().getMinBuildHeight();
        setDeltaMovement(v.x, onGround() || !ground ? 0 : Math.max(-.3, v.y - .03), v.z);
        setXRot(getXRot() * .85f);
    }

    private void lerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps <= 0) return;
        setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps, getZ() + (lerpZ - getZ()) / lerpSteps);
        setYRot(getYRot() + (float) Mth.wrapDegrees(lerpYaw - getYRot()) / lerpSteps);
        setXRot(getXRot() + (float) (lerpPitch - getXRot()) / lerpSteps);
        lerpSteps--;
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        lerpX = x; lerpY = y; lerpZ = z; lerpYaw = yaw; lerpPitch = pitch; lerpSteps = steps;
    }

    /** Move an unoccupied craft through the hangar boundary, retaining its hull and registry IDs. */
    public Starship transferEmpty(ServerLevel target, Vec3 at, float yaw) {
        if (isVehicle() || isRemoved() || jumpTicks()!=0 || level()==target
                || !target.getWorldBorder().isWithinBounds(BlockPos.containing(at))) return null;
        var next = ModEntities.STARSHIP.get().create(target);
        if (next == null) return null;
        target.getChunkAt(BlockPos.containing(at));
        next.restoreFrom(this);
        next.moveTo(at.x, at.y, at.z, yaw, 0);
        next.setDeltaMovement(Vec3.ZERO);
        if (!target.noCollision(next) || !target.addFreshEntity(next)) return null;
        setRemoved(RemovalReason.CHANGED_DIMENSION);
        if (next.isFalcon()) FalconCabin.track(next);
        PlayerIdentity.updateShipLocation(target.getServer(), next);
        return next;
    }

    // ------------------------------------------------------------------ travel

    /** Starts the jump countdown, or returns the reason it cannot start. */
    public Component plot(ServerPlayer pilot, ResourceLocation to) {
        if (getControllingPassenger() != pilot) return Component.translatable("starship.pinnacleofpower.not_pilot");
        if (jumpTicks() > 0) return Component.translatable("starship.pinnacleofpower.busy");
        var world = Galaxy.destination(pilot.server, to);
        if (world == null) return Component.translatable("starship.pinnacleofpower.unknown");
        if (level().dimension().location().equals(to)) return Component.translatable("starship.pinnacleofpower.here");
        if (!Galaxy.freeTravel(pilot) && Credits.get(pilot) < Galaxy.fare(level(), world))
            return Component.translatable("starship.pinnacleofpower.poor");
        if (level().getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) > getY() + 2)
            return Component.translatable("starship.pinnacleofpower.roof");
        course = to;
        ArrivalChunks.approach(Galaxy.level(pilot.server,to),level().dimension().location(),blockPosition());
        // Clients play the charge from the countdown itself, so an aborted jump falls silent.
        entityData.set(JUMP, JUMP_TICKS);
        return null;
    }

    public Vec3 exhaust(int side) {
        var engine=model().engine;
        if (engine!=null) return new Vec3(side*engine.x,engine.y,engine.z);
        return switch (model()) {
            case XWING -> new Vec3(side*1.9,1.48,-3.8);
            case TIE -> new Vec3(side*.37,2.85,-1);
            case SNOWSPEEDER -> new Vec3(side*1.4,.67,-2.7);
            default -> new Vec3(side*.62,.75,-3.35);
        };
    }

    private void charge(ServerLevel level) {
        if (course == null || !(getControllingPassenger() instanceof ServerPlayer pilot)) {
            abort();
            return;
        }
        if (storyPilot!=null && !storyPilot.equals(pilot.getUUID())) { abort(); return; }
        int left = jumpTicks() - 1;
        Vec3 tail = local(fighter() ? exhaust(0) : isShuttle() ? new Vec3(0,1.35,-5.2) : isFalcon() ? new Vec3(0,2.8,-10.9) : new Vec3(0, .8, -3.3));
        level.sendParticles(ParticleTypes.END_ROD, tail.x, tail.y, tail.z, 4, .5, .4, .5, .06);
        entityData.set(JUMP, left);
        if (left > 0) return;
        var to = Galaxy.destination(level.getServer(), course);
        ServerLevel target = Galaxy.level(level.getServer(), course);
        course = null;
        if (storyFix!=null) {
            var fix=storyFix;
            abort();
            if (target!=null && target!=level) travel(target,fix);
            return;
        }
        if (to == null || target == null || target == level) return;
        // Fare is taken at departure, so an aborted countdown costs nothing.
        if (!Galaxy.freeTravel(pilot) && !Credits.spend(pilot, Galaxy.fare(level, to))) {
            pilot.displayClientMessage(Component.translatable("starship.pinnacleofpower.poor"), true);
            return;
        }
        travel(target);
    }

    private void abort() {
        storyFix=null;
        storyPilot=null;
        course = null;
        entityData.set(JUMP, 0);
    }

    /** Moves the ship and everyone aboard, arriving in open air above the surface. */
    public Starship travel(ServerLevel target) { return travel(target,null); }

    private Starship travel(ServerLevel target, BlockPos fix) {
        Starship next = ModEntities.STARSHIP.get().create(target);
        if (next == null) return null;
        var border = target.getWorldBorder();
        double x = Mth.clamp(getX(), border.getMinX() + 32, border.getMaxX() - 32);
        double z = Mth.clamp(getZ(), border.getMinZ() + 32, border.getMaxZ() - 32);
        var id=target.dimension().location();
        var destination=ArrivalChunks.fixed(target,level().dimension().location());
        if (destination==null && fix!=null) destination=fix;
        boolean capital=destination!=null && id.equals(Coruscant.CITY);
        boolean naboo=destination!=null && id.equals(Naboo.WORLD);
        boolean bespin=destination!=null && id.equals(Bespin.WORLD);
        boolean yavin=destination!=null && id.equals(Yavin.WORLD);
        boolean mandalore=destination!=null && id.equals(Mandalore.WORLD);
        boolean kessel=destination!=null && id.equals(Kessel.WORLD);
        boolean tatooine=destination!=null && id.equals(TatooineTowns.WORLD);
        boolean orbitalJump=destination!=null && TrialGenerator.ORBITS.containsValue(id);
        boolean expedition=orbitalJump || destination!=null && TrialGenerator.isSite(target);
        if (destination!=null) {
            x=destination.getX()+.5;
            z=destination.getZ()+.5;
        }
        var port=Starport.get(target);
        var pad=port!=null && getControllingPassenger() instanceof ServerPlayer ? port.assign(this) : null;
        if (pad!=null) {
            x=pad.getX()+.5;
            z=pad.getZ()+.5;
        }
        next.setHull(model());
        target.getChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
        int surface = target.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        double y = Math.min(Math.max(surface, target.getMinBuildHeight() + 64) + 56, Math.max(surface + 4, target.getMaxBuildHeight() - 8));

        if (capital) y = Math.max(surface + 12, 166);
        else if (naboo) y = Math.max(surface + 12, 156);
        // A lower run-in keeps the summit above the nose of the ship in first person.
        else if (yavin) y = Math.max(surface + 12, Yavin.HEART.y+3);
        else if (Galaxy.isOrbit(target)) y = Math.max(160, surface + 8);
        else if (Galaxy.isOrbit(level())) y = Math.max(surface + 8, target.getMaxBuildHeight() - 48);
        if (pad!=null) y=pad.getY()+46;
        while (!target.noCollision(next, next.getBoundingBox().move(x-next.getX(), y-next.getY(), z-next.getZ()))
                && y < target.getMaxBuildHeight()) y += 4;

        level().playSound(null, this, ShipSounds.HYPERSPACE_JUMP.get(), getSoundSource(), 3, isFalcon() ? .82f : 1);
        var captain=getControllingPassenger();
        List<Entity> crew = List.copyOf(getPassengers());
        jumping = true;
        ejectPassengers();
        next.restoreFrom(this);
        next.entityData.set(JUMP, 0);
        next.setDeltaMovement(Vec3.ZERO);
        boolean faceNorth = fix!=null || yavin || kessel || mandalore || bespin || naboo || tatooine || expedition;
        float arriveYaw = capital ? 90 : faceNorth ? 180 : getYRot();
        float arrivePitch = yavin ? 7 : kessel ? 35 : mandalore ? 42 : bespin ? 22 : capital ? 19 : naboo ? 14 : tatooine ? 31 : orbitalJump ? 62 : expedition ? 29 : 0;
        if (pad!=null) {
            arriveYaw=180;
            arrivePitch=23;
            next.approach(port,pad,(ServerPlayer)captain);
        } else if (port!=null && captain instanceof ServerPlayer pilot) {
            pilot.sendSystemMessage(Component.literal("No free bay. Manual approach. Retry with /dock."));
        }
        var terrain=OrbitalTerrain.of(id);
        boolean reentry=terrain!=null && terrain.world.equals(id) && terrain.orbit.equals(level().dimension().location());
        // Do not snap back to a level, north-facing camera on atmospheric entry.
        if(reentry) arriveYaw=getYRot();
        next.moveTo(x, y, z, arriveYaw, reentry ? getXRot() : 0);
        setRemoved(RemovalReason.CHANGED_DIMENSION);
        target.addDuringTeleport(next);
        if (next.isFalcon()) FalconCabin.track(next);
        PlayerIdentity.updateShipLocation(target.getServer(), next);
        for (Entity e : crew) {
            if (!(e instanceof ServerPlayer p)) continue;
            FlightTransit.aboard(p,target,next.blockPosition(),pad==null ? null : port.origin());
            p.teleportTo(target, x, y, z, !reentry && (pad!=null || capital || faceNorth) ? arriveYaw : p.getYRot(),
                    reentry ? p.getXRot() : arrivePitch);
            if (p.level() != target) continue;
            p.startRiding(next, true);
            p.resetFallDistance();
            arrive(p, target);
            com.pinnacle.pop.smuggling.Smuggling.arrive(p);
            if (expedition && !orbitalJump) p.displayClientMessage(Component.literal("Use /trials on foot for the sanctuary guide."), false);
            if (capital) p.displayClientMessage(Component.translatable("city.pinnacleofpower.arrive"), false);
            else if (bespin) p.displayClientMessage(Component.translatable("bespin.pinnacleofpower.arrive"), false);
            else if (naboo) p.displayClientMessage(Component.translatable("naboo.pinnacleofpower.arrive"), false);
            else if (tatooine) p.displayClientMessage(Component.translatable("tatooine.pinnacleofpower.arrive",
                    TatooineTowns.ESPA, TatooineTowns.LATITUDE), false);
        }
        if(terrain!=null && terrain.orbit.equals(id) && next.isVehicle()) {
            // The first detailed mesh should be centred on the destination, even on a cold jump.
            SurfaceScan.survey(next,target);
            next.nextScan=16;
        }
        target.playSound(null, next, ShipSounds.HYPERSPACE_ARRIVE.get(), next.getSoundSource(), 2.5f, isFalcon() ? .82f : 1);
        return next;
    }

    private static void arrive(ServerPlayer p, ServerLevel level) {
        var world = Galaxy.world(level.dimension().location());
        if (world == null || !Credits.chart(p, world.dimension())) return;
        int reward = Math.round(Galaxy.reward(world)
                * com.pinnacle.pop.mmo.GalacticProfile.creditMultiplier(p, com.pinnacle.pop.mmo.GalacticFaction.GALACTIC_AUTHORITY));
        int paid = Credits.add(p, reward);
        com.pinnacle.pop.mmo.GalacticProfile.addReputation(p, com.pinnacle.pop.mmo.GalacticFaction.GALACTIC_AUTHORITY, 60, "World charted");
        if (paid > 0) Reward.DISCOVERY.send(p,"World charted",Reward.paid(paid));
    }

    // ------------------------------------------------------------------ hull

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().dimension().location().equals(FleetCommand.DECK) || isInvulnerableTo(source) || source.getEntity() != null && hasPassenger(source.getEntity())) return false;
        if (level().isClientSide || isRemoved()) return true;
        if (fighter() && !model().available()) return false;
        boolean creative = source.getEntity() instanceof Player p && p.getAbilities().instabuild;
        entityData.set(DAMAGE, damage() + amount * 2);
        markHurt();
        if (creative || damage() >= HULL) {
            // A wrecked ship folds back into its item. It is too expensive to lose outright.
            if (!creative) spawnAtLocation(hullItem(), .5f);
            level().playSound(null, this, ShipSounds.HULL_BREAK.get(), getSoundSource(), 1.4f, isFalcon() ? .8f : 1);
            discard();
        } else level().playSound(null, this, ShipSounds.HULL_HIT.get(), getSoundSource(), 1,
                (isFalcon() ? .75f : 1) * (.9f + random.nextFloat() * .2f));
        return true;
    }

    @Override public void remove(RemovalReason reason) {
        super.remove(reason);
        if (!level().isClientSide && (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED)
                && owner != null && vesselId != null) {
            PlayerIdentity.unregisterShip(level().getServer(), owner, vesselId);
        }
    }

    /** Never lose a ship to the void: it stops at the bottom of the world. */
    @Override protected void onBelowWorld() { setPos(getX(), level().getMinBuildHeight() - 40, getZ()); setDeltaMovement(Vec3.ZERO); }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean canCollideWith(Entity e) { return !(e instanceof LivingEntity) && super.canCollideWith(e); }
    @Override public ItemStack getPickResult() { return hullItem(); }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(isFalcon() ? 12 : model().nativeFighter() ? 9 : isShuttle() ? 6 : 4); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 192 * 192; }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this); }
}

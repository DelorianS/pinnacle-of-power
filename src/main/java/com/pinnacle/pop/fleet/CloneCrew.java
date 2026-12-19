package com.pinnacle.pop.fleet;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A permanent ship's company. Orders and patrols are local to each crew member's duty station. */
public final class CloneCrew extends PathfinderMob {
    private static final EntityDataAccessor<Integer> POST =
            SynchedEntityData.defineId(CloneCrew.class, EntityDataSerializers.INT);
    private static final byte SALUTE = -54;
    private Player visitor;
    private int hailed = -100, line;
    private BlockPos berth;

    public CloneCrew(EntityType<? extends CloneCrew> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, .24)
                .add(Attributes.FOLLOW_RANGE, 10).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POST, 0);
    }

    public void station(int index, BlockPos home) {
        entityData.set(POST, Math.max(0, index));
        berth = home.immutable();
        restrictTo(berth, bridge() ? 1 : 6);
    }

    public int post() { return entityData.get(POST); }
    public boolean bridge() { return post() < 3; }
    public boolean marshal() { return !bridge() && (post() & 1) == 0; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("CrewPost", post());
        if (berth != null) tag.putLong("CrewBerth", berth.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int index=tag.getInt("CrewPost");
        BlockPos home=tag.contains("CrewBerth") ? BlockPos.of(tag.getLong("CrewBerth")) : blockPosition();
        // A saved watch officer can load after the ship has already been refitted.
        if ((index==1 || index==2) && home.getY()==96+14 && level().dimension().location().equals(FleetCommand.DECK)) {
            home=home.offset(0,-3,2);
        }
        station(index,home);
    }

    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDropLoot() { return false; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new Goal() {
            { setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE)); }
            @Override public boolean canUse() {
                if (visitor != null && tickCount - hailed < 54 && visitor.isAlive() && visitor.level() == level()
                        && distanceToSqr(visitor) < 49) return true;
                visitor = null;
                return false;
            }
            @Override public void start() { getNavigation().stop(); }
            @Override public void tick() {
                if (visitor != null) getLookControl().setLookAt(visitor, 40, 24);
            }
        });
        goalSelector.addGoal(2, new Watch());
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    /** Choose targets relative to the assigned post, so long watches never drift onto another deck. */
    private final class Watch extends WaterAvoidingRandomStrollGoal {
        Watch() {
            super(CloneCrew.this, .83);
            setInterval(52);
        }

        @Override protected Vec3 getPosition() {
            if (berth == null || !level().hasChunkAt(berth)) return null;
            if (bridge() || !isWithinRestriction() || random.nextBoolean())
                return blockPosition().equals(berth) ? null : Vec3.atBottomCenterOf(berth);
            for (int n = 0; n < 4; n++) {
                BlockPos p = berth.offset(random.nextInt(5)-2, 0, random.nextInt(9)-4);
                if (level().hasChunkAt(p) && level().isEmptyBlock(p) && level().isEmptyBlock(p.above())
                        && level().getBlockState(p.below()).isSolidRender(level(), p.below())) return Vec3.atBottomCenterOf(p);
            }
            return null;
        }
    }

    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.DEEPSLATE_TILES_STEP, .12f, 1.17f);
    }

    @Override public void handleEntityEvent(byte event) {
        if (event == SALUTE) hailed = tickCount;
        else super.handleEntityEvent(event);
    }

    public float salute(float age) {
        float t = age - hailed;
        if (t <= 0 || t >= 34) return 0;
        float f = Math.min(1, Math.min(t/7, (34-t)/10));
        return f*f*(3-2*f);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && tickCount - hailed >= 24) {
            visitor = player;
            hailed = tickCount;
            getNavigation().stop();
            level().broadcastEntityEvent(this, SALUTE);
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, .48f, 1.16f + post() % 4 * .1f);
            String role = post()>=15 && post()<15+ShipInterior.DUTIES.length ? ShipInterior.DUTIES[post()-15] : switch (post()) {
                case 0 -> "Helm";
                case 1 -> "Signals";
                case 2 -> "Air control";
                default -> marshal() ? "Marshal" : "Deck chief";
            };
            var title = Component.literal(role + "  /  CT-" + (7310 + post()) + "   ")
                    .withStyle(s -> s.withColor(bridge() ? 0x75CDFF : marshal() ? 0xFFD872 : 0xFF9584));
            player.displayClientMessage(title.append(Component.literal(briefing(line++ % 3))
                    .withStyle(s -> s.withColor(0xF4F7FF))), false);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private String briefing(int cue) {
        if(post()>=15) return switch(cue) {
            case 0 -> switch(post()) {
                case 15,16,17 -> "Both ion cores are stable. Watch the amber feed lines overhead.";
                case 18,19 -> "The blue table tracks our flagship. Engineering is further aft.";
                case 20,21,22 -> "Flight operations are aft. Keep going forward for the cargo holds.";
                case 23,24 -> "Leave the gantry clear. Medical is just past the forward bulkhead.";
                case 25,26 -> "Scanners online. Crew quarters are forward of this bay.";
                case 27,28,29 -> "Quiet watch. Mess is forward, then the trees of the oxygen garden.";
                case 30,31 -> "Hot rations just came up from stores. Take a seat.";
                case 32 -> "These trees were brought aboard from the upper terraces.";
                default -> "The observation blister is at the very tip of the bow.";
            };
            case 1 -> "Use the blue panels with gold floor trim to ride the ship tram.";
            default -> "Sneak while using the tram to travel toward the stern.";
        };
        return switch (post()) {
            case 0 -> switch (cue) {
                case 0 -> "The helm is yours. Right-click the sea lantern to take command.";
                case 1 -> "W and S set thrust. Turn with A and D. Give the stern room to swing.";
                default -> "Space for ascent, Shift for descent. Watch the flight path.";
            };
            case 1 -> switch (cue) {
                case 0 -> "Standing by. Press F at the helm to engage the fleet.";
                case 1 -> "Use Tab to cycle contacts. Left click fires on your mark.";
                default -> "Press C to switch views. Keep an eye on the flanks.";
            };
            case 2 -> switch (cue) {
                case 0 -> "R launches the wing from the helm. Signal again to recall.";
                case 1 -> "Flying the sortie yourself? Right-click a parked fighter on the deck.";
                default -> "Press Esc to return to your station.";
            };
            default -> marshal() ? switch (cue) {
                case 0 -> "Pick a parked fighter and right-click it. I'll clear you for launch.";
                case 1 -> "Port and starboard hangars have four cradles each.";
                default -> "Leaving the ship? Head aft or use /venator leave.";
            } : switch (cue) {
                case 0 -> "Four pads on this side. Right-click a parked fighter to fly.";
                case 1 -> "You can deploy the wing from the helm with R, Commander.";
                default -> "The bridge is up top. Look for the sea lantern to take command.";
            };
        };
    }
}

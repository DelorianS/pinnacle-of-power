package com.pinnacle.pop.life;

import com.pinnacle.pop.net.ConsolePacket;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class Inhabitant extends PathfinderMob {
    private static final byte SPEAK = 62;
    public final Species kind;
    private LivingEntity listener;
    private int until, lastGreeting = -40, nextChat, replyAt;
    private static final byte GREET = -53;
    private int spokeAt = -100, greetedAt = -100;

    public Inhabitant(EntityType<Inhabitant> type, Level level, Species kind) {
        super(type,level);
        this.kind = kind;
        if (kind == Species.CINDER_NEWT)
            setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.LAVA,0);
        goalSelector.addGoal(0,new FloatGoal(this) {
            @Override public boolean canUse() {
                return (kind != Species.CINDER_NEWT || !isInLava()) && super.canUse();
            }
        });
        goalSelector.addGoal(1,new PanicGoal(this,1.55));
        if (kind.citizen()) {
            goalSelector.addGoal(2,new Conversation());
            goalSelector.addGoal(3,new Promenade());
        } else {
            var lure = switch (kind) {
                case CRATER_MITE, IRON_TUSK -> Items.IRON_NUGGET;
                case RUST_SAIL -> Items.RAW_COPPER;
                case CINDER_NEWT -> Items.MAGMA_CREAM;
                case CANOPY_VIX -> Items.SWEET_BERRIES;
                default -> Items.WHEAT;
            };
            goalSelector.addGoal(2,new TemptGoal(this,1.14,Ingredient.of(lure),false));
            goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,.95));
        }
        goalSelector.addGoal(4,new LookAtPlayerGoal(this, Player.class,7));
        goalSelector.addGoal(5,new LookAtPlayerGoal(this, Inhabitant.class,5));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }

    @Override public boolean canStandOnFluid(net.minecraft.world.level.material.FluidState fluid) {
        return kind == Species.CINDER_NEWT && fluid.is(net.minecraft.tags.FluidTags.LAVA);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && kind.citizen() && isEffectiveAi()) socialize();
        if (kind == Species.CINDER_NEWT && isInLava()) {
            // Flowing lava has a lower surface than a full source block.
            if (getFluidTypeHeight(net.minecraftforge.common.ForgeMod.LAVA_TYPE.get()) > .18)
                setDeltaMovement(getDeltaMovement().multiply(.86,.5,.86).add(0,.055,0));
            else setOnGround(true);
        }
    }

    // Stagger the local search. Player conversations always take priority over street chatter.
    private void socialize() {
        if (replyAt == tickCount && listener instanceof Inhabitant other && other.listener == this && inRange())
            sayHello();
        if (listener != null || tickCount < nextChat || (tickCount+getId())%97 != 0
                || getLastHurtByMob()!=null || !onGround()) return;
        for (var other : level().getEntitiesOfClass(Inhabitant.class,getBoundingBox().inflate(4,1,4))) {
            if (other == this || !other.kind.citizen() || !other.isEffectiveAi() || !other.onGround()
                    || other.listener != null || other.tickCount < other.nextChat || other.getLastHurtByMob()!=null
                    || !other.isAlive() || distanceToSqr(other)<2.25 || distanceToSqr(other)>16
                    || !hasLineOfSight(other)) continue;
            startChat(other);
            other.startChat(this);
            other.replyAt = other.tickCount+29;
            sayHello();
            break;
        }
    }

    private void startChat(Inhabitant other) {
        listener = other;
        until = tickCount+63;
        nextChat = tickCount+600+random.nextInt(360);
        getNavigation().stop();
    }

    private void sayHello() {
        playSound(kind.call(),.39f,getVoicePitch());
        level().broadcastEntityEvent(this,GREET);
    }

    @Override public boolean removeWhenFarAway(double distance) { return true; }
    @Override public int getAmbientSoundInterval() { return kind.citizen() ? 195 : 235; }
    @Override protected float getSoundVolume() { return kind.citizen() ? .46f : .62f; }
    @Override protected SoundEvent getAmbientSound() { return kind.call(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return kind.alarm(); }
    @Override protected SoundEvent getDeathSound() { return kind.alarm(); }

    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        if (kind.citizen()) playSound(SoundEvents.DEEPSLATE_TILES_STEP,.12f,1.1f / kind.scale);
        else super.playStepSound(pos,state);
    }

    @Override public void playAmbientSound() {
        if (listener != null || tickCount - lastGreeting < 80) return;
        super.playAmbientSound();
        level().broadcastEntityEvent(this,SPEAK);
    }

    @Override public void handleEntityEvent(byte event) {
        if (event == SPEAK || event == GREET) {
            spokeAt = tickCount;
            if (event == GREET) greetedAt = tickCount;
        }
        else super.handleEntityEvent(event);
    }

    private static float envelope(float elapsed, int duration) {
        if (elapsed<0 || elapsed>duration) return 0;
        float x=Math.min(1,Math.min(elapsed/5,(duration-elapsed)/7));
        return x*x*(3-2*x);
    }

    public float voiceEnvelope(float age) { return envelope(age-spokeAt,kind.citizen()?18:22); }
    public float greetingEnvelope(float age) { return envelope(age-greetedAt,31); }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!kind.citizen() || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player,hand);
        if (player instanceof ServerPlayer visitor && tickCount-lastGreeting >= 20) {
            if (listener instanceof Inhabitant other && other.listener==this) other.listener=null;
            listener = visitor;
            until = tickCount + (kind == Species.ORRI_BROKER ? 600 : 70);
            lastGreeting = tickCount;
            getNavigation().stop();
            playSound(kind.call(),.85f,getVoicePitch());
            level().broadcastEntityEvent(this,GREET);
            if (kind == Species.ORRI_BROKER) {
                ConsolePacket.send(visitor, ConsolePacket.Page.EXCHANGE, true);
            } else if (kind == Species.VELI_GUIDE && level().dimension().location().equals(TatooineTowns.WORLD)) {
                boolean port = Math.abs(getBlockX()-TatooineTowns.EISLEY) < Math.abs(getBlockX()-TatooineTowns.ESPA);
                visitor.displayClientMessage(Component.translatable(port ? "tatooine.pinnacleofpower.guide.port"
                        : "tatooine.pinnacleofpower.guide.market", port ? TatooineTowns.ESPA : TatooineTowns.EISLEY,
                        TatooineTowns.LATITUDE), false);
            } else {
                visitor.displayClientMessage(Component.translatable("dialogue.pinnacleofpower."+kind.id+"."+random.nextInt(4)),false);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public boolean tradingWith(Player player) {
        return kind == Species.ORRI_BROKER && listener == player && inRange();
    }

    private boolean inRange() {
        return listener != null && listener.isAlive() && listener.level() == level() && tickCount < until
                && distanceToSqr(listener) < 36 && hasLineOfSight(listener) && isAlive();
    }

    private final class Conversation extends Goal {
        Conversation() { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() {
            if (inRange()) return true;
            listener = null;
            return false;
        }
        @Override public void tick() { if (listener != null) getLookControl().setLookAt(listener,40,30); }
        @Override public void stop() {
            if (listener instanceof Inhabitant other && other.listener==Inhabitant.this) other.listener=null;
            listener = null;
        }
    }

    /** Prefer long, straight walks along public galleries to short, aimless turns on the spot. */
    private final class Promenade extends WaterAvoidingRandomStrollGoal {
        Promenade() {
            super(Inhabitant.this,1);
            setInterval(22);
        }

        @Override protected Vec3 getPosition() {
            var from = blockPosition();
            for (int attempt=0; attempt<5; attempt++) {
                int distance = (7 + random.nextInt(10)) * (random.nextBoolean() ? -1 : 1);
                var to = random.nextBoolean() ? from.offset(distance,0,0) : from.offset(0,0,distance);
                if (level().hasChunkAt(to) && level().isEmptyBlock(to) && level().isEmptyBlock(to.above())
                        && level().getBlockState(to.below()).isSolidRender(level(),to.below()))
                    return Vec3.atBottomCenterOf(to);
            }
            return super.getPosition();
        }
    }
}

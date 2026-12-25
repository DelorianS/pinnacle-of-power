package com.pinnacle.pop.life;

import com.pinnacle.pop.city.NightLife;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.law.PrisonCrew;
import com.pinnacle.pop.net.ConsolePacket;
import net.minecraft.core.particles.ParticleTypes;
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
    PalaceLife.Post post;
    private LivingEntity listener;
    boolean performing;

    boolean freeToListen() {
        return listener == null && post == null && tickCount >= avoidUntil && tickCount >= quietUntil
                && getLastHurtByMob() == null && onGround() && isAlive() && isEffectiveAi();
    }

    void wave() { level().broadcastEntityEvent(this,GREET); }

    void listen(Inhabitant musician) {
        listener = musician;
        until = tickCount + 44;
        getNavigation().stop();
        wave();
    }
    private int until, lastGreeting = -40, nextChat, replyAt;
    private static final byte GREET = -53, TALK = -65; // -65 to -61 select a recorded phrase
    private int phrase = -1, nextLine, quietUntil, answerAt;
    private Inhabitant caller;
    private int avoidUntil;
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
            goalSelector.addGoal(1,new AvoidEntityGoal<BattleDroid>(this,BattleDroid.class,12,1.25,1.5) {
                private int check;
                @Override public boolean canUse() {
                    if (tickCount < check) return false;
                    check=tickCount+15+random.nextInt(10);
                    return super.canUse();
                }
                @Override public void start() {
                    super.start();
                    avoidUntil=tickCount+90;
                    nextChat=Math.max(nextChat,avoidUntil);
                }
            });
            goalSelector.addGoal(2,new Conversation());
            if (kind == Species.VEYR_NAVIGATOR || kind == Species.VELI_GUIDE)
                goalSelector.addGoal(2,new StreetSet(this));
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
            goalSelector.addGoal(3,new Regroup());
            goalSelector.addGoal(4,new WaterAvoidingRandomStrollGoal(this,.95));
        }
        goalSelector.addGoal(4,new LookAtPlayerGoal(this, Player.class,7));
        goalSelector.addGoal(5,new LookAtPlayerGoal(this, Inhabitant.class,5));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
    }

    public int variant() { return Math.floorMod(getUUID().hashCode(),kind.citizen()?6:3); }

    @Override public boolean canBreatheUnderwater() {
        return kind == Species.GUNGAN_RESIDENT || super.canBreatheUnderwater();
    }

    @Override public boolean canStandOnFluid(net.minecraft.world.level.material.FluidState fluid) {
        return kind == Species.CINDER_NEWT && fluid.is(net.minecraft.tags.FluidTags.LAVA);
    }

    @Override public void aiStep() {
        if (getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA)
                && com.pinnacle.pop.holonet.StreetLife.retire(this)) return;
        // Retire legacy, naturally spawned traffic only. Keep named staff, pets and placed NPCs.
        if (!level().isClientSide && tickCount==1 && kind.citizen() && post==null
                && getSpawnType()==net.minecraft.world.entity.MobSpawnType.NATURAL
                && !hasCustomName() && !isPersistenceRequired() && !isLeashed() && !isPassenger()
                && !Population.citizensAllowed(level().dimension().location())) {
            discard();
            return;
        }
        if (!level().isClientSide && !isPassenger() && getTags().contains(NightLife.RIDER)) {
            discard(); // A transient train was unloaded or removed between stops.
            return;
        }
        if (!level().isClientSide && !isPassenger() && tickCount%60==0 && getTags().contains(NightLife.LOCAL)
                && (getPersistentData().contains("arrived") && level().getGameTime()-getPersistentData().getLong("arrived")>240
                    || !level().hasNearbyAlivePlayer(getX(),getY(),getZ(),60)
                    || !BlockPos.of(getPersistentData().getLong("platform")).closerToCenterThan(position(),22))) {
            discard();
            return;
        }
        super.aiStep();
        if (level().isClientSide && !kind.citizen() && isAlive() && !isInvisible()) trail();
        if (!level().isClientSide && isEffectiveAi()) {
            if (post!=null) PalaceLife.perform(this);
            if (kind.citizen()) socialize();
            else if (caller!=null && tickCount>=answerAt) {
                if (caller.isAlive() && caller.level()==level() && distanceToSqr(caller)<225 && getLastHurtByMob()==null) {
                    getLookControl().setLookAt(caller,45,30);
                    super.playAmbientSound();
                    level().broadcastEntityEvent(this,SPEAK);
                }
                caller=null;
            }
        }
        if (kind == Species.CINDER_NEWT && isInLava()) {
            // Flowing lava has a lower surface than a full source block.
            if (getFluidTypeHeight(net.minecraftforge.common.ForgeMod.LAVA_TYPE.get()) > .18)
                setDeltaMovement(getDeltaMovement().multiply(.86,.5,.86).add(0,.055,0));
            else setOnGround(true);
        }
    }

    /** Local effects only. Stagger their phases without sending a particle packet for each animal. */
    private void trail() {
        int phase=tickCount+getId();
        if ((kind==Species.RIME_STRIDER || kind==Species.IRON_TUSK) && phase%72<3) {
            Vec3 facing=getLookAngle();
            var at=getEyePosition().add(facing.scale(.9));
            level().addParticle(ParticleTypes.POOF,at.x,at.y-.12,at.z,facing.x*.03,.012,facing.z*.03);
        } else if (kind==Species.CINDER_NEWT && phase%18==0) {
            level().addParticle(ParticleTypes.SMALL_FLAME,getRandomX(.4),getY(.75),getRandomZ(.4),0,.02,0);
        } else if ((kind==Species.CRATER_MITE || kind==Species.RUST_SAIL || kind==Species.DUNE_BELLOW)
                && phase%7==0 && onGround() && getDeltaMovement().horizontalDistanceSqr()>.001) {
            var floor=level().getBlockState(blockPosition().below());
            if (floor.isSolid()) level().addParticle(new net.minecraft.core.particles.BlockParticleOption(
                    ParticleTypes.BLOCK,floor),getRandomX(.5),getY()+.08,getRandomZ(.5),0,.06,0);
        }
    }

    // Stagger the local search. Player conversations always take priority over street chatter.
    private void socialize() {
        if (kind == Species.KESH_COURIER && (tickCount+getId())%24 == 0 && StreetSet.below(this))
            ((net.minecraft.server.level.ServerLevel)level()).sendParticles(ParticleTypes.WAX_ON,
                    getX(),getEyeY()+.35,getZ(),3,.13,.08,.13,.05);
        if (performing || tickCount<quietUntil || tickCount<avoidUntil) return;
        if (replyAt == tickCount && listener instanceof Inhabitant other && other.listener == this && inRange())
            sayHello();
        if (listener != null || tickCount < nextChat || (tickCount+getId())%97 != 0
                || getLastHurtByMob()!=null || !onGround()) return;
        for (var other : level().getEntitiesOfClass(Inhabitant.class,getBoundingBox().inflate(4,1,4))) {
            if (other == this || other.performing || !other.kind.citizen() || !other.isEffectiveAi() || !other.onGround()
                    || other.listener != null || other.tickCount < other.nextChat || other.tickCount < other.quietUntil || other.getLastHurtByMob()!=null
                    || !other.isAlive() || distanceToSqr(other)<2.25 || distanceToSqr(other)>16
                    || !hasLineOfSight(other)) continue;
            startChat(other);
            other.startChat(this);
            other.replyAt = other.tickCount+38;
            sayHello();
            break;
        }
    }

    private void startChat(Inhabitant other) {
        listener = other;
        until = tickCount+78;
        nextChat = tickCount+600+random.nextInt(360);
        getNavigation().stop();
    }

    private void sayHello() {
        playSound(kind.call(),.39f,getVoicePitch());
        wave();
    }

    /** Individual register stays stable after reloading. Small per-utterance shifts keep repeats natural. */
    private float register() {
        int voice = (int)((getUUID().getMostSignificantBits() >>> 8) & 15);
        return .925f+voice*.01f;
    }

    @Override public float getVoicePitch() {
        return register()+(random.nextFloat()-.5f)*.055f;
    }

    public void speakToVisitor() {
        if (!kind.citizen() || tickCount < quietUntil) return;
        // Both sides know the UUID and phrase, so timing needs only the entity event.
        if (phrase<0) phrase=random.nextInt(kind.phrases());
        else phrase=(phrase+1+random.nextInt(kind.phrases()-1))%kind.phrases();
        quietUntil=tickCount+5+(int)Math.ceil(kind.track(phrase).length()/register());
        playSound(kind.speech(phrase),.77f,register());
        level().broadcastEntityEvent(this,(byte)(TALK+phrase));
    }

    @Override public boolean shouldBeSaved() {
        return post==null && !PrisonCrew.member(this) && !getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA)
                && !getTags().contains(NightLife.LOCAL) && !getTags().contains(NightLife.RIDER) && super.shouldBeSaved();
    }
    @Override public boolean canChangeDimensions() { return post==null && super.canChangeDimensions(); }
    @Override protected boolean shouldDropLoot() { return post==null && super.shouldDropLoot(); }
    @Override public boolean removeWhenFarAway(double distance) { return post==null; }
    @Override public int getAmbientSoundInterval() { return kind.citizen() ? 360 : 255; }
    @Override protected float getSoundVolume() { return kind.citizen() ? .46f : .62f; }
    @Override protected SoundEvent getAmbientSound() { return kind.call(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return kind.alarm(); }
    @Override protected SoundEvent getDeathSound() { return kind.alarm(); }

    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        if (kind.citizen()) playSound(SoundEvents.DEEPSLATE_TILES_STEP,.12f,1.1f / kind.scale);
        else super.playStepSound(pos,state);
    }

    @Override public void playAmbientSound() {
        if (listener != null || tickCount < avoidUntil || tickCount < quietUntil || tickCount - lastGreeting < 80) return;
        super.playAmbientSound();
        level().broadcastEntityEvent(this,SPEAK);
        if (kind.citizen() || random.nextInt(3)!=0) return;
        // A single answering call with no recursive broadcast through the group.
        for (var peer : level().getEntitiesOfClass(Inhabitant.class,getBoundingBox().inflate(14,5,14))) {
            if (peer.kind!=kind || !peer.isEffectiveAi() || peer.caller!=null || peer.tickCount<peer.quietUntil
                    || distanceToSqr(peer)<9 || !hasLineOfSight(peer)) continue;
            peer.caller=this;
            peer.answerAt=peer.tickCount+28+random.nextInt(12);
            peer.quietUntil=peer.answerAt+100;
            quietUntil=tickCount+125;
            break;
        }
    }

    @Override public void handleEntityEvent(byte event) {
        boolean talking = event>=TALK && event<TALK+kind.phrases();
        if (event == SPEAK || event == GREET || talking) {
            phrase = talking ? event-TALK : -1;
            spokeAt = tickCount;
            if (event != SPEAK) greetedAt = tickCount;
        }
        else super.handleEntityEvent(event);
    }

    private static float envelope(float elapsed, int duration) {
        if (elapsed<0 || elapsed>duration) return 0;
        float x=Math.min(1,Math.min(elapsed/5,(duration-elapsed)/7));
        return x*x*(3-2*x);
    }

    public float voiceEnvelope(float age) {
        if (phrase<0) return envelope(age-spokeAt,kind.citizen()?22:20);
        String track=kind.track(phrase);
        float frame=(age-spokeAt)*register();
        int i=(int)frame;
        if (frame<0 || i+1>=track.length()) return 0;
        int a=Character.digit(track.charAt(i),16), b=Character.digit(track.charAt(i+1),16);
        return (a+(b-a)*(frame-i))/15f;
    }
    public float greetingEnvelope(float age) { return envelope(age-greetedAt,31); }

    @Override public boolean isPushable() {
        return !PrisonCrew.member(this) && !getTags().contains("pop_port_market") && !getTags().contains(NightLife.COUNTER)
                && !getTags().contains(NightLife.LOCAL) && super.isPushable();
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (getTags().contains(NightLife.COUNTER) || getTags().contains("pop_port_market") && kind==Species.ORRI_BROKER) {
            if (player instanceof ServerPlayer visitor && tradingWith(player)) {
                if (tickCount-lastGreeting>=20) {
                    speakToVisitor();
                    lastGreeting=tickCount;
                }
                ConsolePacket.send(visitor,ConsolePacket.Page.EXCHANGE,true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!kind.citizen() || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player,hand);
        if (player instanceof ServerPlayer visitor && tickCount-lastGreeting >= 20) {
            if (listener instanceof Inhabitant other && other.listener==this) other.listener=null;
            listener = visitor;
            until = tickCount + (kind == Species.ORRI_BROKER ? 600 : 70);
            lastGreeting = tickCount;
            getNavigation().stop();
            speakToVisitor();
            until=Math.max(until,quietUntil);
            if (kind == Species.ORRI_BROKER) {
                ConsolePacket.send(visitor, ConsolePacket.Page.EXCHANGE, true);
            } else if (kind == Species.KESH_COURIER && StreetSet.below(this)) {
                com.pinnacle.pop.city.WorksDispatch.contact(visitor);
            } else if (post!=null) {
                visitor.displayClientMessage(post.line(nextLine++),false);
            } else if (kind == Species.VELI_GUIDE && level().dimension().location().equals(TatooineTowns.WORLD)) {
                boolean port = Math.abs(getBlockX()-TatooineTowns.EISLEY) < Math.abs(getBlockX()-TatooineTowns.ESPA);
                visitor.displayClientMessage(Component.translatable(port ? "tatooine.pinnacleofpower.guide.port"
                        : "tatooine.pinnacleofpower.guide.market", port ? TatooineTowns.ESPA : TatooineTowns.EISLEY,
                        TatooineTowns.LATITUDE), false);
            } else {
                if (!com.pinnacle.pop.holonet.Reputation.greet(visitor,this,nextLine))
                    visitor.displayClientMessage(LocalTalk.line(this,nextLine),false);
                nextLine++;
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public boolean tradingWith(Player player) {
        if (getTags().contains(NightLife.COUNTER)) {
            var shop=NightLine.shop(player);
            return shop!=null && shop.vendor==kind && level()==player.level() && isAlive()
                    && distanceToSqr(player)<36 && hasLineOfSight(player);
        }
        if (kind!=Species.ORRI_BROKER) return false;
        if (getTags().contains("pop_port_market")) return isAlive() && player.level()==level()
                && distanceToSqr(player)<36 && hasLineOfSight(player)
                && com.pinnacle.pop.space.PortMarkets.port(level().dimension().location())!=null;
        return listener == player && inRange();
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

    /** A separated animal catches up to an older member. Strict ID ordering prevents follow loops. */
    private final class Regroup extends Goal {
        private Inhabitant leader;
        private int retry;

        Regroup() { setFlags(java.util.EnumSet.of(Flag.MOVE)); }

        @Override public boolean canUse() {
            if (tickCount < retry) return false;
            retry=tickCount+80+random.nextInt(60);
            leader=null;
            double best=256;
            for (var peer : level().getEntitiesOfClass(Inhabitant.class,getBoundingBox().inflate(16,5,16))) {
                if (peer.kind!=kind || peer.getId()>=getId() || !peer.isAlive() || !peer.isEffectiveAi()) continue;
                double distance=distanceToSqr(peer);
                if (distance<49) return false;
                if (distance<best && hasLineOfSight(peer)) {
                    best=distance;
                    leader=peer;
                }
            }
            return leader!=null;
        }
        @Override public void start() { getNavigation().moveTo(leader,1.05); }
        @Override public boolean canContinueToUse() {
            return leader.isAlive() && distanceToSqr(leader)>12 && !getNavigation().isDone() && tickCount<retry;
        }
        @Override public void stop() { leader=null; getNavigation().stop(); }
    }

    /** Prefer long, straight walks along public galleries to short, aimless turns on the spot. */
    private final class Promenade extends WaterAvoidingRandomStrollGoal {
        Promenade() {
            super(Inhabitant.this,1);
            setInterval(22);
        }

        @Override protected Vec3 getPosition() {
            if (getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA)) return null;
            if (getTags().contains(NightLife.LOCAL)) return NightLife.walk(Inhabitant.this);
            var from = blockPosition();
            if (post!=null) {
                var home=getRestrictCenter();
                if (!isWithinRestriction(from)) return Vec3.atBottomCenterOf(home);
                int r=post.radius()-1;
                if (r==0 || random.nextInt(3)!=0) return null;
                var to=home.offset(random.nextInt(2*r+1)-r,0,random.nextInt(2*r+1)-r);
                if (!isWithinRestriction(to) || !level().hasChunkAt(to) || !level().isEmptyBlock(to)
                        || !level().isEmptyBlock(to.above()) || !level().getBlockState(to.below()).isSolid()) return null;
                return Vec3.atBottomCenterOf(to);
            }
            for (int attempt=0; attempt<5; attempt++) {
                int distance = (7 + random.nextInt(10)) * (random.nextBoolean() ? -1 : 1);
                var to = random.nextBoolean() ? from.offset(distance,0,0) : from.offset(0,0,distance);
                if (isWithinRestriction(to) && level().hasChunkAt(to) && level().isEmptyBlock(to) && level().isEmptyBlock(to.above())
                        && level().getBlockState(to.below()).isSolidRender(level(),to.below()))
                    return Vec3.atBottomCenterOf(to);
            }
            return super.getPosition();
        }
    }
}

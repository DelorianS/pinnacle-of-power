package com.pinnacle.pop.kessel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** One shift at the working face. The level owns these actors, the journal owns the checkpoints. */
public final class WookieeMiner extends PathfinderMob implements GeoEntity {
    private static final String[] NAMES = {"Ruurra", "Korruk", "Haarlo"};
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(WookieeMiner.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FREE = SynchedEntityData.defineId(WookieeMiner.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WORK = SynchedEntityData.defineId(WookieeMiner.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation MINE = RawAnimation.begin().thenLoop("mine");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int strikes, workTicks;

    public WookieeMiner(EntityType<? extends WookieeMiner> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
        setMaxUpStep(1.05f);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 36).add(Attributes.MOVEMENT_SPEED, .31)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(INDEX, 0);
        entityData.define(FREE, false);
        entityData.define(WORK, false);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "shift", 3, state ->
                state.setAndContinue(free() ? (state.isMoving() ? WALK : IDLE) : entityData.get(WORK) ? MINE : IDLE)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    public int index() { return entityData.get(INDEX); }
    public boolean free() { return entityData.get(FREE); }

    public void traveller(int index) {
        entityData.set(INDEX,index);
        entityData.set(FREE,true);
        setCustomName(Component.literal(NAMES[index]));
    }

    @Override public boolean shouldBeSaved() {
        return !getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA) && super.shouldBeSaved();
    }

    void station(int index) {
        entityData.set(INDEX, index);
        setCustomName(Component.literal(NAMES[index]));
        BlockPos p = Kessel.FACE.offset((index-1)*5, 0, 0);
        moveTo(p.getX()+.5, p.getY(), p.getZ()+.25, 180, 0);
        setYBodyRot(180);
        setYHeadRot(180);
    }

    void release() {
        entityData.set(FREE, true);
        setYRot(0);
        setYHeadRot(0);
        setYBodyRot(0);
        playSound(SoundEvents.CHAIN_BREAK, .8f, .8f);
    }

    @Override public void tick() {
        if (getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA)
                && com.pinnacle.pop.holonet.StreetLife.retire(this)) return;
        super.tick();
        if (!(level() instanceof ServerLevel world) || free()) return;
        setYRot(180);
        setYBodyRot(180);
        setYHeadRot(180);
        BlockPos rock = blockPosition().north(2).above();
        var vein = world.getBlockState(rock);
        boolean work = vein.is(Kessel.VEIN.get());
        // Stagger the first swing, then time impacts to the downstroke of each 1.2s clip.
        work &= tickCount > index()*8;
        entityData.set(WORK, work);
        if (!work) { workTicks = 0; return; }
        if (++workTicks%24 != 15) return;
        playSound(SoundEvents.DEEPSLATE_BREAK, .54f, .84f+.12f*index());
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, vein), getX(), getY()+1.24,
                rock.getZ()+1.12, 7, .16, .19, .09, .06);
        // Chip samples off the seam without excavating the quest room or building up item piles.
        if (++strikes%14 == 0 && world.getEntitiesOfClass(ItemEntity.class, new AABB(rock).inflate(4),
                item -> item.getItem().is(Kessel.SPICE.get())).isEmpty()) {
            Block.popResource(world, rock.south(), new ItemStack(Kessel.SPICE.get()));
        }
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
            if (getTags().contains(com.pinnacle.pop.holonet.StreetLife.EXTRA)) {
                playSound(Kessel.CALL.get(),.75f,1);
                com.pinnacle.pop.holonet.StreetLife.reunion(p,this);
            } else PrisonBreak.get(p.serverLevel()).talk(p, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}

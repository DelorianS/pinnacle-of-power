package com.pinnacle.pop.entity;

import com.pinnacle.pop.client.fx.PowerFx;
import com.pinnacle.pop.power.impl.MeteorCall;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Purely visual + timing carrier for Meteor Call. Its flight path is deterministic (start, target, duration are sent
 * in the spawn packet), so the client computes the exact same position every tick: perfectly smooth, no jitter.
 */
public class MeteorEntity extends Entity implements GeoEntity, IEntityAdditionalSpawnData {
    private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("animation.meteor.spin");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Vec3 start = Vec3.ZERO, target = Vec3.ZERO;
    private int duration = 20;
    private float radius = 6;
    private UUID owner;
    private boolean impacted;

    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static MeteorEntity create(ServerLevel level, ServerPlayer owner, Vec3 start, Vec3 target, int duration, float radius) {
        MeteorEntity m = new MeteorEntity(ModEntities.METEOR.get(), level);
        m.start = start; m.target = target; m.duration = duration; m.radius = radius;
        m.owner = owner == null ? null : owner.getUUID();
        m.setPos(start);
        m.xo = start.x; m.yo = start.y; m.zo = start.z;
        return m;
    }

    /** Position along the flight at progress t (0..1). Accelerates like a real fall. */
    public Vec3 posAt(double t) {
        double e = t * t * (0.35 + 0.65 * t);
        return start.lerp(target, Mth.clamp(e, 0, 1));
    }

    public Vec3 flightDir() { return target.subtract(start).normalize(); }
    public float progress(float partial) { return Mth.clamp((tickCount + partial) / duration, 0f, 1f); }

    @Override
    public void tick() {
        super.tick();
        setPos(posAt(Math.min(1.0, tickCount / (double) duration)));
        if (level().isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PowerFx.meteorTrail(this));
        } else if (tickCount >= duration) {
            impactNow();
        }
    }

    /** Lands the meteor exactly once. Also called by a server-side fallback timer. */
    public void impactNow() {
        if (impacted || level().isClientSide) return;
        impacted = true;
        ServerPlayer p = owner == null ? null : ((ServerLevel) level()).getServer().getPlayerList().getPlayer(owner);
        MeteorCall.impact((ServerLevel) level(), p, target, radius);
        discard();
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    @Override
    public void writeSpawnData(FriendlyByteBuf b) {
        b.writeDouble(start.x); b.writeDouble(start.y); b.writeDouble(start.z);
        b.writeDouble(target.x); b.writeDouble(target.y); b.writeDouble(target.z);
        b.writeVarInt(duration); b.writeFloat(radius);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf b) {
        start = new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
        target = new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
        duration = b.readVarInt(); radius = b.readFloat();
        setPos(start); xo = start.x; yo = start.y; zo = start.z;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spin", 0, state -> state.setAndContinue(SPIN)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}

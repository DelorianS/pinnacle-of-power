package com.pinnacle.pop.jetpack;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.JetpackMissile;
import com.pinnacle.pop.item.JetpackItem;
import com.pinnacle.pop.net.JetpackSyncPacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.network.PacketDistributor;

import java.lang.reflect.Field;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Authoritative Mandalorian jetpack propulsion, hover stabilization, dorsal missile trigger,
 * fall-damage cushioning, and state synchronization.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class JetpackFlight {
    public static final class State {
        public int fuel;
        public int missileCd;
        public boolean thrusting;
        public boolean hovering;
        public long lastBurnTick = -1000;
        public int syncTick;
        boolean loadedFromStack;
    }

    private static final Map<UUID, State> STATES = new WeakHashMap<>();
    private static final Field ABOVE_GROUND_TICKS = findAboveGroundField();

    private JetpackFlight() {}

    private static Field findAboveGroundField() {
        try {
            return ObfuscationReflectionHelper.findField(ServerGamePacketListenerImpl.class, "f_9737_");
        } catch (Throwable t) {
            return null;
        }
    }

    private static void clearAboveGround(ServerPlayer player) {
        if (ABOVE_GROUND_TICKS == null || player.connection == null) return;
        try {
            ABOVE_GROUND_TICKS.setInt(player.connection, 0);
        } catch (Throwable ignored) {}
    }

    public static ItemStack equipped(LivingEntity entity) {
        if (entity == null) return ItemStack.EMPTY;
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        return chest.getItem() instanceof JetpackItem ? chest : ItemStack.EMPTY;
    }

    private static State stateFor(Player player, ItemStack stack) {
        State st = STATES.computeIfAbsent(player.getUUID(), k -> new State());
        if (!st.loadedFromStack && !stack.isEmpty()) {
            st.fuel = JetpackItem.getFuel(stack);
            st.missileCd = JetpackItem.getMissileCd(stack);
            st.loadedFromStack = true;
        }
        return st;
    }

    public static int getFuel(Player player) {
        ItemStack stack = equipped(player);
        return stack.isEmpty() ? 0 : stateFor(player, stack).fuel;
    }

    public static int getMissileCd(Player player) {
        ItemStack stack = equipped(player);
        return stack.isEmpty() ? 0 : stateFor(player, stack).missileCd;
    }

    public static boolean tryFireMissile(ServerPlayer player) {
        ItemStack stack = equipped(player);
        if (stack.isEmpty() || player.isSpectator()) return false;
        JetpackItem jp = (JetpackItem) stack.getItem();
        State st = stateFor(player, stack);
        if (st.missileCd > 0) return false;
        JetpackMissile.fire(player, jp.variant);
        st.missileCd = player.getAbilities().instabuild ? 20 : jp.variant.missileCooldown;
        JetpackItem.setMissileCd(stack, st.missileCd);
        syncToTracking(player, jp.variant, st);
        return true;
    }

    public static void applyInput(ServerPlayer player, boolean thrust, boolean hover, boolean fireMissile) {
        ItemStack stack = equipped(player);
        if (stack.isEmpty()) return;
        JetpackItem jp = (JetpackItem) stack.getItem();
        State st = stateFor(player, stack);
        boolean canFly = !player.isSpectator() && !player.isPassenger() && !player.getAbilities().flying;
        boolean nextThrust = canFly && thrust && (st.fuel > 0 || player.getAbilities().instabuild);
        boolean nextHover = canFly && hover && !nextThrust && !player.onGround()
                && (st.fuel > 0 || player.getAbilities().instabuild);

        if (nextThrust && !st.thrusting) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    Arsenal.JETPACK_IGNITE.get(), SoundSource.PLAYERS, 0.72f, 1.0f);
        }
        boolean stateChanged = nextThrust != st.thrusting || nextHover != st.hovering;
        st.thrusting = nextThrust;
        st.hovering = nextHover;

        boolean fired = fireMissile && tryFireMissile(player);
        if (stateChanged && !fired) {
            syncToTracking(player, jp.variant, st);
        }
    }

    /** Applies thrust or hover velocity impulse to the player (called client-side for responsiveness and mirrored server-side). */
    public static void applyFlightVelocity(Player player, JetpackItem.Variant v, boolean thrust, boolean hover,
                                           double forwardInput, double strafeInput) {
        Vec3 vel = player.getDeltaMovement();
        if (thrust) {
            double rise = vel.y < -0.1 ? vel.y + 0.13 : vel.y + v.thrustAccel;
            double vy = Math.min(v.maxRise, rise);

            Vec3 h = steerVector(player, forwardInput, strafeInput).scale(v.horizAccel);
            double vx = vel.x + h.x;
            double vz = vel.z + h.z;
            double hSpeed = Math.hypot(vx, vz);
            if (hSpeed > v.maxHoriz) {
                double scale = v.maxHoriz / hSpeed;
                vx *= scale;
                vz *= scale;
            }
            player.setDeltaMovement(vx, vy, vz);
            player.resetFallDistance();
        } else if (hover) {
            double vy = Mth.clamp(vel.y * 0.65 + 0.04, -0.06, 0.14);
            Vec3 h = steerVector(player, forwardInput, strafeInput).scale(0.045);
            double vx = Mth.clamp(vel.x * 0.92 + h.x, -v.maxHoriz * 0.72, v.maxHoriz * 0.72);
            double vz = Mth.clamp(vel.z * 0.92 + h.z, -v.maxHoriz * 0.72, v.maxHoriz * 0.72);
            player.setDeltaMovement(vx, vy, vz);
            player.resetFallDistance();
        }
    }

    private static Vec3 steerVector(Player player, double forwardInput, double strafeInput) {
        if (Math.abs(forwardInput) < 0.01 && Math.abs(strafeInput) < 0.01) {
            // If thrusting while not pressing WASD, give zero horizontal drift unless moving slightly along look?
            // Keeping pure vertical lift when no WASD pressed gives crisp Mandalorian control; WASD steers cleanly.
            return Vec3.ZERO;
        }
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw);
        double cos = Mth.cos(yaw);
        Vec3 forward = new Vec3(-sin, 0, cos);
        Vec3 right = new Vec3(-cos, 0, -sin);
        Vec3 combined = forward.scale(forwardInput).add(right.scale(-strafeInput));
        return combined.lengthSqr() > 1e-4 ? combined.normalize() : Vec3.ZERO;
    }

    /** Server tick step for state fuel/cooldowns/impulse (callable directly from tests as well). */
    public static void tickServerState(ServerPlayer player) {
        ItemStack stack = equipped(player);
        if (stack.isEmpty()) {
            State st = STATES.get(player.getUUID());
            if (st != null && (st.thrusting || st.hovering)) {
                st.thrusting = false;
                st.hovering = false;
                Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                        new JetpackSyncPacket(player.getId(), (short) 0, (short) 1, (short) 0, (byte) 0));
            }
            return;
        }

        JetpackItem jp = (JetpackItem) stack.getItem();
        JetpackItem.Variant v = jp.variant;
        State st = stateFor(player, stack);
        boolean creative = player.getAbilities().instabuild;
        long gameTime = player.level().getGameTime();

        if (st.missileCd > 0) st.missileCd--;

        if (player.isSpectator() || player.isPassenger() || player.getAbilities().flying) {
            st.thrusting = false;
            st.hovering = false;
        }

        if (st.thrusting && (st.fuel > 0 || creative)) {
            if (!creative) {
                float save = com.pinnacle.pop.mmo.GalacticProfile.jetpackFuelSaveChance(player);
                if (save <= 0f || player.getRandom().nextFloat() >= save) {
                    st.fuel = Math.max(0, st.fuel - 1);
                }
            }
            st.lastBurnTick = gameTime;
            player.fallDistance = 0f;
            clearAboveGround(player);
            if (st.fuel == 0 && !creative) st.thrusting = false;
        } else if (st.hovering && !player.onGround() && (st.fuel > 0 || creative)) {
            if (!creative && (st.syncTick & 1) == 0) st.fuel = Math.max(0, st.fuel - 1);
            st.lastBurnTick = gameTime;
            player.fallDistance = 0f;
            clearAboveGround(player);
            if (st.fuel == 0 && !creative) st.hovering = false;
        } else {
            st.thrusting = false;
            if (player.onGround()) st.hovering = false;
            int regen = player.onGround() ? 3 : (st.syncTick % 3 == 0 ? 1 : 0);
            if (st.fuel < v.maxFuel && regen > 0) {
                st.fuel = Math.min(v.maxFuel, st.fuel + regen);
            }
        }

        // Persist NBT periodically so disconnecting or logging out saves exact fuel/cooldown
        if (st.syncTick % 10 == 0 || st.thrusting || st.hovering) {
            JetpackItem.setFuel(stack, st.fuel);
            JetpackItem.setMissileCd(stack, st.missileCd);
        }

        if (++st.syncTick % 5 == 0 || st.thrusting || st.hovering || st.missileCd > 0 || st.fuel < v.maxFuel) {
            syncToTracking(player, v, st);
        }
    }

    private static void syncToTracking(ServerPlayer player, JetpackItem.Variant v, State st) {
        if (player.connection == null) return;
        byte flags = (byte) ((st.thrusting ? 1 : 0) | (st.hovering ? 2 : 0));
        Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new JetpackSyncPacket(player.getId(), (short) st.fuel, (short) v.maxFuel, (short) st.missileCd, flags));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.player instanceof ServerPlayer sp) {
            tickServerState(sp);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        ItemStack stack = equipped(player);
        if (stack.isEmpty()) return;
        State st = stateFor(player, stack);
        long sinceBurn = player.level().getGameTime() - st.lastBurnTick;
        if (st.thrusting || st.hovering || (sinceBurn >= 0 && sinceBurn <= 25)) {
            event.setCanceled(true);
        }
    }
}

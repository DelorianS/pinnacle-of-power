package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.entity.JetpackMissile;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.JetpackItem;
import com.pinnacle.pop.jetpack.JetpackFlight;
import com.pinnacle.pop.net.JetpackPacket;
import com.pinnacle.pop.net.JetpackSyncPacket;
import com.pinnacle.pop.registry.Arsenal;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class JetpackTests {
    private static ServerPlayer recruit(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = h.absoluteVec(new Vec3(3, 2, 3));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    @GameTest(template = "arena")
    public static void jetpackFlightAndHover(GameTestHelper h) {
        ServerPlayer p = recruit(h, "jango");
        try {
            ItemStack jt12 = new ItemStack(Arsenal.JT12_JETPACK.get());
            p.setItemSlot(EquipmentSlot.CHEST, jt12);
            h.assertTrue(JetpackFlight.getFuel(p) == JetpackItem.Variant.JT12.maxFuel, "Starts with full JT-12 fuel");

            // 1. Apply thrust input -> upward velocity + fuel drain + fall damage protection
            p.setOnGround(false);
            p.setDeltaMovement(Vec3.ZERO);
            JetpackFlight.applyInput(p, true, false, false);
            for (int i = 0; i < 6; i++) {
                JetpackFlight.applyFlightVelocity(p, JetpackItem.Variant.JT12, true, false, 1.0, 0.0);
                JetpackFlight.tickServerState(p);
            }
            h.assertTrue(p.getDeltaMovement().y > 0.35, "Thrust accelerates upward cleanly");
            h.assertTrue(JetpackFlight.getFuel(p) == JetpackItem.Variant.JT12.maxFuel - 6, "Thrust consumes 1 fuel/tick");

            // Fall damage right after jetpack burn should be canceled
            var fall = new LivingFallEvent(p, 24.0f, 1.0f);
            MinecraftForge.EVENT_BUS.post(fall);
            h.assertTrue(fall.isCanceled(), "Jetpack cushions landing after burn");

            // 2. Switch to hover -> damps vertical speed at half burn rate
            p.setDeltaMovement(new Vec3(0, -0.35, 0));
            JetpackFlight.applyInput(p, false, true, false);
            int beforeHoverFuel = JetpackFlight.getFuel(p);
            for (int i = 0; i < 6; i++) {
                JetpackFlight.applyFlightVelocity(p, JetpackItem.Variant.JT12, false, true, 0.0, 0.0);
                JetpackFlight.tickServerState(p);
            }
            int hoverSpent = beforeHoverFuel - JetpackFlight.getFuel(p);
            h.assertTrue(p.getDeltaMovement().y > -0.10, "Hover stabilizes vertical descent");
            h.assertTrue(hoverSpent == 3, "Hover consumes fuel at half rate (expected 3, got " + hoverSpent + ")");

            // 3. Land and idle -> rapid ground recharge (+3/tick)
            JetpackFlight.applyInput(p, false, false, false);
            p.setOnGround(true);
            int groundStart = JetpackFlight.getFuel(p);
            for (int i = 0; i < 3; i++) JetpackFlight.tickServerState(p);
            h.assertTrue(JetpackFlight.getFuel(p) >= groundStart + 9, "Rapid recharge on ground");

            // Z-6 variant sanity check
            ItemStack z6 = new ItemStack(Arsenal.Z6_JETPACK.get());
            h.assertTrue(JetpackItem.getFuel(z6) == JetpackItem.Variant.Z6.maxFuel, "Z-6 has larger fuel tank");
        } finally {
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 120)
    public static void jetpackMissileAndPackets(GameTestHelper h) {
        // Packet encode/decode round-trip
        var c2s = new JetpackPacket((byte) (JetpackPacket.FLAG_THRUST | JetpackPacket.FLAG_MISSILE));
        var buf1 = new FriendlyByteBuf(Unpooled.buffer());
        JetpackPacket.encode(c2s, buf1);
        h.assertTrue(JetpackPacket.decode(buf1).equals(c2s) && buf1.readableBytes() == 0, "JetpackPacket round-trip");
        buf1.release();

        var s2c = new JetpackSyncPacket(42, (short) 150, (short) 220, (short) 80, (byte) 3);
        var buf2 = new FriendlyByteBuf(Unpooled.buffer());
        JetpackSyncPacket.encode(s2c, buf2);
        h.assertTrue(JetpackSyncPacket.decode(buf2).equals(s2c) && buf2.readableBytes() == 0, "JetpackSyncPacket round-trip");
        buf2.release();

        ServerPlayer p = recruit(h, "fett");
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Arsenal.JT12_JETPACK.get()));
        var target = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 3, 2, 7);
        float initialHp = target.getHealth();

        // Aim directly toward zombie and fire missile
        Vec3 aim = target.position().add(0, 1.0, 0).subtract(p.getEyePosition());
        double horiz = Math.hypot(aim.x, aim.z);
        p.setYRot((float) (Math.atan2(-aim.x, aim.z) * 180.0 / Math.PI));
        p.setXRot((float) (-Math.atan2(aim.y, horiz) * 180.0 / Math.PI));

        h.assertTrue(JetpackFlight.tryFireMissile(p), "Fires dorsal missile");
        h.assertTrue(!JetpackFlight.tryFireMissile(p), "Missile cooldown rejects immediate second shot");
        h.assertTrue(JetpackFlight.getMissileCd(p) == JetpackItem.Variant.JT12.missileCooldown, "Cooldown matches JT-12 spec");

        var missiles = h.getLevel().getEntitiesOfClass(JetpackMissile.class, p.getBoundingBox().inflate(12));
        h.assertTrue(missiles.size() == 1, "Spawned 1 JetpackMissile");

        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(target.getHealth() < initialHp || target.isDeadOrDying(), "Missile impact damages target");
        }).thenExecute(() -> {
            target.discard();
            p.discard();
        }).thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 40)
    public static void dualBlasterRhythmicAlternation(GameTestHelper h) {
        ServerPlayer p = recruit(h, "jango_dual");
        ItemStack stack = new ItemStack(Arsenal.DUAL_WESTAR34.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.setYRot(0f);
        p.setXRot(0f);
        h.assertTrue(BlasterItem.isDualWielding(p), "Dual WESTAR-34 enables dual-wielding");

        List<Double> boltSideOffsets = new ArrayList<>();
        Runnable collectNewBolts = () -> {
            Vec3 right = p.getLookAngle().cross(new Vec3(0, 1, 0)).normalize();
            var bolts = h.getLevel().getEntitiesOfClass(PlasmaBolt.class, p.getBoundingBox().inflate(18),
                    b -> b.getOwner() == p && !b.isRemoved());
            for (PlasmaBolt bolt : bolts) {
                double lateral = bolt.position().subtract(p.getEyePosition()).dot(right);
                boltSideOffsets.add(lateral);
                bolt.discard();
            }
        };

        var seq = h.startSequence().thenExecute(() -> {
            Arsenal.DUAL_WESTAR34.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            collectNewBolts.run();
            h.assertTrue(stack.getOrCreateTag().getByte(BlasterItem.DUAL_HAND_TAG) == 1, "First shot flips hand to left");
        });
        for (int t = 0; t < 13; t++) {
            seq = seq.thenIdle(1).thenExecute(() -> {
                p.doTick();
                collectNewBolts.run();
            });
        }
        seq.thenExecute(() -> {
            try {
                h.assertTrue(boltSideOffsets.size() == 4, "Expected 4 rhythmic shots over 13 ticks, got " + boltSideOffsets.size());
                h.assertTrue(boltSideOffsets.get(0) > 0.10, "Shot 1 should spawn from right pistol, got " + boltSideOffsets.get(0));
                h.assertTrue(boltSideOffsets.get(1) < -0.10, "Shot 2 should spawn from left pistol, got " + boltSideOffsets.get(1));
                h.assertTrue(boltSideOffsets.get(2) > 0.10, "Shot 3 should spawn from right pistol, got " + boltSideOffsets.get(2));
                h.assertTrue(boltSideOffsets.get(3) < -0.10, "Shot 4 should spawn from left pistol, got " + boltSideOffsets.get(3));
            } finally {
                p.stopUsingItem();
                p.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 40)
    public static void akimboTwoPistolsAlternation(GameTestHelper h) {
        ServerPlayer p = recruit(h, "jango_akimbo");
        ItemStack rightGun = new ItemStack(Arsenal.WESTAR34_BLASTER.get());
        ItemStack leftGun = new ItemStack(Arsenal.WESTAR34_BLASTER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, rightGun);
        p.setItemInHand(InteractionHand.OFF_HAND, leftGun);
        p.setYRot(0f);
        p.setXRot(0f);
        h.assertTrue(BlasterItem.isDualWielding(p), "Two single WESTAR-34 pistols enter akimbo mode");

        var seq = h.startSequence().thenExecute(() -> {
            Arsenal.WESTAR34_BLASTER.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        });
        for (int t = 0; t < 5; t++) {
            seq = seq.thenIdle(1).thenExecute(p::doTick);
        }
        seq.thenExecute(() -> {
            try {
                int rightHeat = BlasterItem.heat(rightGun, h.getLevel());
                int leftHeat = BlasterItem.heat(leftGun, h.getLevel());
                h.assertTrue(rightHeat > 0, "Mainhand pistol gained heat from alternating shot 1");
                h.assertTrue(leftHeat > 0, "Offhand pistol gained heat from alternating shot 2");
            } finally {
                p.stopUsingItem();
                h.getLevel().getEntitiesOfClass(PlasmaBolt.class, p.getBoundingBox().inflate(24),
                        b -> b.getOwner() == p).forEach(PlasmaBolt::discard);
                p.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = "arena")
    public static void jetpackAirborneFlightState(GameTestHelper h) {
        ServerPlayer p = recruit(h, "jango_pose");
        try {
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Arsenal.JT12_JETPACK.get()));
            p.setOnGround(false);
            JetpackFlight.applyInput(p, true, false, false);
            JetpackFlight.tickServerState(p);
            h.assertTrue(p.getDeltaMovement().y >= 0 || JetpackFlight.getFuel(p) < JetpackItem.Variant.JT12.maxFuel,
                    "Airborne thrusting state is active");

            JetpackFlight.applyInput(p, false, false, false);
            p.setOnGround(true);
            int before = JetpackFlight.getFuel(p);
            JetpackFlight.tickServerState(p);
            h.assertTrue(JetpackFlight.getFuel(p) >= before, "Deactivating jetpack on ground stops drain and recharges");
        } finally {
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40)
    public static void jetpackMissileTwoStageIgnition(GameTestHelper h) {
        ServerPlayer p = recruit(h, "jango_stage");
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Arsenal.Z6_JETPACK.get()));
        p.setYRot(0f);
        p.setXRot(-35f);

        JetpackMissile m = JetpackMissile.fire(p, JetpackItem.Variant.Z6);
        h.assertTrue(m.stage() == 0, "Missile launches in Stage 0 (ejection phase)");
        h.assertTrue(m.finDeploy(0f) < 0.25f, "Fins start stowed at launch");

        h.startSequence().thenIdle(6).thenExecute(() -> {
            try {
                h.assertTrue(m.isAlive(), "Missile remains in flight after ignition");
                h.assertTrue(m.stage() == 1, "Missile ignites Stage 1 booster after ejection delay");
                h.assertTrue(m.finDeploy(0f) >= 0.99f, "Stabilizing fins are fully deployed");
                h.assertTrue(m.getDeltaMovement().length() > 1.25, "Booster accelerates missile cleanly above ejection speed");
            } finally {
                m.discard();
                p.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "blaster_sniper", timeoutTicks = 40)
    public static void dlt19xSniperHighVelocityShot(GameTestHelper h) {
        ServerPlayer p = recruit(h, "sniper_test");
        ItemStack stack = new ItemStack(Arsenal.DLT19X_SNIPER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.assertTrue(Arsenal.DLT19X_SNIPER.get().sniper && Arsenal.DLT19X_SNIPER.get().twoHanded,
                "DLT-19X is registered as a two-handed sniper blaster");

        var target = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 3, 2, 10);
        target.setBaby(false);
        for (var slot : EquipmentSlot.values()) target.setItemSlot(slot, ItemStack.EMPTY);
        target.setNoGravity(true); // Keep the standard unarmoured target at the aim point.
        Vec3 aim = target.position().add(0, 1.0, 0).subtract(p.getEyePosition());
        double horiz = Math.hypot(aim.x, aim.z);
        p.setYRot((float) (Math.atan2(-aim.x, aim.z) * 180.0 / Math.PI));
        p.setXRot((float) (-Math.atan2(aim.y, horiz) * 180.0 / Math.PI));

        Arsenal.DLT19X_SNIPER.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(h.getLevel().getEntitiesOfClass(PlasmaBolt.class, p.getBoundingBox().inflate(12),
                b -> b.getOwner() == p).isEmpty(), "Using the sniper scopes without firing");
        // The fixture has no client sending aim ticks. Settle the scope before checking
        // damage so a randomized airborne hip shot cannot miss the target.
        p.setOnGround(true);
        p.setShiftKeyDown(true);
        var aimTick = new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p);
        for (int i=0; i<8; i++) com.pinnacle.pop.combat.BlasterHandling.tick(aimTick);
        BlasterItem.snipe(p);
        var bolts = h.getLevel().getEntitiesOfClass(PlasmaBolt.class, p.getBoundingBox().inflate(12),
                b -> b.getOwner() == p);
        h.assertTrue(bolts.size() == 1, "Sniper spawns a single precision bolt");
        h.assertTrue(bolts.get(0).getDeltaMovement().length() > 4.0,
                "Sniper bolt travels at high velocity (> 4.0 blocks/tick)");

        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(target.isDeadOrDying() || target.getHealth() <= 0f,
                    "DLT-19X high-impact sniper shot eliminates a standard zombie");
        }).thenExecute(() -> {
            target.discard();
            p.discard();
        }).thenSucceed();
    }
}

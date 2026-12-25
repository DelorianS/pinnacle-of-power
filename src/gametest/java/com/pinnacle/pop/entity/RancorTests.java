package com.pinnacle.pop.entity;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.entity.Rancor.Attack.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class RancorTests {
    private static ServerPlayer rider(GameTestHelper h, String name) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name));
        player.connection = new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(h.absoluteVec(new Vec3(5.5, 2, 8.5)));
        level.addNewPlayer(player);
        return player;
    }

    private static Rancor beast(GameTestHelper h) {
        for (int x = 1; x <= 9; x++) for (int z = 1; z <= 9; z++)
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        return h.spawn(ModEntities.RANCOR.get(), 5, 2, 5);
    }

    private static void leave(ServerPlayer p) {
        p.stopRiding();
        p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "arena", batch = "rancor", timeoutTicks = 180)
    public static void wildThenTamed(GameTestHelper h) {
        var beast = beast(h);
        var p = rider(h, "Keeper");
        h.assertFalse(p.startRiding(beast), "Cannot ride a wild rancor");
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(beast.getTarget() == p && beast.attack() != NONE, "Hunting a survival player");
        }).thenExecute(() -> {
            var other = rider(h, "Intruder");
            try {
                p.setItemInHand(MAIN_HAND, new ItemStack(Items.BEEF, 3));
                for (int i = 0; i < 3; i++) {
                    h.assertFalse(beast.isTame(), "Needs all three meals");
                    beast.interact(p, MAIN_HAND);
                }
                h.assertTrue(p.getMainHandItem().isEmpty() && beast.isOwnedBy(p), "Consumed meat and bonded");
                h.assertTrue(beast.attack() == NONE && beast.getTarget() == null && !beast.canAttack(p), "Interrupted hunt");
                var saved = beast.saveWithoutId(new CompoundTag());
                var loaded = ModEntities.RANCOR.get().create(h.getLevel());
                loaded.load(saved);
                h.assertTrue(loaded.isTame() && loaded.isOwnedBy(p) && !loaded.removeWhenFarAway(20000), "Persistent owner");
                h.assertFalse(other.startRiding(beast), "Strangers cannot mount");
                beast.interact(p, MAIN_HAND);
                h.assertTrue(beast.getControllingPassenger() == p, "Empty hand mounts");
                h.assertFalse(beast.riderAttack(other, REACH), "Strangers cannot issue orders");
                p.stopRiding();
                h.assertTrue(Math.abs(p.getY() - beast.getY()) < 1 && !p.getBoundingBox().intersects(beast.getBoundingBox()),
                        "Safe dismount at ground level");
                beast.setHealth(40);
                p.setItemInHand(MAIN_HAND, new ItemStack(Items.MUTTON));
                beast.interact(p, MAIN_HAND);
                h.assertTrue(beast.getHealth() == 52 && p.getMainHandItem().isEmpty(), "Owner can heal the mount");
            } finally {
                leave(other);
                leave(p);
            }
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "rancor", timeoutTicks = 100)
    public static void riderAttacks(GameTestHelper h) {
        var beast = beast(h);
        var p = rider(h, "Handler");
        beast.tame(p);
        p.setYRot(0);
        h.assertTrue(p.startRiding(beast), "Mounted");
        var front = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 2, 9);
        var behind = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 2, 2);
        var stationary = h.spawn(EntityType.HUSK, 3, 2, 3);
        stationary.setNoAi(true);
        stationary.setOnGround(false);
        var pet = h.spawnWithNoFreeWill(EntityType.WOLF, 8, 2, 5);
        pet.tame(p);
        var flying = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 2, 3, 5);
        flying.setNoGravity(true);
        h.startSequence().thenIdle(3).thenExecute(() -> {
            h.assertTrue(beast.riderAttack(p, REACH), "Ready");
            h.assertFalse(beast.riderAttack(p, STOMP), "Cannot chain during windup");
            p.setYRot(180);
        }).thenIdle(9).thenExecute(() -> {
            h.assertTrue(front.getHealth() == 100, "Reach lands no earlier than tick 10");
        }).thenIdle(1).thenExecute(() -> {
            h.assertTrue(front.getHealth() == 88 && behind.getHealth() == 100, "Locked forward reach");
            h.assertTrue(front.getLastDamageSource().getDirectEntity() == beast
                    && front.getLastDamageSource().getEntity() == p, "Credit the rider for the rancor's attack");
            h.assertFalse(beast.riderAttack(p, REACH), "Recovery blocks repeat");
            p.stopRiding();
        }).thenIdle(2).thenExecute(() -> {
            h.assertTrue(p.startRiding(beast) && !beast.riderAttack(p, REACH), "Remounting cannot skip recovery");
        }).thenIdle(12).thenExecute(() -> {
            h.assertTrue(beast.riderAttack(p, STOMP), "Ready on tick 24");
        }).thenIdle(13).thenExecute(() -> {
            h.assertTrue(behind.getHealth() == 100, "Stomp windup");
            h.assertTrue(stationary.getHealth() == stationary.getMaxHealth() && !stationary.onGround(),
                    "Immobile target standing on the arena floor without a ground flag");
        }).thenIdle(1).thenExecute(() -> {
            h.assertTrue(behind.getHealth() == 85, "Ground damage behind mount on tick 14");
            h.assertTrue(stationary.getHealth() < stationary.getMaxHealth(), "Stomp reaches an immobile mob standing on a block");
            h.assertTrue(flying.getHealth() == 100, "Airborne target spared " + flying.getHealth());
            h.assertTrue(pet.getHealth() == pet.getMaxHealth(), "Pet spared " + pet.getHealth() + "/" + pet.getMaxHealth());
            h.assertTrue(p.getHealth() == p.getMaxHealth(), "Rider spared " + p.getHealth() + "/" + p.getMaxHealth());
        }).thenIdle(18).thenExecute(() -> {
            h.assertTrue(beast.riderAttack(p, REACH), "Ready on tick 32");
            p.stopRiding();
        }).thenIdle(12).thenExecute(() -> {
            leave(p);
            h.assertTrue(beast.attack() == NONE && behind.getHealth() == 85, "Dismount cancels pending strike");
        }).thenSucceed();
    }
}

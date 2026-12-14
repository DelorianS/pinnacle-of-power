package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.compat.DuelistPatch;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ForceTests {
    private static ServerPlayer caster(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ForceTest")) {
            @Override public boolean hasDisconnected() { return false; }
        };
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(player);
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 1.5)));
        player.setNoGravity(true);
        player.getAbilities().invulnerable = true;
        player.setYRot(0);
        player.setXRot(0);
        return player;
    }

    private static void remove(ServerPlayer player) {
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "arena")
    public static void forceBranch(GameTestHelper h) {
        var player = caster(h);
        try {
            h.assertTrue(Powers.get(12).id.equals("event_horizon"), "Keep saved power indices");
            PowerData.setSkillPoints(player, 42);
            if (SkillTree.enabled()) {
                h.assertTrue(SkillTree.tryUnlock(player, Powers.FORCE_PULL) == SkillTree.Result.PREREQUISITES, "Push required");
                for (var skill : new Power[]{Powers.FORCE_PUSH, Powers.FORCE_PULL, Powers.FORCE_CRUSH, Powers.FORCE_AEGIS, Powers.FORCE_CHOKE})
                    h.assertTrue(SkillTree.tryUnlock(player, skill) == SkillTree.Result.OK, "Unlock " + skill.id);
                h.assertTrue(PowerData.skillPoints(player) == 0, "Correct branch cost");
            }
            var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 7);
            for (int y = 3; y < 7; y++) h.setBlock(new BlockPos(5,y,5), Blocks.STONE);
            h.assertFalse(Powers.FORCE_PULL.cast(player, h.getLevel()), "Cannot pull through cover");
            h.assertFalse(Powers.FORCE_CRUSH.cast(player, h.getLevel()), "Cannot crush through cover");
            h.assertFalse(Powers.FORCE_CHOKE.cast(player, h.getLevel()), "Cannot choke through cover");
            var companion = h.spawnWithNoFreeWill(EntityType.WOLF, 5, 3, 3);
            companion.tame(player);
            h.assertFalse(Powers.FORCE_PULL.cast(player, h.getLevel()), "Owned pet is protected");
            Powers.FORCE_AEGIS.cast(player, h.getLevel());
            var friendly = new Arrow(h.getLevel(), companion);
            h.assertFalse(ForgeEventFactory.onProjectileImpact(friendly, new EntityHitResult(player)),
                    "Friendly shot does not consume a facet");
            for (int i = 0; i < 5; i++) {
                var arrow = new Arrow(h.getLevel(), enemy);
                arrow.setPos(player.getEyePosition().add(0,0,.6));
                arrow.setDeltaMovement(0,0,-2);
                boolean intercepted = ForgeEventFactory.onProjectileImpact(arrow, new EntityHitResult(player));
                h.assertTrue(intercepted == (i < 4), "Four facets, shot " + i);
            }
            var bolts = h.getLevel().getEntitiesOfClass(PlasmaBolt.class, player.getBoundingBox().inflate(2));
            h.assertTrue(bolts.size() == 4 && bolts.stream().allMatch(b -> b.getOwner() == player), "Return ownership");
            h.succeed();
        } finally { remove(player); }
    }

    @GameTest(template = "arena")
    public static void forceChoke(GameTestHelper h) {
        var player = caster(h);
        SkillTree.grant(player, Powers.FORCE_CHOKE);
        PowerData.setSelected(player, Powers.indexOf(Powers.FORCE_CHOKE));
        PowerData.setMana(player, 100);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 7);
        h.setBlock(new BlockPos(5,2,7), Blocks.STONE);
        PowerManager.channel(player, true);
        h.assertTrue(Powers.FORCE_CHOKE.isHolding(player), "Grip should lock");
        // This test player has no connection ticking it. Drive its normal END-tick hook.
        for (int tick = 1; tick <= 22; tick++)
            h.runAfterDelay(tick, () -> Powers.FORCE_CHOKE.tick(player));
        h.runAfterDelay(23, () -> {
            h.assertTrue(enemy.getY() > player.getY() + 1 && enemy.getHealth() <= 91, "Lift and damage pulses " + enemy.position() + " hp " + enemy.getHealth() + " active " + Powers.FORCE_CHOKE.isHolding(player));
            PowerManager.channel(player, false);
            h.assertFalse(Powers.FORCE_CHOKE.isHolding(player), "Key release breaks grip");
        });
        h.runAfterDelay(37, () -> {
            h.assertTrue(enemy.getY() < player.getY() + .4 && enemy.getHealth() == 91, "No damage after release");
            var red = PlasmaBolt.fire(player, player.getLookAngle(), 0);
            var green = PlasmaBolt.fire(player, player.getLookAngle(), 1);
            h.assertTrue(red.color() == PlasmaBolt.RED && green.color() == PlasmaBolt.GREEN, "Laser colors");
            red.discard();
            green.discard();
            remove(player);
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void forceMotion(GameTestHelper h) {
        var player = caster(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 9);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        h.assertTrue(Powers.FORCE_PULL.cast(player, h.getLevel()), "Grab target");
        h.runAfterDelay(16, () -> {
            h.assertTrue(enemy.distanceTo(player) < 3, "Reeled into range");
            h.assertTrue(Powers.FORCE_CRUSH.cast(player, h.getLevel()), "Lift target");
        });
        h.runAfterDelay(30, () -> h.assertTrue(enemy.getY() > player.getY() + 2, "Raised above ground"));
        h.runAfterDelay(49, () -> {
            h.assertTrue(enemy.getHealth() < 75 && enemy.getY() < player.getY() + 1, "Slammed back down");
            Powers.FORCE_PUSH.cast(player, h.getLevel());
        });
        h.runAfterDelay(58, () -> {
            remove(player);
            h.assertTrue(enemy.distanceTo(player) > 4, "Launched away");
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void bladeClash(GameTestHelper h) {
        var a = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 3);
        var b = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        a.setYRot(0); a.setYHeadRot(0); a.setYBodyRot(0);
        b.setYRot(180); b.setYHeadRot(180); b.setYBodyRot(180);
        h.runAfterDelay(4, () -> {
            DuelistPatch.strike(a, 0);
            DuelistPatch.strike(b, 0);
        });
        h.runAfterDelay(11, () -> {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(a, DuelistPatch.class);
            var clip = patch.getAnimator().getPlayerFor(null).getAnimation().get();
            h.assertTrue(clip instanceof yesman.epicfight.api.animation.types.GuardAnimation, "Clash plays recoil animation");
        });
        h.runAfterDelay(28, () -> {
            h.assertTrue(a.getHealth() == a.getMaxHealth() && b.getHealth() == b.getMaxHealth(), "Clash cancels damage");
            h.assertTrue(a.distanceTo(b) > 3.2, "Blades recoil apart " + a.distanceTo(b));
            h.succeed();
        });
    }
}

package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.impl.SilverInstinct;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.world.damagesource.EpicFightDamageSources;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class InstinctTests {
    @GameTest(template = "arena", timeoutTicks = 360)
    public static void silverInstinct(GameTestHelper h) {
        var level = h.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "InstinctTest"));
        // FakePlayer's default handler ignores teleports. Keep vanilla movement but drop network output.
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        for (int x = 1; x < 10; x++) for (int z = 1; z < 10; z++)
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        Vec3 start = h.absoluteVec(new Vec3(5.5, 2, 5.5));
        player.setPos(start);
        player.setOnGround(true);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var power = Powers.SILVER_INSTINCT;
        var story = new net.minecraft.nbt.CompoundTag();
        story.putBoolean("sorcery", true);
        PowerData.root(player).put("chronicle", story);
        PowerData.setUnlocked(player, power, true);
        PowerData.setSelected(player, Powers.all().indexOf(power));
        PowerManager.cast(player);
        h.assertTrue(PowerData.energy(player, 100) == 45 && PowerData.cooldownLeft(player, power) == 640, "Cast cost and cooldown");
        h.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed, "Form speed");
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 2, 7);
        var attack = level.damageSources().mobAttack(enemy);
        h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(player, attack, 4)), "Melee evade");
        h.assertTrue(player.position().distanceTo(start) > 1, "Step sideways");
        h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(player, attack, 4)), "Second hit of volley evaded");
        h.assertFalse(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(player, level.damageSources().fall(), 5)), "Fall still applies");
        Vec3 afterStep = player.position();
        player.setShiftKeyDown(true);
        for (int tick : new int[]{8, 16, 24}) h.runAfterDelay(tick, () -> {
            if (tick == 16) {
                player.setShiftKeyDown(false);
                player.setOnGround(true);
                // No solid landing on either side.
                for (int x = 1; x < 10; x++) for (int z = 1; z < 10; z++)
                    h.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            }
            var arrow = new Arrow(level, enemy);
            var hit = new ProjectileImpactEvent(arrow, new EntityHitResult(player));
            MinecraftForge.EVENT_BUS.post(hit);
            h.assertTrue(hit.getImpactResult() == ProjectileImpactEvent.ImpactResult.SKIP_ENTITY, "Arrow passes");
            h.assertTrue(afterStep.equals(player.position()), "Crouch and missing footing prevent movement");
            if (tick == 16) {
                for (int x = 1; x < 10; x++) for (int z = 1; z < 10; z++)
                    h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                player.setShiftKeyDown(true);
            }
        });
        h.runAfterDelay(5, () -> h.assertTrue(enemy.getHealth() < 100, "Counter landed"));
        var victim = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 3, 2, 4);
        var bystander = h.spawnWithNoFreeWill(EntityType.COW, 3, 2, 6);
        var hostile = h.spawnWithNoFreeWill(EntityType.HUSK, 7, 2, 4);
        h.runAfterDelay(30, () -> {
            victim.hurt(EpicFightDamageSources.playerAttack(player), 4);
            h.assertTrue(victim.getHealth() == 91.5f, "Epic Fight melee empowered");
        });
        h.runAfterDelay(44, () -> {
            h.assertTrue(victim.getHealth() == 59, "All four echo hits and nova landed");
            h.assertTrue(bystander.getHealth() == bystander.getMaxHealth(), "Nova spared bystander");
            h.assertTrue(hostile.isAlive() && hostile.getHealth() <= 5, "Nova wounded nearby hostile");
        });
        h.runAfterDelay(SilverInstinct.DURATION + 1, () -> {
            Powers.SILVER_INSTINCT.tick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            h.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "Speed restored");
            h.assertFalse(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(player, attack, 4)), "Evade expired");
            h.succeed();
        });
    }
}

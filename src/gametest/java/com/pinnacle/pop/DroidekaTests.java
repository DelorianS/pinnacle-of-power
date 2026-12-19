package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.entity.Droideka;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class DroidekaTests {
    private static ServerPlayer recruit(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = h.absoluteVec(new Vec3(5, 3, 2));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    @GameTest(template = "arena", batch = "droideka", timeoutTicks = 60)
    public static void droidekaShieldBlocksMeleeAndBlaster(GameTestHelper h) {
        for (int x = 2; x <= 8; x++) for (int z = 1; z <= 9; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        ServerPlayer p = recruit(h, "obiwan");
        Droideka droid = h.spawnWithNoFreeWill(ModEntities.DROIDEKA.get(), 5, 3, 6);
        droid.setAggressive(true);
        droid.setRolling(false);
        float maxHp = droid.getMaxHealth();

        h.startSequence().thenIdle(2).thenExecute(() -> {
            try {
                droid.aiStep();
                h.assertTrue(droid.isShieldUp(), "Stationary deployed Droideka raises deflector shield");

                // Melee attack must be completely blocked while shielded
                boolean meleeHit = droid.hurt(h.getLevel().damageSources().playerAttack(p), 12f);
                h.assertFalse(meleeHit, "Shield blocks melee attack");
                h.assertTrue(droid.getHealth() == maxHp, "HP unchanged after melee hit");

                // Blaster projectile damage must be completely blocked while shielded
                PlasmaBolt bolt = new PlasmaBolt(ModEntities.BOLT.get(), h.getLevel());
                bolt.setOwner(p);
                boolean blasterHit = droid.hurt(h.getLevel().damageSources().thrown(bolt, p), 14f);
                bolt.discard();
                h.assertFalse(blasterHit, "Shield blocks blaster bolt");
                h.assertTrue(droid.getHealth() == maxHp, "HP unchanged after blaster hit");
            } finally {
                droid.discard();
                p.discard();
            }
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "droideka", timeoutTicks = 60)
    public static void droidekaShieldDropsOnRollAndForce(GameTestHelper h) {
        for (int x = 2; x <= 8; x++) for (int z = 1; z <= 9; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        ServerPlayer p = recruit(h, "quigon");
        Droideka droid = h.spawnWithNoFreeWill(ModEntities.DROIDEKA.get(), 5, 3, 6);
        var dummy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 9);
        droid.setAggressive(true);
        droid.setRolling(false);

        h.startSequence().thenIdle(2).thenExecute(() -> {
            droid.aiStep();
            h.assertTrue(droid.isShieldUp(), "Shield active before Force strike");

            // 1. Force attack (indirectMagic) collapses shield and deals damage
            boolean forceHit = droid.hurt(h.getLevel().damageSources().indirectMagic(p, p), 8f);
            h.assertTrue(forceHit, "Force damage penetrates and shatters deflector shield");
            h.assertFalse(droid.isShieldUp(), "Shield drops immediately on Force hit");
            h.assertTrue(droid.shieldDisruptTicks() > 0, "Force hit applies shield lockout");
        }).thenIdle(12).thenExecute(() -> {
            try {
                // Follow-up melee attack now succeeds after i-frames while shield remains disrupted
                float hpAfterForce = droid.getHealth();
                h.assertFalse(droid.isShieldUp(), "Shield stays down during Force disruption lockout");
                boolean followUp = droid.hurt(h.getLevel().damageSources().playerAttack(p), 6f);
                h.assertTrue(followUp && droid.getHealth() < hpAfterForce, "Melee damages Droideka while shield is down");

                // 2. Rolling always drops the shield
                droid.setRolling(true);
                h.assertFalse(droid.isShieldUp(), "Rolling mode forces shield down");
            } finally {
                dummy.discard();
                droid.discard();
                p.discard();
            }
        }).thenSucceed();
    }
}

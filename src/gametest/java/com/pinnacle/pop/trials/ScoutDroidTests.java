package com.pinnacle.pop.trials;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ScoutDroidTests {
    @GameTest(template = "arena", batch = "jedi_trials")
    public static void scoutRecall(GameTestHelper h) {
        var world = h.getLevel();
        var p = new ServerPlayer(world.getServer(), world, new GameProfile(UUID.randomUUID(), "ScoutTest"));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(3, 2, 3)));
        world.addNewPlayer(p);
        var data = JediTrials.data(p);
        data.putInt("paint", 2);
        var near = p.getBoundingBox().inflate(5);
        try {
            ScoutDroid.follow(p, 2);
            ScoutDroid.follow(p, 2);
            var scouts = world.getEntitiesOfClass(ScoutDroid.class, near, d -> d.owner() == p);
            h.assertTrue(scouts.size() == 1, "Repeated calls should keep a single companion");
            var scout = scouts.get(0);
            h.assertTrue(!scout.getType().canSerialize() && !scout.isPickable(), "Transient companion must not persist or intercept hits");
            h.assertTrue(scout.paint() == 2 && scout.distanceToSqr(p) < 6, "Wrong paint or shoulder offset");
            data.putBoolean("dock", true);
            scout.tick();
            h.assertTrue(scout.isRemoved(), "Docking left a scout in the world");
            data.putBoolean("dock", false);
            ScoutDroid.follow(p, 2);
            var recalled = world.getEntitiesOfClass(ScoutDroid.class, near, d -> d.owner() == p);
            h.assertTrue(recalled.size() == 1, "Unable to call the scout after docking");
            p.discard();
            recalled.get(0).tick();
            h.assertTrue(recalled.get(0).isRemoved(), "Missing pilot left a scout behind");
        } finally {
            world.getEntitiesOfClass(ScoutDroid.class, near).forEach(ScoutDroid::discard);
            if (!p.isRemoved()) p.discard();
        }
        h.succeed();
    }
}

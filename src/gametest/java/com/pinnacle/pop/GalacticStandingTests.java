package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticSpecies;
import com.pinnacle.pop.net.StandingPacket;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Credits;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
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
public class GalacticStandingTests {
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

    @GameTest(template = "arena", batch = "mmo_standing")
    public static void speciesSelectionAndIdentitySync(GameTestHelper h) {
        ServerPlayer p = recruit(h, "mmo_species");
        try {
            float baseMana = PowerData.maxMana(p);
            double baseHp = p.getMaxHealth();

            // First species selection is free and syncs to Chain Code ID + passive traits
            h.assertTrue(GalacticProfile.selectSpecies(p, GalacticSpecies.TOGRUTA, false), "First species pick is free");
            h.assertTrue("Togruta".equals(PlayerIdentity.species(p)), "PlayerIdentity species synced");
            h.assertTrue(Math.abs(PowerData.maxMana(p) - (baseMana + 15f)) < 0.01f, "Togruta grants +15 max mana");

            // Switching species without enough credits fails cleanly
            Credits.set(p, 100);
            h.assertTrue(!GalacticProfile.selectSpecies(p, GalacticSpecies.WOOKIEE, false), "Switching requires 500 credits");
            h.assertTrue(GalacticProfile.species(p) == GalacticSpecies.TOGRUTA, "Species unchanged on failed payment");

            // With sufficient credits, switches cleanly and replaces attributes without stacking
            Credits.set(p, 600);
            h.assertTrue(GalacticProfile.selectSpecies(p, GalacticSpecies.WOOKIEE, false), "Switching succeeds with 500 credits");
            h.assertTrue(Credits.get(p) == 100, "Deducted exact 500 credit fee");
            h.assertTrue("Wookiee".equals(PlayerIdentity.species(p)), "Updated PlayerIdentity species");
            h.assertTrue(Math.abs(p.getMaxHealth() - (baseHp + 6.0)) < 0.01, "Wookiee grants +6 max health");
            h.assertTrue(Math.abs(PowerData.maxMana(p) - baseMana) < 0.01f, "Old Togruta mana bonus cleanly removed");
        } finally {
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "mmo_standing")
    public static void factionReputationRanksAndRivals(GameTestHelper h) {
        ServerPlayer p = recruit(h, "mmo_factions");
        try {
            h.assertTrue(GalacticProfile.pledge(p, GalacticFaction.JEDI_ORDER, false), "Pledge to Jedi Order");
            h.assertTrue("Jedi Order".equals(PlayerIdentity.affiliation(p)), "ID affiliation synced");
            h.assertTrue("Initiate".equals(PlayerIdentity.rank(p)), "Starts at Initiate rank");

            // Gain reputation -> advances rank and creates gentle rival spillover on Sith Covenant
            GalacticProfile.addReputation(p, GalacticFaction.JEDI_ORDER, 500, "Trials");
            h.assertTrue(GalacticProfile.reputation(p, GalacticFaction.JEDI_ORDER) == 500, "Jedi rep added cleanly");
            h.assertTrue("Jedi Knight".equals(PlayerIdentity.rank(p)), "Promoted automatically to Jedi Knight on ID card");
            h.assertTrue(GalacticProfile.reputation(p, GalacticFaction.SITH_COVENANT) == -150,
                    "Rival Sith Covenant receives -30% spillover");

            // Hostile faction blocks non-admin pledge
            GalacticProfile.setReputation(p, GalacticFaction.SITH_COVENANT, -400);
            h.assertTrue(!GalacticProfile.pledge(p, GalacticFaction.SITH_COVENANT, false),
                    "Cannot pledge to a Hostile faction");

            // Packet round-trip verification
            var snap = GalacticProfile.snapshot(p);
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            StandingPacket.View.encode(new StandingPacket.View(snap, true), buf);
            var decoded = StandingPacket.View.decode(buf);
            h.assertTrue(decoded.openScreen() && decoded.snapshot().pledged() == GalacticFaction.JEDI_ORDER
                    && decoded.snapshot().rep(GalacticFaction.JEDI_ORDER) == 500 && buf.readableBytes() == 0,
                    "StandingPacket.View round-trip matches");
            buf.release();
        } finally {
            p.discard();
        }
        h.succeed();
    }
}

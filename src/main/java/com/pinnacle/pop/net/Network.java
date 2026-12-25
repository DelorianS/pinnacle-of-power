package com.pinnacle.pop.net;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class Network {
    // Both peers need the same power indices, sounds and effect vocabulary.
    private static final String V = "78";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PinnacleOfPower.MODID, "main"), Network::protocol, Network::matches, Network::matches);

    // The client also decodes synced starship hull ordinals.
    private static String protocol() {
        return V + "." + com.pinnacle.pop.power.Powers.count()
                + "." + com.pinnacle.pop.quest.Quest.values().length
                + "." + com.pinnacle.pop.relic.ForceRelic.ALL.length
                + "." + com.pinnacle.pop.entity.Starship.Hull.values().length;
    }
    private static boolean matches(String version) { return protocol().equals(version); }

    public static void register() {
        int id = 0;
        CH.registerMessage(id++, FleetPacket.class, FleetPacket::encode, FleetPacket::decode, FleetPacket::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, FleetPacket.View.class, FleetPacket.View::encode, FleetPacket.View::decode, FleetPacket.View::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, RobePacket.class, RobePacket::encode, RobePacket::decode, RobePacket::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, RobePacket.View.class, RobePacket.View::encode, RobePacket.View::decode, RobePacket.View::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, GuardInput.class, GuardInput::encode, GuardInput::decode, GuardInput::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, Maneuver.class, Maneuver::encode, Maneuver::decode, Maneuver::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, CastPacket.class, CastPacket::encode, CastPacket::decode, CastPacket::handle);
        CH.registerMessage(id++, CyclePacket.class, CyclePacket::encode, CyclePacket::decode, CyclePacket::handle);
        CH.registerMessage(id++, SyncPacket.class, SyncPacket::encode, SyncPacket::decode, SyncPacket::handle);
        CH.registerMessage(id++, FxPacket.class, FxPacket::encode, FxPacket::decode, FxPacket::handle);
        CH.registerMessage(id++, SaberStylePacket.class, SaberStylePacket::encode, SaberStylePacket::decode,
                SaberStylePacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, ChannelPacket.class, ChannelPacket::encode, ChannelPacket::decode,
                ChannelPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, UnlockPacket.class, UnlockPacket::encode, UnlockPacket::decode,
                UnlockPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, CreditsPacket.class, CreditsPacket::encode, CreditsPacket::decode,
                CreditsPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, ConsolePacket.class, ConsolePacket::encode, ConsolePacket::decode,
                ConsolePacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, ConsoleAction.class, ConsoleAction::encode, ConsoleAction::decode,
                ConsoleAction::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, OpenPlayerIdPacket.class, OpenPlayerIdPacket::encode, OpenPlayerIdPacket::decode,
                OpenPlayerIdPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, PlayerIdPacket.class, PlayerIdPacket::encode, PlayerIdPacket::decode,
                PlayerIdPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, HelmetDesignPacket.class, HelmetDesignPacket::encode, HelmetDesignPacket::decode,
                HelmetDesignPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, SpicePacket.class, SpicePacket::encode, SpicePacket::decode, SpicePacket::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, SpicePacket.Reply.class, SpicePacket.Reply::encode, SpicePacket.Reply::decode, SpicePacket.Reply::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, HomePacket.class, HomePacket::encode, HomePacket::decode, HomePacket::handle,
                java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, HomePacket.Request.class, HomePacket.Request::encode, HomePacket.Request::decode,
                HomePacket.Request::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, JetpackPacket.class, JetpackPacket::encode, JetpackPacket::decode,
                JetpackPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, JetpackSyncPacket.class, JetpackSyncPacket::encode, JetpackSyncPacket::decode,
                JetpackSyncPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, BoostPacket.class, BoostPacket::encode, BoostPacket::decode,
                BoostPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, AerobaticsPacket.class, AerobaticsPacket::encode, AerobaticsPacket::decode,
                AerobaticsPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, AttitudePacket.class, AttitudePacket::encode, AttitudePacket::decode,
                AttitudePacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        com.pinnacle.pop.law.WatchUpdate.register(CH, id++);
        com.pinnacle.pop.bounty.Board.register(CH,id++);
        CH.registerMessage(id++, OrbitalTraffic.class, OrbitalTraffic::encode, OrbitalTraffic::decode,
                OrbitalTraffic::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        com.pinnacle.pop.quest.QuestPacket.register(CH, id++, id++);
        CH.registerMessage(id++, StandingPacket.class, StandingPacket::encode, StandingPacket::decode,
                StandingPacket::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(id++, StandingPacket.View.class, StandingPacket.View::encode, StandingPacket.View::decode,
                StandingPacket.View::handle, java.util.Optional.of(net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT));
        Approach.register(CH,id++);
        FlightTransit.register(CH,id++);
        BridgeMenu.register(CH,id++);
        com.pinnacle.pop.story.StoryWire.register(CH, id++, id++);
        com.pinnacle.pop.story.StoryGuide.register(CH, id++);
        com.pinnacle.pop.trials.TrialWire.register(CH, id);
        id+=2;
        com.pinnacle.pop.relic.SpoilsWire.register(CH,id++,id++);
        com.pinnacle.pop.holonet.HoloFeed.register(CH,id++);
        com.pinnacle.pop.relic.RelicWire.register(CH,id++,id++);
        SurfaceScan.register(CH,id++);
        com.pinnacle.pop.wish.WishWire.register(CH,id);
    }
}

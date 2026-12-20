package com.pinnacle.pop.quest;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticSpecies;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Reward;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class QuestTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(3, 2, 3)));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static int holocrons(ServerPlayer p) { return p.getInventory().countItem(JediHolocron.ITEM.get()); }

    @GameTest(template = "arena", batch = "quests")
    public static void rewardLinksAndFonts(GameTestHelper h) {
        var wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var badge : Reward.values()) {
                var line = badge.line("Test", Reward.paid(250));
                wire.writeComponent(Reward.link(line, "/quests", "Open journal"));
                var received = wire.readComponent();
                h.assertTrue(received.getStyle().getClickEvent().getValue().equals("/quests")
                        && received.getStyle().getHoverEvent()!=null, "Preserve journal navigation");
                var parts = received.getSiblings();
                h.assertTrue(parts.get(0).getStyle().getFont().toString().equals("pinnacleofpower:rewards")
                        && !parts.get(1).getStyle().getFont().equals(parts.get(0).getStyle().getFont()),
                        "Only the reward mark uses the icon font");
                h.assertTrue(received.getString().contains("250") && !wire.isReadable(), "Preserve the paid amount");
            }
        } finally { wire.release(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void everyQuestPaysAHolocron(GameTestHelper h) {
        for (var q : Quest.values()) {
            h.assertTrue(q.holocrons >= 1 && q.need >= 1, q + " pays at least one holocron");
            h.assertTrue((q.deed == null) != (q.state == null), q + " has exactly one way to progress");
        }
        for (var line : Line.values()) h.assertTrue(!line.quests().isEmpty(), line + " has quests");
        h.assertTrue(Quest.FACE_ON_FILE.holocrons == 1 && Quest.FACE_ON_FILE.credits == 0 && Quest.FACE_ON_FILE.faction == null,
                "The default reward is one holocron and nothing else");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void rewardsPayOnceAndSeriesPaysBonus(GameTestHelper h) {
        var p = player(h, "quest_claims");
        try {
            h.assertTrue(!Quests.claim(p, Quest.FACE_ON_FILE), "Unfinished quests pay nothing");
            GalacticProfile.selectSpecies(p, GalacticSpecies.TOGRUTA, false);
            Quests.refresh(p);
            h.assertTrue(Quests.status(p, Quest.FACE_ON_FILE) == Status.READY && holocrons(p) == 0, "Rewards wait to be claimed");
            h.assertTrue(Quests.claim(p, Quest.FACE_ON_FILE) && holocrons(p) == 1, "Claim pays one holocron");
            h.assertTrue(!Quests.claim(p, Quest.FACE_ON_FILE) && holocrons(p) == 1, "A repeated claim pays nothing");

            h.assertTrue(GalacticLevel.total(p)==40, "Same claim cannot award Galactic XP twice");
            GalacticProfile.pledge(p, GalacticFaction.JEDI_ORDER, false);
            var ship = new ItemStack(SpaceRegistry.STARSHIP.get());
            p.getInventory().add(ship);
            Quests.refresh(p);
            p.getInventory().clearOrCountMatchingItems(s -> s.is(SpaceRegistry.STARSHIP.get()), -1, p.inventoryMenu.getCraftSlots());
            Quests.refresh(p);
            h.assertTrue(Quests.status(p, Quest.SOMETHING_THAT_FLIES) == Status.READY, "Losing the ship keeps the quest finished");
            int before = holocrons(p), credits = Credits.get(p);
            Quests.claim(p, Quest.CHOOSING_SIDES);
            Quests.claim(p, Quest.SOMETHING_THAT_FLIES);
            h.assertTrue(holocrons(p) == before + 2 && Credits.get(p) == credits + 100, "Credits are paid with the holocrons");
            Quests.complete(p, Quest.HEART_OF_THE_GALAXY);
            before = holocrons(p);
            Quests.claim(p, Quest.HEART_OF_THE_GALAXY);
            h.assertTrue(holocrons(p) == before + Quest.HEART_OF_THE_GALAXY.holocrons + Line.CHAIN_CODE.bonus, "The last claim adds the series bonus");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void orderedSeriesUnlockAndDeedsCount(GameTestHelper h) {
        var p = player(h, "quest_order");
        try {
            h.assertTrue(Quests.status(p, Quest.CALL_OF_KYBER) == Status.ACTIVE, "A series opens on its first quest");
            h.assertTrue(Quests.status(p, Quest.BLADE_OF_YOUR_OWN) == Status.LOCKED, "Later quests wait");
            h.assertTrue(!Quests.complete(p, Quest.BLADE_OF_YOUR_OWN), "Locked quests can't be finished");
            Quests.complete(p, Quest.CALL_OF_KYBER);
            h.assertTrue(Quests.status(p, Quest.BLADE_OF_YOUR_OWN) == Status.ACTIVE, "Finishing opens the next before the claim");

            for (int i = 0; i < 12; i++) Quests.record(p, Deed.BATTLE_DROID);
            h.assertTrue(Quests.progress(p, Quest.SCRAP_VALUE) == 10 && Quests.status(p, Quest.SCRAP_VALUE) == Status.READY, "Kills stop at the goal");
            h.assertTrue(Quests.progress(p, Quest.SHIELD_BREAKER) == 0, "Other deeds are untouched");

            Quests.track(p, Quest.THREE_LESSONS);
            h.assertTrue(Quests.tracked(p) == null, "Locked quests can't be navigated");
            Quests.track(p, Quest.SHIELD_BREAKER);
            h.assertTrue(Quests.tracked(p) == Quest.SHIELD_BREAKER, "Open quests can");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void missingWorldHidesItsQuests(GameTestHelper h) {
        var p = player(h, "quest_worlds");
        try {
            boolean tatooine = com.pinnacle.pop.space.Galaxy.level(p.server, Quest.WRETCHED_HIVE.place.world()) != null;
            for (var q : Line.TWIN_SUNS.quests())
                h.assertTrue((Quests.status(p, q) == Status.UNAVAILABLE) != tatooine, q + " follows whether Tatooine is installed");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void journalSurvivesDeathAndTheWire(GameTestHelper h) {
        var p = player(h, "quest_saves");
        var reborn = player(h, "quest_saves_2");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Quests.record(p, Deed.DUELIST);
            Quests.track(p, Quest.CROSSED_BLADES);
            Quests.questClone(new PlayerEvent.Clone(reborn, p, true));
            h.assertTrue(Quests.progress(reborn, Quest.CROSSED_BLADES) == 1 && Quests.tracked(reborn) == Quest.CROSSED_BLADES, "Death keeps the journal");

            var sent = Quests.view(p, true);
            QuestPacket.View.encode(sent, buf);
            var got = QuestPacket.View.decode(buf);
            h.assertTrue(got.open() && got.tracked() == Quest.CROSSED_BLADES && Arrays.equals(sent.status(), got.status())
                    && sent.guide().equals(got.guide())
                    && Arrays.equals(sent.progress(), got.progress()) && buf.readableBytes() == 0, "Journal packet round trip");
        } finally {
            buf.release();
            p.discard();
            reborn.discard();
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void holocronGrantsASkillPoint(GameTestHelper h) {
        var p = player(h, "quest_study");
        try {
            int before = PowerData.skillPoints(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JediHolocron.ITEM.get(), 2));
            JediHolocron.ITEM.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            h.assertTrue(PowerData.skillPoints(p) == before + 1 && p.getMainHandItem().getCount() == 1, "One holocron becomes one point");
        } finally { p.discard(); }
        h.succeed();
    }
}

package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.quest.Place;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Holds the latest quest journal and draws the tracker for the quest being navigated. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class QuestClient {
    private static final int GOLD = 0xFFE3C58A, CREAM = 0xFFF1EADB;
    private static QuestPacket.View latest;

    public static void requestOpen() { send(QuestPacket.Action.OPEN, null); }
    static void send(QuestPacket.Action action, Quest quest) { Network.CH.sendToServer(new QuestPacket(action, quest)); }

    static boolean claimable() { return latest != null && latest.claimable(); }

    public static void receive(QuestPacket.View view) {
        latest = view;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof QuestScreen screen) screen.update(view);
        else if (view.open()) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1f, .6f));
            mc.setScreen(new QuestScreen(view));
        }
    }

    /** Blocks to the quest's marker, or -1 when it has none in this world. */
    static int distance(Quest q) {
        var mc = Minecraft.getInstance();
        Place to = q.place;
        if (to == null || !to.marked() || mc.player == null || !mc.player.level().dimension().location().equals(to.world())) return -1;
        return Mth.floor(Math.hypot(to.x() + .5 - mc.player.getX(), to.z() + .5 - mc.player.getZ()));
    }

    /** Distance in this world, the planet's name in another. */
    static String whereabouts(Quest q) {
        if (q.place == null) return "Any world";
        int d = distance(q);
        return d < 0 ? q.place.planet() : d + "m";
    }

    @SubscribeEvent public static void questLogout(ClientPlayerNetworkEvent.LoggingOut e) { latest = null; }

    @SubscribeEvent public static void questTracker(RenderGuiEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (latest == null || latest.tracked() == null || mc.player == null || mc.player.isSpectator()
                || mc.screen != null || mc.options.hideGui || mc.options.renderDebug) return;
        Quest q = latest.tracked();
        boolean ready = latest.status(q) == Status.READY;
        GuiGraphics g = e.getGuiGraphics();
        var font = mc.font;

        String goal = ready ? "Claim the reward on your Player ID" : q.objective;
        if (!ready && q.need > 1) goal += "  " + latest.progress(q) + "/" + q.need;
        int d = distance(q);
        String where = ready || q.place == null ? "" : d < 0 ? q.place.planet() : q.place.site() + "  " + d + "m";

        int max = e.getWindow().getGuiScaledWidth() / 2 - 20;
        int x = 8, y = e.getWindow().getGuiScaledHeight() / 3;
        // The Jedi trials journal already uses this corner on Ilum and Kamino.
        if (TrialGenerator.isSite(mc.level)) y += 36;
        int w = Math.min(max, Math.max(font.width(q.title), Math.max(font.width(goal), font.width(where) + 12))) + 18;
        int h = where.isEmpty() ? 28 : 40;
        g.fillGradient(x, y, x + w, y + h, 0xB0283348, 0x90202A3D);
        g.fill(x, y, x + 2, y + h, ready ? GOLD : 0xFF7F9BE8);
        QuestScreen.diamond(g, x + 10, y + 8, 3, GOLD);
        g.drawString(font, font.plainSubstrByWidth(q.title, w - 20), x + 17, y + 4, GOLD);
        g.drawString(font, font.plainSubstrByWidth(goal, w - 10), x + 6, y + 16, CREAM);
        if (where.isEmpty()) return;
        g.drawString(font, font.plainSubstrByWidth(where, w - 22), x + 18, y + 28, 0xFFA9B6CE);
        if (d < 0) QuestScreen.pin(g, x + 10, y + 32, 0xFFA9B6CE, 0xFF283348);
        else pointer(g, x + 10, y + 32, q.place, mc.player.getX(), mc.player.getZ(), mc.player.getViewYRot(e.getPartialTick()));
    }

    /** Arrowhead aimed at the marker. Straight up is dead ahead. */
    private static void pointer(GuiGraphics g, int x, int y, Place to, double px, double pz, float yaw) {
        double bearing = Math.toDegrees(Math.atan2(-(to.x() + .5 - px), to.z() + .5 - pz));
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + .5f, y, 0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.wrapDegrees((float) bearing - yaw)));
        for (int i = 0; i < 6; i++) {
            int half = (i + 1) / 2;
            g.fill(-half - 1, i - 3, half + 1, i - 2, 0xFFE3C58A);
        }
        pose.popPose();
    }

    private QuestClient() {}
}

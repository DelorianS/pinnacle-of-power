package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.quest.Place;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.registry.QuestSounds;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/** Holds the latest quest journal and draws the tracker for the quest being navigated. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class QuestClient {
    private static final int GOLD = 0xFFE3C58A, CREAM = 0xFFF1EADB;
    private static QuestPacket.View latest;
    static final net.minecraft.client.KeyMapping TECHNIQUE=new net.minecraft.client.KeyMapping(
            "key.pinnacleofpower.technique",org.lwjgl.glfw.GLFW.GLFW_KEY_SEMICOLON,"key.categories.pinnacleofpower");

    @Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Keys {
        @SubscribeEvent public static void register(net.minecraftforge.client.event.RegisterKeyMappingsEvent e) {
            e.register(TECHNIQUE);
        }
    }

    @SubscribeEvent public static void ability(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        if (e.phase!=net.minecraftforge.event.TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        while (TECHNIQUE.consumeClick()) {
            if (mc.screen!=null || mc.player==null || latest==null) continue;
            if (latest.art()==null) mc.player.connection.sendCommand("quests abilities");
            else if (latest.readyAt()<=mc.player.level().getGameTime()) send(QuestPacket.Action.USE,null);
        }
    }

    @SubscribeEvent public static void recovery(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        if (latest==null || latest.art()==null || mc.player==null || mc.player.isSpectator()
                || mc.screen!=null || mc.options.hideGui || mc.options.renderDebug || mc.player.isPassenger()) return;
        long left=latest.readyAt()-mc.player.level().getGameTime();
        if (left<=0) return;
        var g=event.getGuiGraphics();
        String text=latest.art().title+"  "+(left+19)/20+"s";
        int w=mc.font.width(text), x=event.getWindow().getGuiScaledWidth()-w-12;
        int y=event.getWindow().getGuiScaledHeight()-63;
        g.fill(x-4,y-3,x+w+4,y+12,0xC3091526);
        g.fill(x,y+9,x+(int)(w*Mth.clamp(1-left/(20f*latest.art().seconds),0,1)),y+10,0xFFBF99FF);
        g.drawString(mc.font,text,x,y,0xFFE6D9FF,false);
    }

    static void play(RegistryObject<SoundEvent> sound, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound.get(), 1, volume));
    }

    public static void requestOpen() { send(QuestPacket.Action.OPEN, null); }
    static void send(QuestPacket.Action action, Quest quest) { Network.CH.sendToServer(new QuestPacket(action, quest)); }

    static boolean sith() { return latest != null && latest.guide().stage()==com.pinnacle.pop.story.Campaign.Stage.SITH; }
    static int venators() { return latest == null ? 0 : latest.guide().venators(); }

    static String summary() {
        if (latest!=null) for (var q:com.pinnacle.pop.quest.Route.GEAR.beats)
            if (latest.status(q)==Status.READY) return com.pinnacle.pop.armor.Vanguard.reward(q).title+" ready in Gear";
        if (latest!=null) for (var cache:com.pinnacle.pop.quest.WeaponCache.values())
            if (latest.pending(cache.quest)) return cache.title+" ready in Weapons";
        if (claimable()) return "Reward ready to claim";
        return latest != null && latest.tracked() != null ? latest.tracked().title : "Journal & navigation";
    }

    static boolean claimable() {
        return latest!=null && (latest.claimable() ||
                com.pinnacle.pop.quest.Route.WEAPONS.beats.stream().anyMatch(latest::pending));
    }

    public static void receive(QuestPacket.View view) {
        latest = view;
        Minecraft mc = Minecraft.getInstance();
        if (!view.open() && mc.screen instanceof QuestScreen screen) screen.update(view);
        else if (view.open()) {
            play(QuestSounds.OPEN, .56f);
            mc.setScreen(new QuestScreen(view));
        }
    }

    static Place destination(Quest q) {
        return latest != null && latest.status(q) == Status.ACTIVE
                ? latest.guide().destination(q, latest.progress(q)) : q.place;
    }

    /** Blocks to the quest's marker, or -1 when it has none in this world. */
    static int distance(Quest q) {
        var mc = Minecraft.getInstance();
        Place to = destination(q);
        if (to == null || !to.marked() || mc.player == null || !mc.player.level().dimension().location().equals(to.world())) return -1;
        return Mth.floor(Math.hypot(to.x() + .5 - mc.player.getX(), to.z() + .5 - mc.player.getZ()));
    }

    /** Distance in this world, the planet's name in another. */
    static String whereabouts(Quest q) {
        Place to = destination(q);
        if (to == null) return q == Quest.LINE_OF_BATTLE ? "Orbit" : "Any world";
        int d = distance(q);
        return d < 0 ? to.planet() : d + "m";
    }

    @SubscribeEvent public static void questLogout(ClientPlayerNetworkEvent.LoggingOut e) { latest = null; }

    @SubscribeEvent public static void questTracker(RenderGuiEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (latest == null || latest.tracked() == null || ArenaBossBar.fightingKun() || CampaignScreen.current()!=null || mc.player == null || mc.player.isSpectator()
                || mc.screen != null || mc.options.hideGui || mc.options.renderDebug) return;
        Quest q = latest.tracked();
        boolean ready = latest.status(q) == Status.READY;
        GuiGraphics g = e.getGuiGraphics();
        var font = mc.font;

        boolean gear=q.line==com.pinnacle.pop.quest.Line.VANGUARD;
        String goal = ready ? (gear ? "Claim in /quests gear" : "Claim in /quests") : latest.guide().objective(q,latest.progress(q));
        String count = !ready && q.need > 1 ? "  " + latest.progress(q) + "/" + q.need : "";
        Place to = destination(q);
        int d = distance(q);
        String where = ready || to == null ? "" : d < 0 ? to.planet() : to.site() + "  " + d + "m";

        if (gear && where.isEmpty()) where=com.pinnacle.pop.armor.Vanguard.reward(q).title;
        int max = e.getWindow().getGuiScaledWidth() / 2 - 20;
        int x = 8, y = e.getWindow().getGuiScaledHeight() / 3;
        // The Jedi trials journal already uses this corner on Ilum and Kamino.
        if (TrialGenerator.isSite(mc.level)) y += 36;
        int w = Math.min(max, Math.max(font.width(q.title), Math.max(font.width(goal + count), font.width(where) + 12))) + 18;
        int h = where.isEmpty() ? 28 : 40;
        g.fillGradient(x, y, x + w, y + h, 0xB0283348, 0x90202A3D);
        g.fill(x, y, x + 2, y + h, ready ? GOLD : 0xFF7F9BE8);
        QuestScreen.diamond(g, x + 10, y + 8, 3, GOLD);
        g.drawString(font, font.plainSubstrByWidth(q.title, w - 20), x + 17, y + 4, GOLD);
        g.drawString(font, font.plainSubstrByWidth(goal, w - 10 - font.width(count)) + count, x + 6, y + 16, CREAM);
        if (where.isEmpty()) return;
        g.drawString(font, font.plainSubstrByWidth(where, w - 22), x + 18, y + 28, 0xFFA9B6CE);
        if (gear && (to==null || ready)) QuestScreen.diamond(g,x+10,y+32,3,GOLD);
        else if (d < 0) QuestScreen.pin(g, x + 10, y + 32, 0xFFA9B6CE, 0xFF283348);
        else pointer(g, x + 10, y + 32, to, mc.player.getX(), mc.player.getZ(), mc.player.getViewYRot(e.getPartialTick()));
    }

    /** Arrowhead aimed at the marker. Straight up is dead ahead. */
    private static void pointer(GuiGraphics g, int x, int y, Place to, double px, double pz, float yaw) {
        pointer(g,x,y,to.x()+.5-px,to.z()+.5-pz,yaw,0xFFE3C58A);
    }

    static void pointer(GuiGraphics g, int x, int y, double dx, double dz, float yaw, int color) {
        double bearing = Math.toDegrees(Math.atan2(-dx, dz));
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + .5f, y, 0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.wrapDegrees((float) bearing - yaw)));
        for (int i = 0; i < 6; i++) {
            int half = (i + 1) / 2;
            g.fill(-half - 1, i - 3, half + 1, i - 2, color);
        }
        pose.popPose();
    }

    private QuestClient() {}
}

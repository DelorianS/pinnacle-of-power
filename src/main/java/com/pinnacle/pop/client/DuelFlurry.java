package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BladeFlurry;
import com.pinnacle.pop.combat.BladeFlurry.Score;
import com.pinnacle.pop.combat.Flourish;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static com.pinnacle.pop.combat.BladeFlurry.*;

/** Flurries this client can see, and the timing track for the one its player is in. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class DuelFlurry {
    record Bout(int lead, int other, long start, int style) {
        boolean has(int id) { return lead == id || other == id; }
        int rival(int id) { return lead == id ? other : lead; }
    }

    private static final List<Bout> bouts = new ArrayList<>();
    private static Bout mine;
    private static Score score;
    private static int called = Score.NONE;
    private static long calledAt = -100;

    private DuelFlurry() {}

    public static void receive(int lead, int other, long start, int style) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        bouts.removeIf(b -> b.has(lead) || b.has(other));
        if (mine != null && (mine.has(lead) || mine.has(other))) mine = null;
        if (start < 0) {
            DuelCamera.endFlurry();
            return;
        }
        var bout = new Bout(lead, other, start, style);
        bouts.add(bout);
        if (mc.player == null || !bout.has(mc.player.getId())) return;
        mine = bout;
        score = new Score();
        called = Score.NONE;
        calledAt = -100;
        DuelCamera.flurry(bout.rival(mc.player.getId()), start);
    }

    static void clear() {
        bouts.clear();
        mine = null;
    }

    private static Bout of(Entity fighter) {
        for (var b : bouts) if (b.has(fighter.getId())) return b;
        return null;
    }

    /** The choreography a fighter is in, or -1. The first of the pair leads. */
    static int style(LivingEntity fighter) {
        var bout = of(fighter);
        return bout == null ? -1 : bout.style;
    }

    static boolean leads(LivingEntity fighter) {
        var bout = of(fighter);
        return bout != null && bout.lead == fighter.getId();
    }

    /** Which beat a contact at this moment belongs to. */
    static int beat(LivingEntity fighter) {
        var bout = of(fighter);
        if (bout == null) return 0;
        int age = (int) (fighter.level().getGameTime() - bout.start), best = 0;
        for (int i = 1; i < BEATS.length; i++) if (Math.abs(age - BEATS[i]) < Math.abs(age - BEATS[best])) best = i;
        return best;
    }

    static boolean press() {
        var level = Minecraft.getInstance().level;
        if (mine == null || level == null) return false;
        Network.CH.sendToServer(Maneuver.LOCK);
        int mark = score.press((int) (level.getGameTime() - mine.start));
        if (mark != Score.NONE) {
            called = mark;
            calledAt = level.getGameTime();
        }
        return true;
    }

    // Epic Fight consumes attack clicks before vanilla fires its interaction event, so listen to the button itself.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre event) {
        var mc = Minecraft.getInstance();
        if (event.getAction() != GLFW.GLFW_PRESS || mc.screen != null || mc.player == null
                || !mc.options.keyAttack.matchesMouse(event.getButton())) return;
        if (CombatHud.strike(mc.player)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(InputEvent.Key event) {
        var mc = Minecraft.getInstance();
        if (event.getAction() == GLFW.GLFW_PRESS && mc.screen == null && mc.player != null
                && mc.options.keyAttack.matches(event.getKey(), event.getScanCode())) CombatHud.strike(mc.player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            clear();
            return;
        }
        long now = mc.level.getGameTime();
        bouts.removeIf(b -> now - b.start > END + 6 || now < b.start - 40);
        if (mine != null && now - mine.start > END) mine = null;
        // Plain models and first person have no clip of their own. The turn before the last beat becomes a roll of the wrist.
        boolean first = mc.options.getCameraType().isFirstPerson();
        for (var b : bouts) if (now - b.start == 42)
            for (int id : new int[]{b.lead, b.other}) if ((!Compat.epicFight() || first && id == mc.player.getId()) && mc.level.getEntity(id) instanceof LivingEntity fighter)
                DuelFlourish.play(fighter, Flourish.TWIRL.ordinal());
        int rival = mine != null ? mine.rival(mc.player.getId()) : CombatHud.locking() ? DuelCamera.rival() : -1;
        // Both circle while they are held together. Keep the player square to the opponent.
        if (rival >= 0 && mc.level.getEntity(rival) instanceof LivingEntity foe && mc.screen == null) {
            var line = foe.getEyePosition().subtract(mc.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-line.x, line.z));
            mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * .32f);
        }
    }

    private static void ring(GuiGraphics g, int x, int y, int half, int color) {
        // A diamond, so it never reads as part of the crosshair.
        for (int i = 0; i <= half; i++) {
            int w = half - i;
            g.fill(x - w - 1, y - i, x - w, y - i + 1, color);
            g.fill(x + w, y - i, x + w + 1, y - i + 1, color);
            g.fill(x - w - 1, y + i, x - w, y + i + 1, color);
            g.fill(x + w, y + i, x + w + 1, y + i + 1, color);
        }
    }

    private static int color(int mark) {
        return switch (mark) { case Score.BEST -> 0xFFD873; case Score.GOOD -> 0xBFF3FF; case Score.MISS -> 0xFF6A52; default -> 0x52606E; };
    }

    /** Marks fall in from both sides and meet in the diamond on the beat. */
    static boolean draw(Minecraft mc, GuiGraphics g, int w, int h) {
        if (mine == null) return false;
        float age = mc.level.getGameTime() + mc.getFrameTime() - mine.start;
        int x = w / 2, y = Math.round(h * .74f);
        float in = Mth.clamp(age / 5, 0, 1) * Mth.clamp((END + 1 - age) / 3, 0, 1);
        int alpha = (int) (255 * in) << 24;
        if (in < .05f) return true;
        g.fill(x - 74, y - 13, x + 75, y + 25, (int) (150 * in) << 24 | 0x05090F);
        g.fill(x - 70, y, x + 71, y + 1, (int) (110 * in) << 24 | 0x6F8A9C);
        int next = 0;
        while (next < BEATS.length && (age > BEATS[next] + WINDOW + .5f || score.marks[next] != Score.NONE)) next++;
        boolean now = next < BEATS.length && Math.abs(age - BEATS[next]) <= WINDOW + .5f;
        ring(g, x, y, now ? 9 : 7, alpha | (now ? 0xFFE28C : 0xD5E6F0));
        for (int i = next; i < BEATS.length; i++) {
            float left = BEATS[i] - age;
            if (left > 22 || left < -1) continue;
            int gap = Math.round(Math.max(0, left) * 3.1f), tall = i == BEATS.length - 1 ? 8 : 6;
            int tint = i == next ? 0xFFF4CC : 0x9FC4D6;
            for (int side = -1; side <= 1; side += 2) g.fill(x + side * gap - 1, y - tall, x + side * gap + 1, y + tall + 1, alpha | tint);
        }
        for (int i = 0; i < BEATS.length; i++) {
            int mark = score.marks[i] == Score.NONE && age > BEATS[i] + WINDOW + .5f ? Score.MISS : score.marks[i];
            int cx = x + (i - 2) * 11, size = i == BEATS.length - 1 ? 3 : 2;
            g.fill(cx - size, y + 17 - size, cx + size, y + 17 + size, alpha | color(mark));
        }
        float since = age + mine.start - calledAt;
        Component text = null;
        int tint = 0xE8F4FA;
        if (since >= 0 && since < 7) {
            text = Component.translatable("hud.pinnacleofpower.flurry." + (called == Score.BEST ? "best" : called == Score.GOOD ? "good" : "miss"));
            tint = color(called);
        } else if (age < BEATS[0] + 4) text = Component.translatable("hud.pinnacleofpower.flurry", mc.options.keyAttack.getTranslatedKeyMessage());
        if (text != null) g.drawCenteredString(mc.font, text, x, y - 25, alpha | tint);
        return true;
    }
}

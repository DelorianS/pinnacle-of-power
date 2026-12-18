package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pinnacle.pop.quest.JediHolocron;
import com.pinnacle.pop.quest.Line;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The quest journal: series and quests on the left, the chosen quest and its rewards on the right.
 * Opened from the Player ID. It shows what the server last sent and asks it for every change.
 */
public final class QuestScreen extends Screen {
    private static final int GOLD = 0xFFE3C58A, CREAM = 0xFFF1EADB, MUTED = 0xFF9DA9BF, DARK = 0xFF333B4D,
            ROW = 0xB0394A5E, BLUE = 0xFF7F9BE8;
    private static final int TOP = 24, FOOT = 30, HEAD_H = 15, SERIES_H = 25, QUEST_H = 23, TAB_W = 26;

    private enum Tab {
        ALL("In Progress"), JEDI("Jedi Quests"), WORLD("World Quests"), CONTRACT("Contracts"), DONE("Completed");
        final String title;
        Tab(String title) { this.title = title; }
    }

    /** One line of the list. Headings carry a kind, series a line and quests both a line and a quest. */
    private record Row(Line.Kind kind, Line line, Quest quest, int y, int h) {}
    private record Reward(ItemStack icon, int color, int count, Component name) {}

    private static Quest remembered;

    private QuestPacket.View view;
    private final List<Row> rows = new ArrayList<>();
    private Tab tab = Tab.ALL;
    private boolean overview, dragging;
    private Quest selected;
    private int scroll, content, age;

    public QuestScreen(QuestPacket.View view) {
        super(Component.translatable("screen.pinnacleofpower.quests"));
        this.view = view;
        selected = view.tracked() != null ? view.tracked() : remembered;
    }

    void update(QuestPacket.View next) {
        view = next;
        layout();
    }

    @Override protected void init() {
        layout();
        reveal();
    }

    @Override public void tick() { age++; }
    @Override public boolean isPauseScreen() { return false; }

    // ---- geometry, in GUI pixels so text stays crisp at every scale ----

    private int listX() { return Math.max(8, width / 15); }
    private int listW() { return width * 36 / 100; }
    private int listBottom() { return height - FOOT; }
    private int paneX() { return listX() + listW() + Math.max(14, width / 30); }
    private int paneR() { return width - Math.max(10, width / 14); }
    private int tabX(Tab t) { return width / 2 - Tab.values().length * TAB_W / 2 + t.ordinal() * TAB_W; }
    private int buttonW() { return Math.min(124, width * 32 / 100); }

    private boolean shown(Quest q) {
        Status s = view.status(q);
        if (s == Status.UNAVAILABLE) return false;
        if (tab == Tab.DONE) return s == Status.CLAIMED;
        if (tab != Tab.ALL && !q.line.kind.name().equals(tab.name())) return false;
        return overview || s == Status.ACTIVE || s == Status.READY;
    }

    private void layout() {
        rows.clear();
        int y = 0;
        for (var kind : Line.Kind.values()) {
            boolean heading = false;
            for (var line : Line.values()) {
                if (line.kind != kind) continue;
                var quests = line.quests().stream().filter(this::shown).toList();
                if (quests.isEmpty()) continue;
                if (!heading) {
                    rows.add(new Row(kind, null, null, y, HEAD_H));
                    y += HEAD_H;
                    heading = true;
                }
                rows.add(new Row(null, line, null, y, SERIES_H));
                y += SERIES_H + 2;
                for (var q : quests) {
                    rows.add(new Row(null, line, q, y, QUEST_H));
                    y += QUEST_H + 2;
                }
                y += 4;
            }
        }
        content = y;
        if (selected == null || rows.stream().noneMatch(r -> r.quest == selected))
            selected = rows.stream().filter(r -> r.quest != null).map(Row::quest).findFirst().orElse(null);
        scrollTo(scroll);
    }

    private void scrollTo(int to) { scroll = Mth.clamp(to, 0, Math.max(0, content - (listBottom() - TOP - 4))); }

    private void reveal() {
        for (var r : rows) if (r.quest != null && r.quest == selected) {
            int span = listBottom() - TOP - 4;
            if (r.y < scroll) scrollTo(r.y - SERIES_H - HEAD_H);
            else if (r.y + r.h > scroll + span) scrollTo(r.y + r.h - span + 8);
        }
    }

    // ---- drawing ----

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        float fade = Mth.clamp((age + partial) / 5f, 0, 1);
        g.fillGradient(0, 0, width, height, (int) (0xDC * fade) << 24 | 0x3E4A68, (int) (0xF2 * fade) << 24 | 0x565878);
        RenderSystem.enableBlend();
        header(g, mx, my);
        list(g, mx, my);
        if (selected != null) details(g, mx, my);
        else g.drawString(font, "Nothing here yet.", paneX(), TOP + 12, MUTED);
        footer(g, mx, my);
        RenderSystem.disableBlend();
        super.render(g, mx, my, partial);
    }

    private void header(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, width, 20, 0xC82B3347);
        // Ribbon with an exclamation mark
        g.fill(8, 2, 18, 14, GOLD);
        for (int i = 0; i < 5; i++) {
            g.fill(8, 14 + i, 13 - i, 15 + i, GOLD);
            g.fill(13 + i, 14 + i, 18, 15 + i, GOLD);
        }
        mark(g, 13, 8, DARK);
        fit(g, overview && tab == Tab.ALL ? "All Quests" : tab.title, listX() + 12, 6, tabX(Tab.ALL) - listX() - 32, 1, GOLD);

        chip(g, "Q", tabX(Tab.ALL) - 14, 4);
        chip(g, "E", tabX(Tab.DONE) + TAB_W + 3, 4);
        for (var t : Tab.values()) {
            int cx = tabX(t) + TAB_W / 2;
            boolean on = t == tab, hover = my < 20 && mx >= tabX(t) && mx < tabX(t) + TAB_W;
            if (on) {
                disc(g, cx, 9, 8, CREAM);
                g.fill(tabX(t), 19, tabX(t) + TAB_W, 20, GOLD);
            }
            int c = on ? DARK : hover ? CREAM : 0xFFB3B09F;
            switch (t) {
                case ALL -> {
                    diamond(g, cx, 5, 2, c);
                    diamond(g, cx, 13, 2, c);
                    diamond(g, cx - 4, 9, 2, c);
                    diamond(g, cx + 4, 9, 2, c);
                }
                case JEDI -> {
                    diamond(g, cx, 9, 6, c);
                    diamond(g, cx, 9, 4, on ? CREAM : 0xFF2B3347);
                    diamond(g, cx, 9, 2, c);
                }
                case WORLD -> mark(g, cx, 9, c);
                case CONTRACT -> {
                    g.renderOutline(cx - 5, 4, 10, 11, c);
                    for (int i = 0; i < 3; i++) g.fill(cx - 3, 7 + i * 2, cx + (i == 2 ? 0 : 3), 8 + i * 2, c);
                }
                case DONE -> check(g, cx, 9, c);
            }
            if (t == Tab.ALL && view.claimable()) diamond(g, cx + 9, 4, 2, 0xFFFFCF5C);
        }
        boolean hover = overClose(mx, my);
        disc(g, width - 16, 10, 8, hover ? 0xFFFFFFFF : CREAM);
        for (int i = -3; i <= 3; i++) {
            g.fill(width - 17 + i, 9 + i, width - 15 + i, 10 + i, DARK);
            g.fill(width - 17 + i, 9 - i, width - 15 + i, 10 - i, DARK);
        }
    }

    private void list(GuiGraphics g, int mx, int my) {
        int x = listX(), w = listW(), bottom = listBottom();
        g.enableScissor(x - 2, TOP, x + w + 2, bottom);
        boolean inside = my >= TOP && my < bottom && mx >= x && mx < x + w;
        for (var r : rows) {
            int y = TOP + 2 + r.y - scroll;
            if (y + r.h < TOP || y > bottom) continue;
            if (r.kind != null) {
                mark(g, x + 5, y + 6, CREAM);
                g.drawString(font, r.kind.title, x + 13, y + 3, CREAM);
            } else if (r.quest == null) {
                g.fillGradient(x, y, x + w, y + r.h, 0xE02B3550, 0xE0384A78);
                g.renderOutline(x, y, w, r.h, 0x706F86C8);
                g.fill(x, y, x + 2, y + r.h, BLUE);
                diamond(g, x + 9, y + 8, 3, GOLD);
                diamond(g, x + 9, y + 8, 1, DARK);
                var all = r.line.quests().stream().filter(q -> view.status(q) != Status.UNAVAILABLE).toList();
                String done = all.stream().filter(q -> view.status(q) == Status.CLAIMED).count() + "/" + all.size();
                int dw = font.width(done);
                g.drawString(font, done, x + w - dw - 6, y + 5, 0xFFB9AD90);
                fit(g, r.line.title, x + 16, y + 4, w - dw - 28, 1, GOLD);
                fit(g, r.line.region, x + 16, y + 15, w - 24, .75f, 0xFFB9AD90);
            } else quest(g, r.quest, x + 6, y, w - 12, inside && my >= y && my < y + r.h);
        }
        g.disableScissor();

        int span = bottom - TOP - 4;
        if (content <= span) return;
        int bar = Math.max(12, span * span / content), at = TOP + 2 + (span - bar) * scroll / (content - span);
        g.fill(x + w + 5, TOP + 2, x + w + 6, bottom - 2, 0x508C9ABA);
        g.fill(x + w + 4, at, x + w + 7, at + bar, 0xFFD8D2C4);
    }

    private void quest(GuiGraphics g, Quest q, int x, int y, int w, boolean hover) {
        Status s = view.status(q);
        boolean on = q == selected, ready = s == Status.READY;
        g.fill(x, y, x + w, y + QUEST_H, on ? 0xD84C6180 : hover ? 0xC4455870 : ROW);
        if (on) {
            g.renderOutline(x, y, w, QUEST_H, 0xA0B9C8F0);
            g.fill(x, y, x + 4, y + QUEST_H, BLUE);
            diamond(g, x + 2, y + QUEST_H / 2, 1, 0xFFD9FBFF);
        }
        fit(g, q.title, x + 8, y + 4, w - 30, 1, s == Status.LOCKED ? MUTED : CREAM);
        String sub = switch (s) {
            case READY -> "Reward ready";
            case LOCKED -> "Locked";
            case CLAIMED -> "Completed";
            default -> QuestClient.whereabouts(q);
        };
        fit(g, sub, x + 8, y + 14, w - 30, .75f, ready ? 0xFFFFCF5C : MUTED);
        int cx = x + w - 13, cy = y + QUEST_H / 2;
        switch (s) {
            case READY -> {
                diamond(g, cx, cy, 6, 0xFFFFCF5C);
                mark(g, cx, cy, DARK);
            }
            case CLAIMED -> check(g, cx, cy, 0xFF8FD6A4);
            case LOCKED -> lock(g, cx, cy, MUTED);
            default -> {
                boolean tracked = q == view.tracked();
                disc(g, cx, cy, 7, tracked ? 0xFF6D84C9 : 0x50202838);
                pin(g, cx, cy, tracked ? 0xFFFFFFFF : 0xFFA5A89F, tracked ? 0xFF6D84C9 : 0xFF394A5E);
            }
        }
    }

    private void details(GuiGraphics g, int mx, int my) {
        Quest q = selected;
        Status s = view.status(q);
        int x = paneX(), r = paneR(), w = r - x, y = TOP + 5;
        fit(g, q.title, x, y, w, 1.3f, CREAM);
        y += 15;
        String journal = q.line.title;
        int jw = Math.min(font.width(journal), w * 6 / 10);
        pin(g, x + 3, y + 4, GOLD, 0xFF48526D);
        fit(g, q.place == null ? "Any world" : q.place.site(), x + 11, y, w - jw - 18, 1, 0xFFC9C3B4);
        fit(g, journal, r - jw, y, jw, 1, GOLD);
        y += 13;
        rule(g, x, r, y);
        y += 6;

        g.fill(x, y, r, y + 16, 0x90323C52);
        diamond(g, x + 8, y + 8, 4, GOLD);
        diamond(g, x + 8, y + 8, 2, 0xFF39435A);
        diamond(g, x + 8, y + 8, 1, GOLD);
        String count = "(" + view.progress(q) + "/" + q.need + ")";
        int cw = font.width(count);
        g.drawString(font, count, r - cw - 5, y + 4, view.progress(q) >= q.need ? 0xFF9FE3B1 : CREAM);
        fit(g, q.objective, x + 17, y + 4, w - cw - 28, 1, CREAM);
        y += 22;

        int rewardsY = height - FOOT - 47;
        String text = q.brief;
        if (s == Status.LOCKED) text = "Finish the earlier quests in this series first.";
        for (var row : font.split(Component.literal(text), w)) {
            if (y + 9 > rewardsY - 2) break;
            g.drawString(font, row, x, y, 0xFFE4E1DA);
            y += 10;
        }
        rewards(g, q, s, x, r, rewardsY, mx, my);
    }

    private List<Reward> rewards(Quest q) {
        var out = new ArrayList<Reward>();
        var holocron = new ItemStack(JediHolocron.ITEM.get());
        out.add(new Reward(holocron, 0xFFB17A3A, q.holocrons, holocron.getHoverName()));
        if (q.credits > 0) out.add(new Reward(new ItemStack(SpaceRegistry.CHIP.get()), 0xFF47789A, q.credits, Component.literal("Credits")));
        if (q.faction != null) out.add(new Reward(ItemStack.EMPTY, q.faction.color, q.rep,
                Component.literal(q.faction.displayName + " reputation")));
        return out;
    }

    private void rewards(GuiGraphics g, Quest q, Status s, int x, int r, int y, int mx, int my) {
        g.fill(x, y, r, y + 1, 0x60C9C3D8);
        boolean paid = s == Status.CLAIMED;
        String caption = paid ? "Rewards claimed" : s == Status.READY ? "Your rewards are ready" : "Complete the quest to obtain rewards";
        fit(g, caption, x, y + 5, r - x, 1, s == Status.READY ? 0xFFFFCF5C : CREAM);
        Component tip = null;
        int at = x;
        for (var reward : rewards(q)) {
            int top = y + 17, size = 27;
            g.fillGradient(at, top, at + size, top + size, mix(reward.color, 0xFF2B3347, .45f), mix(reward.color, 0xFF2B3347, .1f));
            if (reward.icon.isEmpty()) {
                diamond(g, at + 13, top + 9, 7, CREAM);
                diamond(g, at + 13, top + 9, 5, reward.color);
                diamond(g, at + 13, top + 9, 2, CREAM);
            } else g.renderItem(reward.icon, at + 5, top + 1);
            var pose = g.pose();
            pose.pushPose();
            // Items draw in front of the screen, so the count strip has to sit above them.
            pose.translate(0, 0, 200);
            g.fill(at, top + size - 9, at + size, top + size, 0xB0202738);
            String n = String.valueOf(reward.count);
            fit(g, n, at + size / 2 - Math.min(size - 2, font.width(n)) / 2, top + size - 8, size - 2, 1, 0xFFFFFFFF);
            if (paid) {
                g.fill(at, top, at + size, top + size, 0x90202738);
                check(g, at + 13, top + 11, 0xFF9FE3B1);
            }
            pose.popPose();
            if (mx >= at && mx < at + size && my >= top && my < top + size) tip = reward.name;
            at += size + 5;
        }
        // Series bonus beside the cards
        boolean open = q.line.quests().stream().anyMatch(o -> view.status(o) != Status.CLAIMED && view.status(o) != Status.UNAVAILABLE);
        if (open && r - at > 60) {
            var lines = font.split(Component.literal("Finish the series for " + q.line.bonus + " more Jedi Holocrons"), (int) ((r - at - 4) / .8f));
            for (int i = 0; i < Math.min(3, lines.size()); i++) {
                g.pose().pushPose();
                g.pose().translate(at + 4, y + 19 + i * 8, 0);
                g.pose().scale(.8f, .8f, 1);
                g.drawString(font, lines.get(i), 0, 0, GOLD);
                g.pose().popPose();
            }
        }
        if (tip != null) g.renderTooltip(font, tip, mx, my);
    }

    private void footer(GuiGraphics g, int mx, int my) {
        rule(g, 4, width - 4, height - FOOT + 3);
        button(g, listX(), overview ? "Active Quests" : "Quest Overview", "", true, over(listX(), mx, my));
        if (selected == null) return;
        Status s = view.status(selected);
        String label = switch (s) {
            case READY -> "Claim Rewards";
            case ACTIVE -> selected == view.tracked() ? "Cancel Navigation" : "Navigate";
            case LOCKED -> "Locked";
            default -> "Completed";
        };
        boolean live = s == Status.READY || s == Status.ACTIVE;
        button(g, paneR() - buttonW(), label, live ? "F" : "", live, over(paneR() - buttonW(), mx, my));
    }

    private void button(GuiGraphics g, int x, String label, String key, boolean live, boolean hover) {
        int w = buttonW(), y = height - 21, c = !live ? 0xFF8C90A0 : hover ? 0xFFFFFFFF : CREAM;
        disc(g, x + 7, y + 8, 8, c);
        disc(g, x + w - 8, y + 8, 8, c);
        g.fill(x + 7, y, x + w - 8, y + 17, c);
        diamond(g, x + 11, y + 8, 5, DARK);
        diamond(g, x + 11, y + 8, 4, c);
        diamond(g, x + 11, y + 8, 2, DARK);
        float scale = Math.min(1, (w - 30f) / font.width(label));
        g.pose().pushPose();
        g.pose().translate(x + 20 + (w - 30 - font.width(label) * scale) / 2, y + 8.5f - 4 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, label, 0, 0, DARK, false);
        g.pose().popPose();
        if (!key.isEmpty()) chip(g, key, x - 4, y + 7);
    }

    private static void rule(GuiGraphics g, int x, int r, int y) {
        g.fill(x + 4, y, r - 4, y + 1, 0x70C9C3D8);
        diamond(g, x + 3, y, 2, 0xA0C9C3D8);
        diamond(g, r - 4, y, 2, 0xA0C9C3D8);
    }

    private void chip(GuiGraphics g, String key, int x, int y) {
        g.fill(x, y, x + 11, y + 12, DARK);
        g.fill(x + 1, y + 1, x + 10, y + 11, CREAM);
        g.drawString(font, key, x + 3, y + 2, DARK, false);
    }

    /** Draws text at up to the given scale, shrinking and then trimming it to fit. */
    private void fit(GuiGraphics g, String text, int x, int y, int room, float scale, int color) {
        if (room <= 4) return;
        float s = Math.min(scale, Math.max(scale * .7f, room / (float) font.width(text)));
        String cut = font.width(text) * s > room + .5f
                ? font.plainSubstrByWidth(text, (int) (room / s) - font.width("...")) + "..." : text;
        g.pose().pushPose();
        g.pose().translate(x, y + (scale - s) * 4, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, cut, 0, 0, color);
        g.pose().popPose();
    }

    static void diamond(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int i = -r; i <= r; i++) {
            int half = r - Math.abs(i);
            g.fill(cx - half, cy + i, cx + half + 1, cy + i + 1, color);
        }
    }

    /** Map pin with its tip four pixels below the centre. */
    static void pin(GuiGraphics g, int cx, int cy, int color, int hole) {
        g.fill(cx - 1, cy - 4, cx + 2, cy + 3, color);
        g.fill(cx - 2, cy - 3, cx + 3, cy + 1, color);
        g.fill(cx, cy + 3, cx + 1, cy + 5, color);
        g.fill(cx, cy - 2, cx + 1, cy, hole);
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int i = -r; i <= r; i++) {
            int half = (int) Math.sqrt((r + .4) * (r + .4) - i * i);
            g.fill(cx - half, cy + i, cx + half + 1, cy + i + 1, color);
        }
    }

    private static void mark(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 1, cy - 4, cx + 1, cy + 1, color);
        g.fill(cx - 1, cy + 2, cx + 1, cy + 4, color);
    }

    private static void check(GuiGraphics g, int cx, int cy, int color) {
        for (int i = 0; i < 3; i++) g.fill(cx - 5 + i, cy + i, cx - 3 + i, cy + 2 + i, color);
        for (int i = 0; i < 6; i++) g.fill(cx - 2 + i, cy + 2 - i, cx + i, cy + 4 - i, color);
    }

    private static void lock(GuiGraphics g, int cx, int cy, int color) {
        g.renderOutline(cx - 2, cy - 5, 5, 6, color);
        g.fill(cx - 4, cy - 1, cx + 5, cy + 5, color);
        g.fill(cx, cy + 1, cx + 1, cy + 3, DARK);
    }

    private static int mix(int a, int b, float t) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8)
            out = out << 8 | Math.round(Mth.lerp(t, a >> shift & 255, b >> shift & 255));
        return out;
    }

    // ---- input ----

    private boolean overClose(double mx, double my) { return my < 20 && mx >= width - 26; }
    private boolean over(int x, double mx, double my) {
        return mx >= x && mx < x + buttonW() && my >= height - 21 && my < height - 4;
    }

    private void click(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch));
    }

    private void select(Quest q) {
        selected = remembered = q;
        click(1.5f);
        reveal();
    }

    private void show(Tab next) {
        if (next == tab) return;
        tab = next;
        scroll = 0;
        layout();
        click(1.25f);
    }

    private void act() {
        if (selected == null) return;
        switch (view.status(selected)) {
            case READY -> QuestClient.send(QuestPacket.Action.CLAIM, selected);
            case ACTIVE -> QuestClient.send(QuestPacket.Action.TRACK, selected == view.tracked() ? null : selected);
            default -> { return; }
        }
        click(1);
    }

    private void step(int by) {
        var quests = rows.stream().filter(r -> r.quest != null).map(Row::quest).toList();
        if (!quests.isEmpty()) select(quests.get(Mth.clamp(quests.indexOf(selected) + by, 0, quests.size() - 1)));
    }

    private boolean onBar(double mx, double my) {
        int x = listX() + listW();
        return content > listBottom() - TOP - 4 && mx >= x + 2 && mx < x + 10 && my >= TOP && my < listBottom();
    }

    private void dragTo(double my) {
        int span = listBottom() - TOP - 4, bar = Math.max(12, span * span / content);
        scrollTo((int) ((my - TOP - 2 - bar / 2.0) * (content - span) / Math.max(1, span - bar)));
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (overClose(mx, my)) { onClose(); return true; }
        if (my < 20) for (var t : Tab.values()) if (mx >= tabX(t) && mx < tabX(t) + TAB_W) { show(t); return true; }
        if (over(listX(), mx, my)) {
            overview = !overview;
            if (tab == Tab.DONE) tab = Tab.ALL;
            layout();
            click(1.1f);
            return true;
        }
        if (over(paneR() - buttonW(), mx, my)) { act(); return true; }
        if (onBar(mx, my)) { dragging = true; dragTo(my); return true; }
        if (my >= TOP && my < listBottom() && mx >= listX() + 6 && mx < listX() + listW() - 6)
            for (var r : rows) {
                int y = TOP + 2 + r.y - scroll;
                if (r.quest != null && my >= y && my < y + r.h) { select(r.quest); return true; }
            }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        dragTo(my);
        return true;
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        scrollTo(scroll - (int) Math.round(delta * 18));
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        var tabs = Tab.values();
        switch (key) {
            case GLFW.GLFW_KEY_Q -> show(tabs[Math.max(0, tab.ordinal() - 1)]);
            case GLFW.GLFW_KEY_E -> show(tabs[Math.min(tabs.length - 1, tab.ordinal() + 1)]);
            case GLFW.GLFW_KEY_F -> act();
            case GLFW.GLFW_KEY_UP -> step(-1);
            case GLFW.GLFW_KEY_DOWN -> step(1);
            default -> {
                if (!PlayerIdClient.OPEN_ID.matches(key, scan)) return super.keyPressed(key, scan, mods);
                onClose();
            }
        }
        return true;
    }
}

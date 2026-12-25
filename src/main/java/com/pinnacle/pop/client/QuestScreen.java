package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pinnacle.pop.quest.JediHolocron;
import com.pinnacle.pop.armor.Vanguard;
import com.pinnacle.pop.wish.Prism;
import com.pinnacle.pop.armor.Plating;
import com.pinnacle.pop.quest.Line;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.kessel.Phrik;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.quest.QuestPacket;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.quest.Route;
import com.pinnacle.pop.quest.WeaponCache;
import com.pinnacle.pop.quest.Technique;
import com.pinnacle.pop.registry.QuestSounds;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.story.Campaign;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The quest journal: series and quests on the left, the chosen quest and its rewards on the right.
 * Opened from the datapad or Player ID. It shows what the server last sent and asks it for every change.
 */
public final class QuestScreen extends DatapadPage {
    private static final int GOLD = 0xFFE3C58A, CREAM = 0xFFF1EADB, MUTED = 0xFFAFBED2, DARK = 0xFF18263B,
            ROW = 0x9D283952, BLUE = 0xFF90B6ED;
    private static final int FOOT = 30, HEAD_H = 15, SERIES_H = 25, QUEST_H = 23;

    private enum Tab {
        ALL("Active"), GEAR("Gear", Route.GEAR), WEAPONS("Weapons",Route.WEAPONS), ARTS("Abilities",Route.ARTS),
        JEDI("Jedi", Route.JEDI), HUNTER("Hunter", Route.HUNTER), SITH("Sith", Route.SITH),
        WORLD("World"), CONTRACT("Jobs"), DONE("Done");
        final String title;
        final Route route;
        Tab(String title) { this(title, null); }
        Tab(String title, Route route) { this.title = title; this.route = route; }
    }

    /** One line of the list. Headings carry a kind, series a line and quests both a line and a quest. */
    private record Row(Line.Kind kind, Line line, Quest quest, int y, int h) {}
    private record Reward(ItemStack icon, int color, int count, Component name) {}

    private final Map<String, ResourceLocation> illustrations = new HashMap<>();
    private final Map<Vanguard, ItemStack> gearIcons=new java.util.EnumMap<>(Vanguard.class);
    private final Map<Prism.Kind, ItemStack> wishIcons=new java.util.EnumMap<>(Prism.Kind.class);
    private QuestPacket.View view;
    private final List<Row> rows = new ArrayList<>();
    private Tab tab = Tab.ALL;
    private boolean overview, dragging;
    private Quest selected;
    private int scroll, content, age;
    private int confirmUntil;
    private int actionKey = -1;
    private final Map<WeaponCache,ItemStack> weapons=new java.util.EnumMap<>(WeaponCache.class);
    private boolean armory() { return tab==Tab.WEAPONS || tab==Tab.ARTS; }

    public QuestScreen(QuestPacket.View view) {
        super(Component.translatable("screen.pinnacleofpower.quests"));
        this.view = view;
        if (view.page()!=null) {
            tab=Tab.valueOf(view.page().name());
            return;
        }
        selected = view.tracked();
        if (view.wishes()) {
            tab=Tab.WORLD;
            selected=nextWish();
            return;
        }
        if (selected!=null && selected.line==Line.VANGUARD) {
            tab=Tab.GEAR;
            if (Route.GEAR.beats.stream().anyMatch(q -> view.status(q)==Status.READY)) selected=null;
            return;
        }
        Route current = Route.current(view.guide().stage());
        if (current != null && (selected == null || current.beats.contains(selected)))
            tab = Tab.valueOf(current.name());
    }

    private Quest nextWish() {
        var group=Line.PRISM.quests();
        return group.stream().filter(q->view.status(q)==Status.READY).findFirst()
                .orElseGet(()->group.stream().filter(q->view.status(q)==Status.ACTIVE).findFirst().orElse(null));
    }

    void update(QuestPacket.View next) {
        boolean claimed = selected != null && view.status(selected) == Status.READY && next.status(selected) == Status.CLAIMED;
        if (!claimed && view.tracked() != next.tracked())
            QuestClient.play(next.tracked() == null ? QuestSounds.UNPIN : QuestSounds.PIN, .54f);
        view = next;
        if (claimed && !armory()) selected = selected.line==Line.PRISM ? nextWish() : null;
        layout();
        if (claimed) reveal();
    }

    @Override protected void init() {
        layout();
        reveal();
    }

    @Override public Component getNarrationMessage() {
        if (selected == null) return getTitle();
        String path = tab.route == null ? tab.title : tab.route.title;
        return Component.literal(path + ". " + selected.title + ". " + view.status(selected) + ". "
                + (view.status(selected) == Status.ACTIVE ? view.guide().objective(selected,view.progress(selected)) : selected.objective)
                + ". " + view.progress(selected) + " of " + selected.need + ". " + selected.brief);
    }

    @Override public void removed() {
        illustrations.values().forEach(minecraft.getTextureManager()::release);
        illustrations.clear();
        super.removed();
    }

    @Override public void tick() { age++; }
    @Override public boolean isPauseScreen() { return false; }

    // ---- geometry, in GUI pixels so text stays crisp at every scale ----

    private int top() { return tab.route == null ? 25 : 54; }
    private int accent() { return tab.route == null ? BLUE : tab.route.color; }
    private int tabW() { return Math.min(64, (width - 78) / Tab.values().length); }
    private int listX() { return Math.max(8, width / 15); }
    private int listW() { return width * 36 / 100; }
    private int listBottom() { return height - FOOT; }
    private int paneX() { return listX() + listW() + Math.max(14, width / 30); }
    private int paneR() { return width - Math.max(10, width / 14); }
    private int tabX(Tab t) { return width / 2 - Tab.values().length * tabW() / 2 + t.ordinal() * tabW(); }
    private int buttonW() { return Math.min(124, width * 32 / 100); }

    private boolean shown(Quest q) {
        Status s = view.status(q);
        if (s == Status.UNAVAILABLE || s == Status.CLOSED) return false;
        if (tab == Tab.DONE) return s == Status.CLAIMED;
        if (tab != Tab.ALL && !q.line.kind.name().equals(tab.name())) return false;
        return overview || s == Status.ACTIVE || s == Status.READY;
    }

    private void layout() {
        rows.clear();
        int y = 0;
        if (tab.route != null) {
            for (var q : tab.route.beats) {
                rows.add(new Row(null, q.line, q, y, QUEST_H));
                y += QUEST_H + 2;
            }
        } else for (var kind : Line.Kind.values()) {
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
        if (selected == null || rows.stream().noneMatch(r -> r.quest == selected)) {
            var quests = rows.stream().map(Row::quest).filter(q -> q != null).toList();
            // An old save may have many unclaimed rewards. Open a career on its next playable step.
            Status first = tab.route == null || tab==Tab.GEAR || armory() ? Status.READY : Status.ACTIVE;
            Status second = tab.route == null || tab==Tab.GEAR || armory() ? Status.ACTIVE : Status.READY;
            selected = tab==Tab.WEAPONS ? quests.stream().filter(view::pending).findFirst().orElse(null) : null;
            if (tab==Tab.ARTS && view.art()!=null) selected=view.art().quest;
            if (tab==Tab.ARTS && selected==null) selected=quests.stream().filter(q->view.status(q)==Status.CLAIMED)
                    .reduce((a,b)->b).orElse(null);
            if (selected==null) selected = quests.stream().filter(q -> view.status(q) == first).findFirst().orElse(null);
            if (selected == null) selected = quests.stream().filter(q -> view.status(q) == second)
                    .findFirst().orElse(quests.isEmpty() ? null : quests.get(0));
        }
        scrollTo(scroll);
    }

    private void scrollTo(int to) { scroll = Mth.clamp(to, 0, Math.max(0, content - (listBottom() - top() - 4))); }

    private void reveal() {
        for (var r : rows) if (r.quest != null && r.quest == selected) {
            int span = listBottom() - top() - 4;
            if (r.y < scroll) scrollTo(r.y - SERIES_H - HEAD_H);
            else if (r.y + r.h > scroll + span) scrollTo(r.y + r.h - span + 8);
        }
    }

    // ---- drawing ----

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        float fade = Mth.clamp((age + partial) / 5f, 0, 1);
        g.fillGradient(0, 0, width, height, (int) (0xF8 * fade) << 24 | 0x0B1526, (int) (0xFD * fade) << 24 | 0x1F2D46);
        RenderSystem.enableBlend();
        header(g, mx, my);
        if (tab.route != null) timeline(g);
        list(g, mx, my);
        if (selected != null) details(g, mx, my);
        else g.drawString(font, "Nothing here yet.", paneX(), top() + 12, MUTED);
        footer(g, mx, my);
        RenderSystem.disableBlend();
        super.render(g, mx, my, partial);
    }

    private void header(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, width, 21, 0xE0091121);
        diamond(g, 13, 10, 7, GOLD);
        diamond(g, 13, 10, 5, DARK);
        mark(g, 13, 10, GOLD);
        if (tabX(Tab.ALL) > 90) g.drawString(font, "Journal", 26, 6, GOLD);
        chip(g, "Q", tabX(Tab.ALL) - 14, 4);
        chip(g, "E", tabX(Tab.DONE) + tabW() + 3, 4);
        for (var t : Tab.values()) {
            int x = tabX(t), w = tabW();
            boolean on = t == tab, hover = my < 21 && mx >= x && mx < x + w;
            int color = t.route == null ? CREAM : t.route.color;
            if (on || hover) g.fillGradient(x, 0, x + w, 21, 0x002D465C, on ? 0xFF30445D : 0x90253752);
            if (on) g.fill(x + 2, 19, x + w - 2, 21, color);
            float scale = Math.min(1, (w - 5f) / font.width(t.title));
            fit(g, t.title, x + (w - Math.round(font.width(t.title) * scale)) / 2, 6, w - 4, scale,
                    on || hover || t.route != null ? color : MUTED);
            if (t == Tab.ALL ? view.claimable() : t.route != null && !t.route.closed(view.guide().stage()) &&
                    t.route.beats.stream().anyMatch(q -> view.status(q) == Status.READY || t==Tab.WEAPONS && view.pending(q)))
                diamond(g, x + w - 3, 4, 2, 0xFFFFCF5C);
        }
        boolean hover = overClose(mx, my);
        disc(g, width - 16, 10, 8, hover ? 0xFFFFFFFF : CREAM);
        for (int i = -3; i <= 3; i++) {
            g.fill(width - 17 + i, 9 + i, width - 15 + i, 10 + i, DARK);
            g.fill(width - 17 + i, 9 - i, width - 15 + i, 10 - i, DARK);
        }
    }

    private void timeline(GuiGraphics g) {
        Route route = tab.route;
        int x = listX(), r = paneR(), n = route.beats.size(), color = route.color;
        int finished = 0, available = n;
        for (var q : route.beats) {
            var status = view.status(q);
            if (armory() && (status == Status.CLOSED || status == Status.UNAVAILABLE)) available--;
            else if (armory() ? status == Status.CLAIMED : view.progress(q) >= q.need) finished++;
        }
        boolean closed = route.closed(view.guide().stage());
        String label = route.title + "   " + finished + " / " + available;
        String rank = closed ? "Path closed" : view.guide().stage() == Campaign.Stage.LEGACY ? "Free study" : view.guide().stage().title;
        if (route==Route.WEAPONS) {
            long waiting=route.beats.stream().filter(view::pending).count();
            rank=waiting>0 ? waiting+" free to collect" : "First issue free";
        }
        if (route==Route.ARTS) rank=abilityKey()+"   /   "+(view.art()==null ? "Equip a field ability" : view.art().title);
        if (route==Route.GEAR) {
            int points=Vanguard.equipped(minecraft.player);
            int next=Math.max(2,points+1);
            rank="Set "+Math.min(4,points)+"/4   •   "+(points>=4 ? "Full power" : "At "+next+"   "+Vanguard.bonus(next));
        }
        if (!closed && route == Route.JEDI && view.guide().venators() > 0)
            rank = (view.guide().venators() == 1 ? "Knight" : "Master") + "  /  General  /  " +
                    (view.guide().venators() == 1 ? "1 Venator" : "3 Venators");
        if (route == Route.SITH && view.guide().stage() == Campaign.Stage.SITH)
            rank = "Sith Lord  /  3 Providence dreadnaughts";
        if (!closed && route == Route.HUNTER && view.guide().stage() == Campaign.Stage.HUNTER)
            rank = view.progress(Quest.LIVING_PROOF) > 0 ? "Palace hunter" :
                    view.progress(Quest.MATCHED_PAIR) == 3 ? "Matched Westars" :
                    view.progress(Quest.MATCHED_PAIR) + " / 3 career contracts";
        g.fill(0, 21, width, 50, 0xA01A283E);
        fit(g, label, x, 27, paneX() - x - 5, 1, color);
        int labelX = Math.max(paneX(), r - font.width(rank));
        fit(g, rank, labelX, 27, r - labelX, 1, closed ? MUTED : CREAM);
        for (int i = 0; i < n; i++) {
            var q = route.beats.get(i);
            int from = x + (r - x) * i / n, end = x + (r - x) * (i + 1) / n - 2;
            int c = switch (view.status(q)) {
                case READY -> GOLD;
                case CLAIMED -> color;
                case ACTIVE -> mix(color, DARK, .56f);
                default -> 0xFF394D63;
            };
            g.fill(from, 41, end, 44, c);
            if (q == selected) {
                diamond(g, (from + end) / 2, 42, 4, CREAM);
                diamond(g, (from + end) / 2, 42, 2, DARK);
            }
        }
    }

    private void list(GuiGraphics g, int mx, int my) {
        int x = listX(), w = listW(), bottom = listBottom();
        g.enableScissor(x - 2, top(), x + w + 2, bottom);
        boolean inside = my >= top() && my < bottom && mx >= x && mx < x + w;
        for (var r : rows) {
            int y = top() + 2 + r.y - scroll;
            if (y + r.h < top() || y > bottom) continue;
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

        int span = bottom - top() - 4;
        if (content <= span) return;
        int bar = Math.max(12, span * span / content), at = top() + 2 + (span - bar) * scroll / (content - span);
        g.fill(x + w + 5, top() + 2, x + w + 6, bottom - 2, 0x508C9ABA);
        g.fill(x + w + 4, at, x + w + 7, at + bar, 0xFFD8D2C4);
    }

    private void quest(GuiGraphics g, Quest q, int x, int y, int w, boolean hover) {
        Status s = view.status(q);
        boolean on = q == selected, ready = s == Status.READY;
        if (tab.route != null) {
            int index = tab.route.beats.indexOf(q);
            int c = s == Status.READY ? GOLD : s == Status.ACTIVE || s == Status.CLAIMED ? accent() : MUTED;
            if (index > 0) g.fill(x + 2, y - 3, x + 3, y + 5, 0x90596A80);
            if (index + 1 < tab.route.beats.size()) g.fill(x + 2, y + 17, x + 3, y + QUEST_H, 0x90596A80);
            String number = String.valueOf(index + 1);
            fit(g, number, x + 3 - font.width(number) / 2, y + 7, 12, .9f, c);
            x += 12;
            w -= 12;
        }
        g.fill(x, y, x + w, y + QUEST_H, on ? mix(accent(), DARK, .78f) : hover ? 0xC4455870 : ROW);
        if (on) {
            g.renderOutline(x, y, w, QUEST_H, accent());
            g.fill(x, y, x + 3, y + QUEST_H, accent());
            diamond(g, x + 2, y + QUEST_H / 2, 1, 0xFFD9FBFF);
        }
        boolean locked = s == Status.LOCKED || s == Status.CLOSED || s == Status.UNAVAILABLE;
        String name=tab==Tab.WEAPONS ? WeaponCache.forQuest(q).title : tab==Tab.ARTS ? Technique.forQuest(q).title : q.title;
        fit(g, name, x + 7, y + 4, w - 27, 1, locked ? MUTED : CREAM);
        String sub = switch (s) {
            case READY -> "Reward ready";
            case CLOSED -> "Path closed";
            case UNAVAILABLE -> "Unavailable";
            case LOCKED -> "Locked";
            case CLAIMED -> "Completed";
            default -> (q.need > 1 ? view.progress(q) + "/" + q.need + "   " : "") + QuestClient.whereabouts(q);
        };
        if (q.line==Line.VANGUARD && s!=Status.UNAVAILABLE) {
            var gear=Vanguard.reward(q);
            sub=gear.tier()+"  /  "+gear.title;
        }
        if (armory() && s!=Status.CLOSED && s!=Status.UNAVAILABLE) {
            sub=q.title;
            if (tab==Tab.WEAPONS && view.pending(q)) sub="Collect free";
            if (tab==Tab.ARTS && view.art()==Technique.forQuest(q)) sub="Equipped";
        }
        fit(g, sub, x + 8, y + 14, w - 30, .75f, ready || tab==Tab.WEAPONS && view.pending(q) ? 0xFFFFCF5C : MUTED);
        int cx = x + w - 13, cy = y + QUEST_H / 2;
        switch (s) {
            case READY -> {
                diamond(g, cx, cy, 6, 0xFFFFCF5C);
                mark(g, cx, cy, DARK);
            }
            case CLAIMED -> check(g, cx, cy, 0xFF8FD6A4);
            case CLOSED, LOCKED, UNAVAILABLE -> lock(g, cx, cy, MUTED);
            default -> {
                boolean tracked = q == view.tracked();
                disc(g, cx, cy, 7, tracked ? 0xFF6D84C9 : 0x50202838);
                pin(g, cx, cy, tracked ? 0xFFFFFFFF : 0xFFA5A89F, tracked ? 0xFF6D84C9 : 0xFF394A5E);
            }
        }
    }

    private void banner(GuiGraphics g, Quest q, int x, int y, int w, int h) {
        String scene = switch (q) {
            case RED_ECHOES, CHART_MORABAND, ANSWER_KAMINO -> "tomb";
            case STORM_OVER_KAMINO, LINE_OF_BATTLE, SIEGE, ECLIPSE -> "fleet";
            case ALLIANCES -> "master";
            case OBSIDIAN -> "sith";
            case MAGMA -> "forge";
            case MASTER_OF_DAWN, A_NEW_DAWN -> "vault";
            case LORD_OF_ASH, IRON_CROWN -> "ignition";
            case LAST_VIGIL -> "master";
            default -> switch (q.line) {
                case LAST_TAUNG -> "mandalore";
                case HUNTER -> "hunter";
                case SITH -> "sith";
                default -> "jedi";
            };
        };
        var image = illustrations.computeIfAbsent(scene, ChronicleScreen::illustration);
        int iw = ChronicleScreen.Panorama.W, ih = ChronicleScreen.Panorama.H;
        int crop = Math.min(ih, iw * h / w);
        int focus = switch (scene) {
            case "sith", "tomb" -> 86;
            case "fleet" -> crop > 70 ? 95 : 111;
            default -> 111;
        };
        int offset = Mth.clamp(focus - crop * 2 / 5, 0, ih - crop);
        g.blit(image, x, y, w, h, 0, offset, iw, crop, iw, ih);
        g.fillGradient(x, y, x + w, y + h, h < 44 ? 0x60091426 : 0x08091426, 0xF5091426);
        g.fill(x, y + h - 1, x + w, y + h, accent());
        fit(g, q.title, x + 6, y + h - 16, w - 12, 1.3f, CREAM);
    }

    private void details(GuiGraphics g, int mx, int my) {
        Quest q = selected;
        Status s = view.status(q);
        int x = paneX(), r = paneR(), w = r - x, y = top() + 5;
        if (armory()) {
            fieldDetails(g,q,s,x,r,y,mx,my);
            return;
        }
        if (q.line==Line.VANGUARD) {
            gearDetails(g,q,s,x,r,y,mx,my);
            return;
        }
        if (tab.route == null && (q.line != Line.LAST_TAUNG || height < 240)) {
            fit(g, q.title, x, y, w, 1.3f, CREAM);
            y += 15;
        } else {
            int reserve = tab.route == null ? 220 : 250;
            int h = Math.max(24, Math.min(w * 2 / 3, height - reserve));
            banner(g, q, x, y - 3, w, h);
            y += h + 3;
        }
        String journal = q.line.title;
        int jw = Math.min(font.width(journal), w * 6 / 10);
        pin(g, x + 3, y + 4, GOLD, 0xFF48526D);
        fit(g, q.place == null ? QuestClient.whereabouts(q) : QuestClient.destination(q).site(), x + 11, y, w - jw - 18, 1, 0xFFC9C3B4);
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
        fit(g, s == Status.ACTIVE ? view.guide().objective(q,view.progress(q)) : q.objective, x + 17, y + 4, w - cw - 28, 1, CREAM);
        g.fill(x, y + 16, r, y + 18, 0xFF364961);
        g.fill(x, y + 16, x + w * view.progress(q) / q.need, y + 18, accent());
        y += 23;

        int rewardsY = height - FOOT - 47;
        String text = q.brief;
        if (s == Status.CLOSED) text = "Your story choice closed this path. " + text;
        else if (s == Status.UNAVAILABLE) text = "This world is unavailable on the server.";
        else if (s == Status.LOCKED) {
            var order = tab.route != null ? tab.route.beats : q.line.quests();
            int index = order.indexOf(q);
            if (index > 0 && view.progress(order.get(index - 1)) < order.get(index - 1).need)
                text = "After " + order.get(index - 1).title + ". " + text;
        }
        if (q == Quest.STORM_OVER_KAMINO && view.guide().venators() > 0)
            text = "Republic Army General. Fly a solo Wayfarer into orbit, then use /venator board. Take the white helm on the bridge.";
        float scale = 1;
        while (scale > .68f && font.split(Component.literal(text), (int)(w / scale)).size() * 10 * scale > rewardsY - y - 2)
            scale -= .05f;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        int offset = 0;
        for (var row : font.split(Component.literal(text), (int)(w / scale))) {
            if (y + (offset + 9) * scale > rewardsY) break;
            g.drawString(font, row, 0, offset, 0xFFE4E7EE);
            offset += 10;
        }
        g.pose().popPose();
        if (q.line==Line.PRISM) wishPreview(g,x,r,y+(int)(offset*scale),rewardsY);
        rewards(g, q, s, x, r, rewardsY, mx, my);
    }

    private void wishPreview(GuiGraphics g,int left,int right,int top,int bottom) {
        if (bottom-top<82 || right-left<185) return;
        int y=(top+bottom)/2, step=Math.min(90,(right-left)/3);
        g.fillGradient(left,y-35,right,y+35,0x70243B53,0x80202C44);
        g.drawCenteredString(font,"Jedi Temple rewards",(left+right)/2,y-30,GOLD);
        for (var k:Prism.Kind.values()) {
            int x=(left+right)/2+(k.ordinal()-1)*step;
            var sample=wishIcons.computeIfAbsent(k,kind->kind.stack(new Prism.Finish(Prism.Grade.RARE,.03f,333)));
            g.pose().pushPose();
            g.pose().translate(x,y+2*Math.sin(age*.06+k.ordinal()),0);
            g.pose().scale(2.1f,2.1f,1);
            g.renderItem(sample,-8,-8);
            g.pose().popPose();
            float scale=Math.min(1f,(step-5f)/font.width(k.title));
            g.pose().pushPose();
            g.pose().translate(x,y+20,0);
            g.pose().scale(scale,scale,1);
            g.drawCenteredString(font,k.title,0,0,CREAM);
            g.pose().popPose();
        }
    }

    private String abilityKey() {
        return QuestClient.TECHNIQUE.isUnbound() ? "Unbound" : "["+QuestClient.TECHNIQUE.getTranslatedKeyMessage().getString()+"]";
    }

    private void fieldDetails(GuiGraphics g,Quest q,Status s,int x,int r,int y,int mx,int my) {
        boolean weapon=tab==Tab.WEAPONS;
        var cache=WeaponCache.forQuest(q);
        var art=Technique.forQuest(q);
        ItemStack icon=weapon ? weapons.computeIfAbsent(cache,WeaponCache::stack) : new ItemStack(art.icon);
        String tier=weapon ? cache.tier() : art.tier();
        int color=tier.equals("Mythic") ? GOLD : accent();
        int w=r-x, bottom=height-FOOT-14;
        int h=Mth.clamp((bottom-y)/4,22,43);
        g.fillGradient(x,y,r,y+h,mix(color,DARK,.71f),DARK);
        g.fill(x,y,x+2,y+h,color);
        g.pose().pushPose();
        g.pose().translate(x+5,y+3,0);
        g.pose().scale((h-6)/16f,(h-6)/16f,1);
        g.renderItem(icon,0,0);
        g.pose().popPose();
        boolean hover=mx>=x && mx<r && my>=y && my<y+h;
        fit(g,weapon ? cache.title : art.title,x+h+4,y+h/2-10,w-h-7,1.1f,color);
        int ticks=weapon ? 0 : art.recoveryTicks(minecraft.player);
        String seconds=ticks%20==0 ? Integer.toString(ticks/20) : Float.toString(ticks/20f);
        String stat=weapon ? icon.getItem().getDescription().getString() : seconds+"s recovery   "+abilityKey();
        fit(g,tier+"   /   "+stat,x+h+4,y+h/2+2,w-h-7,.86f,CREAM);
        y+=h+5;
        String progress=view.progress(q)+"/"+q.need;
        fit(g,q.title,x,y,w-font.width(progress)-5,1,CREAM);
        g.drawString(font,progress,r-font.width(progress),y,color);
        g.fill(x,y+11,r,y+13,0xFF394B62);
        g.fill(x,y+11,x+w*view.progress(q)/q.need,y+13,color);
        y+=17;
        String task=switch(s) {
            case CLOSED -> "Your career closes this path.";
            case UNAVAILABLE -> "World unavailable on this server.";
            case ACTIVE -> view.guide().objective(q,view.progress(q));
            case CLAIMED -> weapon ? (view.pending(q) ? "Collect your first copy free." : "Reissues have the original specifications.") :
                    (art==view.art() ? "Equipped. Press "+abilityKey()+" in combat." : "Equip to replace your current field ability.");
            case READY -> "Claim the quest below to unlock.";
            default -> q.objective;
        };
        String effect=weapon ? cache.perk : art.effect;
        String story=weapon ? cache.lore : art.lore;
        float scale=1;
        while (scale>.6f && (font.split(Component.literal(task),(int)(w/scale)).size()+
                font.split(Component.literal(effect),(int)(w/scale)).size())*10*scale+4>bottom-y) scale-=.05f;
        for (String line:List.of(task,effect,story)) {
            boolean memory=line.equals(story);
            var rows=font.split(Component.literal(line),(int)(w/scale));
            int step=Math.round(10*scale);
            if (memory && y+step*rows.size()>bottom) break;
            for (var row:rows) {
                if (y+step>bottom) break;
                g.pose().pushPose();
                g.pose().translate(x,y,0);
                g.pose().scale(scale,scale,1);
                g.drawString(font,row,0,0,memory ? MUTED : line.equals(effect) ? color : CREAM);
                g.pose().popPose();
                y+=step;
            }
            y+=3;
        }
        rule(g,x,r,bottom);
        String links="";
        if (!weapon) for (var link:Plating.Link.values()) if (link.active(minecraft.player))
            links+=links.isEmpty() ? "Plating   •   "+link.title() : " + "+link.title();
        fit(g,weapon ? (s==Status.CLAIMED && !view.pending(q) ? "Replacement   •   "+cache.price+" credits" :
                "Claim quest → collect weapon") : links.isEmpty() ? "Shared recovery   •   /plating" : links,x,bottom+4,w,.85f,GOLD);
        if (hover && weapon) g.renderTooltip(font,icon,mx,my);
        if (hover && !weapon) g.renderTooltip(font,font.split(Component.literal(story),Math.min(width-28,210)),mx,my);
    }

    private void gearDetails(GuiGraphics g,Quest q,Status s,int x,int r,int y,int mx,int my) {
        var gear=Vanguard.reward(q);
        int color=switch(gear) {
            case TREADS, GUARDS -> 0xFF7EE5BA;
            case SHELL, VISOR -> 0xFF94C9FF;
            default -> 0xFFFFCF76;
        };
        int w=r-x, bottom=height-FOOT, space=bottom-y;
        int h=Math.max(23,Math.min(46,space/4));
        g.fillGradient(x,y,r,y+h,mix(color,DARK,.70f),DARK);
        g.fill(x,y,x+2,y+h,color);
        var item=gearIcons.computeIfAbsent(gear,Vanguard::stack);
        float size=(h-6)/16f;
        g.pose().pushPose();
        g.pose().translate(x+5,y+3,0);
        g.pose().scale(size,size,1);
        g.renderItem(item,0,0);
        g.pose().popPose();
        int tx=x+h+3;
        fit(g,gear.title,tx,y+h/2-10,r-tx-3,h>=30 ? 1.17f : 1,color);
        fit(g,gear.perk+"  •  Set +"+gear.weight(),tx,y+h/2+2,r-tx-3,.85f,CREAM);
        boolean hover=mx>=x && mx<r && my>=y && my<y+h;
        y+=h+5;
        String count=view.progress(q)+"/"+q.need;
        int countW=font.width(count);
        String task=s==Status.ACTIVE ? view.guide().objective(q,view.progress(q)) : q.objective;
        fit(g,task,x,y,w-countW-5,1,CREAM);
        g.drawString(font,count,r-countW,y,color);
        g.fill(x,y+11,r,y+13,0xFF394B62);
        g.fill(x,y+11,x+w*view.progress(q)/q.need,y+13,color);
        y+=17;
        String text=q.brief;
        if (q==Quest.FIRST_POSTING && s==Status.READY)
            text="Equip the boots before Patrol. Take two posts to expose command. Win to earn Rally Guards and activate Speed II on hostile kills.";
        if (s==Status.LOCKED) {
            int i=Route.GEAR.beats.indexOf(q);
            while (--i>=0) {
                var previous=Route.GEAR.beats.get(i);
                if (view.status(previous)==Status.UNAVAILABLE) continue;
                text="After "+previous.title+". "+text;
                break;
            }
        } else if (s==Status.UNAVAILABLE) text="This world is unavailable on the server.";
        else if (q==Quest.FIRST_POSTING && view.guide().stage()==Campaign.Stage.LEGACY)
            text="Use /faction pledge to choose a side in free play, or forge a saber on Ilum. Wear your boots into Patrol.";
        int end=bottom-14;
        float scale=1;
        while (scale>.61f && font.split(Component.literal(text),(int)(w/scale)).size()*10*scale>end-y) scale-=.05f;
        for (var line:font.split(Component.literal(text),(int)(w/scale))) {
            if (y+9*scale>end) break;
            g.pose().pushPose();
            g.pose().translate(x,y,0);
            g.pose().scale(scale,scale,1);
            g.drawString(font,line,0,0,MUTED);
            g.pose().popPose();
            y+=Math.round(10*scale);
        }
        int points=Vanguard.equipped(minecraft.player);
        var cache=WeaponCache.forQuest(q);
        var art=Technique.forQuest(q);
        if (cache!=null && art!=null && end-y>=14) {
            fit(g,cache.title+"   +   "+art.title,x,y+3,w,.85f,GOLD);
            y+=13;
        }
        if (end-y>=44) {
            fit(g,"Hostile kills   /   8s cooldown",x,y+3,w,.85f,color);
            for (int i=2;i<=4;i++)
                fit(g,i+"   "+Vanguard.bonus(i),x,y+14+(i-2)*10,w,.85f,points>=i ? color : MUTED);
        } else if (end-y>=14) {
            fit(g,"On kill   •   Speed / Heal / Shield   •   8s",x,y+3,w,.8f,color);
        }
        rule(g,x,r,end);
        String payout=gear.tier()+"   /   "+q.galacticXp()+" XP   •   "+q.holocrons+" holocron"+(q.holocrons==1?"":"s");
        if (q.credits>0) payout+="   •   "+q.credits+" cr";
        fit(g,s==Status.CLAIMED ? "Claimed   /   Replace at /vanguard" : payout,x,end+4,w,.86f,GOLD);
        if (hover) g.renderTooltip(font,item,mx,my);
    }

    private List<Reward> rewards(Quest q) {
        var out = new ArrayList<Reward>();
        var cache=WeaponCache.forQuest(q);
        var art=Technique.forQuest(q);
        if (cache!=null) out.add(new Reward(weapons.computeIfAbsent(cache,WeaponCache::stack),Route.WEAPONS.color,1,
                Component.literal(cache.title+"   •   /quests weapons")));
        if (art!=null) out.add(new Reward(new ItemStack(art.icon),Route.ARTS.color,1,
                Component.literal(art.title+"   •   /quests abilities")));
        if (q == Quest.PRISON_BREAK) {
            var ingot = new ItemStack(Kessel.PHRIK.get());
            out.add(new Reward(ingot, 0xFFBC94D2, Phrik.REWARD, ingot.getHoverName()));
        }
        if (q.line==Line.PRISM) {
            var wish = new ItemStack(Prism.HOLOCRON.get());
            out.add(new Reward(wish,0xFF50DDEC,1,wish.getHoverName()));
        }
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
        String caption = switch (s) {
            case CLAIMED -> "Rewards claimed";
            case CLOSED, UNAVAILABLE -> "Rewards unavailable";
            case READY -> "Your rewards are ready";
            default -> "Quest rewards";
        };
        if (s!=Status.UNAVAILABLE && s!=Status.CLOSED) caption+="   •   "+q.galacticXp()+" XP";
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
        boolean open = q.line.quests().stream().noneMatch(o -> view.status(o) == Status.CLOSED)
                && q.line.quests().stream().anyMatch(o -> view.status(o) != Status.CLAIMED && view.status(o) != Status.UNAVAILABLE);
        if (open && r - at > 60) {
            var text=q.line==Line.PRISM ? "Wish at the Jedi Temple. First series bonus  +2 Jedi Holocrons"
                    : "Finish the series for " + q.line.bonus + " more Jedi Holocrons";
            var lines = font.split(Component.literal(text), (int) ((r - at - 4) / .8f));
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

    private String gearCommand() {
        if (tab!=Tab.GEAR && !armory()) return "story";
        return switch(selected) {
            case FIELD_TEST, BREAKTHROUGH, SPEARHEAD -> "campaigns";
            case SHELL_ARMOR, SHIELD_BREAKER -> "spoils";
            case IRON_LEGACY -> "mandalore";
            default -> "story";
        };
    }

    private void footer(GuiGraphics g, int mx, int my) {
        rule(g, 4, width - 4, height - FOOT + 3);
        boolean viewable=!armory() || selected!=null && view.status(selected)!=Status.CLOSED && view.status(selected)!=Status.UNAVAILABLE;
        button(g, listX(), armory() ? "View quest" : tab==Tab.GEAR ? "/"+gearCommand() : tab.route != null ? "Open Story" : overview ? "Active Quests" : "Quest Overview", "", viewable, over(listX(), mx, my));
        if (selected == null) return;
        Status s = view.status(selected);
        String label = switch (s) {
            case READY -> "Claim Rewards";
            case ACTIVE -> selected == view.tracked() ? "Cancel Navigation" : "Navigate";
            case CLOSED -> "Path closed";
            case UNAVAILABLE -> "Unavailable";
            case LOCKED -> "Locked";
            default -> "Completed";
        };
        if (s==Status.CLAIMED && tab==Tab.WEAPONS)
            label=view.pending(selected) ? "Collect free" : age<confirmUntil ? "Pay "+WeaponCache.forQuest(selected).price+" cr?" : "Reissue";
        if (s==Status.CLAIMED && tab==Tab.ARTS) label=view.art()==Technique.forQuest(selected) ? "Equipped" : "Equip";
        boolean live = s == Status.READY || s == Status.ACTIVE || s==Status.CLAIMED &&
                (tab==Tab.WEAPONS || tab==Tab.ARTS && view.art()!=Technique.forQuest(selected));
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

    @Override public void onClose() {
        QuestClient.play(QuestSounds.CLOSE, .42f);
        super.onClose();
    }

    private void select(Quest q) {
        confirmUntil=0;
        if (selected != q) QuestClient.play(QuestSounds.SELECT, .38f);
        selected = q;
        reveal();
    }

    private void show(Tab next) {
        confirmUntil=0;
        if (next == tab) return;
        tab = next;
        selected = null;
        scroll = 0;
        layout();
        reveal();
        QuestClient.play(switch (tab) {
            case JEDI -> QuestSounds.JEDI;
            case HUNTER -> QuestSounds.HUNTER;
            case SITH -> QuestSounds.SITH;
            default -> QuestSounds.PAGE;
        }, .5f);
    }

    private void act() {
        if (selected == null) return;
        switch (view.status(selected)) {
            case CLAIMED -> {
                if (tab==Tab.ARTS && Technique.forQuest(selected)!=view.art()) QuestClient.send(QuestPacket.Action.EQUIP,selected);
                if (tab==Tab.WEAPONS) {
                    if (view.pending(selected)) QuestClient.send(QuestPacket.Action.ISSUE,selected);
                    else if (age<confirmUntil) {
                        confirmUntil=0;
                        QuestClient.send(QuestPacket.Action.REPLACE,selected);
                    } else confirmUntil=age+60;
                }
            }
            case READY -> QuestClient.send(QuestPacket.Action.CLAIM, selected);
            case ACTIVE -> QuestClient.send(QuestPacket.Action.TRACK, selected == view.tracked() ? null : selected);
            default -> { return; }
        }
    }

    private void step(int by) {
        var quests = rows.stream().filter(r -> r.quest != null).map(Row::quest).toList();
        if (!quests.isEmpty()) select(quests.get(Mth.clamp(quests.indexOf(selected) + by, 0, quests.size() - 1)));
    }

    private boolean onBar(double mx, double my) {
        int x = listX() + listW();
        return content > listBottom() - top() - 4 && mx >= x + 2 && mx < x + 10 && my >= top() && my < listBottom();
    }

    private void dragTo(double my) {
        int span = listBottom() - top() - 4, bar = Math.max(12, span * span / content);
        scrollTo((int) ((my - top() - 2 - bar / 2.0) * (content - span) / Math.max(1, span - bar)));
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (overClose(mx, my)) { onClose(); return true; }
        if (my < 21) for (var t : Tab.values()) if (mx >= tabX(t) && mx < tabX(t) + tabW()) { show(t); return true; }
        if (tab.route != null && my >= 37 && my <= 48 && mx >= listX() && mx < paneR()) {
            var beats = tab.route.beats;
            select(beats.get((int) ((mx - listX()) * beats.size() / (paneR() - listX()))));
            return true;
        }
        if (over(listX(), mx, my)) {
            if (armory()) {
                if (selected==null || view.status(selected)==Status.CLOSED || view.status(selected)==Status.UNAVAILABLE) return true;
                var goal=selected;
                overview=true;
                show(goal.line==Line.VANGUARD ? Tab.GEAR : Tab.ALL);
                if (rows.stream().anyMatch(row -> row.quest==goal)) select(goal);
                return true;
            }
            if (tab.route != null) {
                String command=gearCommand();
                if (command.equals("mandalore")) minecraft.setScreen(null);
                minecraft.player.connection.sendCommand(command);
                return true;
            }
            overview = !overview;
            if (tab == Tab.DONE) tab = Tab.ALL;
            layout();
            reveal();
            QuestClient.play(QuestSounds.PAGE, .46f);
            return true;
        }
        if (over(paneR() - buttonW(), mx, my)) { act(); return true; }
        if (onBar(mx, my)) { dragging = true; dragTo(my); return true; }
        if (my >= top() && my < listBottom() && mx >= listX() + 6 && mx < listX() + listW() - 6)
            for (var r : rows) {
                int y = top() + 2 + r.y - scroll;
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

    @Override public boolean keyReleased(int key, int scan, int mods) {
        if (key == actionKey) actionKey = -1;
        return super.keyReleased(key, scan, mods);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        var tabs = Tab.values();
        switch (key) {
            case GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_LEFT -> show(tabs[Math.max(0, tab.ordinal() - 1)]);
            case GLFW.GLFW_KEY_E, GLFW.GLFW_KEY_RIGHT -> show(tabs[Math.min(tabs.length - 1, tab.ordinal() + 1)]);
            case GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                // Key auto-repeat must never confirm a paid replacement.
                if (actionKey == -1) {
                    actionKey = key;
                    act();
                }
            }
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

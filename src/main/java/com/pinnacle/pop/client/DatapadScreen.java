package com.pinnacle.pop.client;

import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.relic.SpoilsWire;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import static com.pinnacle.pop.client.Wayfinder.Seal.*;

/** A personal directory. All actions use the same entry points as the individual shortcuts. */
final class DatapadScreen extends Screen {
    private static final int GOLD = 0xFFFFCE80, ICE = 0xFF8CE8F5;
    private final PlayerIdentity.Snapshot id;
    private final ResourceLocation skin;
    private final Entry[] entries = new Entry[8];
    private int left, top, span, panel, row, selection;

    DatapadScreen(PlayerIdentity.Snapshot id) {
        super(Component.literal("Galactic datapad"));
        this.id = id;
        skin = PlayerIdScreen.resolveSkin(id);
    }

    @Override protected void init() {
        span = Math.min(536, width - 20);
        panel = span * 36 / 100;
        row = Math.min(39, (height - 64) / entries.length);
        left = (width - span) / 2;
        top = (height - row * entries.length) / 2;
        entry(0, SUN, "Story", StoryHud.chapter(), () -> minecraft.player.connection.sendCommand("story"));
        entry(1, SIGHT, "Quests", QuestClient.summary(), QuestClient::requestOpen);
        entry(2, CRYSTAL, "Skills", ClientState.skillPoints == 1 ? "1 skill point available" : ClientState.skillPoints + " skill points available",
                () -> minecraft.setScreen(new SkillTreeScreen()));
        entry(3, WING, "Standing", "Factions & reputation", StandingClient::requestOpen);
        entry(4, ECLIPSE, "Boss Relics", "Collection & rewards", () -> SpoilsWire.request(0));
        entry(5, LEAF, "Player ID", "Chain code & ship registry", () -> minecraft.setScreen(new PlayerIdScreen(id)));
        entry(6, WING, "Vault + Hangar", "Loot, supplies & ships", VaultScreen::open);
        entry(7, SIGHT, "Campaigns", "Clone Wars  /  Field operations", () -> minecraft.player.connection.sendCommand("campaigns"));
        addRenderableWidget(Button.builder(Component.literal("Force Relics"), b -> minecraft.player.connection.sendCommand("forcerelics"))
                .bounds(left, top + row * entries.length + 5, 88, 15).build(HoloButton::new));
        addRenderableWidget(Button.builder(Component.literal("HoloNet"), b -> minecraft.player.connection.sendCommand("holonet"))
                .bounds(left + span - 126, top + row * entries.length + 5, 63, 15).build(HoloButton::new));
        addRenderableWidget(Button.builder(Component.literal("Esc  Close"), b -> onClose())
                .bounds(left + span - 59, top + row * entries.length + 5, 59, 15).build(HoloButton::new));
        select(selection);
    }

    private void entry(int i, Wayfinder.Seal seal, String name, String detail, Runnable open) {
        entries[i] = addRenderableWidget(new Entry(i, seal, name, detail, open));
    }

    private void select(int index) {
        selection = Math.floorMod(index, entries.length);
        setFocused(entries[selection]);
    }

    @Override public void mouseMoved(double x, double y) {
        for (Entry entry : entries) if (entry.isMouseOver(x, y)) select(entry.index);
        super.mouseMoved(x, y);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (PlayerIdClient.OPEN_ID.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) onClose();
        else if (key == GLFW.GLFW_KEY_UP) select(selection - 1);
        else if (key == GLFW.GLFW_KEY_DOWN) select(selection + 1);
        else if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8) {
            select(key - GLFW.GLFW_KEY_1);
            entries[selection].playDownSound(minecraft.getSoundManager());
            entries[selection].onPress();
        } else return super.keyPressed(key, scan, mods);
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fillGradient(0, 0, width, height, 0xDD04101D, 0xF1020710);
        int right = left + span, bottom = top + row * entries.length - 2;
        int mid = left + panel / 2;
        g.fill(left - 5, top - 26, right + 5, bottom + 25, 0xDA050F19);
        g.fill(left, top - 5, right, top - 4, 0xFF316479);
        g.fill(left, top - 5, left + panel, top - 4, GOLD);
        g.drawString(font, Wayfinder.type("Datapad"), left, top - 19, GOLD);
        String code = "ID  /  " + id.chainCode();
        g.drawString(font, code, right - font.width(code), top - 18, ICE);
        g.fillGradient(left, top, left + panel, bottom, 0xFF123046, 0xFF091727);
        int size = Math.min(42, row + 4);
        int face = top + (row * 3 - size) / 2;
        orbit(g, mid, face + size / 2, Math.min(panel / 3, row + 5));
        for (int u = 8; u <= 40; u += 32)
            g.blit(skin, mid-size/2, face, size, size, u, 8f, 8, 8, 64, 64);
        center(g, id.playerName(), mid, top + 3 * row, 0xFFFFFFFF);
        center(g, id.affiliation().isBlank() ? "Independent" : id.affiliation(), mid, top + 3 * row + 12, ICE);
        var level = LevelMeter.current();
        String label = level.label();
        if (font.width(label) > panel - 8) label = "Lv. " + level.level() + "  •  "
                + (level.level() == com.pinnacle.pop.mmo.GalacticLevel.MAX ? "MAX" : level.progress() + "/" + level.required() + " XP");
        if (font.width(label) > panel - 8) label = "Level " + level.level();
        center(g, label, mid, bottom - 40, 0xFFB1CCDD);
        LevelMeter.bar(g, left + 10, bottom - 28, panel - 20, ICE);
        center(g, SpaceClient.credits(SpaceClient.balance()).getString(), mid, bottom - 17, GOLD);
        g.fill(left, bottom + 4, right, bottom + 5, 0xFF316479);
        if (span>=355) g.drawString(font, "1–"+entries.length+"  Open    ↑ ↓  Select", left+97, bottom + 11, 0xFFA5BDD0);
        super.render(g, mx, my, partial);
    }

    private void center(GuiGraphics g, String text, int x, int y, int color) {
        g.drawCenteredString(font, font.plainSubstrByWidth(text, panel - 8), x, y, color);
    }

    private void orbit(GuiGraphics g, int x, int y, int r) {
        for (int i = 0; i < 80; i++) {
            int sx = left + 3 + i * 157 % (panel - 6), sy = top + 2 + i * i * 23 % (row * 3 - 5);
            g.fill(sx, sy, sx + 1, sy + 1, i % 4 == 0 ? 0xA5B0EDFF : 0x483D97AB);
        }
        double phase = (minecraft.level.getGameTime() % 480) * Math.PI / 240;
        for (int i = 0; i < 144; i++) {
            double a = Math.PI * i / 72;
            int sx = x + (int)Math.round(r * Math.cos(a)), sy = y + (int)Math.round(r * Math.sin(a));
            g.fill(sx, sy, sx + 1, sy + 1, i % 6 == 0 ? ICE : 0x805CACC3);
        }
        int sx = x + (int)(r * Math.cos(phase)), sy = y + (int)(r * Math.sin(phase));
        g.fill(sx - 2, sy - 2, sx + 3, sy + 3, 0x44FFBD56);
        g.fill(sx - 1, sy - 1, sx + 2, sy + 2, GOLD);
    }

    private final class Entry extends Button {
        final int index;
        final Wayfinder.Seal seal;
        final String name, detail;

        Entry(int i, Wayfinder.Seal seal, String name, String detail, Runnable open) {
            super(left + panel + 5, top + i * row, span - panel - 5, row - 2,
                    Component.literal(name + ". " + detail), b -> open.run(), DEFAULT_NARRATION);
            this.index = i;
            this.seal = seal;
            this.name = name;
            this.detail = detail;
        }

        @Override public void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean activeRow = isFocused();
            if (activeRow) selection = index;
            int x = getX(), y = getY(), end = x + getWidth(), base = y + getHeight(), cy = (y + base) / 2;
            g.fillGradient(x, y, end, base, activeRow ? 0xFF24495A : 0xFF102639, activeRow ? 0xFF163548 : 0xFF0A1B2C);
            g.fill(x, y, x + 2, base, activeRow ? GOLD : 0xFF316075);
            g.drawCenteredString(font, seal.glyph, x + 15, cy - 4, seal.color);
            boolean compact = getHeight() < 21;
            g.drawString(font, Wayfinder.type(name), x + 30, cy - (compact ? 4 : 10), activeRow ? GOLD : 0xFFE7F7FF);
            if (!compact) {
                String subtitle = detail;
                if (font.width(detail) > getWidth() - 52)
                    subtitle = font.plainSubstrByWidth(detail, getWidth() - 52 - font.width("…")) + "…";
                g.drawString(font, subtitle, x + 30, cy + 2,
                        index == 1 && QuestClient.claimable() ? GOLD : 0xFFA6C6D6);
            }
            g.drawCenteredString(font, "" + (index + 1), end - 12, cy - 4, activeRow ? GOLD : ICE);
        }
    }
}

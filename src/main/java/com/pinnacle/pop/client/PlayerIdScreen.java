package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pinnacle.pop.identity.PlayerIdentity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Digital hologram-blue Star Wars Chain Code ID plaque.
 * Displays the subject's portrait emitter, 2-digit dial code, chain code ID,
 * and structured cells for Species, Affiliation, Rank, Owned Ships, and Crimes.
 */
public final class PlayerIdScreen extends Screen {
    private static final int W = 340, H = 196;
    private static final int SHIP_CELL_X = 229, SHIP_CELL_Y = 86, SHIP_CELL_W = 97, SHIP_CELL_H = 34;
    private static final int CRIME_CELL_X = 126, CRIME_CELL_Y = 125, CRIME_CELL_W = 200, CRIME_CELL_H = 55;
    private static final int STANDING_BTN_X = 50, STANDING_BTN_Y = 172, STANDING_BTN_W = 64, STANDING_BTN_H = 14;
    private static final int STORY_BTN_Y = 140, QUESTS_BTN_Y = 156;

    private final PlayerIdentity.Snapshot snapshot;
    private final ResourceLocation skin;
    private int age;
    private int crimeScroll;

    public PlayerIdScreen(PlayerIdentity.Snapshot snapshot) {
        super(Component.translatable("screen.pinnacleofpower.player_id"));
        this.snapshot = snapshot;
        this.skin = resolveSkin(snapshot);
    }

    private static ResourceLocation resolveSkin(PlayerIdentity.Snapshot snapshot) {
        var conn = Minecraft.getInstance().getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(snapshot.playerId());
            if (info != null) return info.getSkinLocation();
        }
        return DefaultPlayerSkin.getDefaultSkin(snapshot.playerId());
    }

    private float layoutScale() {
        return Math.min(1f, Math.min((width - 24f) / W, (height - 34f) / H));
    }

    private float layoutX(float scale) { return (width - W * scale) * 0.5f; }
    private float layoutY(float scale) { return (height - H * scale) * 0.5f; }

    @Override
    public void tick() {
        age++;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        float partial = minecraft.getFrameTime();
        float openT = Mth.clamp((age + partial) / 6f, 0f, 1f);
        float unfold = 1f - (1f - openT) * (1f - openT) * (1f - openT);
        float time = (minecraft.level != null ? minecraft.level.getGameTime() % 24000 : age) + partial;

        g.fillGradient(0, 0, width, height, 0x9E020B17, 0xBC031020);

        float scale = layoutScale();
        float ox = layoutX(scale), oy = layoutY(scale);

        g.pose().pushPose();
        g.pose().translate(ox, oy + (1f - unfold) * 14f, 0f);
        g.pose().scale(scale, scale * (0.86f + 0.14f * unfold), 1f);

        RenderSystem.enableBlend();
        drawPlaqueShell(g, time);
        drawCircuitBackground(g, time);
        drawLeftHousing(g, time);
        drawTopSpine(g, time);
        drawIdentityFields(g, time);
        if (own()) {
            drawButton(g, "STORY", STORY_BTN_Y, (mx - ox) / scale, (my - oy) / scale);
            drawButton(g, "QUESTS", QUESTS_BTN_Y, (mx - ox) / scale, (my - oy) / scale);
            drawButton(g, "STANDING", STANDING_BTN_Y, (mx - ox) / scale, (my - oy) / scale);
            if (QuestClient.claimable()) QuestScreen.diamond(g, STANDING_BTN_X + STANDING_BTN_W - 2, QUESTS_BTN_Y + 1, 3, 0xFFFFCF5C);
        }
        RenderSystem.disableBlend();

        g.pose().popPose();

        // Bottom close hint outside plaque
        var closeHint = Component.translatable("screen.pinnacleofpower.player_id.close",
                PlayerIdClient.OPEN_ID.getTranslatedKeyMessage());
        int hintY = Math.min(height - 13, Math.round(oy + H * scale + 6f));
        g.drawCenteredString(font, closeHint, width / 2, hintY, 0xAA56CDE8);

        // Tooltip for full ship roster when hovering Owned Ships cell
        double lx = (mx - ox) / scale;
        double ly = (my - oy) / scale;
        if (!snapshot.ships().isEmpty() && lx >= SHIP_CELL_X && lx < SHIP_CELL_X + SHIP_CELL_W
                && ly >= SHIP_CELL_Y && ly < SHIP_CELL_Y + SHIP_CELL_H) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable("screen.pinnacleofpower.player_id.ships").withStyle(ChatFormatting.AQUA));
            for (var s : snapshot.ships()) {
                tip.add(Component.literal("• " + formatShipLine(s)).withStyle(ChatFormatting.WHITE));
            }
            g.renderTooltip(font, tip, Optional.empty(), mx, my);
        }

        super.render(g, mx, my, delta);
    }

    private void drawPlaqueShell(GuiGraphics g, float time) {
        int auraAlpha = (int) (26 + 10 * Mth.sin(time * 0.14f));
        int aura = (auraAlpha << 24) | 0x2CE0FF;

        // Soft holographic outer bloom around the asymmetric plaque silhouette
        fillDisc(g, 56, 90, 58, aura);
        g.fill(46, -2, 340, 192, (auraAlpha / 2 << 24) | 0x2CE0FF);

        // Dark chamfered bridge connecting the left cog housing seamlessly to the right data plate
        g.fill(56, 24, 118, 144, 0xEA05182B);

        // Stepped lower-left chamfer body under the cog housing (tapers inward cleanly)
        for (int row = 0; row < 45; row++) {
            int y = 144 + row;
            int left = row < 12 ? 34 + row : row < 24 ? 46 : 46 + (row - 24) * 6 / 21;
            g.fill(left, y, 118, y + 1, 0xEA05182B);
            g.fill(left, y, left + 2, y + 1, 0xFF3DE2FF);
            if (row == 44) g.fill(left, y, 118, y + 1, 0xFF3DE2FF);
        }

        // Right holographic data plate backing (118..334, 24..188)
        g.fillGradient(118, 24, 334, 188, 0xDB04182D, 0xE6072542);
        // Outer and inner double-bevel frame
        g.fill(118, 24, 334, 25, 0xFF45E8FF);
        g.fill(118, 187, 334, 188, 0xFF35C8EB);
        g.fill(333, 24, 334, 188, 0xFF45E8FF);
        g.fill(118, 24, 119, 188, 0xAA2DBAE0);
        g.renderOutline(121, 27, 210, 158, 0x553AD8FF);

        // Corner brackets on the right plate
        bracket(g, 121, 27, 1, 1, 0xFF7CF4FF);
        bracket(g, 330, 27, -1, 1, 0xFF7CF4FF);
        bracket(g, 121, 184, 1, -1, 0xFF7CF4FF);
        bracket(g, 330, 184, -1, -1, 0xFF7CF4FF);
    }

    private void drawCircuitBackground(GuiGraphics g, float time) {
        // Horizontal hologram scanlines over the right data plate
        for (int y = 28; y < 185; y += 2) {
            g.fill(122, y, 330, y + 1, 0x0F48E4FF);
        }

        // Deterministic etched geometric trace pattern echoing the Chain Code card grid
        int trace = 0x1B46D9FF;
        int dimBlock = 0x122DA8E0;
        for (int col = 0; col < 10; col++) {
            int bx = 124 + col * 20;
            for (int row = 0; row < 7; row++) {
                int by = 32 + row * 21;
                int h = (col * 31 + row * 17) & 7;
                if (h < 3) {
                    g.fill(bx, by, bx + 16, by + 1, trace);
                    g.fill(bx, by, bx + 1, by + 12, trace);
                } else if (h < 5) {
                    g.fill(bx + 2, by + 2, bx + 14, by + 13, dimBlock);
                    g.fill(bx + 2, by + 2, bx + 14, by + 3, trace);
                } else {
                    g.fill(bx + 4, by + 6, bx + 18, by + 7, trace);
                    g.fill(bx + 10, by + 1, bx + 11, by + 15, trace);
                }
            }
        }

        // Subtle sweeping holographic light band across the data plate
        int sweepY = 28 + Math.round(((time * 0.9f) % 154f));
        g.fill(122, sweepY - 2, 330, sweepY + 3, 0x1054ECFF);
        g.fill(122, sweepY, 330, sweepY + 1, 0x289AF6FF);
    }

    private void drawLeftHousing(GuiGraphics g, float time) {
        int cx = 56, cy = 90;

        // Knurled gear teeth around the left semicircular arc only (108..252 deg)
        for (int i = 0; i < 20; i++) {
            double ang = Math.toRadians(108 + i * 7.5);
            int tx = cx + (int) Math.round(Math.cos(ang) * 56.5);
            int ty = cy + (int) Math.round(Math.sin(ang) * 56.5);
            g.fill(tx - 1, ty - 1, tx + 2, ty + 2, i % 2 == 0 ? 0xFF4AEBFF : 0xFF1F7FA3);
        }

        // Outer cyan circular bezel + dark holographic metal interior (x = 2..110)
        fillDisc(g, cx, cy, 54, 0xFF42E8FF);
        fillDisc(g, cx, cy, 52, 0xEE06192C);
        fillDisc(g, cx, cy, 47, 0x33209EDB);
        fillDisc(g, cx, cy, 45, 0xEE041323);

        // Recessed left-side circular portrait emitter (ex = 42, ey = 88)
        int ex = 42, ey = 88;
        fillDisc(g, ex, ey, 24, 0x9935D0FF);
        fillDisc(g, ex, ey, 22, 0xFF03101D);

        // Rotating 3-arc scanner reticle around the portrait ring
        float rot = time * 0.06f;
        for (int k = 0; k < 3; k++) {
            double start = rot + k * (Math.PI * 2.0 / 3.0);
            for (int step = 0; step < 9; step++) {
                double a = start + step * 0.11;
                int px = ex + (int) Math.round(Math.cos(a) * 23.5);
                int py = ey + (int) Math.round(Math.sin(a) * 23.5);
                g.fill(px, py, px + 1, py + 1, step < 3 ? 0xFFBAFAFF : 0xAA3AD8FF);
            }
        }

        // Player head skin rendered inside the circular emitter cavity (diagonal 21.2 < radius 22)
        int headSize = 30;
        int hx = ex - headSize / 2;
        int hy = ey - headSize / 2;
        RenderSystem.setShaderColor(0.42f, 0.90f, 1.0f, 0.94f);
        g.blit(skin, hx, hy, headSize, headSize, 8f, 8f, 8, 8, 64, 64);
        g.blit(skin, hx - 1, hy - 1, headSize + 2, headSize + 2, 40f, 8f, 8, 8, 64, 64);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        // Fine scanlines across the hologram portrait + inner framing ring
        for (int y = hy; y < hy + headSize; y += 2) {
            g.fill(hx, y, hx + headSize, y + 1, 0x24124066);
        }
        ringDisc(g, ex, ey, 22, 0xFF56EEFF);

        // Bottom-left chamfer louvers (echoing the 4 vent grooves on the lower-left)
        for (int l = 0; l < 4 && !own(); l++) {
            int ly = 154 + l * 6;
            int lx = 50 + l * 2;
            g.fill(lx, ly, lx + 22, ly + 2, 0xBB196F94);
            g.fill(lx, ly, lx + 22, ly + 1, 0xAA4BEBFF);
        }

        // Inset 2-digit counter tumbler window inside right half of the hub (matching the "24" dial)
        String digits = String.format(Locale.ROOT, "%02d", Mth.clamp(snapshot.dialCode(), 0, 99));
        int wx = 74, wy = 66;
        g.fill(wx - 2, wy - 2, wx + 30, wy + 20, 0xEE08243E);
        g.renderOutline(wx - 2, wy - 2, 32, 22, 0xCC48E6FF);
        for (int d = 0; d < 2; d++) {
            int dx = wx + d * 15;
            g.fill(dx, wy, dx + 13, wy + 18, 0xFF030D19);
            g.renderOutline(dx, wy, 13, 18, 0xAA2AB6E0);
            g.drawCenteredString(font, digits.substring(d, d + 1), dx + 7, wy + 5, 0xFFE6FCFF);
        }

        // Bright diagonal energy slash along the seam between the left hub and right data plate
        int sx0 = 114, sy0 = 96;
        int sx1 = 96, sy1 = 138;
        int steps = 42;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            int px = Math.round(Mth.lerp(t, sx0, sx1));
            int py = Math.round(Mth.lerp(t, sy0, sy1));
            g.fill(px - 2, py - 1, px + 3, py + 2, 0x353CE4FF);
            g.fill(px - 1, py, px + 2, py + 1, 0xCC62F0FF);
            g.fill(px, py, px + 1, py + 1, 0xFFF2FFFF);
        }
    }

    private void drawTopSpine(GuiGraphics g, float time) {
        // Beveled crown shoulder seamlessly joining left cog housing into top spine rail
        for (int i = 0; i < 12; i++) {
            g.fill(34 + i, 35 - i, 46, 36 - i, 0xEA05182B);
            g.fill(34 + i, 35 - i, 36 + i, 36 - i, 0xFF56EEFF);
        }

        // Stepped upper Spine Rail from hub crown (x=46) to right edge (x=334)
        g.fill(46, 3, 212, 24, 0xF0061C33);
        g.fill(212, 7, 334, 24, 0xEE05182C);
        g.fill(46, 2, 212, 4, 0xFF56EEFF);
        g.fill(212, 2, 214, 8, 0xFF56EEFF);
        g.fill(212, 7, 334, 8, 0xFF42E8FF);
        g.fill(46, 23, 334, 24, 0xAA29B4DF);

        // Decorative geometric Aurebesh-style tick segments on the left spine rail
        int gx = 54;
        for (int i = 0; i < 8; i++) {
            int gw = (i % 3 == 0) ? 7 : 4;
            int gy = 9 + (i & 1) * 2;
            g.fill(gx, gy, gx + gw, gy + 2, 0xCC5CEEFF);
            if (i % 2 == 0) g.fill(gx + 1, gy + 4, gx + gw - 1, gy + 6, 0x8835BBE8);
            gx += gw + 4;
        }

        // Right header label: GALACTIC ID // CC-XXXX-XXXX
        Component header = Component.translatable("screen.pinnacleofpower.player_id.header");
        String codeText = header.getString() + "  //  " + snapshot.chainCode();
        g.pose().pushPose();
        g.pose().translate(328, 12, 0);
        g.pose().scale(0.82f, 0.82f, 1f);
        g.drawString(font, codeText, -font.width(codeText), 0, 0xFFB8F8FF);
        g.pose().popPose();
    }

    private void drawIdentityFields(GuiGraphics g, float time) {
        int left = 126, right = 326;

        // Player name + VERIFIED status pulse
        g.drawString(font, Component.literal(snapshot.playerName()).withStyle(ChatFormatting.BOLD),
                left, 33, 0xFFE8FCFF);

        Component verified = Component.translatable("screen.pinnacleofpower.player_id.verified");
        float vScale = 0.72f;
        int vw = Math.round(font.width(verified) * vScale);
        int dotAlpha = (int) (175 + 80 * Mth.sin(time * 0.25f));
        g.fill(right - vw - 8, 35, right - vw - 4, 39, (dotAlpha << 24) | 0x54FFDA);
        drawScaledString(g, verified, right - vw, 34, vScale, 0xFF78FFE8);

        g.fill(left, 46, right, 47, 0xAA3CE2FF);

        // Row 1: SPECIES | AFFILIATION (left blank if unset)
        drawFieldCell(g, left, 53, 97, 28, "species", snapshot.species());
        drawFieldCell(g, 229, 53, 97, 28, "affiliation", snapshot.affiliation());

        // Row 2: RANK | OWNED SHIPS (left blank if unset/empty)
        drawFieldCell(g, left, 86, 97, 34, "rank", snapshot.rank());
        drawShipsCell(g, SHIP_CELL_X, SHIP_CELL_Y, SHIP_CELL_W, SHIP_CELL_H);

        // Row 3: CRIMES (left blank if empty)
        drawCrimesCell(g, CRIME_CELL_X, CRIME_CELL_Y, CRIME_CELL_W, CRIME_CELL_H);
    }

    private void drawFieldCell(GuiGraphics g, int x, int y, int w, int h, String key, String value) {
        g.fill(x, y, x + w, y + h, 0xAA031222);
        g.renderOutline(x, y, w, h, 0x772CC6EC);
        g.fill(x, y, x + 2, y + 6, 0xFF4AEBFF);

        Component label = Component.translatable("screen.pinnacleofpower.player_id." + key);
        drawScaledString(g, label, x + 5, y + 4, 0.72f, 0xFF64CEF0);

        if (value != null && !value.isEmpty()) {
            String trimmed = font.plainSubstrByWidth(value, w - 10);
            g.drawString(font, trimmed, x + 5, y + 14, 0xFFE6FCFF);
        }
    }

    private void drawShipsCell(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xAA031222);
        g.renderOutline(x, y, w, h, 0x772CC6EC);
        g.fill(x, y, x + 2, y + 6, 0xFF4AEBFF);

        Component label = Component.translatable("screen.pinnacleofpower.player_id.ships");
        drawScaledString(g, label, x + 5, y + 4, 0.72f, 0xFF64CEF0);

        List<PlayerIdentity.ShipEntry> ships = snapshot.ships();
        if (ships.isEmpty()) return;

        int total = 0;
        for (var s : ships) total += s.count();
        String badge = String.valueOf(total);
        g.pose().pushPose();
        g.pose().translate(x + w - 4, y + 4, 0);
        g.pose().scale(0.72f, 0.72f, 1f);
        g.drawString(font, badge, -font.width(badge), 0, 0xFF9DF6FF);
        g.pose().popPose();

        int maxLines = ships.size() > 2 ? 1 : ships.size();
        for (int i = 0; i < maxLines; i++) {
            String line = font.plainSubstrByWidth(formatShipLine(ships.get(i)), Math.round((w - 10) / 0.80f));
            drawScaledText(g, line, x + 5, y + 13 + i * 9, 0.80f, 0xFFE6FCFF);
        }
        if (ships.size() > 2) {
            Component more = Component.translatable("screen.pinnacleofpower.player_id.more", ships.size() - 1);
            drawScaledString(g, more, x + 5, y + 23, 0.76f, 0xFF78E6FF);
        }
    }

    private void drawCrimesCell(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xAA031222);
        g.renderOutline(x, y, w, h, 0x772CC6EC);
        g.fill(x, y, x + 2, y + 6, 0xFF4AEBFF);

        Component label = Component.translatable("screen.pinnacleofpower.player_id.crimes");
        drawScaledString(g, label, x + 5, y + 4, 0.72f, 0xFF64CEF0);
        g.fill(x + 5, y + 12, x + w - 5, y + 13, 0x443CE2FF);

        List<String> crimes = snapshot.crimes();
        if (crimes.isEmpty()) return;

        int maxRows = 4;
        int start = Mth.clamp(crimeScroll, 0, Math.max(0, crimes.size() - maxRows));
        for (int i = 0; i < maxRows && start + i < crimes.size(); i++) {
            String entry = font.plainSubstrByWidth("• " + crimes.get(start + i), Math.round((w - 12) / 0.82f));
            drawScaledText(g, entry, x + 5, y + 16 + i * 9, 0.82f, 0xFFFFB2A8);
        }
    }

    private String formatShipLine(PlayerIdentity.ShipEntry ship) {
        String loc;
        if (ship.dimensionId() == null || ship.dimensionId().isEmpty()) {
            loc = Component.translatable("screen.pinnacleofpower.player_id.stowed").getString();
        } else {
            ResourceLocation id = ResourceLocation.tryParse(ship.dimensionId());
            if (id != null) {
                String plain = Arrays.stream(id.getPath().split("[_/]"))
                        .filter(s -> !s.isEmpty())
                        .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                        .reduce((a, b) -> a + " " + b)
                        .orElse(id.getPath());
                loc = Component.translatableWithFallback(
                        "planet." + id.getNamespace() + "." + id.getPath().replace('/', '.'), plain).getString();
            } else {
                loc = ship.dimensionId();
            }
        }
        String base = ship.name() + " · " + loc;
        return ship.count() > 1 ? base + " x" + ship.count() : base;
    }

    private void drawScaledString(GuiGraphics g, Component text, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, 0, 0, color);
        g.pose().popPose();
    }

    private void drawScaledText(GuiGraphics g, String text, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, 0, 0, color);
        g.pose().popPose();
    }

    private static void bracket(GuiGraphics g, int x, int y, int dx, int dy, int color) {
        g.fill(dx > 0 ? x : x - 6, y, dx > 0 ? x + 6 : x, y + 1, color);
        g.fill(x, dy > 0 ? y : y - 6, x + 1, dy > 0 ? y + 6 : y, color);
    }

    private static void fillDisc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(Math.max(0.0, r * r - dy * dy));
            if (half > 0) g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
        }
    }

    private static void ringDisc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int i = 0; i < 64; i++) {
            double a = i * Math.PI * 2.0 / 64.0;
            int px = cx + (int) Math.round(Math.cos(a) * r);
            int py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    /** Quests and standing belong to the viewer, so another player's card has no buttons. */
    private boolean own() {
        return minecraft.player != null && snapshot.playerId().equals(minecraft.player.getUUID());
    }

    private static boolean overButton(int y, double lx, double ly) {
        return lx >= STANDING_BTN_X && lx < STANDING_BTN_X + STANDING_BTN_W && ly >= y && ly < y + STANDING_BTN_H;
    }

    private void drawButton(GuiGraphics g, String label, int y, double lx, double ly) {
        boolean hov = overButton(y, lx, ly);
        g.fill(STANDING_BTN_X, y, STANDING_BTN_X + STANDING_BTN_W, y + STANDING_BTN_H, hov ? 0xDD0D3A5B : 0xCC062038);
        g.renderOutline(STANDING_BTN_X, y, STANDING_BTN_W, STANDING_BTN_H, hov ? 0xFF8CF6FF : 0xAA3AD8FF);
        int tw = font.width(label);
        g.pose().pushPose();
        g.pose().translate(STANDING_BTN_X + STANDING_BTN_W / 2f, y + 4f, 0);
        g.pose().scale(0.72f, 0.72f, 1f);
        g.drawString(font, label, -tw / 2, 0, hov ? 0xFFFFFFFF : 0xFFB8F6FF);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && own()) {
            float scale = layoutScale();
            double lx = (mx - layoutX(scale)) / scale;
            double ly = (my - layoutY(scale)) / scale;
            if (overButton(STORY_BTN_Y, lx, ly)) {
                minecraft.player.connection.sendCommand("story");
                return true;
            }
            if (overButton(QUESTS_BTN_Y, lx, ly)) {
                QuestClient.requestOpen();
                return true;
            }
            if (overButton(STANDING_BTN_Y, lx, ly)) {
                StandingClient.requestOpen();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (snapshot.crimes().size() > 4) {
            crimeScroll = Mth.clamp(crimeScroll - (int) Math.signum(delta), 0, snapshot.crimes().size() - 4);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (PlayerIdClient.OPEN_ID.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (StandingClient.OPEN_STANDING.matches(key, scan) && own()) {
            StandingClient.requestOpen();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticSpecies;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.OpenPlayerIdPacket;
import com.pinnacle.pop.net.StandingPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/**
 * Digital hologram-blue Star Wars Galactic Standing & Species Registry console.
 * Seamlessly matches the Chain Code ID plaque aesthetic with zero intrusive HUD clutter.
 */
public final class StandingScreen extends DatapadPage {
    private static final int W = 408, H = 252;
    private static final int TAB_FACTIONS = 0, TAB_SPECIES = 1;

    private GalacticProfile.Snapshot snapshot;
    private int tab = TAB_FACTIONS;
    private int age;
    private boolean identityChanged;

    public StandingScreen(GalacticProfile.Snapshot snapshot) {
        super(Component.translatable("screen.pinnacleofpower.standing"));
        this.snapshot = snapshot;
    }

    public void update(GalacticProfile.Snapshot next) {
        identityChanged |= !java.util.Objects.equals(snapshot.speciesId(), next.speciesId())
                || !java.util.Objects.equals(snapshot.pledgedId(), next.pledgedId());
        this.snapshot = next;
    }

    @Override public void onClose() {
        if (fromDatapad() && identityChanged && minecraft.player != null && minecraft.player.isAlive())
            Network.CH.sendToServer(new OpenPlayerIdPacket(-1));
        else super.onClose();
    }

    private float layoutScale() {
        return Math.min(1f, Math.min((width - 24f) / W, (height - 32f) / H));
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

        g.fillGradient(0, 0, width, height, 0xA0020B17, 0xBE031020);

        float scale = layoutScale();
        float ox = layoutX(scale), oy = layoutY(scale);
        double lx = (mx - ox) / scale;
        double ly = (my - oy) / scale;

        g.pose().pushPose();
        g.pose().translate(ox, oy + (1f - unfold) * 14f, 0f);
        g.pose().scale(scale, scale * (0.88f + 0.12f * unfold), 1f);

        RenderSystem.enableBlend();
        drawShell(g, time);
        drawHeader(g, lx, ly);
        if (tab == TAB_FACTIONS) {
            drawFactionsTab(g, lx, ly);
        } else {
            drawSpeciesTab(g, lx, ly);
        }
        drawFooter(g);
        RenderSystem.disableBlend();

        g.pose().popPose();

        var hint = Component.translatable("screen.pinnacleofpower.standing.close",
                StandingClient.OPEN_STANDING.getTranslatedKeyMessage());
        int hintY = Math.min(height - 12, Math.round(oy + H * scale + 5f));
        g.drawCenteredString(font, backHint(hint), width / 2, hintY, 0xFF89DDF2);

        super.render(g, mx, my, delta);
    }

    private void drawShell(GuiGraphics g, float time) {
        int auraAlpha = (int) (20 + 8 * Mth.sin(time * 0.14f));
        g.fill(-3, -3, W + 3, H + 3, (auraAlpha << 24) | 0x2CE0FF);
        g.fillGradient(0, 0, W, H, 0xE4041528, 0xEC06223C);
        g.renderOutline(0, 0, W, H, 0xFF45E8FF);
        g.renderOutline(3, 3, W - 6, H - 6, 0x553AD8FF);

        // Scanlines & subtle holographic sweep bar
        for (int y = 4; y < H - 4; y += 2) {
            g.fill(4, y, W - 4, y + 1, 0x0C48E4FF);
        }
        int sweepY = 28 + Math.round((time * 0.85f) % (H - 40f));
        g.fill(4, sweepY - 1, W - 4, sweepY + 2, 0x1054ECFF);
        g.fill(4, sweepY, W - 4, sweepY + 1, 0x249AF6FF);

        bracket(g, 4, 4, 1, 1, 0xFF7CF4FF);
        bracket(g, W - 5, 4, -1, 1, 0xFF7CF4FF);
        bracket(g, 4, H - 5, 1, -1, 0xFF7CF4FF);
        bracket(g, W - 5, H - 5, -1, -1, 0xFF7CF4FF);
    }

    private void drawHeader(GuiGraphics g, double lx, double ly) {
        g.fill(4, 4, W - 4, 30, 0xCC061C34);
        g.fill(4, 30, W - 4, 31, 0xAA3CE2FF);

        g.drawString(font, Component.translatable("screen.pinnacleofpower.standing.header")
                .withStyle(ChatFormatting.BOLD), 12, 9, 0xFFE8FCFF);

        GalacticSpecies sp = snapshot.species();
        GalacticFaction pl = snapshot.pledged();
        String sub = (sp != null ? sp.displayName : "Unregistered Species")
                + "  •  "
                + (pl != null ? pl.displayName + " (" + pl.rankTitle(snapshot.rep(pl)) + ")" : "Unaffiliated");
        drawScaled(g, sub, 12, 20, 0.72f, 0xFF74DCFA);

        // Tab pills and datapad shortcut
        drawPill(g, 224, 9, 62, 16, "FACTIONS", tab == TAB_FACTIONS, inBox(lx, ly, 224, 9, 62, 16));
        drawPill(g, 290, 9, 54, 16, "SPECIES", tab == TAB_SPECIES, inBox(lx, ly, 290, 9, 54, 16));
        drawPill(g, 348, 9, 50, 16, "DATAPAD", false, inBox(lx, ly, 348, 9, 50, 16));
    }

    private void drawFactionsTab(GuiGraphics g, double lx, double ly) {
        GalacticFaction[] factions = GalacticFaction.values();
        GalacticFaction pledged = snapshot.pledged();
        int startY = 38;
        int rowH = 37;
        int gap = 3;

        for (int i = 0; i < factions.length; i++) {
            GalacticFaction f = factions[i];
            int y = startY + i * (rowH + gap);
            int x = 10;
            int rw = W - 20;
            int rep = snapshot.rep(f);
            GalacticFaction.Standing st = f.standing(rep);
            int rankIdx = f.rankIndex(rep);
            boolean isPledged = f == pledged;
            boolean hostile = rep < GalacticFaction.HOSTILE_THRESHOLD;

            g.fill(x, y, x + rw, y + rowH, isPledged ? 0xCC0A2A46 : 0xAA041425);
            g.renderOutline(x, y, rw, rowH, isPledged ? f.color : 0x662CC6EC);
            g.fill(x, y, x + 3, y + rowH, f.color);

            // Title + Standing badge + Rank title
            g.drawString(font, f.displayName, x + 9, y + 4, 0xFFEAFDFF);
            String badge = st.label + "  •  " + f.rankTitle(rep);
            drawScaled(g, badge, x + 136, y + 5, 0.78f, st.color);

            // Reputation progress bar
            int barX = x + 9, barY = y + 16, barW = 248, barH = 5;
            g.fill(barX, barY, barX + barW, barY + barH, 0xCC020B15);
            g.renderOutline(barX - 1, barY - 1, barW + 2, barH + 2, 0x5536BCE0);
            int floor = f.currentFloor(rep);
            int next = f.nextThreshold(rep);
            float frac = rep >= GalacticFaction.MAX_REP ? 1f
                    : Mth.clamp((rep - floor) / (float) Math.max(1, next - floor), 0f, 1f);
            int fillW = Math.round(barW * frac);
            if (fillW > 0) g.fill(barX, barY, barX + fillW, barY + barH, f.color);

            String repTxt = rep + " / " + next;
            drawScaled(g, repTxt, barX + barW + 6, barY - 1, 0.72f, 0xFF9DEEFF);

            // Active rank perk readout
            String perk = f.perkSummary(rankIdx);
            GalacticFaction rival = f.rival();
            if (rival != null) perk += "   |   Rival: " + rival.shortName;
            drawScaled(g, perk, x + 9, y + 26, 0.70f, isPledged ? 0xFF98F6D8 : 0xFF6BBBD6);

            // Pledge button
            int bx = x + rw - 66, by = y + 9, bw = 58, bh = 18;
            boolean hov = inBox(lx, ly, bx, by, bw, bh);
            int btnFill = isPledged ? 0xCC114A5C : hostile ? 0x88361016 : hov ? 0xCC124A72 : 0xAA082640;
            int btnOut = isPledged ? f.color : hostile ? 0xAAFF4E4E : hov ? 0xFF7CF4FF : 0x8838C8EB;
            g.fill(bx, by, bx + bw, by + bh, btnFill);
            g.renderOutline(bx, by, bw, bh, btnOut);
            String label = isPledged ? "PLEDGED" : hostile ? "HOSTILE" : "PLEDGE";
            int textCol = isPledged ? 0xFFFFFFFF : hostile ? 0xFFFF8888 : 0xFFD4F8FF;
            drawCenteredScaled(g, label, bx + bw / 2, by + 6, 0.76f, textCol);
        }
    }

    private void drawSpeciesTab(GuiGraphics g, double lx, double ly) {
        GalacticSpecies[] list = GalacticSpecies.values();
        GalacticSpecies active = snapshot.species();
        int cols = 2;
        int cardW = 190, cardH = 44, gapX = 8, gapY = 6;
        int startX = 10, startY = 39;

        for (int i = 0; i < list.length; i++) {
            GalacticSpecies sp = list[i];
            int col = i % cols;
            int row = i / cols;
            int x = startX + col * (cardW + gapX);
            int y = startY + row * (cardH + gapY);
            boolean selected = sp == active;
            boolean hov = inBox(lx, ly, x, y, cardW, cardH);

            g.fill(x, y, x + cardW, y + cardH, selected ? 0xCC0B2E4C : hov ? 0xCC092640 : 0xAA041425);
            g.renderOutline(x, y, cardW, cardH, selected ? sp.color : hov ? 0xFF7CF4FF : 0x662CC6EC);
            g.fill(x, y, x + 3, y + cardH, sp.color);

            g.drawString(font, sp.displayName, x + 8, y + 5, 0xFFEAFDFF);
            if (selected) {
                drawScaled(g, "ACTIVE", x + cardW - 34, y + 6, 0.72f, sp.color);
            } else if (hov) {
                String cost = active == null ? "FREE" : GalacticProfile.SPECIES_CHANGE_COST + " CR";
                drawScaled(g, cost, x + cardW - 34, y + 6, 0.72f, 0xFFFFD86B);
            }
            drawScaled(g, sp.tagline, x + 8, y + 17, 0.70f, 0xFF7CD6F5);

            String perks = font.plainSubstrByWidth(sp.perkSummary, Math.round((cardW - 14) / 0.68f));
            drawScaled(g, perks, x + 8, y + 29, 0.68f, 0xFFB8F8DF);
        }
    }

    private void drawFooter(GuiGraphics g) {
        g.fill(4, H - 18, W - 4, H - 4, 0xBB05172A);
        g.fill(4, H - 18, W - 4, H - 17, 0x6638C8EB);
        String msg = tab == TAB_FACTIONS
                ? "Earn standing organically via Bounties, Jedi Trials, Smuggling, Planet Charting & Combat"
                : (snapshot.species() == null
                ? "First species registration is FREE  •  Updates your Chain Code ID card immediately"
                : "Bio-registry transfer fee: " + GalacticProfile.SPECIES_CHANGE_COST + " credits  •  Balance: " + String.format("%,d", snapshot.credits()) + " cr");
        drawScaled(g, msg, 10, H - 13, 0.70f, 0xFF7CD6F5);
    }

    private void drawPill(GuiGraphics g, int x, int y, int w, int h, String label, boolean active, boolean hov) {
        g.fill(x, y, x + w, y + h, active ? 0xDD0E3C5C : hov ? 0xCC0A2D4A : 0xAA051A30);
        g.renderOutline(x, y, w, h, active ? 0xFF7CF4FF : hov ? 0xCC5CE6FF : 0x772EAED8);
        drawCenteredScaled(g, label, x + w / 2, y + 5, 0.74f, active ? 0xFFFFFFFF : 0xFFB2EEFF);
    }

    private void drawScaled(GuiGraphics g, String text, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, 0, 0, color);
        g.pose().popPose();
    }

    private void drawCenteredScaled(GuiGraphics g, String text, int cx, int y, float scale, int color) {
        int tw = font.width(text);
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, -tw / 2, 0, color);
        g.pose().popPose();
    }

    private static boolean inBox(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void bracket(GuiGraphics g, int x, int y, int dx, int dy, int color) {
        g.fill(dx > 0 ? x : x - 6, y, dx > 0 ? x + 6 : x, y + 1, color);
        g.fill(x, dy > 0 ? y : y - 6, x + 1, dy > 0 ? y + 6 : y, color);
    }

    private static void clickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.15f, 0.35f));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        float scale = layoutScale();
        double lx = (mx - layoutX(scale)) / scale;
        double ly = (my - layoutY(scale)) / scale;

        if (inBox(lx, ly, 224, 9, 62, 16)) { tab = TAB_FACTIONS; clickSound(); return true; }
        if (inBox(lx, ly, 290, 9, 54, 16)) { tab = TAB_SPECIES; clickSound(); return true; }
        if (inBox(lx, ly, 348, 9, 50, 16)) {
            clickSound();
            Network.CH.sendToServer(new OpenPlayerIdPacket(-1));
            return true;
        }

        if (tab == TAB_FACTIONS) {
            GalacticFaction[] factions = GalacticFaction.values();
            int startY = 38, rowH = 37, gap = 3;
            for (int i = 0; i < factions.length; i++) {
                GalacticFaction f = factions[i];
                int y = startY + i * (rowH + gap);
                int bx = 10 + (W - 20) - 66, by = y + 9, bw = 58, bh = 18;
                if (inBox(lx, ly, bx, by, bw, bh)) {
                    if (f != snapshot.pledged() && snapshot.rep(f) >= GalacticFaction.HOSTILE_THRESHOLD) {
                        clickSound();
                        Network.CH.sendToServer(new StandingPacket(StandingPacket.Action.PLEDGE, f.id));
                    }
                    return true;
                }
            }
        } else {
            GalacticSpecies[] list = GalacticSpecies.values();
            int cardW = 190, cardH = 44, gapX = 8, gapY = 6, startX = 10, startY = 39;
            for (int i = 0; i < list.length; i++) {
                int x = startX + (i % 2) * (cardW + gapX);
                int y = startY + (i / 2) * (cardH + gapY);
                if (inBox(lx, ly, x, y, cardW, cardH)) {
                    GalacticSpecies sp = list[i];
                    if (sp != snapshot.species()) {
                        clickSound();
                        Network.CH.sendToServer(new StandingPacket(StandingPacket.Action.SET_SPECIES, sp.id));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (StandingClient.OPEN_STANDING.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (PlayerIdClient.OPEN_ID.matches(key, scan)) {
            Network.CH.sendToServer(new OpenPlayerIdPacket(-1));
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

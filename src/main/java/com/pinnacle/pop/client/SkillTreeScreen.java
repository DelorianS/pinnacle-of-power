package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.UnlockPacket;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.Tier;
import com.pinnacle.pop.power.SkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * The skill tree: one column per {@link Tier}, lines from each power to its prerequisites. Click a lit node to
 * spend skill points on it. The server re-checks every rule; this screen only mirrors the synced state.
 */
public class SkillTreeScreen extends Screen {
    private static final int ROWS = 5, NODE_H = 24;
    private static final String ID = PinnacleOfPower.MODID;

    private boolean force = Powers.get(ClientState.selected).isForce();
    private int left, top, colW, nodeW, rowH;

    public SkillTreeScreen() { super(Component.translatable("screen." + ID + ".skill_tree")); }

    @Override
    protected void init() {
        left = width < 520 ? 4 : 16;
        colW = (width - 2 * left) / Tier.values().length;
        nodeW = Math.min(colW - (width < 520 ? 7 : 14), 124);
        top = 64;
        rowH = Math.max(NODE_H + 6, (height - 36 - top - NODE_H) / (ROWS - 1));
    }

    private int nodeX(Power p) { return left + p.tier.ordinal() * colW + (colW - nodeW) / 2; }
    private int nodeY(Power p) { return top + p.row * rowH; }

    private static boolean unlocked(Power p) { return ClientState.isUnlocked(Powers.indexOf(p)); }

    private static boolean available(Power p) {
        if (unlocked(p)) return false;
        for (String id : p.requires) {
            Power r = Powers.byId(id);
            if (r != null && !unlocked(r)) return false;
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.fillGradient(0, 0, width, height, 0xA30A1422, 0xC1050813);
        float time = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + partial;

        for (int i=0;i<2;i++) {
            boolean active = force == (i==1);
            int x = width/2-112+i*114;
            int tint = i==1 ? 0xFF62E6FF : 0xFFD49AFF;
            g.fill(x,4,x+110,22,active ? 0xDF20364B : 0xBB0C1021);
            g.fill(x,20,x+110,22,active ? tint : 0x55475A70);
            g.drawCenteredString(font, Component.translatable("screen."+ID+(i==1?".force":".sorcery")),
                    x+55,9,active || mx>=x && mx<x+110 && my<22 ? tint : 0xFFACB3C3);
        }
        g.drawCenteredString(font, Component.translatable("screen." + ID + ".skill_points", ClientState.skillPoints),
                width / 2, 25, 0xFFFFD27A);

        // Tier headers
        for (Tier t : Tier.values()) {
            int cx = left + t.ordinal() * colW + colW / 2;
            g.drawCenteredString(font, t.displayName(), cx, 38, t.color);
            g.drawCenteredString(font, Component.translatable("screen." + ID + ".tier_cost", t.cost), cx, 48, 0xFF8A8A8A);
            if (t.ordinal() > 0) g.fill(left + t.ordinal() * colW, 36, left + t.ordinal() * colW + 1, height - 30, 0x22FFFFFF);
        }

        // Links first so the nodes sit on top of them.
        for (Power p : Powers.all()) {
            if (p.isForce()!=force) continue;
            for (String id : p.requires) {
                Power r = Powers.byId(id);
                if (r == null) continue;
                int col = unlocked(r) && unlocked(p) ? p.tier.color : unlocked(r) ? 0xFFDDDDDD : 0xFF444444;
                link(g, nodeX(r) + nodeW, nodeY(r) + NODE_H / 2, nodeX(p), nodeY(p) + NODE_H / 2, col);
            }
        }

        Power hovered = null;
        int selected = Math.floorMod(ClientState.selected, Math.max(1, Powers.count()));
        for (Power p : Powers.all()) {
            if (p.isForce()!=force) continue;
            int x = nodeX(p), y = nodeY(p);
            boolean on = unlocked(p), avail = available(p), afford = ClientState.skillPoints >= p.skillCost();
            boolean hover = mx >= x && mx < x + nodeW && my >= y && my < y + NODE_H;
            if (hover) hovered = p;

            int border, bg, text;
            if (on) {
                border = p.tier.color; bg = (p.tier.color & 0x00FFFFFF) | 0x40000000; text = 0xFFFFFFFF;
            } else if (avail) {
                float pulse = 0.55f + 0.45f * Mth.sin(time * 0.25f);
                int a = afford ? (int) (120 + 135 * pulse) : 110;
                border = (a << 24) | (afford ? 0xFFFFFF : 0xAA6666); bg = 0xC0101010; text = afford ? 0xFFFFFFFF : 0xFFAAAAAA;
            } else {
                border = 0xFF333333; bg = 0xC0080808; text = 0xFF5A5A5A;
            }
            if (hover) bg = (bg & 0x00FFFFFF) | 0xE0000000 | (on ? 0x202020 : 0x181818);
            g.fill(x, y, x + nodeW, y + NODE_H, bg);
            g.renderOutline(x, y, nodeW, NODE_H, border);
            if (SkillTree.canRank(p)) {
                int w = (int)((nodeW - 4) * (.65f + .32f * Mth.sin(time * .08f - p.tier.ordinal())));
                g.fill(x+2, y+1, x+2+w, y+2, (p.color & 0xFFFFFF) | (on || hover ? 0xFF000000 : 0x77000000));
            }
            if (p.tier.ordinal() >= Tier.COSMIC.ordinal() && on) {
                // Cosmic and God nodes shimmer once unlocked.
                int a = (int) (60 + 60 * Mth.sin(time * 0.15f + p.row));
                g.renderOutline(x - 1, y - 1, nodeW + 2, NODE_H + 2, (a << 24) | (p.tier.color & 0xFFFFFF));
            }
            if (Powers.indexOf(p) == selected && on) g.fill(x + 2, y + 2, x + 4, y + NODE_H - 2, p.tier.color);

            String name = p.displayName().getString();
            float scale = Math.min(1f, (nodeW - 9f) / Math.max(1, font.width(name)));
            g.pose().pushPose();
            g.pose().translate(x + 6, y + 4, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, name, 0, 0, text);
            g.pose().popPose();
            if (on && SkillTree.canRank(p)) {
                int rank = ClientState.rank(Powers.indexOf(p));
                int span = (nodeW - 8) / SkillTree.MAX_RANK;
                for (int i = 0; i < SkillTree.MAX_RANK; i++) {
                    int start = x + 6 + span * i;
                    int color = i < rank ? p.color : i == rank && ClientState.skillPoints >= rank ? 0xFFFFD27A : 0xFF444858;
                    g.fill(start, y + 16, start + span - 2, y + (i < rank ? 20 : 18), color);
                }
                continue;
            }
            String status = on ? Component.translatable("screen." + ID + ".unlocked").getString()
                    : p.starter ? "" : Component.translatable("screen." + ID + ".cost", p.skillCost()).getString();
            g.drawString(font, status, x + 6, y + 14, on ? p.tier.color : avail && afford ? 0xFFFFD27A : 0xFF9298AC);
        }

        g.drawCenteredString(font, Component.translatable("screen." + ID + ".hint"), width / 2, height - 18, 0xFF777777);

        if (hovered != null) g.renderComponentTooltip(font, tooltip(hovered), mx, my);
        super.render(g, mx, my, partial);
    }

    private void link(GuiGraphics g, int x1, int y1, int x2, int y2, int col) {
        if (x2 < x1) {
            int mid = (x1 + x2) / 2;
            g.fill(mid, Math.min(y1, y2)+NODE_H/2, mid+1, Math.max(y1, y2)-NODE_H/2, col);
            return;
        }
        int mid = (x1 + x2) / 2;
        // Route cross-tier prerequisites between columns and through the spare fourth row.
        if (x2 - x1 > colW && y1 != y2) {
            int lane = top + 3 * rowH + NODE_H / 2;
            g.fill(x1, y1, x1+4, y1+1, col);
            g.fill(x1+3, Math.min(y1,lane), x1+4, Math.max(y1,lane)+1, col);
            g.fill(x1+3, lane, x2-2, lane+1, col);
            g.fill(x2-3, Math.min(y2,lane), x2-2, Math.max(y2,lane)+1, col);
            g.fill(x2-3, y2, x2, y2+1, col);
            return;
        }
        g.fill(x1, y1, mid + 1, y1 + 1, col);
        g.fill(mid, Math.min(y1, y2), mid + 1, Math.max(y1, y2) + 1, col);
        g.fill(mid, y2, x2, y2 + 1, col);
    }

    private static List<Component> tooltip(Power p) {
        List<Component> lines = new ArrayList<>();
        lines.add(p.displayName().copy().withStyle(s -> s.withColor(p.tier.color & 0xFFFFFF).withBold(true)));
        lines.add(p.tier.displayName().copy().withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("power." + ID + "." + p.id + ".desc").withStyle(ChatFormatting.WHITE));
        lines.add(Component.translatable("screen." + ID + ".stats", p.cost, Math.round(p.cooldownTicks / 20f)).withStyle(ChatFormatting.DARK_AQUA));
        if (p.requires.length > 0) {
            var req = Component.translatable("screen." + ID + ".requires").withStyle(ChatFormatting.GRAY);
            for (int i = 0; i < p.requires.length; i++) {
                Power r = Powers.byId(p.requires[i]);
                if (r == null) continue;
                req.append(i == 0 ? " " : ", ").append(r.displayName().copy().withStyle(unlocked(r) ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            lines.add(req);
        }
        if (unlocked(p) && SkillTree.canRank(p)) {
            int rank = ClientState.rank(Powers.indexOf(p));
            lines.add(Component.translatable("screen." + ID + ".rank", rank, SkillTree.MAX_RANK).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("power." + ID + "." + p.id + ".rank").withStyle(ChatFormatting.GRAY));
            if (rank < SkillTree.MAX_RANK) lines.add(Component.translatable("screen." + ID + ".upgrade", rank)
                    .withStyle(ClientState.skillPoints >= rank ? ChatFormatting.GOLD : ChatFormatting.RED));
        } else if (unlocked(p)) lines.add(Component.translatable("screen." + ID + ".unlocked").withStyle(ChatFormatting.GREEN));
        else if (available(p)) lines.add(Component.translatable(ClientState.skillPoints >= p.skillCost()
                ? "screen." + ID + ".click" : "screen." + ID + ".need", p.skillCost()).withStyle(ChatFormatting.GOLD));
        else lines.add(Component.translatable("screen." + ID + ".locked").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button==0 && my>=4 && my<22 && mx>=width/2-112 && mx<width/2+112) {
            force = mx >= width/2;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, .9f));
            return true;
        }
        if (button == 0 || button == 1) {
            for (Power p : Powers.all()) {
                if (p.isForce()!=force) continue;
                int x = nodeX(p), y = nodeY(p);
                if (mx >= x && mx < x + nodeW && my >= y && my < y + NODE_H) {
                    int rank = ClientState.rank(Powers.indexOf(p));
                    if (button == 1 && unlocked(p) && SkillTree.canRank(p) && rank < SkillTree.MAX_RANK
                            && ClientState.skillPoints >= rank) {
                        Network.CH.sendToServer(new UnlockPacket(Powers.indexOf(p), rank));
                    } else if (button == 0 && (unlocked(p) || available(p) && ClientState.skillPoints >= p.skillCost())) {
                        Network.CH.sendToServer(new UnlockPacket(Powers.indexOf(p)));
                        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientEvents.SKILLS.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}

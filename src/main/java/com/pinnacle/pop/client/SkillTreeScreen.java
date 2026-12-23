package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.UnlockPacket;
import com.pinnacle.pop.power.ForcePath;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.Tier;
import com.pinnacle.pop.power.SkillTree;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;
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
public class SkillTreeScreen extends DatapadPage {
    private static final int ROWS = 5, NODE_H = 24;
    private static final String ID = PinnacleOfPower.MODID;

    private static final String[] TABS = {"sorcery", "force", "assassin"};
    private static final int[] TAB_TINT = {0xFFD49AFF, 0xFF62E6FF, 0xFFFF9A62};
    private String tab = Powers.get(ClientState.selected).disciplineKey();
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

    private static boolean lesson(Power p) { return p.isForce() && ClientState.path != ForcePath.LEGACY; }
    private static boolean gated(Power p) {
        if (p.isAssassin()) return !ClientState.hunter;
        return p.isForce() ? lesson(p) || ForcePath.requiresTraining(p) : !ClientState.sorcery;
    }

    // Draw the story as a fork after knighthood. Legacy players retain the original purchase graph.
    private int nodeX(Power p) {
        int col = !lesson(p) ? p.tier.ordinal()
                : p == Powers.FORCE_PUSH ? 0 : p == Powers.FORCE_PULL ? 1 : p == Powers.FORCE_SLING ? 2
                : p == Powers.FORCE_AEGIS || p == Powers.FORCE_CRUSH || p == Powers.FORCE_HURL || p == Powers.ONLY_THE_FORCE ? 3 : 4;
        return left + col * colW + (colW - nodeW) / 2;
    }

    private int nodeY(Power p) {
        int row = !lesson(p) ? p.row
                : p == Powers.EMERALD_LIGHTNING || p == Powers.ONLY_THE_FORCE ? 0
                : p == Powers.FORCE_AEGIS || p == Powers.FORCE_RESTRAIN ? 1
                : p == Powers.FORCE_CRUSH || p == Powers.FORCE_CHOKE ? 3
                : p == Powers.FORCE_LIGHTNING ? 4 : 2;
        return top + row * rowH;
    }

    private static int accent(Power power) {
        if (!lesson(power)) return power.tier.color;
        return switch (ForcePath.requirement(power)) {
            case SITH -> 0xFFFF5275;
            case MASTER, HURL, TRIAD, UNITY -> power.color;
            default -> 0xFF65E7FF;
        };
    }

    private void drawTraining(GuiGraphics g, float time) {
        String message = switch (ClientState.path) {
            case UNTRAINED -> "These techniques require Jedi training.";
            case INITIATE -> "The first lesson is to let go. Equip Force Push.";
            case PADAWAN -> "Push and Pull now answer your call.";
            case KNIGHT -> "A Knight's path forks on Moraband.";
            case MASTER -> "Shield allies, bind foes and heal with lightning.";
            case SITH -> "The spirits have taught you the dark arts.";
            case TEST -> "All techniques at rank V  ·  Testing";
            default -> "";
        };
        int color = switch (ClientState.path) {
            case SITH -> 0xFFFF7990;
            case MASTER -> 0xFFFFD57C;
            default -> 0xFF9FCDDD;
        };
        g.drawCenteredString(font, message, width / 2, 42, color);
        drawEquipped(g, time, color);
        branch(g, Powers.FORCE_PUSH, Powers.FORCE_PULL);
        branch(g, Powers.FORCE_PULL, Powers.FORCE_SLING);
        branch(g, Powers.FORCE_SLING, Powers.FORCE_AEGIS);
        branch(g, Powers.FORCE_AEGIS, Powers.FORCE_RESTRAIN);
        branch(g, Powers.FORCE_AEGIS, Powers.EMERALD_LIGHTNING);
        branch(g, Powers.FORCE_SLING, Powers.FORCE_CRUSH);
        branch(g, Powers.FORCE_SLING, Powers.FORCE_HURL);
        branch(g, Powers.FORCE_AEGIS, Powers.SABER_TRIAD);
        branch(g, Powers.FORCE_CRUSH, Powers.SABER_TRIAD);
        branch(g, Powers.FORCE_CRUSH, Powers.FORCE_CHOKE);
        branch(g, Powers.FORCE_CRUSH, Powers.FORCE_LIGHTNING);
    }

    private void drawEquipped(GuiGraphics g, float time, int color) {
        int x = nodeX(Powers.FORCE_PUSH), y = top + rowH - 23;
        int w = Math.min(300, nodeX(Powers.FORCE_SLING) + nodeW - x);
        int index = ClientState.selected;
        Power p = Powers.get(index);
        boolean equipped = p.isForce() && ClientState.isUnlocked(index);
        if (equipped) color = p.color;
        g.fillGradient(x, y, x+w, y+46, 0xDA142534, 0xD1081120);
        g.fill(x, y, x+2, y+46, color);
        // A faceted crystal pulses in the colour of the active technique.
        int pulse = (int)(160 + 65 * Mth.sin(time * .09f));
        for (int j=-12; j<=12; j++) {
            int radius = (12 - Math.abs(j)) / 2;
            g.fill(x+18-radius, y+23+j, x+19, y+24+j, color);
            g.fill(x+19, y+23+j, x+19+radius, y+24+j, (color & 0xFFFFFF) | (pulse << 24));
        }
        String heading = equipped ? p.displayName().getString()
                + (SkillTree.canRank(p) ? "  ·  " + ClientState.rank(index) + " / " + SkillTree.MAX_RANK : "")
                : "No technique equipped";
        g.drawString(font, heading, x+34, y+5, color, false);
        Component info = equipped ? Component.translatable("screen." + ID + ".stats", p.cost, Math.round(p.cooldownTicks / 20f))
                : Component.literal(ClientState.path == ForcePath.UNTRAINED
                        ? "Open /story to follow your path." : "Click a lit technique to equip it.");
        g.drawWordWrap(font, info, x+34, y+18, w-40, 0xFFD5E3F2);
    }

    private void branch(GuiGraphics g, Power from, Power to) {
        int color = (accent(to) & 0xFFFFFF) | (unlocked(to) ? 0xFF000000 : 0x66000000);
        link(g, nodeX(from) + nodeW, nodeY(from) + NODE_H / 2, nodeX(to), nodeY(to) + NODE_H / 2, color);
    }

    private static boolean unlocked(Power p) { return ClientState.isUnlocked(Powers.indexOf(p)); }

    private static boolean available(Power p) {
        if (unlocked(p) || gated(p)) return false;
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

        for (int i=0;i<TABS.length;i++) {
            boolean active = tab.equals(TABS[i]);
            int x = width/2-169+i*114;
            int tint = TAB_TINT[i];
            g.fill(x,4,x+110,22,active ? 0xDF20364B : 0xBB0C1021);
            g.fill(x,20,x+110,22,active ? tint : 0x55475A70);
            var title = Component.translatable("screen."+ID+"."+TABS[i]);
            if (i == 1 && ClientState.path != ForcePath.LEGACY) title.append(" · " + ClientState.path.title);
            g.drawCenteredString(font, title, x+55,9,active || mx>=x && mx<x+110 && my<22 ? tint : 0xFFACB3C3);
        }
        g.drawCenteredString(font, Component.translatable("screen." + ID + ".skill_points", ClientState.skillPoints)
                .append("    •    " + LevelMeter.current().label()), width / 2, 25, 0xFFFFD27A);
        LevelMeter.bar(g,width/2-112,34,224,0xFF69DFD8);

        boolean training = tab.equals("force") && ClientState.path != ForcePath.LEGACY;
        if (training) drawTraining(g, time);
        else for (Tier t : Tier.values()) {
            int cx = left + t.ordinal() * colW + colW / 2;
            g.drawCenteredString(font, t.displayName(), cx, 38, t.color);
            g.drawCenteredString(font, Component.translatable("screen." + ID + ".tier_cost", t.cost), cx, 48, 0xFF8A8A8A);
            if (t.ordinal() > 0) g.fill(left + t.ordinal() * colW, 36, left + t.ordinal() * colW + 1, height - 30, 0x22FFFFFF);
        }

        // Links first so the nodes sit on top of them.
        for (Power p : Powers.all()) {
            if (!p.disciplineKey().equals(tab) || lesson(p)) continue;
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
            if (!p.disciplineKey().equals(tab)) continue;
            int x = nodeX(p), y = nodeY(p);
            boolean on = unlocked(p), avail = available(p), afford = ClientState.skillPoints >= p.skillCost();
            boolean hover = mx >= x && mx < x + nodeW && my >= y && my < y + NODE_H;
            if (hover) hovered = p;

            int border, bg, text, accent = accent(p);
            if (on) {
                border = accent; bg = (accent & 0x00FFFFFF) | 0x40000000; text = 0xFFFFFFFF;
            } else if (avail) {
                float pulse = 0.55f + 0.45f * Mth.sin(time * 0.25f);
                int a = afford ? (int) (120 + 135 * pulse) : 110;
                border = (a << 24) | (afford ? 0xFFFFFF : 0xAA6666); bg = 0xC0101010; text = afford ? 0xFFFFFFFF : 0xFFAAAAAA;
            } else if (gated(p)) {
                border = (accent & 0xFFFFFF) | 0x66000000; bg = 0xD5091020; text = 0xFFADB3C1;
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
                g.renderOutline(x - 1, y - 1, nodeW + 2, NODE_H + 2, (a << 24) | (accent & 0xFFFFFF));
            }
            if (Powers.indexOf(p) == selected && on) g.fill(x + 2, y + 2, x + 4, y + NODE_H - 2, accent);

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
                    : p == Powers.ONLY_THE_FORCE ? "Jedi Lv. 50"
                    : p == Powers.SABER_TRIAD ? "Lv. 25"
                    : gated(p) ? p.isForce() ? ForcePath.requirement(p).title : p.isAssassin() ? "Hunters" : "Dathomir"
                    : p.starter ? "" : Component.translatable("screen." + ID + ".cost", p.skillCost()).getString();
            float statusScale = Math.min(1f, (nodeW - 9f) / Math.max(1, font.width(status)));
            g.pose().pushPose();
            g.pose().translate(x + 6, y + 14, 0);
            g.pose().scale(statusScale, statusScale, 1);
            g.drawString(font, status, 0, 0, on || gated(p) ? accent : avail && afford ? 0xFFFFD27A : 0xFF9298AC);
            g.pose().popPose();
        }

        Component hint = tab.equals("sorcery") && !ClientState.sorcery ? Component.literal("Complete your initiation on Dathomir to awaken Sorcery.")
                : tab.equals("assassin") && !ClientState.hunter ? Component.literal(SkillTree.HUNTER_GATE)
                : training ? Component.literal("Click to equip. Right-click to raise a technique's rank.")
                : Component.translatable("screen." + ID + ".hint");
        g.drawCenteredString(font, hint, width / 2, height - (fromDatapad() ? 24 : 18), 0xFFA6B8CF);
        if (fromDatapad()) g.drawCenteredString(font, backHint(Component.empty()), width / 2, height - 12, 0xFF89DDF2);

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
        lines.add(p.displayName().copy().withStyle(s -> s.withColor(accent(p) & 0xFFFFFF).withBold(true)));
        lines.add((p.isForce() && gated(p) ? Component.literal(ForcePath.requirement(p).title) : p.tier.displayName().copy()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("power." + ID + "." + p.id + ".desc").withStyle(ChatFormatting.WHITE));
        lines.add(Component.translatable("screen." + ID + ".stats", p.cost, Math.round(p.cooldownTicks / 20f)).withStyle(ChatFormatting.DARK_AQUA));
        if (p.requires.length > 0 && !gated(p)) {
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
        else if (gated(p)) lines.add(Component.literal(p.isAssassin() ? SkillTree.HUNTER_GATE : ForcePath.instruction(p)).withStyle(ChatFormatting.GOLD));
        else if (available(p)) lines.add(Component.translatable(ClientState.skillPoints >= p.skillCost()
                ? "screen." + ID + ".click" : "screen." + ID + ".need", p.skillCost()).withStyle(ChatFormatting.GOLD));
        else lines.add(Component.translatable("screen." + ID + ".locked").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button==0 && my>=4 && my<22 && mx>=width/2-169 && mx<width/2+169) {
            tab = TABS[Mth.clamp((int)(mx-(width/2-169))/114, 0, TABS.length-1)];
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, .9f));
            return true;
        }
        if (button == 0 || button == 1) {
            for (Power p : Powers.all()) {
                if (!p.disciplineKey().equals(tab)) continue;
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
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            int next = java.util.Arrays.asList(TABS).indexOf(tab) + (key == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
            tab = TABS[Mth.clamp(next, 0, TABS.length-1)];
            return true;
        }
        if (ClientEvents.SKILLS.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}

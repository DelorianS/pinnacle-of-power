package com.pinnacle.pop.client;

import com.mojang.math.Axis;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.SaberStylePacket;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.function.IntSupplier;

import static com.pinnacle.pop.item.SaberStyle.*;
import static net.minecraft.world.InteractionHand.*;

public final class SaberWorkshop extends Screen {
    private static final int W = 308, H = 208;
    private final EnumMap<InteractionHand, ItemStack> originals = new EnumMap<>(InteractionHand.class);
    private final EnumMap<InteractionHand, SaberStyle> drafts = new EnumMap<>(InteractionHand.class);
    private final EnumMap<InteractionHand, SaberForm> forms = new EnumMap<>(InteractionHand.class);
    private boolean combat;
    private final int slot;
    private InteractionHand hand;
    private int left, top;

    private static Component label(String key) {
        return Component.translatable("saber.pinnacleofpower." + key);
    }

    private SaberWorkshop(Minecraft mc) {
        super(label("workshop"));
        slot = mc.player.getInventory().selected;
        for (var h : InteractionHand.values()) {
            var stack = mc.player.getItemInHand(h);
            if (stack.getItem() instanceof SaberItem) {
                originals.put(h, stack.copy());
                drafts.put(h, read(stack));
                forms.put(h, ((SaberItem) stack.getItem()).form);
                if (hand == null) hand = h;
            }
        }
    }

    public static boolean open(Minecraft mc) {
        if (mc.player == null || mc.player.isSpectator()) return false;
        var screen = new SaberWorkshop(mc);
        if (screen.hand == null) return false;
        mc.setScreen(screen);
        return true;
    }

    private Design design() { return ((SaberItem) originals.get(hand).getItem()).design; }
    private SaberStyle current() { return drafts.get(hand); }
    private int accent() { return 0xFF000000 | current().color(design()); }

    @Override protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (drafts.size() == 2) {
            button(188, 6, 108, 17, hand == MAIN_HAND ? "main" : "off", () -> {
                hand = hand == MAIN_HAND ? OFF_HAND : MAIN_HAND;
                rebuildWidgets();
            });
        }
        button(90, 178, 48, 20, combat ? "blade" : "forms", () -> { combat = !combat; rebuildWidgets(); });
        button(12, 178, 70, 20, "reset", () -> {
            if (combat) forms.put(hand, SaberForm.NATIVE);
            else drafts.put(hand, DEFAULT);
            rebuildWidgets();
        });
        button(145, 178, 67, 20, "cancel", this::onClose);
        button(218, 178, 78, 20, "apply", this::save);
        if (combat) {
            for (var form : SaberForm.values()) {
                button(12, 43 + form.ordinal() * 32, 107, 24, "form." + form.ordinal(),
                        () -> forms.put(hand, form));
            }
            return;
        }
        for (int i = 0; i < CRYSTALS; i++) {
            int crystal = i;
            addRenderableWidget(new Choice(144 + i * 17, 51, 15, 16, "crystal." + i,
                    () -> choose(crystal, current().finish(), current().energy(), current().grip()), crystal));
        }
        row(78, "finish", () -> current().finish(), FINISHES,
                v -> choose(current().crystal(), v, current().energy(), current().grip()));
        row(111, "energy", () -> current().energy(), ENERGIES,
                v -> choose(current().crystal(), current().finish(), v, current().grip()));
        row(144, "grip", () -> current().grip(), GRIPS,
                v -> choose(current().crystal(), current().finish(), current().energy(), v));
    }

    private void row(int y, String name, IntSupplier index, int count, java.util.function.IntConsumer set) {
        button(144, y + 4, 17, 18, "prev", () -> set.accept((index.getAsInt() + count - 1) % count));
        button(279, y + 4, 17, 18, "next", () -> set.accept((index.getAsInt() + 1) % count));
        button(163, y + 4, 114, 18, name + "." + index.getAsInt(), () -> set.accept((index.getAsInt() + 1) % count));
    }

    private void button(int x, int y, int w, int h, String key, Runnable action) {
        addRenderableWidget(new Choice(x, y, w, h, key, action, -1));
    }

    private void choose(int crystal, int finish, int energy, int grip) {
        drafts.put(hand, new SaberStyle(crystal, finish, energy, grip));
        rebuildWidgets();
    }

    private void save() {
        for (var h : drafts.keySet()) {
            ItemStack before = originals.get(h);
            var oldForm = ((SaberItem) before.getItem()).form;
            if (read(before).equals(drafts.get(h)) && oldForm == forms.get(h)) continue;
            var design = ((SaberItem) before.getItem()).design;
            Network.CH.sendToServer(new SaberStylePacket(h, slot, design.ordinal(), read(before).packed(), drafts.get(h).packed(), oldForm, forms.get(h)));
        }
        onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        var player = minecraft.player;
        if (player == null || !player.isAlive() || player.getInventory().selected != slot
                || originals.entrySet().stream().anyMatch(e -> !ItemStack.isSameItemSameTags(e.getValue(), player.getItemInHand(e.getKey()))))
            onClose();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int x = left, y = top;
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF48546C);
        g.fillGradient(x, y, x + W, y + H, 0xFF151E30, 0xFF0B101C);
        g.fill(x, y, x + W, y + 2, accent());
        g.drawString(font, title, x + 12, y + 11, 0xFFF0F8FF);
        g.fill(x + 12, y + 28, x + 296, y + 29, 0xFF38445D);
        if (combat) {
            var form = forms.get(hand);
            int cy = y + 43 + form.ordinal() * 32;
            g.fill(x + 8, cy, x + 11, cy + 24, form.tint);
            g.fillGradient(x + 127, y + 35, x + 296, y + 142, 0xFF060C18, 0xFF152337);
            g.drawString(font, form.title(), x + 134, y + 41, form.tint);
            int[] values = {form.poise, form.speed, form.strength, form.agility};
            for (int i = 0; i < values.length; i++) {
                int row = y + 61 + 19 * i;
                g.drawString(font, label("stat." + i), x + 134, row, 0xFFDFEBFF);
                g.fill(x + 190, row + 2, x + 255, row + 7, 0xFF2D3D52);
                g.fill(x + 190, row + 2, x + 190 + values[i] * 65 / 50, row + 7, form.tint);
                g.drawString(font, "+" + values[i] + "%", x + 260, row, form.tint);
            }
            g.drawCenteredString(font, label("form." + form.ordinal() + ".desc"), x + W/2, y + 147, form.tint);
            g.drawCenteredString(font, label("lead"), x + W/2, y + 161, 0xFFAABBD1);
            super.render(g, mouseX, mouseY, partial);
            return;
        }
        g.fillGradient(x + 12, y + 35, x + 133, y + 169, 0xFF050B15, 0xFF182237);
        for (int i = -4; i <= 4; i++) {
            g.fill(x + 72 + i * 12, y + 42, x + 73 + i * 12, y + 151, 0x142F6685);
            g.fill(x + 18, y + 96 + i * 12, x + 127, y + 97 + i * 12, 0x142F6685);
        }
        g.drawCenteredString(font, originals.get(hand).getItem().getDescription(), x + 72, y + 155, accent());
        g.drawString(font, label("crystal"), x + 144, y + 37, 0xFFAABBD1);
        Component name = label("crystal." + current().crystal());
        g.drawString(font, name, x + 296 - font.width(name), y + 37, accent());
        g.drawString(font, label("finish"), x + 144, y + 71, 0xFFAABBD1);
        g.drawString(font, label("energy"), x + 144, y + 104, 0xFFAABBD1);
        g.drawString(font, label("grip"), x + 144, y + 137, 0xFFAABBD1);
        g.flush();
        var pose = g.pose();
        float time = minecraft.player.tickCount + partial;
        float size = design() == Design.VESPER ? 38 : design() == Design.SOLSTICE ? 65 : 52;
        pose.pushPose();
        pose.translate(x + 72, y + 95 + Mth.sin(time * .08f) * 2, 80);
        pose.scale(size, -size, size);
        pose.mulPose(Axis.ZP.rotationDegrees(-40 + (current().grip() == 1 ? 12 : current().grip() == 2 ? -12 : 0)));
        pose.mulPose(Axis.YP.rotationDegrees(24 * Mth.sin(time * .06f)));
        pose.translate(0, design() == Design.VESPER ? 0 : -.65, 0);
        SaberRenderer.renderSaber(pose, g.bufferSource(), design(), current(), time, 1.38f, 1, 0);
        g.flush();
        pose.popPose();
        super.render(g, mouseX, mouseY, partial);
    }

    private final class Choice extends Button {
        private final int swatch;
        private final boolean apply;

        Choice(int x, int y, int w, int h, String key, Runnable click, int swatch) {
            super(left + x, top + y, w, h, label(key), button -> click.run(), DEFAULT_NARRATION);
            this.swatch = swatch;
            this.apply = key.equals("apply");
        }

        @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean selected = swatch == current().crystal();
            g.fill(x, y, x+w, y+h, isHoveredOrFocused() || selected ? 0xFFFFFFFF : 0xFF37465F);
            if (swatch >= 0) {
                int tint = 0xFF000000 | new SaberStyle(swatch, 0, 0, 0).color(design());
                g.fill(x+1,y+1,x+w-1,y+h-1,0xFF0B101C);
                g.fill(x+3,y+3,x+w-3,y+h-3,tint);
                if (swatch == 0) g.drawCenteredString(font, "*", x+w/2, y+5, 0xFFFFFFFF);
            } else {
                g.fill(x+1,y+1,x+w-1,y+h-1,apply ? accent() : isHoveredOrFocused() ? 0xFF344C66 : 0xFF1B293F);
                g.drawString(font, getMessage(), x+(w-font.width(getMessage()))/2, y+(h-8)/2,
                        apply ? 0xFF07101A : 0xFFE3EEFF, false);
            }
        }
    }
}

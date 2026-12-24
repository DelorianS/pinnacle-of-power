package com.pinnacle.pop.client;

import com.mojang.math.Axis;
import com.pinnacle.pop.mmo.SaberMastery;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.SaberStylePacket;
import com.pinnacle.pop.registry.Sabers.Design;
import com.pinnacle.pop.client.SaberAudio.Cue;
import com.pinnacle.pop.item.SaberTuning.Dial;
import static com.pinnacle.pop.item.SaberTuning.Dial.*;
import net.minecraft.Util;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.components.Tooltip;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import java.util.Locale;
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
    private enum Page {
        BLADE, OPTICS(Setting.CORE, Setting.WIDTH, Setting.HALO),
        SOUND(Setting.HUM, Setting.SWITCH, Setting.PITCH, Setting.VOLUME), FORMS;

        final Setting[] options;
        Page(Setting... options) { this.options = options; }
    }
    private Page page = Page.BLADE;
    private enum Group { BLADE, HILT, MOTION, MIXER }
    private enum Panel {
        SCULPT(Group.BLADE, PROFILE, TAPER, BOW, POINT), COLOR(Group.BLADE, RED, GREEN, BLUE), EDGE(Group.BLADE, EDGE_RED, EDGE_GREEN, EDGE_BLUE),
        CENTER(Group.BLADE, CORE_RED, CORE_GREEN, CORE_BLUE), LIGHT(Group.BLADE, CORE_WIDTH, FLARE, GLOW),
        SHAPE(Group.BLADE, LENGTH, WIDTH, TIP, HALO), CLASSICS(Group.HILT, CROWN, COLLAR, POMMEL), HANDLE(Group.HILT, HILT, BANDS, ACCENT, GUARDS),
        EMITTER(Group.HILT, CROWN, FINS, FIN_LENGTH, SPLAY),
        FITTINGS(Group.HILT, COLLAR, COLLAR_SIZE, POMMEL, RIB),
        ANIMATION(Group.MOTION, IGNITION, RATE, PULSE), TRAILS(Group.MOTION, TRAIL, LINGER),
        MIX(Group.MIXER, MASTER, TONE, MOTION), MOTOR(Cue.HUM), START(Cue.IGNITE),
        STOP(Cue.RETRACT), CUT(Cue.SWING), STRIKE(Cue.CLASH), DEFLECT(Cue.RICOCHET), BIND(Cue.LOCK);

        final Group group;
        final Dial[] dials;
        final Cue sound;
        Panel(Group group, Dial... dials) {
            this.group = group;
            this.dials = dials;
            sound = null;
        }
        Panel(Cue sound) {
            group = Group.MIXER;
            this.sound = sound;
            dials = new Dial[] {sound.file, sound.gain, sound.pitch};
        }
        boolean rgb() { return this == COLOR || this == EDGE || this == CENTER; }
        String key() { return "panel." + name().toLowerCase(Locale.ROOT); }
    }

    private Panel panel;
    private boolean menu, solo, rotating;
    private float zoom = 1, spin;
    private int ignitionAge = 40;
    private SimpleSoundInstance cue, motor;
    private int previewTicks, previewDuration = 38;

    public boolean auditioning() { return previewTicks > 0; }

    private void stopPreview() {
        var manager = minecraft.getSoundManager();
        if (cue != null) manager.stop(cue);
        if (motor != null) manager.stop(motor);
        cue = motor = null;
        previewTicks = 0;
    }

    private SimpleSoundInstance play(Cue sample) {
        var style = current();
        float volume = sample.volume(style) * sample.level;
        if (volume == 0) return null;
        float base = switch (sample) {
            case HUM, IGNITE, RETRACT -> style.pitch(design());
            default -> 1;
        };
        var sound = SimpleSoundInstance.forUI(sample.sample(style, design()), sample.tune(style, base), volume);
        minecraft.getSoundManager().play(sound);
        return sound;
    }

    private void audition() {
        if (panel == null || panel.sound == null) {
            preview();
            return;
        }
        stopPreview();
        solo = true;
        cue = play(panel.sound);
        if (panel.sound == Cue.IGNITE) ignitionAge = 0;
        previewDuration = previewTicks = panel.sound == Cue.HUM ? 80
                : (panel.sound == Cue.IGNITE && current().get(Setting.SWITCH) == 4) ? 58 : 48;
    }

    private void preview() {
        stopPreview();
        solo = false;
        ignitionAge = 0;
        cue = play(Cue.IGNITE);
        motor = play(Cue.HUM);
        previewDuration = previewTicks = current().get(Setting.SWITCH) == 4 ? 56 : 38;
    }

    @Override public void removed() { stopPreview(); }

    private static String key(Setting option) { return option.name().toLowerCase(Locale.ROOT); }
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
    private int accent() {
        int rgb = current().color(design());
        int brightness = (rgb >> 16) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255);
        return brightness < 1050 ? 0xFFB9CFFF : 0xFF000000 | rgb;
    }

    private void show(Panel next) {
        stopPreview();
        panel = next;
        menu = false;
        zoom = 1;
        rebuildWidgets();
    }

    private void cycle(int step) {
        var pages = Panel.values();
        int index = panel.ordinal();
        do index = Math.floorMod(index + step, pages.length);
        while (pages[index].group != panel.group);
        show(pages[index]);
    }

    private void fineControls() {
        for (var tab : Group.values()) {
            button(10 + tab.ordinal() * 41, 178, 40, 20, "group." + tab.name().toLowerCase(Locale.ROOT), () -> {
                if (tab == panel.group) cycle(1);
                else for (Panel next : Panel.values()) if (next.group == tab) { show(next); break; }
            });
        }
        if (menu) {
            int i = 0;
            for (Panel next : Panel.values()) if (next.group == panel.group) {
                button(144 + (i % 2) * 78, 36 + i / 2 * 27, 74, 23, next.key(), () -> show(next));
                i++;
            }
            button(144, 150, 152, 17, "back", () -> show(panel));
            return;
        }
        button(144, 34, 17, 17, "prev", () -> cycle(-1));
        button(163, 34, 114, 17, panel.key(), () -> { menu = true; rebuildWidgets(); })
                .setTooltip(Tooltip.create(label("list")));
        button(279, 34, 17, 17, "next", () -> cycle(1));
        if (panel == Panel.CLASSICS) {
            for (int i=0;i<4;i++) {
                int set=i;
                button(144+(i%2)*78,57+(i/2)*23,74,20,"classic."+i,()->{
                    drafts.put(hand,current().classic(set));
                    rebuildWidgets();
                }).setTooltip(Tooltip.create(label("classic.help")));
            }
            row(117,"sleeve",()->Math.max(0,current().grip()-3),5,v->{
                drafts.put(hand,current().withGrip(v==0 ? 0 : v+3));
                rebuildWidgets();
            });
            return;
        }
        int row = 0;
        for (Dial dial : panel.dials) {
            if (dial == GUARDS && design() != Design.CINDERWAKE) continue;
            addRenderableWidget(new Slider(dial, row++));
        }
        if (panel.group == Group.MIXER) {
            button(18, 146, 108, 18, "listen", this::audition);
            button(144, 149, 75, 18, "folder", () -> Util.getPlatform().openFile(SaberAudio.DIRECTORY.toFile()));
            button(221, 149, 75, 18, "reload", () -> {
                stopPreview();
                minecraft.reloadResourcePacks();
            });
        } else if (panel.rgb()) {
            button(144, 149, 75, 18, "copy", () -> minecraft.keyboardHandler.setClipboard(hex()));
            button(221, 149, 75, 18, "paste", () -> {
                String input = minecraft.keyboardHandler.getClipboard().trim();
                if (!input.matches("#?[0-9a-fA-F]{6}")) {
                    minecraft.gui.setOverlayMessage(label("invalid"), false);
                    return;
                }
                int rgb = Integer.parseInt(input.replace("#", ""), 16);
                for (int i = 0; i < 3; i++) drafts.put(hand, current().with(panel.dials[i], rgb >> (16 - 8*i) & 255));
            });
        } else if (panel == Panel.ANIMATION || panel == Panel.SHAPE || panel == Panel.SCULPT) {
            button(18, 146, 108, 18, "ignite", this::preview);
        }
    }

    private int previewColor() {
        int hot = current().color(design()), edge = current().edge(design());
        return panel == Panel.COLOR ? hot : panel == Panel.EDGE ? edge : current().core(hot, edge);
    }

    private String hex() {
        return String.format(Locale.ROOT, "#%06X", previewColor());
    }

    @Override protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (drafts.size() == 2) {
            button(164, 6, 63, 17, hand == MAIN_HAND ? "main" : "off", () -> {
                stopPreview();
                hand = hand == MAIN_HAND ? OFF_HAND : MAIN_HAND;
                rebuildWidgets();
            });
        }
        button(230, 6, 32, 17, "export", () -> {
            minecraft.keyboardHandler.setClipboard(current().blueprint());
            minecraft.gui.setOverlayMessage(label("copied"), false);
        }).setTooltip(Tooltip.create(label("export_help")));
        button(264, 6, 34, 17, "import", () -> {
            var style = SaberStyle.parseBlueprint(minecraft.keyboardHandler.getClipboard().trim());
            if (style.isEmpty()) {
                minecraft.gui.setOverlayMessage(label("bad_plan"), false);
                return;
            }
            stopPreview();
            drafts.put(hand, style.get());
            rebuildWidgets();
            minecraft.gui.setOverlayMessage(label("pasted"), false);
        }).setTooltip(Tooltip.create(label("import_help")));
        button(101, 6, 60, 17, panel == null ? "fine" : "presets",
                () -> show(panel != null ? null : page == Page.SOUND ? Panel.MIX : Panel.SCULPT));
        if (panel == null) for (var tab : Page.values()) {
            button(10 + tab.ordinal() * 41, 178, 40, 20, tab.name().toLowerCase(Locale.ROOT), () -> {
                stopPreview();
                page = tab;
                rebuildWidgets();
            });
        }
        button(178, 178, 36, 20, "reset", () -> {
            stopPreview();
            if (panel != null) {
                if (panel==Panel.CLASSICS) drafts.put(hand,current().withGrip(0));
                for (var dial : panel.dials) drafts.put(hand, current().with(dial, dial.initial));
            } else if (page == Page.FORMS) forms.put(hand, SaberForm.NATIVE);
            else if (page == Page.BLADE) drafts.put(hand, new SaberStyle(0, 0, 0, current().grip(), current().tuning(), current().fine()));
            else for (var option : page.options) drafts.put(hand, current().with(option, 0));
            rebuildWidgets();
        });
        button(216, 178, 42, 20, "cancel", this::onClose);
        button(260, 178, 38, 20, "apply", this::save);
        if (panel != null) {
            fineControls();
            return;
        }
        if (page == Page.SOUND) button(22, 146, 101, 19, "listen", this::preview);
        if (page.options.length > 0) {
            for (int i = 0; i < page.options.length; i++) {
                var option = page.options[i];
                row(44 + i * 34, key(option), () -> current().get(option), option.choices, v -> {
                    drafts.put(hand, current().with(option, v));
                    rebuildWidgets();
                    if (page == Page.SOUND) preview();
                });
            }
            return;
        }
        if (page == Page.FORMS) {
            for (var form : SaberForm.values()) {
                button(12, 35 + form.ordinal() * 27, 107, 24, "form." + form.ordinal(),
                        () -> forms.put(hand, form));
            }
            return;
        }
        for (int i = 0; i < CRYSTALS; i++) {
            int crystal = i;
            addRenderableWidget(new Choice(144 + i * 17, 51, 15, 16, "crystal." + i,
                    () -> choose(crystal, current().finish(), current().energy(), current().grip()), crystal));
        }
        row(89, "finish", () -> current().finish(), FINISHES,
                v -> choose(current().crystal(), v, current().energy(), current().grip()));
        row(133, "energy", () -> current().energy(), ENERGIES,
                v -> choose(current().crystal(), current().finish(), v, current().grip()));
    }

    private void row(int y, String name, IntSupplier index, int count, java.util.function.IntConsumer set) {
        button(144, y + 4, 17, 18, "prev", () -> set.accept((index.getAsInt() + count - 1) % count));
        button(279, y + 4, 17, 18, "next", () -> set.accept((index.getAsInt() + 1) % count));
        button(163, y + 4, 114, 18, name + "." + index.getAsInt(), () -> set.accept((index.getAsInt() + 1) % count));
    }

    private Choice button(int x, int y, int w, int h, String key, Runnable action) {
        return addRenderableWidget(new Choice(x, y, w, h, key, action, -1));
    }

    private void choose(int crystal, int finish, int energy, int grip) {
        drafts.put(hand, new SaberStyle(crystal, finish, energy, grip, current().tuning(), current().fine()));
        rebuildWidgets();
    }

    private void save() {
        for (var h : drafts.keySet()) {
            ItemStack before = originals.get(h);
            var oldForm = ((SaberItem) before.getItem()).form;
            if (read(before).equals(drafts.get(h)) && oldForm == forms.get(h)) continue;
            var design = ((SaberItem) before.getItem()).design;
            Network.CH.sendToServer(new SaberStylePacket(h, slot, design.ordinal(), read(before), drafts.get(h), oldForm, forms.get(h)));
        }
        onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (ignitionAge < 40) ignitionAge++;
        if (previewTicks > 0 && --previewTicks == 0) {
            stopPreview();
            if (!solo) cue = play(Cue.RETRACT);
        }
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
        int tab = panel == null ? page.ordinal() : panel.group.ordinal();
        g.fill(x + 10 + tab * 41, y + 175, x + 50 + tab * 41, y + 177, accent());
        if (panel == null && page == Page.FORMS) {
            var form = forms.get(hand);
            int cy = y + 35 + form.ordinal() * 27;
            g.fill(x + 8, cy, x + 11, cy + 24, form.tint);
            g.fillGradient(x + 127, y + 35, x + 296, y + 142, 0xFF060C18, 0xFF152337);
            g.drawString(font, form.title(), x + 134, y + 41, form.tint);
            int level=LevelMeter.current().level();
            int bonus=SaberMastery.percent(level);
            String mastery="Lv "+level+"  +"+bonus+"%";
            g.drawString(font,mastery,x+289-font.width(mastery),y+41,0xFFFFD58A);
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
            if (mouseX>=x+127 && mouseX<x+296 && mouseY>=y+35 && mouseY<y+142) {
                double total=(1+form.speed/100d)*(100+bonus)-100;
                String next=level>=com.pinnacle.pop.mmo.GalacticLevel.MAX ? "Mastery complete"
                        : "Next +"+SaberMastery.STEP+"% at Galactic Lv. "+(level/10+1)*10;
                g.renderComponentTooltip(font,java.util.List.of(
                        Component.literal(String.format(Locale.ROOT,"Attack speed  +%.1f%%",total)),
                        Component.literal("Form +"+form.speed+"% × Mastery +"+bonus+"%"),
                        Component.literal(next)),mouseX,mouseY);
            }
            return;
        }
        g.fillGradient(x + 12, y + 35, x + 133, y + 169, 0xFF050B15, 0xFF182237);
        for (int i = -4; i <= 4; i++) {
            g.fill(x + 72 + i * 12, y + 42, x + 73 + i * 12, y + 151, 0x142F6685);
            g.fill(x + 18, y + 96 + i * 12, x + 127, y + 97 + i * 12, 0x142F6685);
        }
        boolean shortView = panel == null ? page == Page.SOUND :
                panel.group == Group.MIXER || panel == Panel.ANIMATION || panel == Panel.SHAPE || panel == Panel.SCULPT;
        if (!shortView) {
            if (panel != null && panel.rgb())
                g.drawCenteredString(font, hex(), x + 72, y + 155, 0xFFDEEAFF);
            else g.drawCenteredString(font, originals.get(hand).getItem().getDescription(), x + 72, y + 155, accent());
        }
        if (panel != null) {
            if (!menu) drawDetails(g, x, y);
        } else if (page == Page.BLADE) {
            g.drawString(font, label("crystal"), x + 144, y + 37, 0xFFAABBD1);
            Component name = label("crystal." + current().crystal());
            g.drawString(font, name, x + 296 - font.width(name), y + 37, accent());
            g.drawString(font, label("finish"), x + 144, y + 82, 0xFFAABBD1);
            g.drawString(font, label("energy"), x + 144, y + 126, 0xFFAABBD1);
        } else {
            for (int i = 0; i < page.options.length; i++)
                g.drawString(font, label(key(page.options[i])), x + 144, y + 37 + i * 34, 0xFFAABBD1);
            if (previewTicks > 0) g.fill(x + 22, y + 143, x + 22 + 101 * (previewDuration - previewTicks) / Math.max(1, previewDuration), y + 145, accent());
        }
        g.flush();
        var pose = g.pose();
        float time = minecraft.player.tickCount + partial;
        float size = design() == Design.VESPER ? 38 : design() == Design.SOLSTICE ? 65 : 52;
        size *= (shortView ? .86f : 1f) / Math.max(1, current().fine().scale(LENGTH));
        if (panel != null && panel.group == Group.HILT) size = design() == Design.SOLSTICE ? 148 : 108;
        size *= zoom;
        g.enableScissor(x + 12, y + 35, x + 133, y + (shortView ? 144 : 152));
        pose.pushPose();
        pose.translate(x + 72, y + (shortView ? 87 : 95) + Mth.sin(time * .08f) * 2, 80);
        pose.scale(size, -size, size);
        pose.mulPose(Axis.ZP.rotationDegrees(-40));
        pose.mulPose(Axis.YP.rotationDegrees(spin + 24 * Mth.sin(time * .06f)));
        pose.translate(0, design() == Design.VESPER || panel != null && panel.group == Group.HILT ? 0 : -.65 * current().fine().scale(LENGTH), 0);
        float t = Mth.clamp((ignitionAge + partial) / current().fine().get(IGNITION), 0, 1);
        SaberRenderer.renderSaber(pose, g.bufferSource(), design(), current(), time, panel!=null && panel.group==Group.HILT ? 1f : 1.38f, panel==Panel.CLASSICS ? 0 : t*t*(3-2*t), 0,forms.get(hand)==SaberForm.MERIDIAN,SaberRenderer.PREVIEW);
        g.flush();
        pose.popPose();
        g.disableScissor();
        super.render(g, mouseX, mouseY, partial);
    }

    private void drawDetails(GuiGraphics g, int x, int y) {
        if (panel == Panel.CLASSICS)
            g.drawString(font,label("sleeve"),x+144,y+108,0xFFB6CCE6);
        if (panel == Panel.EMITTER && current().fine().get(CROWN) == 0) {
            g.drawCenteredString(font, label("crown_hint"), x + 220, y + 156, 0xFFAABBD1);
        } else if (panel.group == Group.MIXER) {
            var sample = panel.sound;
            int slot = sample == null ? 0 : current().fine().get(sample.file);
            String path = sample == null ? label("mixhelp").getString()
                    : (slot == 0 ? "1" : slot) + "/" + sample.key + ".ogg";
            g.drawString(font, path, x + 144, y + 132, 0xFFBFD7F2);
            if (sample != null) {
                boolean ok = sample.available(current());
                Component status = label(slot == 0 ? "builtin" : ok ? "ready" : "missing");
                g.drawString(font, status, x + 296 - font.width(status), y + 132,
                        slot == 0 ? 0xFFBFD7F2 : ok ? 0xFF74FFB6 : 0xFFFFB074);
            }
            if (previewTicks > 0) g.fill(x + 18, y + 143, x + 126, y + 145, accent());
        } else if (panel.rgb()) {
            g.fill(x + 144, y + 131, x + 296, y + 143, 0xFF000000 |
                    previewColor());
        } else {
            g.drawCenteredString(font, label(panel != null && panel.group == Group.HILT ? "rotate" : "adjust"), x + 220, y + 156, 0xFFAABBD1);
        }
    }

    private boolean overModel(double x, double y) {
        return (panel != null || page != Page.FORMS) && x >= left+12 && x < left+133 && y >= top+35 && y < top+144;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        rotating = button == 0 && overModel(x, y);
        if (rotating) return true;
        if (button == 1 && overModel(x, y)) {
            spin = 0;
            zoom = 1;
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (rotating) {
            spin += dx * 3;
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        rotating = false;
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double delta) {
        if (overModel(x, y)) {
            zoom = Mth.clamp(zoom + (float) delta * .12f, .6f, 3f);
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    private final class Slider extends AbstractWidget {
        private final Dial dial;

        Slider(Dial dial, int row) {
            super(left+144, top+55+row*24, 152, 23, label("dial." + dial.name().toLowerCase(Locale.ROOT)));
            this.dial = dial;
            setTooltip(Tooltip.create(label("slider_help")));
            setTooltipDelay(850);
        }

        private int value() { return current().fine().get(dial); }
        private int effective() {
            if (!panel.rgb() || value() != -1) return value();
            int channel = dial.ordinal() - panel.dials[0].ordinal();
            return previewColor() >> (16 - channel * 8) & 255;
        }

        private String display() {
            int v = value();
            if (dial == PROFILE || dial == CROWN || dial == COLLAR || dial == POMMEL)
                return label(dial.name().toLowerCase(Locale.ROOT) + "." + v).getString();
            if (dial == SPLAY) return v + "\u00b0";
            if (dial == POINT || dial == BOW) return v + "%";
            if (panel.rgb() && v == -1) return label("auto").getString() + " " + effective();
            if ((v == -1 && dial.min == -1) || (v == 0 && dial == BANDS)) return label("auto").getString();
            if (dial.min == -1200) return (v > 0 ? "+" : "") + v + " ct";
            if (dial == ACCENT) return v + "\u00b0";
            if (dial == IGNITION || dial == LINGER) return v*50 + " ms";
            if (dial.initial == 100) return v + "%";
            if (panel.sound != null && dial == panel.sound.file && v == 0) return label("builtin").getString();
            return Integer.toString(v);
        }

        private void set(int v) {
            v = Mth.clamp(v, dial.min, dial.max);
            if (value() == v) return;
            drafts.put(hand, current().with(dial, v));
            if (dial == IGNITION) ignitionAge = 0;
            if (panel.group == Group.MIXER) stopPreview();
        }

        private void slide(double x) {
            set(dial.min + (int) Math.round((x - getX() - 2) / (width - 4) * (dial.max - dial.min)));
        }

        @Override public boolean mouseClicked(double x, double y, int button) {
            if (!isMouseOver(x, y)) return false;
            if (button == 1) {
                set(dial.initial);
                return true;
            }
            if (button != 0) return false;
            slide(x);
            return true;
        }
        @Override protected void onDrag(double x, double y, double dx, double dy) { slide(x); }
        @Override public boolean mouseScrolled(double x, double y, double delta) {
            set(effective() + (delta > 0 ? 1 : -1) * (hasShiftDown() ? 10 : 1));
            return true;
        }
        @Override public boolean keyPressed(int key, int scan, int modifiers) {
            int step = hasShiftDown() ? 10 : 1;
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> set(effective() - step);
                case GLFW.GLFW_KEY_RIGHT -> set(effective() + step);
                case GLFW.GLFW_KEY_HOME -> set(dial.initial);
                case GLFW.GLFW_KEY_END -> set(dial.max);
                default -> { return false; }
            }
            return true;
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
        @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage() {
            return getMessage().copy().append(" " + display());
        }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            String text = display();
            g.drawString(font, getMessage(), x, y+1, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFB6CCE6);
            g.drawString(font, text, x+width-font.width(text), y+1, accent());
            int pos = x+2 + Math.round((effective()-dial.min)*(width-4f)/(dial.max-dial.min));
            int zero = x+2 + Math.round((dial.initial-dial.min)*(width-4f)/(dial.max-dial.min));
            g.fill(x, y+14, x+width, y+18, 0xFF354765);
            g.fill(x, y+14, pos, y+18, accent());
            g.fill(zero, y+12, zero+1, y+20, 0xFF899BBC);
            g.fill(pos-2, y+11, pos+2, y+21, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFDAE8FF);
        }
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

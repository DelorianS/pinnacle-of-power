package com.pinnacle.pop.client.helmet;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import com.pinnacle.pop.helmet.CustomHelmetItem;
import com.pinnacle.pop.helmet.HelmetDesign;
import com.pinnacle.pop.helmet.HelmetDesign.MatSlot;
import com.pinnacle.pop.helmet.HelmetDesign.Part;
import com.pinnacle.pop.helmet.HelmetDesign.Shape;
import com.pinnacle.pop.helmet.HelmetDesign.ShellDial;
import com.pinnacle.pop.helmet.HelmetPresets;
import com.pinnacle.pop.helmet.HelmetPresets.Preset;
import com.pinnacle.pop.helmet.HelmetPresets.QuickPart;
import com.pinnacle.pop.net.HelmetDesignPacket;
import com.pinnacle.pop.net.HelmetDesignPacket.Target;
import com.pinnacle.pop.net.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import static com.pinnacle.pop.helmet.HelmetDesign.ShellDial.*;

/** Interactive 3D sculpting workshop for {@link CustomHelmetItem}. */
public final class HelmetWorkshopScreen extends Screen {
    private static final int W = 380, H = 234;
    private static final int[] SWATCHES = {
            0x8B1D20, 0x17181E, 0xB8C2CE, 0xEAEEF4, 0x4E5C45,
            0xC98850, 0xE8B243, 0x2AF4FF, 0x2968CC, 0xFF5630
    };

    private enum Tab { PRESETS, SCULPT, VISOR, FINISH, PARTS }
    private enum SculptPage { CROWN, FACE, BROW, RIM }
    private enum PartPage { POS, ROT, SIZE, MAT }

    private final Target target;
    private final int hotbarSlot;
    private final ItemStack original;
    private HelmetDesign draft;

    private final ArrayDeque<HelmetDesign> undo = new ArrayDeque<>();
    private final ArrayDeque<HelmetDesign> redo = new ArrayDeque<>();
    private HelmetDesign checkpoint;

    // Record one edit per gesture, even if a slider sent dozens of drag events.
    private void checkpoint() {
        if (!draft.equals(checkpoint)) {
            if (undo.size() == 64) undo.removeFirst();
            undo.addLast(checkpoint);
            redo.clear();
            checkpoint = draft;
        }
    }

    private void restore(boolean forward) {
        checkpoint();
        var from = forward ? redo : undo;
        if (from.isEmpty()) return;
        (forward ? undo : redo).addLast(draft);
        checkpoint = draft = from.removeLast();
        partIndex = Math.min(partIndex, Math.max(0, draft.parts().size() - 1));
        quickMenu = false;
        rebuildWidgets();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        checkpoint();
        if (hasControlDown() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            restore(key == GLFW.GLFW_KEY_Y || hasShiftDown());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private Tab tab = Tab.SCULPT;
    private SculptPage sculptPage = SculptPage.CROWN;
    private PartPage partPage = PartPage.POS;
    private int colorSlot; // 0=primary, 1=secondary, 2=trim, 3=visor
    private int partIndex;
    private boolean quickMenu;

    private boolean showHeadGuide = true;
    private boolean autoSpin;
    private boolean rotating;
    private float yaw = -24f;
    private float pitch = 12f;
    private float zoom = 1.0f;
    private int left, top;

    private HelmetWorkshopScreen(Minecraft mc, Target target) {
        super(text("title"));
        this.target = target;
        this.hotbarSlot = mc.player.getInventory().selected;
        this.original = targetStack(mc, target).copy();
        checkpoint = this.draft = HelmetDesign.read(this.original);
    }

    private static ItemStack targetStack(Minecraft mc, Target t) {
        return switch (t) {
            case HEAD -> mc.player.getItemBySlot(EquipmentSlot.HEAD);
            case MAIN_HAND -> mc.player.getMainHandItem();
            case OFF_HAND -> mc.player.getOffhandItem();
        };
    }

    public static boolean open(Minecraft mc) {
        if (mc.player == null || mc.player.isSpectator()) return false;
        Target found = null;
        if (mc.player.getMainHandItem().getItem() instanceof CustomHelmetItem) found = Target.MAIN_HAND;
        else if (mc.player.getOffhandItem().getItem() instanceof CustomHelmetItem) found = Target.OFF_HAND;
        else if (mc.player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof CustomHelmetItem) found = Target.HEAD;
        if (found == null) return false;
        mc.setScreen(new HelmetWorkshopScreen(mc, found));
        return true;
    }

    public static void openForHand(InteractionHand hand) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        Target t = hand == InteractionHand.MAIN_HAND ? Target.MAIN_HAND : Target.OFF_HAND;
        if (targetStack(mc, t).getItem() instanceof CustomHelmetItem) {
            mc.setScreen(new HelmetWorkshopScreen(mc, t));
        }
    }

    private static Component text(String key) {
        return Component.translatable("helmet.pinnacleofpower." + key);
    }

    private int accent() {
        int col = draft.get(VISOR_GLOW) > 35 ? draft.get(VISOR_COLOR) : draft.get(TRIM_COLOR);
        int lum = ((col >> 16) & 255) * 3 + ((col >> 8) & 255) * 6 + (col & 255);
        return lum < 950 ? 0xFF7FD6FF : (0xFF000000 | col);
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;

        btn(220, 6, 36, 17, text("undo"), () -> restore(false));
        btn(258, 6, 36, 17, text("redo"), () -> restore(true));
        btn(296, 6, 36, 17, text("export"), () -> {
            minecraft.keyboardHandler.setClipboard(draft.toBlueprint());
            minecraft.gui.setOverlayMessage(text("copied"), false);
        }).setTooltip(Tooltip.create(text("export_help")));
        btn(334, 6, 36, 17, text("import"), () -> {
            var parsed = HelmetDesign.parseBlueprint(minecraft.keyboardHandler.getClipboard().trim());
            if (parsed.isEmpty()) {
                minecraft.gui.setOverlayMessage(text("bad_plan"), false);
                return;
            }
            draft = parsed.get();
            partIndex = Math.min(partIndex, Math.max(0, draft.parts().size() - 1));
            quickMenu = false;
            rebuildWidgets();
            minecraft.gui.setOverlayMessage(text("pasted"), false);
        }).setTooltip(Tooltip.create(text("import_help")));

        // Viewport toggle buttons
        btn(12, 188, 71, 15, text(showHeadGuide ? "head_on" : "head_off"), () -> {
            showHeadGuide = !showHeadGuide;
            rebuildWidgets();
        }, false);
        btn(87, 188, 71, 15, text(autoSpin ? "spin_on" : "spin_off"), () -> {
            autoSpin = !autoSpin;
            rebuildWidgets();
        }, false);

        // Bottom Tabs
        for (Tab t : Tab.values()) {
            btn(10 + t.ordinal() * 44, 207, 42, 20, text("tab." + t.name().toLowerCase(Locale.ROOT)), () -> {
                tab = t;
                quickMenu = false;
                rebuildWidgets();
            }, false);
        }

        // Bottom Actions
        btn(242, 207, 40, 20, text("reset"), this::resetTab, false);
        btn(284, 207, 42, 20, text("cancel"), this::onClose, false);
        btn(328, 207, 42, 20, text("apply"), this::saveAndClose, true);

        switch (tab) {
            case PRESETS -> initPresetsTab();
            case SCULPT -> initSculptTab();
            case VISOR -> initVisorTab();
            case FINISH -> initFinishTab();
            case PARTS -> initPartsTab();
        }
    }

    private void initPresetsTab() {
        Preset[] all = Preset.values();
        for (int i = 0; i < all.length; i++) {
            Preset p = all[i];
            int col = i % 2;
            int row = i / 2;
            btn(168 + col * 102, 38 + row * 28, 98, 22, p.title(), () -> {
                draft = p.design();
                partIndex = 0;
                rebuildWidgets();
            }, false);
        }
        btn(168, 154, 200, 20, text("randomize"), () -> {
            draft = HelmetPresets.randomize(minecraft.player.getRandom());
            partIndex = 0;
            rebuildWidgets();
        }, false);
    }

    private void initSculptTab() {
        for (SculptPage sp : SculptPage.values()) {
            btn(168 + sp.ordinal() * 51, 34, 47, 16,
                    text("sculpt." + sp.name().toLowerCase(Locale.ROOT)), () -> {
                        sculptPage = sp;
                        rebuildWidgets();
                    }, false);
        }
        switch (sculptPage) {
            case CROWN -> addDials(ROUNDNESS, CROWN_DOME, CROWN_HEIGHT, CROWN_POINT, CROWN_RIDGE);
            case FACE -> addDials(FACE_TAPER, JAW_TAPER, CHIN_POINT, FACE_SLANT, CHEEK_INSET);
            case BROW -> addDials(BROW_OVERHANG, BROW_ANGLE, NOSE_RIDGE, SCALE);
            case RIM -> {
                cycleRow(168, 56, 200, "coverage." + draft.get(COVERAGE), () -> draft.get(COVERAGE), 4,
                        v -> { draft = draft.with(COVERAGE, v); rebuildWidgets(); });
                addDialAt(NECK_FLARE, 168, 84, 200, 22);
                addDialAt(NECK_DROP, 168, 110, 200, 22);
                addDialAt(BACK_DROP, 168, 136, 200, 22);
            }
        }
    }

    private void initVisorTab() {
        cycleRow(168, 36, 200, "visor." + draft.get(VISOR_STYLE), () -> draft.get(VISOR_STYLE), 8,
                v -> { draft = draft.with(VISOR_STYLE, v); rebuildWidgets(); });
        addDialAt(VISOR_WIDTH, 168, 60, 200, 22);
        addDialAt(VISOR_HEIGHT, 168, 86, 200, 22);
        addDialAt(VISOR_Y, 168, 112, 200, 22);
        addDialAt(VISOR_RECESS, 168, 138, 200, 22);
        addDialAt(VISOR_GLOW, 168, 164, 200, 22);
    }

    private void initFinishTab() {
        cycleRow(168, 34, 200, "finish." + draft.get(FINISH), () -> draft.get(FINISH), 6,
                v -> { draft = draft.with(FINISH, v); rebuildWidgets(); });
        cycleRow(168, 54, 200, "trim." + draft.get(TRIM_STYLE), () -> draft.get(TRIM_STYLE), 6,
                v -> { draft = draft.with(TRIM_STYLE, v); rebuildWidgets(); });
        addDialAt(WEAR, 168, 74, 200, 22);

        String[] slotNames = {"primary", "secondary", "trim", "visor"};
        for (int i = 0; i < 4; i++) {
            int s = i;
            btn(168 + i * 51, 100, 47, 15, text("color." + slotNames[i]), () -> {
                colorSlot = s;
                rebuildWidgets();
            }, false);
        }

        ShellDial activeColor = activeColorDial();
        for (int c = 0; c < 3; c++) {
            int shift = 16 - c * 8;
            String label = c == 0 ? "R" : c == 1 ? "G" : "B";
            addRenderableWidget(new CustomSlider(168, 120 + c * 21, 200, 19,
                    Component.literal(label), 0, 255, defaultRgb(activeColor, shift),
                    () -> (draft.get(activeColor) >> shift) & 255,
                    v -> {
                        int prev = draft.get(activeColor) & ~(255 << shift);
                        draft = draft.with(activeColor, prev | (v << shift));
                    }));
        }

        for (int i = 0; i < SWATCHES.length; i++) {
            int rgb = SWATCHES[i];
            addRenderableWidget(new SwatchButton(168 + i * 12, 185, 11, 14, rgb, () -> {
                draft = draft.with(activeColor, rgb);
            }));
        }
        btn(292, 185, 36, 14, text("copy"), () ->
                minecraft.keyboardHandler.setClipboard(String.format(Locale.ROOT, "#%06X", draft.get(activeColor))), false);
        btn(331, 185, 37, 14, text("paste"), () -> {
            String clip = minecraft.keyboardHandler.getClipboard().trim();
            if (!clip.matches("#?[0-9a-fA-F]{6}")) {
                minecraft.gui.setOverlayMessage(text("invalid_hex"), false);
                return;
            }
            draft = draft.with(activeColor, Integer.parseInt(clip.replace("#", ""), 16));
        }, false);
    }

    private void initPartsTab() {
        int count = draft.parts().size();
        partIndex = count == 0 ? 0 : Mth.clamp(partIndex, 0, count - 1);

        btn(168, 34, 15, 17, Component.literal("<"), () -> {
            if (draft.parts().isEmpty()) return;
            partIndex = (partIndex + draft.parts().size() - 1) % draft.parts().size();
            rebuildWidgets();
        }, false);
        btn(185, 34, 62, 17, count == 0 ? text("no_parts")
                : Component.literal((partIndex + 1) + " / " + count), () -> {
            if (count > 1) {
                partIndex = (partIndex + 1) % count;
                rebuildWidgets();
            }
        }, false);
        btn(249, 34, 15, 17, Component.literal(">"), () -> {
            if (draft.parts().isEmpty()) return;
            partIndex = (partIndex + 1) % draft.parts().size();
            rebuildWidgets();
        }, false);
        btn(268, 34, 32, 17, text("add"), () -> {
            if (draft.parts().size() >= HelmetDesign.MAX_PARTS) return;
            draft = draft.addPart(Part.defaultPart());
            partIndex = draft.parts().size() - 1;
            quickMenu = false;
            rebuildWidgets();
        }, false);
        btn(302, 34, 35, 17, text("quick"), () -> {
            quickMenu = !quickMenu;
            rebuildWidgets();
        }, false);
        btn(339, 34, 29, 17, text("del"), () -> {
            if (draft.parts().isEmpty()) return;
            draft = draft.removePart(partIndex);
            partIndex = Math.max(0, Math.min(partIndex, draft.parts().size() - 1));
            rebuildWidgets();
        }, false);

        if (quickMenu) {
            QuickPart[] quick = QuickPart.values();
            for (int i = 0; i < quick.length; i++) {
                QuickPart qp = quick[i];
                int col = i % 2;
                int row = i / 2;
                btn(168 + col * 102, 56 + row * 24, 98, 20, qp.title(), () -> {
                    if (draft.parts().size() >= HelmetDesign.MAX_PARTS) return;
                    draft = draft.addPart(qp.create());
                    partIndex = draft.parts().size() - 1;
                    quickMenu = false;
                    rebuildWidgets();
                }, false);
            }
            btn(168, 178, 200, 18, text("back"), () -> { quickMenu = false; rebuildWidgets(); }, false);
            return;
        }

        if (draft.parts().isEmpty()) {
            btn(188, 92, 160, 22, text("quick_open"), () -> { quickMenu = true; rebuildWidgets(); }, false);
            return;
        }

        for (PartPage pp : PartPage.values()) {
            btn(168 + pp.ordinal() * 51, 55, 47, 16,
                    text("partpage." + pp.name().toLowerCase(Locale.ROOT)), () -> {
                        partPage = pp;
                        rebuildWidgets();
                    }, false);
        }

        Part current = draft.parts().get(partIndex);
        btn(168, 182, 98, 16, text(current.mirror() ? "mirror_on" : "mirror_off"), () -> {
            updatePart(p -> p.withMirror(!p.mirror()));
            rebuildWidgets();
        }, false);
        btn(270, 182, 98, 16, text("duplicate"), () -> {
            if (draft.parts().size() >= HelmetDesign.MAX_PARTS) return;
            Part copy = current.withPos(current.x(), current.y() + 4, current.z());
            draft = draft.addPart(copy);
            partIndex = draft.parts().size() - 1;
            rebuildWidgets();
        }, false);

        switch (partPage) {
            case POS -> {
                Shape[] shapes = Shape.values();
                cycleRow(168, 75, 200, "shape." + current.shape().name().toLowerCase(Locale.ROOT),
                        () -> current.shape().ordinal(), shapes.length, v -> {
                            updatePart(p -> p.withShape(shapes[v]));
                            rebuildWidgets();
                        });
                partSlider(168, 98, 22, "pos_x", -60, 60, 0, () -> selectedPart().x(),
                        v -> updatePart(p -> p.withPos(v, p.y(), p.z())));
                partSlider(168, 123, 22, "pos_y", -60, 60, 0, () -> selectedPart().y(),
                        v -> updatePart(p -> p.withPos(p.x(), v, p.z())));
                partSlider(168, 148, 22, "pos_z", -60, 60, 0, () -> selectedPart().z(),
                        v -> updatePart(p -> p.withPos(p.x(), p.y(), v)));
            }
            case ROT -> {
                partSlider(168, 82, 23, "rot_x", -180, 180, 0, () -> selectedPart().rx(),
                        v -> updatePart(p -> p.withRot(v, p.ry(), p.rz())));
                partSlider(168, 110, 23, "rot_y", -180, 180, 0, () -> selectedPart().ry(),
                        v -> updatePart(p -> p.withRot(p.rx(), v, p.rz())));
                partSlider(168, 138, 23, "rot_z", -180, 180, 0, () -> selectedPart().rz(),
                        v -> updatePart(p -> p.withRot(p.rx(), p.ry(), v)));
            }
            case SIZE -> {
                partSlider(168, 74, 20, "scale_x", 10, 300, 100, () -> selectedPart().sx(),
                        v -> updatePart(p -> p.withScale(v, p.sy(), p.sz(), p.taper(), p.curve())));
                partSlider(168, 95, 20, "scale_y", 10, 300, 100, () -> selectedPart().sy(),
                        v -> updatePart(p -> p.withScale(p.sx(), v, p.sz(), p.taper(), p.curve())));
                partSlider(168, 116, 20, "scale_z", 10, 300, 100, () -> selectedPart().sz(),
                        v -> updatePart(p -> p.withScale(p.sx(), p.sy(), v, p.taper(), p.curve())));
                partSlider(168, 137, 20, "taper", -100, 100, 0, () -> selectedPart().taper(),
                        v -> updatePart(p -> p.withScale(p.sx(), p.sy(), p.sz(), v, p.curve())));
                partSlider(168, 158, 20, "curve", -100, 100, 0, () -> selectedPart().curve(),
                        v -> updatePart(p -> p.withScale(p.sx(), p.sy(), p.sz(), p.taper(), v)));
            }
            case MAT -> {
                MatSlot[] slots = MatSlot.values();
                cycleRow(168, 75, 200, "mat." + current.matSlot().name().toLowerCase(Locale.ROOT),
                        () -> current.matSlot().ordinal(), slots.length, v -> {
                            updatePart(p -> p.withMatSlot(slots[v]));
                            rebuildWidgets();
                        });
                btn(168, 97, 200, 16, text(current.emissive() ? "emissive_on" : "emissive_off"), () -> {
                    updatePart(p -> p.withEmissive(!p.emissive()));
                    rebuildWidgets();
                }, false);
                if (current.matSlot() == MatSlot.CUSTOM) {
                    for (int c = 0; c < 3; c++) {
                        int shift = 16 - c * 8;
                        String ch = c == 0 ? "R" : c == 1 ? "G" : "B";
                        addRenderableWidget(new CustomSlider(168, 117 + c * 20, 200, 18,
                                Component.literal(ch), 0, 255, (0xB8C4D4 >> shift) & 255,
                                () -> (selectedPart().customColor() >> shift) & 255,
                                v -> updatePart(p -> {
                                    int prev = p.customColor() & ~(255 << shift);
                                    return p.withCustomColor(prev | (v << shift));
                                })));
                    }
                }
            }
        }
    }

    private Part selectedPart() {
        return draft.parts().get(Mth.clamp(partIndex, 0, draft.parts().size() - 1));
    }

    private void updatePart(java.util.function.UnaryOperator<Part> op) {
        if (partIndex >= 0 && partIndex < draft.parts().size()) {
            draft = draft.withPart(partIndex, op.apply(draft.parts().get(partIndex)));
        }
    }

    private void addDials(ShellDial... dials) {
        for (int i = 0; i < dials.length; i++) {
            addDialAt(dials[i], 168, 56 + i * 26, 200, 23);
        }
    }

    private void addDialAt(ShellDial dial, int x, int y, int w, int h) {
        addRenderableWidget(new CustomSlider(x, y, w, h,
                Component.translatable(dial.langKey()), dial.min, dial.max, dial.initial,
                () -> draft.get(dial), v -> draft = draft.with(dial, v)));
    }

    private void partSlider(int x, int y, int h, String key, int min, int max, int init,
                            IntSupplier get, IntConsumer set) {
        addRenderableWidget(new CustomSlider(x, y, 200, h,
                text("part." + key), min, max, init, get, set));
    }

    private void cycleRow(int x, int y, int w, String valueKey, IntSupplier get, int count, IntConsumer set) {
        btn(x, y, 18, 17, Component.literal("<"), () -> set.accept((get.getAsInt() + count - 1) % count), false);
        btn(x + 20, y, w - 40, 17, text(valueKey), () -> set.accept((get.getAsInt() + 1) % count), false);
        btn(x + w - 18, y, 18, 17, Component.literal(">"), () -> set.accept((get.getAsInt() + 1) % count), false);
    }

    private ForgeBtn btn(int x, int y, int w, int h, Component msg, Runnable click, boolean primary) {
        return addRenderableWidget(new ForgeBtn(left + x, top + y, w, h, msg, click, primary));
    }

    private ForgeBtn btn(int x, int y, int w, int h, Component msg, Runnable click) {
        return btn(x, y, w, h, msg, click, false);
    }

    private ShellDial activeColorDial() {
        return switch (colorSlot) {
            case 1 -> SECONDARY_COLOR;
            case 2 -> TRIM_COLOR;
            case 3 -> VISOR_COLOR;
            default -> PRIMARY_COLOR;
        };
    }

    private static int defaultRgb(ShellDial dial, int shift) {
        return (dial.initial >> shift) & 255;
    }

    private void resetTab() {
        if (tab == Tab.PRESETS) {
            draft = HelmetDesign.defaultDesign();
            partIndex = 0;
        } else if (tab == Tab.VISOR) {
            for (ShellDial d : new ShellDial[]{VISOR_STYLE, VISOR_WIDTH, VISOR_HEIGHT, VISOR_Y, VISOR_RECESS, VISOR_GLOW}) {
                draft = draft.with(d, d.initial);
            }
        } else if (tab == Tab.FINISH) {
            for (ShellDial d : new ShellDial[]{FINISH, TRIM_STYLE, WEAR, PRIMARY_COLOR, SECONDARY_COLOR, TRIM_COLOR, VISOR_COLOR}) {
                draft = draft.with(d, d.initial);
            }
        } else if (tab == Tab.SCULPT) {
            for (ShellDial d : ShellDial.values()) {
                if (d.ordinal() <= SCALE.ordinal()) draft = draft.with(d, d.initial);
            }
        } else if (tab == Tab.PARTS) {
            draft = draft.withParts(java.util.List.of());
            partIndex = 0;
        }
        rebuildWidgets();
    }

    private void saveAndClose() {
        if (!draft.equals(HelmetDesign.read(original))) {
            Network.CH.sendToServer(new HelmetDesignPacket(target, hotbarSlot, draft));
        }
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (autoSpin) yaw = Mth.wrapDegrees(yaw + 1.4f);
        var player = minecraft.player;
        if (player == null || !player.isAlive()
                || (target == Target.MAIN_HAND && player.getInventory().selected != hotbarSlot)
                || !ItemStack.isSameItemSameTags(original, targetStack(minecraft, target))) {
            onClose();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int x = left, y = top;
        int accent = accent();

        // Outer frame & dark slate panel
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF475773);
        g.fillGradient(x, y, x + W, y + H, 0xFF141D2F, 0xFF0A0F1A);
        g.fill(x, y, x + W, y + 2, accent);
        g.drawString(font, title, x + 12, y + 10, 0xFFF2F8FF);
        g.drawString(font, text("target." + target.name().toLowerCase(Locale.ROOT)), x + 104, y + 10, 0xFF8AA8CC);
        g.fill(x + 10, y + 27, x + W - 10, y + 28, 0xFF33415A);

        // Active tab indicator bar
        g.fill(x + 10 + tab.ordinal() * 44, y + 204, x + 52 + tab.ordinal() * 44, y + 206, accent);

        // Left 3D Turntable Viewport
        int vx = x + 12, vy = y + 34, vw = 146, vh = 151;
        g.fill(vx - 1, vy - 1, vx + vw + 1, vy + vh + 1, 0xFF2D3F5A);
        g.fillGradient(vx, vy, vx + vw, vy + vh, 0xFF050A14, 0xFF142136);
        for (int i = -4; i <= 4; i++) {
            g.fill(vx + vw / 2 + i * 14, vy + 6, vx + vw / 2 + i * 14 + 1, vy + vh - 6, 0x163882A8);
            g.fill(vx + 6, vy + vh / 2 + i * 14, vx + vw - 6, vy + vh / 2 + i * 14 + 1, 0x163882A8);
        }

        // Right sub-panel cues
        if (tab == Tab.FINISH) {
            int activeCol = draft.get(activeColorDial());
            g.fill(x + 168 + colorSlot * 51, y + 115, x + 215 + colorSlot * 51, y + 117, accent);
            g.fill(x + 332, y + 10, x + 368, y + 11, 0);
            g.fill(x + 12, vy + vh - 12, x + 32, vy + vh - 4, 0xFF000000 | activeCol);
        } else if (tab == Tab.SCULPT) {
            g.fill(x + 168 + sculptPage.ordinal() * 51, y + 50, x + 215 + sculptPage.ordinal() * 51, y + 52, accent);
        } else if (tab == Tab.PARTS && !quickMenu && !draft.parts().isEmpty()) {
            g.fill(x + 168 + partPage.ordinal() * 51, y + 71, x + 215 + partPage.ordinal() * 51, y + 73, accent);
        } else if (tab == Tab.PRESETS) {
            g.drawCenteredString(font, text("viewport_hint"), x + 268, y + 184, 0xFF8AA8CC);
        }

        g.flush();
        Lighting.setupForEntityInInventory();
        g.enableScissor(vx, vy, vx + vw, vy + vh);
        var ps = g.pose();
        ps.pushPose();
        float time = (minecraft.player.tickCount + partial);
        float bob = Mth.sin(time * 0.06f) * 1.6f;
        float previewScale = 124f * zoom;
        ps.translate(vx + vw * 0.5f, vy + vh * 0.52f + bob, 140f);
        ps.scale(previewScale, previewScale, previewScale);
        // In GuiGraphics screen space +Y is down; Z-180 flips upright while keeping +Z front facing the camera.
        ps.mulPose(Axis.ZP.rotationDegrees(180f));
        ps.mulPose(Axis.XP.rotationDegrees(pitch));
        ps.mulPose(Axis.YP.rotationDegrees(yaw));
        if (showHeadGuide) HelmetRenderer.renderHeadGuide(ps, g.bufferSource());
        HelmetRenderer.renderDesign(ps, g.bufferSource(), draft, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        g.flush();
        ps.popPose();
        g.disableScissor();
        Lighting.setupFor3DItems();

        super.render(g, mouseX, mouseY, partial);
    }

    private boolean overViewport(double mx, double my) {
        return mx >= left + 12 && mx < left + 158 && my >= top + 34 && my < top + 185;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        checkpoint();
        if (overViewport(mx, my)) {
            if (button == 0) {
                rotating = true;
                return true;
            }
            if (button == 1) {
                yaw = -24f;
                pitch = 12f;
                zoom = 1.0f;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (rotating) {
            yaw = Mth.wrapDegrees(yaw + (float) dx * 1.9f);
            pitch = Mth.clamp(pitch - (float) dy * 1.4f, -75f, 75f);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        rotating = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        checkpoint();
        if (overViewport(mx, my)) {
            zoom = Mth.clamp(zoom + (float) delta * 0.14f, 0.55f, 2.5f);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    private final class CustomSlider extends AbstractWidget {
        private final int min, max, initial;
        private final IntSupplier get;
        private final IntConsumer set;

        CustomSlider(int x, int y, int w, int h, Component msg, int min, int max, int initial,
                     IntSupplier get, IntConsumer set) {
            super(left + x, top + y, w, h, msg);
            this.min = min;
            this.max = max;
            this.initial = initial;
            this.get = get;
            this.set = set;
        }

        private void apply(int v) {
            set.accept(Mth.clamp(v, min, max));
        }

        private void slide(double mx) {
            apply(min + (int) Math.round((mx - getX() - 2) / (width - 4f) * (max - min)));
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver(mx, my)) return false;
            if (button == 1) {
                apply(initial);
                return true;
            }
            if (button == 0) {
                slide(mx);
                return true;
            }
            return false;
        }

        @Override
        protected void onDrag(double mx, double my, double dx, double dy) {
            slide(mx);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            apply(get.getAsInt() + (delta > 0 ? 1 : -1) * (hasShiftDown() ? 10 : 1));
            return true;
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            int step = hasShiftDown() ? 10 : 1;
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> apply(get.getAsInt() - step);
                case GLFW.GLFW_KEY_RIGHT -> apply(get.getAsInt() + step);
                case GLFW.GLFW_KEY_HOME -> apply(initial);
                case GLFW.GLFW_KEY_END -> apply(max);
                default -> { return false; }
            }
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY();
            int val = get.getAsInt();
            int acc = accent();
            String valStr = Integer.toString(val);
            g.drawString(font, getMessage(), x, y + 1, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFB8CCE6);
            g.drawString(font, valStr, x + width - font.width(valStr), y + 1, acc);

            int barY = y + height - 6;
            int pos = x + 2 + Math.round((val - min) * (width - 4f) / Math.max(1, max - min));
            int defPos = x + 2 + Math.round((initial - min) * (width - 4f) / Math.max(1, max - min));
            g.fill(x, barY, x + width, barY + 4, 0xFF2D3C55);
            g.fill(x, barY, pos, barY + 4, acc);
            g.fill(defPos, barY - 2, defPos + 1, barY + 6, 0xFF7D93B8);
            g.fill(pos - 2, barY - 2, pos + 2, barY + 6, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFE3EEFF);
        }
    }

    private final class ForgeBtn extends Button {
        private final boolean primary;

        ForgeBtn(int x, int y, int w, int h, Component msg, Runnable click, boolean primary) {
            super(x, y, w, h, msg, b -> click.run(), DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int acc = accent();
            g.fill(x, y, x + w, y + h, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF36455E);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1,
                    primary ? acc : isHoveredOrFocused() ? 0xFF2F4762 : 0xFF19263B);
            g.drawCenteredString(font, getMessage(), x + w / 2, y + (h - 8) / 2,
                    primary ? 0xFF071019 : 0xFFE6F0FF);
        }
    }

    private final class SwatchButton extends Button {
        private final int rgb;

        SwatchButton(int x, int y, int w, int h, int rgb, Runnable click) {
            super(left + x, top + y, w, h, Component.empty(), b -> click.run(), DEFAULT_NARRATION);
            this.rgb = rgb;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean active = draft.get(activeColorDial()) == rgb;
            g.fill(x, y, x + w, y + h, active || isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF36455E);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000 | rgb);
        }
    }
}

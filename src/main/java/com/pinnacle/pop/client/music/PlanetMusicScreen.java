package com.pinnacle.pop.client.music;

import com.pinnacle.pop.client.HoloButton;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * In-game manager for assigning custom music (YouTube links or local {@code .ogg}/{@code .wav} paths)
 * to any planet or dimension.
 */
public final class PlanetMusicScreen extends Screen {
    private static final int LIST_W = 166;
    private static final int ROW_H = 22;

    private final Screen parent;
    private final List<Galaxy.Entry> knownWorlds;
    private final List<String> dimensions = new ArrayList<>();
    private String selectedDim;
    private String currentDim;
    private double scroll;

    private EditBox sourceBox;
    private Button saveBtn, clearBtn, togglePlayBtn;
    private VolumeSlider volumeSlider;

    public PlanetMusicScreen() {
        this(null, List.of());
    }

    public PlanetMusicScreen(Screen parent, List<Galaxy.Entry> knownWorlds) {
        super(Component.translatable("screen.pinnacleofpower.music"));
        this.parent = parent;
        this.knownWorlds = knownWorlds == null ? List.of() : knownWorlds;
        PlanetMusicConfig.ensureLoaded();
        collectDimensions();
    }

    private void collectDimensions() {
        dimensions.clear();
        var mc = Minecraft.getInstance();
        currentDim = mc.level != null ? mc.level.dimension().location().toString() : null;
        var seen = new LinkedHashSet<String>();
        if (currentDim != null) seen.add(currentDim);
        for (var e : knownWorlds) seen.add(e.world().dimension().toString());
        if (mc.getConnection() != null) {
            for (var key : mc.getConnection().levels()) seen.add(key.location().toString());
        }
        seen.addAll(PlanetMusicConfig.allTracks().keySet());
        dimensions.addAll(seen);
        if (selectedDim == null || !seen.contains(selectedDim)) {
            selectedDim = dimensions.isEmpty() ? null : dimensions.get(0);
        }
    }

    private static String displayName(String dimId) {
        ResourceLocation id = ResourceLocation.tryParse(dimId);
        if (id == null) return dimId;
        String plain = Arrays.stream(id.getPath().split("[_/]")).filter(s -> !s.isEmpty())
                .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                .reduce((a, b) -> a + " " + b).orElse(id.getPath());
        return Component.translatableWithFallback("planet." + id.getNamespace() + "." + id.getPath().replace('/', '.'), plain).getString();
    }

    @Override protected void init() {
        int panelX = Math.max(20, (width - 440) / 2);
        int panelW = Math.min(440, width - 40);
        int detailX = panelX + LIST_W + 14;
        int detailW = Math.max(140, panelX + panelW - detailX - 10);

        sourceBox = addRenderableWidget(new EditBox(font, detailX, 92, detailW, 20,
                Component.translatable("screen.pinnacleofpower.music.url_hint")));
        sourceBox.setMaxLength(512);
        sourceBox.setHint(Component.translatable("screen.pinnacleofpower.music.url_hint").withStyle(ChatFormatting.DARK_GRAY));

        int halfW = (detailW - 6) / 2;
        saveBtn = addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.music.save"), b -> saveSelected())
                .bounds(detailX, 118, halfW, 20).build(HoloButton::new));
        clearBtn = addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.music.clear"), b -> clearSelected())
                .bounds(detailX + halfW + 6, 118, detailW - halfW - 6, 20).build(HoloButton::new));

        togglePlayBtn = addRenderableWidget(Button.builder(toggleLabel(), b -> {
            if (PlanetMusicPlayer.isPlaying()) PlanetMusicPlayer.stop();
            else PlanetMusicPlayer.replay();
            b.setMessage(toggleLabel());
        }).bounds(detailX, 144, halfW, 20).build(HoloButton::new));

        volumeSlider = addRenderableWidget(new VolumeSlider(detailX + halfW + 6, 144, detailW - halfW - 6, 20,
                PlanetMusicConfig.volume()));

        addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.music.done"), b -> onClose())
                .bounds(detailX + detailW - 76, height - 34, 76, 20).build(HoloButton::new));

        syncSelection();
    }

    private Component toggleLabel() {
        return Component.translatable(PlanetMusicPlayer.isPlaying()
                ? "screen.pinnacleofpower.music.stop" : "screen.pinnacleofpower.music.replay");
    }

    private void syncSelection() {
        if (sourceBox == null) return;
        String current = selectedDim != null ? PlanetMusicConfig.getTrack(selectedDim) : null;
        sourceBox.setValue(current == null ? "" : current);
        sourceBox.moveCursorToEnd();
        boolean hasDim = selectedDim != null;
        saveBtn.active = hasDim;
        clearBtn.active = hasDim && current != null;
    }

    private void saveSelected() {
        if (selectedDim == null) return;
        String src = sourceBox.getValue().trim();
        PlanetMusicConfig.setTrack(selectedDim, src);
        PlanetMusicConfig.save();
        clearBtn.active = !src.isEmpty();
        if (selectedDim.equals(currentDim)) {
            PlanetMusicPlayer.replay();
        } else if (!src.isEmpty()) {
            YouTubeAudioFetcher.resolveAsync(src, null, null);
        }
    }

    private void clearSelected() {
        if (selectedDim == null) return;
        PlanetMusicConfig.removeTrack(selectedDim);
        PlanetMusicConfig.save();
        sourceBox.setValue("");
        clearBtn.active = false;
        if (selectedDim.equals(currentDim)) {
            PlanetMusicPlayer.reloadCurrent();
        }
    }

    @Override public void tick() {
        if (sourceBox != null) sourceBox.tick();
        if (togglePlayBtn != null) togglePlayBtn.setMessage(toggleLabel());
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fillGradient(0, 0, width, height, 0xE8040812, 0xF00A1322);

        int panelX = Math.max(20, (width - 440) / 2);
        int panelW = Math.min(440, width - 40);
        int panelTop = 18;
        int panelBottom = height - 18;
        g.fill(panelX, panelTop, panelX + panelW, panelBottom, 0xD80A1220);
        g.renderOutline(panelX, panelTop, panelW, panelBottom - panelTop, 0xAA62E6D3);

        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), panelX + 12, panelTop + 8, 0xFFE8FFFB);

        // Left planet list
        int listX = panelX + 8;
        int listTop = panelTop + 26;
        int listBottom = panelBottom - 10;
        g.fill(listX, listTop, listX + LIST_W, listBottom, 0x80050A14);
        g.renderOutline(listX, listTop, LIST_W, listBottom - listTop, 0x4462E6D3);

        int viewH = listBottom - listTop;
        int contentH = dimensions.size() * ROW_H;
        double maxScroll = Math.max(0, contentH - viewH);
        scroll = Mth.clamp(scroll, 0, maxScroll);

        g.enableScissor(listX + 1, listTop + 1, listX + LIST_W - 1, listBottom - 1);
        for (int i = 0; i < dimensions.size(); i++) {
            String dim = dimensions.get(i);
            int y = listTop + i * ROW_H - (int) scroll;
            if (y + ROW_H < listTop || y > listBottom) continue;
            boolean sel = dim.equals(selectedDim);
            boolean here = dim.equals(currentDim);
            boolean hasTrack = PlanetMusicConfig.getTrack(dim) != null;
            if (sel) {
                g.fill(listX + 2, y + 1, listX + LIST_W - 2, y + ROW_H - 1, 0x5562E6D3);
                g.renderOutline(listX + 2, y + 1, LIST_W - 4, ROW_H - 2, 0xFF62E6D3);
            } else if (mx >= listX && mx <= listX + LIST_W && my >= Math.max(listTop, y) && my <= Math.min(listBottom, y + ROW_H)) {
                g.fill(listX + 2, y + 1, listX + LIST_W - 2, y + ROW_H - 1, 0x26FFFFFF);
            }
            String prefix = (hasTrack ? "♪ " : "");
            String label = prefix + displayName(dim) + (here ? " (Here)" : "");
            String clipped = font.plainSubstrByWidth(label, LIST_W - 12);
            int col = here ? 0xFFFFD58A : hasTrack ? 0xFF8CE39A : 0xFFD5E4F5;
            g.drawString(font, clipped, listX + 6, y + 7, col);
        }
        g.disableScissor();

        // Right detail pane
        int detailX = panelX + LIST_W + 14;
        int detailW = Math.max(140, panelX + panelW - detailX - 10);
        if (selectedDim != null) {
            g.drawString(font, Component.literal(displayName(selectedDim)).withStyle(ChatFormatting.BOLD),
                    detailX, 46, 0xFFFFFFFF);
            g.drawString(font, font.plainSubstrByWidth(selectedDim, detailW), detailX, 58, 0xFF7FA6C4);
            g.drawString(font, Component.translatable("screen.pinnacleofpower.music.source_label"),
                    detailX, 78, 0xFFA2C4D8);

            String configured = PlanetMusicConfig.getTrack(selectedDim);
            String statusText;
            int statusColor;
            if (configured == null) {
                statusText = "No custom track assigned (vanilla music plays).";
                statusColor = 0xFF7C92A8;
            } else {
                String fetch = YouTubeAudioFetcher.status(configured);
                boolean live = selectedDim.equals(PlanetMusicPlayer.nowPlayingDimension());
                statusText = live ? "Now playing (" + fetch + ")" : "Status: " + fetch;
                statusColor = fetch.startsWith("Error") ? 0xFFFF7A62 : live ? 0xFF8CE39A : 0xFFFFD58A;
            }
            g.drawWordWrap(font, Component.literal(statusText), detailX, 174, detailW, statusColor);
            g.drawWordWrap(font, Component.translatable("screen.pinnacleofpower.music.help"),
                    detailX, 206, detailW, 0xFF6B8098);
        }

        super.render(g, mx, my, delta);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int panelX = Math.max(20, (width - 440) / 2);
        int listX = panelX + 8;
        int listTop = 44;
        int listBottom = height - 28;
        if (button == 0 && mx >= listX && mx <= listX + LIST_W && my >= listTop && my <= listBottom) {
            int idx = (int) ((my - listTop + scroll) / ROW_H);
            if (idx >= 0 && idx < dimensions.size()) {
                selectedDim = dimensions.get(idx);
                syncSelection();
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        int panelX = Math.max(20, (width - 440) / 2);
        if (mx >= panelX + 8 && mx <= panelX + 8 + LIST_W) {
            int viewH = Math.max(40, height - 72);
            double maxScroll = Math.max(0, dimensions.size() * ROW_H - viewH);
            scroll = Mth.clamp(scroll - delta * 18, 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return false; }

    private static final class VolumeSlider extends AbstractSliderButton {
        VolumeSlider(int x, int y, int w, int h, float initial) {
            super(x, y, w, h, Component.empty(), Mth.clamp(initial, 0f, 1f));
            updateMessage();
        }

        @Override protected void updateMessage() {
            setMessage(Component.translatable("screen.pinnacleofpower.music.volume", Math.round(value * 100)));
        }

        @Override protected void applyValue() {
            PlanetMusicConfig.setVolume((float) value);
            PlanetMusicConfig.save();
        }
    }
}

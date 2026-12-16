package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.*;

/**
 * Galaxy map. Star systems sit on a spiral and their worlds circle them. Drag to pan, scroll to zoom, click a world
 * to plot a course. Names and planet images come from whichever mod added the world.
 */
public final class GalaxyScreen extends Screen {
    private static final int PANEL = 152;

    private record Star(ResourceLocation id, float x, float y, int color, List<Galaxy.Entry> worlds) {}

    private final List<Galaxy.Entry> worlds;
    private final List<Star> stars = new ArrayList<>();
    private final Map<ResourceLocation, ResourceLocation> images = new HashMap<>();
    private Galaxy.Entry selected;
    private float panX, panY, zoom = 1.15f;
    private boolean dragged, panning;
    private Button launch;

    private final boolean carrier;
    public GalaxyScreen(List<Galaxy.Entry> worlds) { this(worlds,false); }
    GalaxyScreen(List<Galaxy.Entry> worlds,boolean carrier) {
        super(Component.translatable("screen.pinnacleofpower.galaxy"));
        this.carrier=carrier;
        this.worlds = worlds;
        var systems = new LinkedHashMap<ResourceLocation, List<Galaxy.Entry>>();
        worlds.stream().sorted(Comparator.comparing((Galaxy.Entry e) -> !e.world().dimension().equals(Galaxy.HOME))
                        .thenComparingInt(e -> e.world().tier()).thenComparing(e -> e.world().dimension()))
                .forEach(e -> systems.computeIfAbsent(e.world().system(), k -> new ArrayList<>()).add(e));
        int i = 0, n = systems.size();
        float ring = n == 1 ? 0 : Math.max(125, n * 36);
        for (var system : systems.entrySet()) {
            double angle = 2.5 + i++ * Math.PI * 2 / n;
            int hue = Math.floorMod(system.getKey().hashCode(), 5);
            stars.add(new Star(system.getKey(), (float) Math.cos(angle) * ring, (float) Math.sin(angle) * ring * .72f,
                    new int[]{0xFFD98A, 0xFFB27A, 0xA8D8FF, 0xFFF2CF, 0xFF9A86}[hue], system.getValue()));
        }
        for (var star : stars) for (var e : star.worlds) if (e.here()) { panX = -star.x; panY = -star.y; }
        for (var e : worlds) images.put(e.world().dimension(), image(e.world().dimension()));
    }

    /** Planet images already shipped by the mod that owns the world, or null for a drawn disc. */
    static ResourceLocation image(ResourceLocation id) {
        var resources = Minecraft.getInstance().getResourceManager();
        var options = id.equals(Galaxy.HOME) ? List.of(new ResourceLocation("ad_astra", "textures/environment/earth.png"))
                : List.of(new ResourceLocation(id.getNamespace(), "textures/environment/" + id.getPath() + ".png"),
                new ResourceLocation(id.getNamespace(), "textures/sky/" + id.getPath() + ".png"));
        for (var option : options) if (resources.getResource(option).isPresent()) return option;
        return null;
    }

    private static Component name(String kind, ResourceLocation id) {
        String plain = Arrays.stream(id.getPath().split("[_/]")).filter(s -> !s.isEmpty())
                .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1)).reduce((a, b) -> a + " " + b).orElse(id.getPath());
        return Component.translatableWithFallback(kind + "." + id.getNamespace() + "." + id.getPath().replace('/', '.'), plain);
    }

    /** Preselects a world, as a click would. */
    public void select(ResourceLocation id) {
        for (var e : worlds) if (e.world().dimension().equals(id)) selected = e;
    }

    @Override protected void init() {
        if(!carrier) addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.board"), b -> {
            SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.BOARD));
            onClose();
        }).bounds(8,height-40,Math.min(view()-16,115),19).build());
        int x = width - PANEL + 10;
        launch = addRenderableWidget(Button.builder(carrier?Component.literal("Jump to orbit"):Component.translatable("screen.pinnacleofpower.launch"), b -> {
            if (selected == null) return;
            SpaceClient.send(new ConsoleAction(carrier?ConsoleAction.Kind.JUMP:ConsoleAction.Kind.LAUNCH, selected.world().dimension(), 0));
            onClose();
        }).bounds(x, height - 54, PANEL - 20, 20).build());
        if(!carrier) addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.exchange"),
                b -> SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.EXCHANGE))).bounds(x, height - 30, PANEL - 20, 20).build());
    }

    private int view() { return width - PANEL; }
    private float sx(float x) { return view() / 2f + (x + panX) * zoom; }
    private float sy(float y) { return height / 2f + (y + panY) * zoom; }
    private float orbit(int i) { return 18 + i * 10.5f; }
    private float size(Galaxy.Entry e) { return Mth.clamp((4.2f + e.world().gravity() * .18f) * zoom, 3.5f, 16); }

    private float[] place(Star star, int i, float time) {
        // Golden-angle spacing and one shared speed keep neighbours from ever lining up.
        double a = star.id.hashCode() % 360 + i * 2.39996 + time * .0012;
        return new float[]{sx(star.x + (float) Math.cos(a) * orbit(i)), sy(star.y + (float) Math.sin(a) * orbit(i) * .62f)};
    }

    private static float time(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() % 1_000_000 + partial;
    }

    private Galaxy.Entry at(double mx, double my, float partial) {
        if (mx >= view()) return null;
        for (var star : stars) for (int i = 0; i < star.worlds.size(); i++) {
            var p = place(star, i, time(partial));
            float r = size(star.worlds.get(i)) + 3;
            if (Math.abs(mx - p[0]) <= r && Math.abs(my - p[1]) <= r) return star.worlds.get(i);
        }
        return null;
    }

    @Override public void tick() {
        if (minecraft.player == null || !carrier && !(minecraft.player.getVehicle() instanceof Starship)) onClose();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        // Screens receive the real-time frame delta. Orbits need the tick fraction.
        float partial = minecraft.getFrameTime(), time = time(partial);
        g.fillGradient(0, 0, width, height, 0xFF05070F, 0xFF0B0F1E);
        g.enableScissor(0, 0, view(), height);
        backdrop(g, time);
        float[] from = null, to = null;
        for (var star : stars) for (int i = 0; i < star.worlds.size(); i++) {
            if (star.worlds.get(i).here()) from = place(star, i, time);
            if (star.worlds.get(i) == selected && !selected.here()) to = place(star, i, time);
        }
        if (from != null && to != null) route(g, from, to, time);
        var hovered = at(mx, my, partial);
        for (var star : stars) system(g, star, time, hovered);
        g.disableScissor();
        g.drawString(font, carrier?Component.literal("VENATOR   /   HYPERSPACE"):title, 8, 8, 0xFFE8FFFB);
        g.drawString(font, Component.translatable("screen.pinnacleofpower.galaxy.hint"), 8, height - 14, 0xFF63758A);
        panel(g);
        super.render(g, mx, my, delta);
    }

    private void backdrop(GuiGraphics g, float time) {
        for (int i = 0; i < 170; i++) {
            int x = (int) (Mth.frac(i * .754877f) * view()), y = (int) (Mth.frac(i * .569840f) * height);
            int a = 70 + (int) (60 * Mth.sin(time * .04f + i));
            g.fill(x, y, x + 1, y + 1, a << 24 | (i % 7 == 0 ? 0xFFD9A8 : 0xBBD4FF));
        }
        // Two spiral arms that pan and zoom with the map.
        for (int i = 0; i < 520; i++) {
            float t = i / 520f, spread = Mth.frac(i * .6180339f) - .5f, r = 20 + t * 330;
            double a = t * 7.5 + (i % 2) * Math.PI + spread * .55;
            int x = (int) sx((float) Math.cos(a) * r), y = (int) sy((float) Math.sin(a) * r * .72f + spread * 18);
            int dot = i % 9 == 0 && zoom > .8f ? 2 : 1;
            g.fill(x, y, x + dot, y + dot, (int) (75 * (1 - t * .7f)) << 24 | (i % 3 == 0 ? 0xC79BFF : 0x7FA8FF));
        }
    }

    private void route(GuiGraphics g, float[] a, float[] b, float time) {
        int n = Math.max(4, (int) (Mth.length(b[0] - a[0], b[1] - a[1]) / 5));
        for (int i = 0; i < n; i++) {
            float t = (i + Mth.frac(time * .06f)) / n;
            int x = (int) Mth.lerp(t, a[0], b[0]), y = (int) Mth.lerp(t, a[1], b[1]);
            g.fill(x, y, x + 2, y + 1, 0xFF62E6D3);
        }
    }

    private void system(GuiGraphics g, Star star, float time, Galaxy.Entry hovered) {
        float cx = sx(star.x), cy = sy(star.y);
        for (int i = 0; i < star.worlds.size(); i++) {
            int dots = Math.min(140, (int) (30 + orbit(i) * zoom));
            for (int d = 0; d < dots; d++) {
                double a = d * Math.PI * 2 / dots;
                int x = (int) (cx + Math.cos(a) * orbit(i) * zoom), y = (int) (cy + Math.sin(a) * orbit(i) * zoom * .62);
                g.fill(x, y, x + 1, y + 1, 0x38A9C8E8);
            }
        }
        float sun = Mth.clamp(7 * zoom, 4, 17);
        for (int glow = 4; glow > 0; glow--) disc(g, cx, cy, sun + glow * 2.2f, 0x16 << 24 | star.color, false);
        disc(g, cx, cy, sun, 0xFF000000 | star.color, true);
        for (int i = 0; i < star.worlds.size(); i++) {
            var e = star.worlds.get(i);
            var p = place(star, i, time);
            float r = size(e);
            var image = images.get(e.world().dimension());
            if (image != null) g.blit(image, (int) (p[0] - r), (int) (p[1] - r), (int) (r * 2), (int) (r * 2), 0, 0, 1, 1, 1, 1);
            else disc(g, p[0], p[1], r, 0xFF000000 | tint(e), true);
            if (e.here() || e == selected || e == hovered) {
                int x = (int) (p[0] - r) - 3, y = (int) (p[1] - r) - 3, s = (int) (r * 2) + 6;
                g.renderOutline(x, y, s, s, e.here() ? 0xFFFFD58A : e == selected ? 0xFF62E6D3 : 0xA0FFFFFF);
            }
            if (zoom > .95f || e == hovered || e == selected)
                label(g, name("planet", e.world().dimension()), p[0], p[1] + r + 4, e.here() ? 0xFFFFD58A : 0xFFD5E4F5);
        }
        label(g, name("solar_system", star.id), cx, cy - Math.max(orbit(star.worlds.size()) * zoom * .62f, sun + 8) - 12, 0xFF000000 | star.color);
    }

    private void label(GuiGraphics g, Component text, float x, float y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(.75f, .75f, 1);
        g.drawCenteredString(font, text, 0, 0, color);
        g.pose().popPose();
    }

    private static int tint(Galaxy.Entry e) {
        int t = e.world().temperature();
        return t > 80 ? 0xD9743C : t < -40 ? 0x9CC4DE : e.world().oxygen() ? 0x5FA873 : 0xB09A80;
    }

    private static void disc(GuiGraphics g, float cx, float cy, float r, int color, boolean shade) {
        int n = Mth.ceil(r);
        for (int y = -n; y < n; y++) {
            int half = (int) Math.sqrt(Math.max(0, r * r - (y + .5f) * (y + .5f)));
            if (half == 0) continue;
            g.fill((int) cx - half, (int) cy + y, (int) cx + half, (int) cy + y + 1, color);
            if (shade) g.fill((int) cx + half / 3, (int) cy + y, (int) cx + half, (int) cy + y + 1, 0x30000000);
        }
    }

    private void panel(GuiGraphics g) {
        int x = view(), left = x + 10, right = width - 10, y = 12;
        g.fill(x, 0, width, height, 0xE60A121D);
        g.fill(x, 0, x + 1, height, 0xFF62E6D3);
        g.drawString(font, SpaceClient.credits(SpaceClient.balance()), left, y, 0xFFFFD58A);
        y += 18;
        boolean pilot = carrier || minecraft.player.getVehicle() instanceof Starship ship && ship.getControllingPassenger() == minecraft.player;
        launch.active = pilot && selected != null && !selected.here() && selected.fare() <= SpaceClient.balance();
        if (selected == null) {
            g.drawWordWrap(font, Component.translatable(worlds.size() < 2 ? "screen.pinnacleofpower.galaxy.empty"
                    : "screen.pinnacleofpower.galaxy.pick"), left, y, PANEL - 20, 0xFF93A8BC);
            return;
        }
        var w = selected.world();
        g.drawString(font, name("planet", w.dimension()).copy().withStyle(ChatFormatting.BOLD), left, y, 0xFFFFFFFF);
        g.drawString(font, name("solar_system", w.system()), left, y + 11, 0xFF8FB7B4);
        y += 28;
        y = row(g, "gravity", String.format("%.2f g", w.gravity() / 9.807f), left, right, y, 0xFFDDF7F3);
        y = row(g, "temperature", w.temperature() + " °C", left, right, y, Math.abs(w.temperature()) > 50 ? 0xFFFF9B72 : 0xFFDDF7F3);
        y = row(g, "air", Component.translatable("screen.pinnacleofpower.air." + (w.oxygen() ? "yes" : "no")).getString(),
                left, right, y, w.oxygen() ? 0xFF8CE39A : 0xFFFF9B72);
        y = row(g, "fare", selected.fare() == 0 ? Component.translatable("screen.pinnacleofpower.free").getString()
                : SpaceClient.credits(selected.fare()).getString(), left, right, y, selected.fare() > SpaceClient.balance() ? 0xFFFF7A62 : 0xFFFFD58A);
        if (selected.reward() > 0) y = row(g, "reward", "+" + SpaceClient.credits(selected.reward()).getString(), left, right, y, 0xFF8CE39A);
        y += 6;
        String note = selected.here() ? "here" : !pilot ? "copilot" : selected.fare() > SpaceClient.balance() ? "poor"
                : !w.oxygen() || Math.abs(w.temperature()) > 50 ? "suit" : "ready";
        g.drawWordWrap(font, Component.translatable("screen.pinnacleofpower.note." + note), left, y, PANEL - 20, 0xFF93A8BC);
    }

    private int row(GuiGraphics g, String key, String value, int left, int right, int y, int color) {
        g.drawString(font, Component.translatable("screen.pinnacleofpower.row." + key), left, y, 0xFF6F879C);
        g.drawString(font, value, right - font.width(value), y, color);
        return y + 12;
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        dragged = false;
        if (super.mouseClicked(mx, my, button)) return true;
        panning = mx < view();
        return panning;
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && panning && !dragged) {
            var hit = at(mx, my, minecraft.getFrameTime());
            if (hit != null) selected = hit;
        }
        panning = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!panning) return super.mouseDragged(mx, my, button, dx, dy);
        if (Math.abs(dx) + Math.abs(dy) > .5) dragged = true;
        panX = Mth.clamp(panX + (float) dx / zoom, -420, 420);
        panY = Mth.clamp(panY + (float) dy / zoom, -420, 420);
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        float before = zoom;
        zoom = Mth.clamp(zoom * (delta > 0 ? 1.18f : 1 / 1.18f), .4f, 3.2f);
        // Keep the point under the cursor still.
        float ox = (float) mx - view() / 2f, oy = (float) my - height / 2f;
        panX += ox / zoom - ox / before;
        panY += oy / zoom - oy / before;
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (SpaceClient.MAP.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}

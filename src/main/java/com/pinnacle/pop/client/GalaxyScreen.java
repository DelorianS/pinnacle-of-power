package com.pinnacle.pop.client;

import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.trials.TrialGenerator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.client.music.PlanetMusicScreen;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsoleAction;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.*;

/**
 * Galactic astrogation chart. Star systems sit along the spiral arms of the galaxy — with our own Solar System
 * charted in the Orion Spur — and worlds orbit their parent stars. Drag to pan, scroll to zoom, click a star
 * to focus its system, or click a world to plot a jump course.
 */
public final class GalaxyScreen extends Screen {
    private static final int PANEL = 166;
    private static final float DISC_ASPECT = 0.72f;
    private static final float GALAXY_RX = 480f;
    private static final float GALAXY_RY = GALAXY_RX * DISC_ASPECT;
    private static final ResourceLocation GALAXY_TEX = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/environment/galaxy_map.png");

    private static final ResourceLocation SYS_CORE = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "core_worlds");
    private static final ResourceLocation SYS_MID_RIM = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "mid_rim");
    private static final ResourceLocation SYS_OUTER_RIM = ResourceLocation.fromNamespaceAndPath("swplanets", "outer_rims");
    private static final ResourceLocation SYS_SOL = ResourceLocation.fromNamespaceAndPath("ad_astra", "solar_system");
    private static final ResourceLocation SYS_PROXIMA = ResourceLocation.fromNamespaceAndPath("ad_astra", "proxima_centauri");

    private record Star(ResourceLocation id, float x, float y, int color, String region, List<Galaxy.Entry> worlds) {
        boolean hasHere() {
            for (var e : worlds) if (current(e)) return true;
            return false;
        }
        boolean isSol() {
            if (id.equals(SYS_SOL)) return true;
            for (var e : worlds) if (e.world().dimension().equals(Galaxy.HOME)) return true;
            return false;
        }
    }

    private record Curated(float x, float y, int color, String region) {}

    private static final Map<ResourceLocation, Curated> CURATED = Map.of(
            SYS_CORE, new Curated(42f, -22f, 0xFFF4D4, "core_worlds"),
            SYS_MID_RIM, new Curated(156f, 94f, 0xFFE494, "mid_rim"),
            Yavin.SYSTEM, new Curated(191f, -144f, 0xFF7854, "outer_rim"),
            SYS_OUTER_RIM, new Curated(278f, -24f, 0xFFB06E, "outer_rim"),
            SYS_SOL, new Curated(-236f, 78f, 0xFFE88C, "orion_spur"),
            SYS_PROXIMA, new Curated(-318f, -36f, 0xFF9266, "orion_spur")
    );

    private static final Map<String, Integer> SOL_ORDER = Map.of(
            "mercury", 0,
            "venus", 1,
            "overworld", 2,
            "moon", 3,
            "mars", 4
    );

    private static final float[] REGION_RADII = {105f, 215f, 325f, 430f};

    private final List<Galaxy.Entry> worlds;
    private final List<Star> stars = new ArrayList<>();
    private final Map<ResourceLocation, Star> starBySystem = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> images = new HashMap<>();
    private final List<int[]> lanes = new ArrayList<>();

    private Galaxy.Entry selected;
    private float panX, panY, zoom = 0.64f;
    private float targetPanX, targetPanY, targetZoom;
    private boolean gliding;
    private boolean dragged, panning;
    private Button launch, orbitButton;
    private final Map<Button, Galaxy.Entry> shortcuts = new LinkedHashMap<>();

    private final boolean carrier;
    public GalaxyScreen(List<Galaxy.Entry> worlds) { this(worlds,false); }
    GalaxyScreen(List<Galaxy.Entry> worlds,boolean carrier) {
        super(Component.translatable("screen.pinnacleofpower.galaxy"));
        this.carrier=carrier;
        this.worlds = worlds;

        var systems = new LinkedHashMap<ResourceLocation, List<Galaxy.Entry>>();
        worlds.stream()
                .sorted(Comparator.comparing((Galaxy.Entry e) -> !e.world().dimension().equals(Galaxy.HOME))
                        .thenComparingInt(GalaxyScreen::planetOrder)
                        .thenComparingInt(e -> e.world().tier())
                        .thenComparing(e -> e.world().dimension()))
                .forEach(e -> systems.computeIfAbsent(e.world().system(), k -> new ArrayList<>()).add(e));

        int fallbackIndex = 0;
        for (var entry : systems.entrySet()) {
            var sysId = entry.getKey();
            var list = entry.getValue();
            if (sysId.equals(SYS_SOL)) {
                list.sort(Comparator.comparingInt(GalaxyScreen::planetOrder)
                        .thenComparing(e -> e.world().dimension()));
            }
            Star star = placeStar(sysId, list, fallbackIndex);
            if (!CURATED.containsKey(sysId)) fallbackIndex++;
            stars.add(star);
            starBySystem.put(sysId, star);
        }

        buildHyperlanes();

        // Start framed on a sweeping overview of the spiral galaxy gently biased toward the current star
        Star hereStar = null;
        for (var star : stars) if (star.hasHere()) hereStar = star;
        if (hereStar != null) {
            panX = -hereStar.x * 0.28f;
            panY = -hereStar.y * 0.28f;
        }
        zoom = stars.size() <= 1 ? 1.15f : 0.64f;
        targetPanX = panX;
        targetPanY = panY;
        targetZoom = zoom;

        for (var e : worlds) images.put(e.world().dimension(), image(e.world().dimension()));
    }

    private static boolean current(Galaxy.Entry entry) {
        if (entry.here()) return true;
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().location().equals(TrialGenerator.ORBITS.get(entry.world().dimension()));
    }

    private static int planetOrder(Galaxy.Entry e) {
        return SOL_ORDER.getOrDefault(e.world().dimension().getPath(), 20);
    }

    private Star placeStar(ResourceLocation id, List<Galaxy.Entry> list, int fallbackIndex) {
        var preset = CURATED.get(id);
        if (preset != null) {
            return new Star(id, preset.x, preset.y, preset.color, preset.region, list);
        }
        int hash = Math.abs(id.hashCode());
        int[] palette = {0xFFD98A, 0xFFB27A, 0xA8D8FF, 0xFFF2CF, 0xFF9A86};
        int color = palette[hash % palette.length];
        for (int attempt = 0; attempt < 24; attempt++) {
            int arm = (fallbackIndex + attempt) % 4;
            float t = 0.42f + 0.46f * Mth.frac((hash * 0.000173f) + attempt * 0.21f);
            float r = 165f + t * 210f;
            double angle = arm * (Math.PI * 0.5) + 0.65 + t * 1.95;
            float x = (float) (Math.cos(angle) * r);
            float y = (float) (Math.sin(angle) * r * DISC_ASPECT);
            if (!collides(x, y, 92f)) {
                return new Star(id, x, y, color, regionFor(x, y), list);
            }
        }
        double a = 1.1 + fallbackIndex * 2.39996;
        float x = (float) Math.cos(a) * 290f;
        float y = (float) Math.sin(a) * 290f * DISC_ASPECT;
        return new Star(id, x, y, color, regionFor(x, y), list);
    }

    private boolean collides(float x, float y, float minDist) {
        float minSq = minDist * minDist;
        for (var s : stars) {
            float dx = s.x - x, dy = s.y - y;
            if (dx * dx + dy * dy < minSq) return true;
        }
        return false;
    }

    private static String regionFor(float x, float y) {
        float r = (float) Math.hypot(x, y / DISC_ASPECT);
        if (r < 110f) return "core_worlds";
        if (r < 220f) return "mid_rim";
        if (r < 335f) return "outer_rim";
        return "frontier";
    }

    private void buildHyperlanes() {
        connectIfPresent(SYS_CORE, SYS_MID_RIM);
        connectIfPresent(SYS_MID_RIM, SYS_OUTER_RIM);
        connectIfPresent(SYS_OUTER_RIM, Yavin.SYSTEM);
        connectIfPresent(SYS_CORE, Yavin.SYSTEM);
        connectIfPresent(SYS_CORE, SYS_SOL);
        connectIfPresent(SYS_SOL, SYS_PROXIMA);
        // Connect any extra expansion systems to their nearest charted neighbor
        for (int i = 0; i < stars.size(); i++) {
            var s = stars.get(i);
            if (CURATED.containsKey(s.id)) continue;
            int best = -1;
            float bestD = Float.MAX_VALUE;
            for (int j = 0; j < stars.size(); j++) {
                if (i == j) continue;
                var o = stars.get(j);
                float d = (o.x - s.x) * (o.x - s.x) + (o.y - s.y) * (o.y - s.y);
                if (d < bestD) { bestD = d; best = j; }
            }
            if (best >= 0) lanes.add(new int[]{i, best});
        }
    }

    private void connectIfPresent(ResourceLocation a, ResourceLocation b) {
        int ia = indexOfSystem(a), ib = indexOfSystem(b);
        if (ia >= 0 && ib >= 0) lanes.add(new int[]{ia, ib});
    }

    private int indexOfSystem(ResourceLocation id) {
        for (int i = 0; i < stars.size(); i++) if (stars.get(i).id.equals(id)) return i;
        return -1;
    }

    /** Planet images already shipped by the mod that owns the world, or null for a drawn disc. */
    static ResourceLocation image(ResourceLocation id) {
        var resources = Minecraft.getInstance().getResourceManager();
        var options = id.equals(Galaxy.HOME) ? List.of(ResourceLocation.fromNamespaceAndPath("ad_astra", "textures/environment/earth.png"))
                : List.of(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/environment/" + id.getPath() + ".png"),
                ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/sky/" + id.getPath() + ".png"));
        for (var option : options) if (resources.getResource(option).isPresent()) return option;
        return null;
    }

    static Component name(String kind, ResourceLocation id) {
        String plain = Arrays.stream(id.getPath().split("[_/]")).filter(s -> !s.isEmpty())
                .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1)).reduce((a, b) -> a + " " + b).orElse(id.getPath());
        return Component.translatableWithFallback(kind + "." + id.getNamespace() + "." + id.getPath().replace('/', '.'), plain);
    }

    private static Component regionName(String key) {
        return Component.translatable("screen.pinnacleofpower.region." + key);
    }

    /** Preselects a world, as a click would. */
    public void select(ResourceLocation id) {
        for (var e : worlds) if (e.world().dimension().equals(id)) {
            selected = e;
            var star = starBySystem.get(e.world().system());
            focusOn(star.x, star.y, 1.95f);
            return;
        }
    }

    private void focusOn(float x, float y, float z) {
        targetPanX = Mth.clamp(-x, -460f, 460f);
        targetPanY = Mth.clamp(-y, -380f, 380f);
        targetZoom = Mth.clamp(z, 0.42f, 3.0f);
        gliding = true;
    }

    @Override protected void init() {
        int btnY = height - 40;
        int avail = Math.max(80, view() - 16);
        int bx = 8;
        if (!carrier) {
            int boardW = Math.min(avail, QuestClient.sith() ? 103 : 84);
            var board = addRenderableWidget(Button.builder(QuestClient.sith() ? Component.literal("Board Providence") : Component.translatable("screen.pinnacleofpower.board"), b -> {
                SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.BOARD));
                onClose();
            }).bounds(bx, btnY, boardW, 19).build(HoloButton::new));
            int ships = QuestClient.venators();
            board.setTooltip(Tooltip.create(Component.literal(QuestClient.sith() ? "Sith Lord • Three Providence dreadnaughts. Use G at the helm to issue orders." : switch (ships) {
                case 1 -> "Republic Army General • One Venator. Complete the vigil on Ilum for fleet command.";
                case 3 -> "Jedi Master • Three Venators. Use G at the helm to issue orders.";
                default -> "Take the Sith oath on Moraband or earn a Jedi commission by saving Kamino.";
            })));
            bx += boardW + 4;
        }
        if (bx + 52 <= view() - 8) {
            addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.galaxy.overview"), b -> {
                focusOn(0f, 0f, 0.56f);
            }).bounds(bx, btnY, 52, 19).build(HoloButton::new));
            bx += 56;
        }
        if (bx + 40 <= view() - 8) {
            addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.galaxy.sol"), b -> {
                Star sol = null;
                for (var s : stars) if (s.isSol()) { sol = s; break; }
                if (sol != null) {
                    focusOn(sol.x, sol.y, 1.24f);
                    for (var e : sol.worlds) if (e.world().dimension().equals(Galaxy.HOME)) { selected = e; break; }
                }
            }).bounds(bx, btnY, 40, 19).build(HoloButton::new));
            bx += 44;
        }
        if (bx + 52 <= view() - 8) {
            addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.music.button"), b -> {
                Minecraft.getInstance().setScreen(new PlanetMusicScreen(this, worlds));
            }).bounds(bx, btnY, 52, 19).build(HoloButton::new));
        }

        int x = width - PANEL + 10;
        shortcuts.clear();
        for (var entry : worlds) {
            var id = entry.world().dimension();
            if (!TrialGenerator.ORBITS.containsKey(id)) continue;
            int top = 78 + Mth.clamp((height-159)/3, 24, 32) * shortcuts.size();
            Button pin = addRenderableWidget(Button.builder(name("planet", id), b -> select(id))
                    .bounds(x + 30, top, PANEL - 50, 20).build(HoloButton::new));
            shortcuts.put(pin, entry);
        }
        launch = addRenderableWidget(Button.builder(carrier?Component.literal("Jump to orbit"):Component.translatable("screen.pinnacleofpower.launch"), b -> {
            if (selected == null) return;
            SpaceClient.send(new ConsoleAction(carrier?ConsoleAction.Kind.JUMP:ConsoleAction.Kind.LAUNCH, selected.world().dimension(), 0));
            onClose();
        }).bounds(x, height - 54, PANEL - 20, 20).build(HoloButton::new));
        orbitButton = addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.orbit"), b -> {
            if (selected == null) return;
            var target = TrialGenerator.ORBITS.get(selected.world().dimension());
            if (target == null) return;
            SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.LAUNCH, target, 0));
            onClose();
        }).bounds(x + 75, height - 54, PANEL - 95, 20).build(HoloButton::new));
        orbitButton.visible = false;
        if(!carrier) addRenderableWidget(Button.builder(Component.translatable("screen.pinnacleofpower.exchange"),
                b -> SpaceClient.send(new ConsoleAction(ConsoleAction.Kind.EXCHANGE))).bounds(x, height - 30, PANEL - 20, 20).build(HoloButton::new));
    }

    private int view() { return width - PANEL; }
    private float sx(float x) { return view() / 2f + (x + panX) * zoom; }
    private float sy(float y) { return height / 2f + (y + panY) * zoom; }
    private float orbit(int i) { return 18f + i * 10.5f; }
    private float size(Galaxy.Entry e) { return Mth.clamp((4.3f + e.world().gravity() * 0.18f) * zoom, 3.6f, 16.5f); }

    private float[] place(Star star, int i, float time) {
        double a = star.id.hashCode() % 360 + i * 2.39996 + time * 0.0012;
        return new float[]{sx(star.x + (float) Math.cos(a) * orbit(i)), sy(star.y + (float) Math.sin(a) * orbit(i) * 0.62f)};
    }

    private static float time(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() % 1_000_000 + partial;
    }

    private Galaxy.Entry planetAt(double mx, double my, float partial) {
        if (mx >= view()) return null;
        float t = time(partial);
        for (var star : stars) {
            for (int i = 0; i < star.worlds.size(); i++) {
                var p = place(star, i, t);
                float r = size(star.worlds.get(i)) + 3.5f;
                if (Math.abs(mx - p[0]) <= r && Math.abs(my - p[1]) <= r) return star.worlds.get(i);
            }
        }
        return null;
    }

    private Star starAt(double mx, double my) {
        if (mx >= view()) return null;
        for (var star : stars) {
            float cx = sx(star.x), cy = sy(star.y);
            float r = Math.max(12f, Mth.clamp(7.5f * zoom, 5f, 17f) + 6f);
            if ((mx - cx) * (mx - cx) + (my - cy) * (my - cy) <= r * r) return star;
        }
        return null;
    }

    @Override public void tick() {
        if (minecraft.player == null || !carrier && !(minecraft.player.getVehicle() instanceof Starship)) onClose();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        if (gliding) {
            float f = Mth.clamp(delta * 0.24f, 0.04f, 0.35f);
            panX = Mth.lerp(f, panX, targetPanX);
            panY = Mth.lerp(f, panY, targetPanY);
            zoom = Mth.lerp(f, zoom, targetZoom);
            if (Math.abs(panX - targetPanX) < 0.3f && Math.abs(panY - targetPanY) < 0.3f && Math.abs(zoom - targetZoom) < 0.005f) {
                panX = targetPanX;
                panY = targetPanY;
                zoom = targetZoom;
                gliding = false;
            }
        }

        float partial = minecraft.getFrameTime(), time = time(partial);
        g.fillGradient(0, 0, width, height, 0xFF03050C, 0xFF080D1B);

        g.enableScissor(0, 0, view(), height);
        backdrop(g, time);
        galacticGrid(g);
        hyperlanes(g, time);

        float[] from = null, to = null;
        for (var star : stars) {
            for (int i = 0; i < star.worlds.size(); i++) {
                if (current(star.worlds.get(i))) from = place(star, i, time);
                if (star.worlds.get(i) == selected && !current(selected)) to = place(star, i, time);
            }
        }
        if (from != null && to != null) route(g, from, to, time);

        var hoveredPlanet = planetAt(mx, my, partial);
        var hoveredStar = hoveredPlanet == null ? starAt(mx, my) : null;
        for (var star : stars) system(g, star, time, hoveredPlanet, hoveredStar);

        g.disableScissor();

        // Top-left header badge
        g.drawString(font, (carrier?Component.literal(DeckView.designation()+"   /   HYPERSPACE"):title.copy()).withStyle(ChatFormatting.BOLD), 8, 8, 0xFFE8FFFB);
        g.drawString(font, Component.translatable("screen.pinnacleofpower.galaxy.hint"), 8, height - 14, 0xFF6B8098);

        panel(g);
        super.render(g, mx, my, delta);
    }

    private void backdrop(GuiGraphics g, float time) {
        // Parallax deep-field stars
        int vw = view();
        for (int i = 0; i < 210; i++) {
            float parallax = (i % 3 == 0) ? 0.05f : 0.02f;
            int x = Math.floorMod((int) (Mth.frac(i * 0.754877f) * vw + panX * parallax), Math.max(1, vw));
            int y = Math.floorMod((int) (Mth.frac(i * 0.569840f) * height + panY * parallax), Math.max(1, height));
            int a = 55 + (int) (55 * Mth.sin(time * 0.035f + i * 1.7f));
            int col = i % 9 == 0 ? 0xFFE3B8 : i % 4 == 0 ? 0x9EC8FF : 0xCCD8EE;
            g.fill(x, y, x + 1, y + 1, a << 24 | col);
        }

        // High-resolution 4-arm barred spiral galaxy texture
        int gx0 = Math.round(sx(-GALAXY_RX));
        int gy0 = Math.round(sy(-GALAXY_RY));
        int gw = Math.max(1, Math.round(sx(GALAXY_RX)) - gx0);
        int gh = Math.max(1, Math.round(sy(GALAXY_RY)) - gy0);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1f, 1f, 1f, 0.94f);
        g.blit(GALAXY_TEX, gx0, gy0, gw, gh, 0f, 0f, 1024, 1024, 1024, 1024);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    private void galacticGrid(GuiGraphics g) {
        float cx = sx(0f), cy = sy(0f);

        // Subtle radial sector lines (every 30 degrees) from inner rim outward
        for (int k = 0; k < 12; k++) {
            double ang = k * Math.PI / 6.0;
            float cos = (float) Math.cos(ang), sin = (float) Math.sin(ang);
            int steps = 28;
            for (int s = 0; s < steps; s++) {
                float r = Mth.lerp(s / (float) steps, 105f, 430f);
                int x = (int) (cx + cos * r * zoom);
                int y = (int) (cy + sin * r * DISC_ASPECT * zoom);
                g.fill(x, y, x + 1, y + 1, 0x1680B8E8);
            }
        }

        // Concentric galactic region ellipses
        for (int idx = 0; idx < REGION_RADII.length; idx++) {
            float rad = REGION_RADII[idx];
            int dots = Mth.clamp((int) (rad * zoom * 0.95f), 72, 260);
            int color = idx == 0 ? 0x36F4D794 : idx == 1 ? 0x2A8AD8F5 : 0x2079A8D8;
            for (int d = 0; d < dots; d++) {
                double a = d * Math.PI * 2.0 / dots;
                int x = (int) (cx + Math.cos(a) * rad * zoom);
                int y = (int) (cy + Math.sin(a) * rad * DISC_ASPECT * zoom);
                g.fill(x, y, x + 1, y + 1, color);
            }
        }

        // Galactic region labels (visible at overview and mid-zoom)
        if (zoom < 1.55f) {
            regionCaption(g, "core_worlds", 0f, -66f, 0x9AEAD59B);
            regionCaption(g, "mid_rim", 162f, -112f, 0x809CD2F2);
            regionCaption(g, "outer_rim", 272f, 118f, 0x7A90BFE6);
            regionCaption(g, "orion_spur", -255f, 148f, 0x9AF5D88E);
        }
    }

    private void regionCaption(GuiGraphics g, String key, float gx, float gy, int color) {
        g.pose().pushPose();
        g.pose().translate(sx(gx), sy(gy), 0);
        float scale = Mth.clamp(0.68f + zoom * 0.12f, 0.65f, 0.85f);
        g.pose().scale(scale, scale, 1f);
        g.drawCenteredString(font, regionName(key).getString().toUpperCase(Locale.ROOT), 0, 0, color);
        g.pose().popPose();
    }

    private void hyperlanes(GuiGraphics g, float time) {
        for (int[] edge : lanes) {
            Star a = stars.get(edge[0]), b = stars.get(edge[1]);
            float ax = sx(a.x), ay = sy(a.y), bx = sx(b.x), by = sy(b.y);
            float dist = (float) Mth.length(bx - ax, by - ay);
            int steps = Mth.clamp((int) (dist / 4.5f), 8, 120);
            // Subtle curved control point pulled gently around the galactic center
            float mx = (ax + bx) * 0.5f, my = (ay + by) * 0.5f;
            float cx = sx(0f), cy = sy(0f);
            float qx = mx + (mx - cx) * 0.08f;
            float qy = my + (my - cy) * 0.08f;
            for (int i = 2; i < steps - 1; i++) {
                float t = i / (float) steps;
                float u = 1f - t;
                int px = (int) (u * u * ax + 2 * u * t * qx + t * t * bx);
                int py = (int) (u * u * ay + 2 * u * t * qy + t * t * by);
                int pulse = (i + (int) (time * 0.15f)) % 14 == 0 ? 0x58A8F0FF : 0x2E74BCE0;
                g.fill(px, py, px + 1, py + 1, pulse);
            }
        }
    }

    private void route(GuiGraphics g, float[] a, float[] b, float time) {
        float dist = (float) Mth.length(b[0] - a[0], b[1] - a[1]);
        int n = Math.max(6, (int) (dist / 5f));
        for (int i = 0; i < n; i++) {
            float t = (i + Mth.frac(time * 0.07f)) / n;
            int x = (int) Mth.lerp(t, a[0], b[0]), y = (int) Mth.lerp(t, a[1], b[1]);
            g.fill(x - 1, y - 1, x + 2, y + 2, 0x3862E6D3);
            g.fill(x, y, x + 2, y + 1, 0xFF7CF7E4);
        }
    }

    private void system(GuiGraphics g, Star star, float time, Galaxy.Entry hoveredPlanet, Star hoveredStar) {
        float cx = sx(star.x), cy = sy(star.y);
        boolean detailed = zoom >= 0.70f || star == hoveredStar;
        boolean hereSys = star.hasHere();
        boolean sol = star.isSol();

        // Planetary orbital rings (brighter when zoomed in, soft whisper at galaxy overview)
        int orbitAlpha = detailed ? 0x42 : 0x1D;
        for (int i = 0; i < star.worlds.size(); i++) {
            float or = orbit(i) * zoom;
            int dots = Mth.clamp((int) (26 + or * 1.4f), 28, 160);
            int ringCol = star.worlds.get(i) == selected ? 0xAB62E6D3 : (sol && star.worlds.get(i).world().dimension().equals(Galaxy.HOME))
                    ? ((orbitAlpha + 0x1C) << 24 | 0x7AE4FF)
                    : (orbitAlpha << 24 | 0xA9C8E8);
            for (int d = 0; d < dots; d++) {
                double a = d * Math.PI * 2.0 / dots;
                int x = (int) (cx + Math.cos(a) * or);
                int y = (int) (cy + Math.sin(a) * or * 0.62f);
                g.fill(x, y, x + 1, y + 1, ringCol);
            }
        }

        // Pulsing beacon halo for current system or hovered star
        if (hereSys || star == hoveredStar || sol) {
            float pulse = 1f + 0.14f * Mth.sin(time * 0.08f);
            float haloR = Mth.clamp((sol ? 14f : 12f) * zoom, 7.5f, 22f) * pulse;
            int haloCol = hereSys ? 0x90FFD58A : sol ? 0x706EE6FF : 0x90FFFFFF;
            ellipseRing(g, cx, cy, haloR, haloR * 0.82f, haloCol, 36);
        }

        // Star corona + flare cross + core disc
        float sun = Mth.clamp(6.8f * zoom, 3.6f, 15.5f);
        for (int glow = 4; glow > 0; glow--) {
            disc(g, cx, cy, sun + glow * 2.3f, (0x18 - glow * 2) << 24 | star.color, false);
        }
        int flare = (int) (sun * 2.3f);
        g.fill((int) cx - flare, (int) cy, (int) cx + flare + 1, (int) cy + 1, 0x48 << 24 | star.color);
        g.fill((int) cx, (int) cy - flare, (int) cx + 1, (int) cy + flare + 1, 0x48 << 24 | star.color);
        disc(g, cx, cy, sun, 0xFF000000 | star.color, true);
        disc(g, cx - sun * 0.2f, cy - sun * 0.2f, sun * 0.45f, 0x90FFFFFF, false);

        // Worlds orbiting the star
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < star.worlds.size(); i++) {
            var e = star.worlds.get(i);
            var p = place(star, i, time);
            float r = size(e);
            var img = images.get(e.world().dimension());
            if (img != null) {
                g.blit(img, (int) (p[0] - r), (int) (p[1] - r), Math.max(2, (int) (r * 2)), Math.max(2, (int) (r * 2)), 0, 0, 1, 1, 1, 1);
            } else {
                disc(g, p[0], p[1], r, 0xFF000000 | tint(e), true);
            }
            if (current(e) || e == selected || e == hoveredPlanet) {
                int bx = (int) (p[0] - r) - 3, by = (int) (p[1] - r) - 3, bs = (int) (r * 2) + 6;
                g.renderOutline(bx, by, bs, bs, current(e) ? 0xFFFFD58A : e == selected ? 0xFF62E6D3 : 0xC0FFFFFF);
            }
            if (zoom > 0.88f || e == hoveredPlanet || e == selected || (current(e) && zoom > 0.60f)) {
                label(g, name("planet", e.world().dimension()), p[0], p[1] + r + 4,
                        current(e) ? 0xFFFFD58A : e == selected ? 0xFF7CF7E4 : 0xFFD5E4F5);
            }
        }
        RenderSystem.disableBlend();

        // System name label (and HOME SYSTEM badge for our Solar System)
        float labelY = cy - Math.max(orbit(star.worlds.size()) * zoom * 0.62f, sun + 9f) - 11f;
        label(g, name("solar_system", star.id), cx, labelY, 0xFF000000 | star.color);
        if (sol && zoom < 1.15f) {
            label(g, Component.translatable("screen.pinnacleofpower.galaxy.home_tag"), cx, labelY - 9f, 0xFF7CE8FF);
        }
    }

    private static void ellipseRing(GuiGraphics g, float cx, float cy, float rx, float ry, int color, int dots) {
        for (int d = 0; d < dots; d++) {
            double a = d * Math.PI * 2.0 / dots;
            int x = (int) (cx + Math.cos(a) * rx);
            int y = (int) (cy + Math.sin(a) * ry);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private void label(GuiGraphics g, Component text, float x, float y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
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
            int half = (int) Math.sqrt(Math.max(0, r * r - (y + 0.5f) * (y + 0.5f)));
            if (half == 0) continue;
            g.fill((int) cx - half, (int) cy + y, (int) cx + half, (int) cy + y + 1, color);
            if (shade) g.fill((int) cx + half / 3, (int) cy + y, (int) cx + half, (int) cy + y + 1, 0x30000000);
        }
    }

    private void panel(GuiGraphics g) {
        int x = view(), left = x + 10, right = width - 10, y = 11;
        g.fill(x, 0, width, height, 0xEA08101B);
        g.fill(x, 0, x + 1, height, 0xFF62E6D3);
        g.drawString(font, SpaceClient.credits(SpaceClient.balance()), left, y, 0xFFFFD58A);
        y += 14;
        g.fill(left, y, right, y + 1, 0x3662E6D3);
        y += 8;

        boolean pilot = carrier || minecraft.player.getVehicle() instanceof Starship ship && ship.getControllingPassenger() == minecraft.player;
        var orbit = selected == null ? null : TrialGenerator.ORBITS.get(selected.world().dimension());
        boolean split = !carrier && orbit != null;
        if (orbitButton.visible != split) {
            orbitButton.visible = split;
            launch.setWidth(split ? 71 : PANEL - 20);
            launch.setMessage(split ? Component.translatable("screen.pinnacleofpower.surface") : Component.translatable("screen.pinnacleofpower.launch"));
        }
        orbitButton.active = split && pilot && !orbit.equals(minecraft.level.dimension().location())
                && selected.fare() <= SpaceClient.balance();
        launch.active = pilot && selected != null && !selected.here() && selected.fare() <= SpaceClient.balance();
        for (var shortcut : shortcuts.entrySet()) {
            Button pin = shortcut.getKey();
            pin.visible = selected == null && pin.getY() + 25 < height - 54;
            if (!pin.visible) continue;
            var icon = images.get(shortcut.getValue().world().dimension());
            if (icon != null) {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                g.blit(icon, left, pin.getY() - 2, 24, 24, 0, 0, 1, 1, 1, 1);
                RenderSystem.disableBlend();
            }
        }
        if (selected == null) {
            g.drawWordWrap(font, Component.translatable(worlds.size() < 2 ? "screen.pinnacleofpower.galaxy.empty"
                    : "screen.pinnacleofpower.galaxy.pick"), left, y, PANEL - 20, 0xFF93A8BC);
            return;
        }

        var w = selected.world();
        // Live planet globe preview + title stack
        int globe = 34;
        int gx = left, gy = y;
        g.fill(gx - 1, gy - 1, gx + globe + 1, gy + globe + 1, 0x4012283A);
        g.renderOutline(gx - 1, gy - 1, globe + 2, globe + 2, 0x6062E6D3);
        var img = images.get(w.dimension());
        if (img != null) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.blit(img, gx + 1, gy + 1, globe - 2, globe - 2, 0, 0, 1, 1, 1, 1);
            RenderSystem.disableBlend();
        } else {
            disc(g, gx + globe / 2f, gy + globe / 2f, globe * 0.42f, 0xFF000000 | tint(selected), true);
        }

        int tx = left + globe + 7;
        int maxTextW = Math.max(40, right - tx);
        Component planetTitle = name("planet", w.dimension());
        String clippedPlanet = font.plainSubstrByWidth(planetTitle.getString(), maxTextW);
        g.drawString(font, Component.literal(clippedPlanet).withStyle(ChatFormatting.BOLD), tx, y + 2, 0xFFFFFFFF);
        String sysText = font.plainSubstrByWidth(name("solar_system", w.system()).getString(), maxTextW);
        g.drawString(font, sysText, tx, y + 14, 0xFF8FB7B4);
        var parentStar = starBySystem.get(w.system());
        if (orbit != null) {
            var title = Component.translatable("screen.pinnacleofpower.site." + w.dimension().getPath());
            g.drawString(font, title, tx, y + 25, 0xFF62E6D3);
        } else if (parentStar != null) {
            String regText = font.plainSubstrByWidth(regionName(parentStar.region).getString(), maxTextW);
            g.drawString(font, regText, tx, y + 25, 0xFF6FA8CE);
        }

        y += globe + 10;
        g.fill(left, y, right, y + 1, 0x2862E6D3);
        y += 7;

        if (orbit != null) {
            y = row(g, "orbit", name("planet", orbit).getString(), left, right, y, 0xFF9CD4F5);
        } else if (parentStar != null) {
            y = row(g, "region", regionName(parentStar.region).getString(), left, right, y, 0xFF9CD4F5);
        }
        y = row(g, "gravity", String.format("%.2f g", w.gravity() / 9.807f), left, right, y, 0xFFDDF7F3);
        y = row(g, "temperature", w.temperature() + " °C", left, right, y, Math.abs(w.temperature()) > 50 ? 0xFFFF9B72 : 0xFFDDF7F3);
        y = row(g, "air", Component.translatable("screen.pinnacleofpower.air." + (w.oxygen() ? "yes" : "no")).getString(),
                left, right, y, w.oxygen() ? 0xFF8CE39A : 0xFFFF9B72);
        y = row(g, "fare", selected.fare() == 0 ? Component.translatable("screen.pinnacleofpower.free").getString()
                : SpaceClient.credits(selected.fare()).getString(), left, right, y, selected.fare() > SpaceClient.balance() ? 0xFFFF7A62 : 0xFFFFD58A);
        if (selected.reward() > 0) y = row(g, "reward", "+" + SpaceClient.credits(selected.reward()).getString(), left, right, y, 0xFF8CE39A);
        y += 5;
        if (split && pilot && selected.fare() <= SpaceClient.balance()) {
            g.drawWordWrap(font, Component.translatable(orbit.equals(minecraft.level.dimension().location())
                    ? "screen.pinnacleofpower.in_orbit" : "screen.pinnacleofpower.orbit_suit"),
                    left, y, PANEL - 20, 0xFF93A8BC);
            return;
        }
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
        if (panning) gliding = false;
        return panning;
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && panning && !dragged) {
            var hit = planetAt(mx, my, minecraft.getFrameTime());
            if (hit != null) {
                selected = hit;
            } else {
                var star = starAt(mx, my);
                if (star == null) selected = null;
                else {
                    focusOn(star.x, star.y, Math.max(zoom, 1.24f));
                    if (star.worlds.size() == 1) selected = star.worlds.get(0);
                }
            }
        }
        panning = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!panning) return super.mouseDragged(mx, my, button, dx, dy);
        gliding = false;
        if (Math.abs(dx) + Math.abs(dy) > 0.5) dragged = true;
        panX = Mth.clamp(panX + (float) dx / zoom, -520f, 520f);
        panY = Mth.clamp(panY + (float) dy / zoom, -420f, 420f);
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        gliding = false;
        float before = zoom;
        zoom = Mth.clamp(zoom * (delta > 0 ? 1.18f : 1f / 1.18f), 0.38f, 3.2f);
        float ox = (float) mx - view() / 2f, oy = (float) my - height / 2f;
        panX = Mth.clamp(panX + ox / zoom - ox / before, -520f, 520f);
        panY = Mth.clamp(panY + oy / zoom - oy / before, -420f, 420f);
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (SpaceClient.MAP.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean isPauseScreen() { return false; }
}

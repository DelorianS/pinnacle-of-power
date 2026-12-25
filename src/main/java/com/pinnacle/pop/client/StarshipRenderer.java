package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Wayfarer, built from lofted cross sections: a tapered ivory hull with an open cockpit well under a visor canopy,
 * forward-swept teal fins, two engine pods and a half-hoop drive that arches over the stern. Ship space is x left,
 * y up, z forward, one unit per block.
 */
public final class StarshipRenderer extends EntityRenderer<Starship> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(PinnacleOfPower.MODID, "textures/entity/starship.png");
    // Tiles of the 4x4 atlas, in the order tools/gen_starship.py draws them.
    private static final int IVORY = 0, TEAL = 1, METAL = 2, LIGHT = 3, UNDER = 4, VENT = 5, GLASS_TILE = 6, STRIPE = 7,
            FRAME_TILE = 8, NOZZLE = 9, CONSOLE = 10, RED = 11, GREEN = 12, AMBER = 13, SCREEN = 14;

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, int tile) {}
    /** One cross section: position along z, half width, bottom and top. */
    private record Rib(double z, double w, double y0, double y1) {}

    /** Lit hull, pulsing drive glow, steady lamps and screens, canopy glass, and the canopy frame. */
    private static final List<Quad> BODY = new ArrayList<>(), GLOW = new ArrayList<>(), LAMPS = new ArrayList<>(),
            GLASS = new ArrayList<>(), FRAME = new ArrayList<>(), PILOT_SEAT = new ArrayList<>(), CREW_SEATS = new ArrayList<>();

    /** The cockpit opening runs between these hull ribs. */
    private static final double OPEN_FRONT = 1.8, OPEN_BACK = -2.0, WELL_FLOOR = .55;

    static {
        hull();
        cockpit();
        for (int side : new int[]{-1, 1}) {
            pod(side);
            wing(side);
            // Landing skids.
            loft(BODY, side * .72, uniform(METAL), true, new Rib(1.5, .08, .03, .1), new Rib(1.2, .1, 0, .1), new Rib(-1.7, .1, 0, .1));
            for (double z : new double[]{.9, -1.3}) loft(BODY, side * .72, uniform(METAL), true, new Rib(z, .05, .08, .4), new Rib(z - .14, .05, .08, .4));
            // Flank vents behind the cockpit and a sensor cheek ahead of it.
            box(BODY, VENT, side * .98, side * 1.17, .6, .86, -1.75, -.85);
            box(BODY, METAL, side * .8, side * 1.0, .5, .66, 2.0, 2.45);
        }
        spine();
        arch();
        // Chin sensor with a lit lens.
        box(BODY, METAL, -.13, .13, .28, .44, 2.45, 2.95);
        box(LAMPS, SCREEN, -.07, .07, .31, .41, 2.95, 2.97);
    }

    // ------------------------------------------------------------------ hull

    private static void hull() {
        Rib nose = new Rib(4.2, .04, .62, .7), tip = new Rib(3.6, .3, .48, .86), chin = new Rib(2.8, .62, .36, 1.0);
        loft(BODY, 0, new int[]{TEAL, STRIPE, STRIPE, STRIPE, TEAL, UNDER, METAL, UNDER}, true, nose, tip, chin);
        Rib[] ribs = {chin, new Rib(OPEN_FRONT, .95, .26, 1.12), new Rib(.6, 1.12, .2, 1.17), new Rib(-.6, 1.16, .2, 1.18),
                new Rib(OPEN_BACK, 1.05, .24, 1.14), new Rib(-2.7, .86, .32, 1.08), new Rib(-3.15, .62, .42, .98)};
        int[] skin = {TEAL, IVORY, IVORY, IVORY, TEAL, UNDER, METAL, UNDER};
        for (int i = 0; i + 1 < ribs.length; i++) {
            boolean open = ribs[i].z <= OPEN_FRONT && ribs[i + 1].z >= OPEN_BACK && ribs[i].z > OPEN_BACK;
            segment(BODY, 0, skin, ribs[i], ribs[i + 1], open ? 2 : -1);
        }
        cap(BODY, 0, METAL, ribs[ribs.length - 1], ribs[ribs.length - 2]);
        // Stern plate with a vent across it.
        Rib stern = ribs[ribs.length - 1];
        box(BODY, VENT, -.3, .3, .55, .85, stern.z - .03, stern.z + .02);
    }

    /** The well under the canopy: walls, floor, a sloped dashboard with screens, and three seat backs. */
    private static void cockpit() {
        Rib[] edge = {new Rib(OPEN_FRONT, .95, .26, 1.12), new Rib(.6, 1.12, .2, 1.17), new Rib(-.6, 1.16, .2, 1.18),
                new Rib(OPEN_BACK, 1.05, .24, 1.14)};
        for (int i = 0; i + 1 < edge.length; i++) {
            Rib a = edge[i], b = edge[i + 1];
            for (int side : new int[]{-1, 1}) {
                double xa = side * .6 * a.w, xb = side * .6 * b.w;
                // The wall faces into the well, so the reference point sits outside it.
                quad(BODY, METAL, new Vec3(side * 5, .8, (a.z + b.z) / 2), new Vec3(xa, a.y1, a.z), new Vec3(xb, b.y1, b.z),
                        new Vec3(xb, WELL_FLOOR, b.z), new Vec3(xa, WELL_FLOOR, a.z));
                // A raised sill along the opening.
                quad(BODY, FRAME_TILE, new Vec3(side * 5, a.y1, (a.z + b.z) / 2), new Vec3(xa, a.y1, a.z), new Vec3(xb, b.y1, b.z),
                        new Vec3(xb, b.y1 + .05, b.z), new Vec3(xa, a.y1 + .05, a.z));
            }
            quad(BODY, UNDER, new Vec3(0, -5, (a.z + b.z) / 2), new Vec3(.6 * a.w, WELL_FLOOR, a.z), new Vec3(-.6 * a.w, WELL_FLOOR, a.z),
                    new Vec3(-.6 * b.w, WELL_FLOOR, b.z), new Vec3(.6 * b.w, WELL_FLOOR, b.z));
        }
        Rib front = edge[0], back = edge[edge.length - 1];
        double fw = .6 * front.w, bw = .6 * back.w;
        quad(BODY, CONSOLE, new Vec3(0, .8, 5), new Vec3(fw, front.y1, front.z), new Vec3(-fw, front.y1, front.z),
                new Vec3(-fw, WELL_FLOOR, front.z), new Vec3(fw, WELL_FLOOR, front.z));
        quad(BODY, METAL, new Vec3(0, .8, -5), new Vec3(bw, back.y1, back.z), new Vec3(-bw, back.y1, back.z),
                new Vec3(-bw, WELL_FLOOR, back.z), new Vec3(bw, WELL_FLOOR, back.z));
        // Dashboard: a sloped console ahead of the pilot's knees, with two lit screens.
        double dz = front.z - .02;
        quad(BODY, CONSOLE, new Vec3(0, -5, 0), new Vec3(.46, front.y1 - .02, dz), new Vec3(-.46, front.y1 - .02, dz),
                new Vec3(-.46, .97, 1.6), new Vec3(.46, .97, 1.6));
        quad(BODY, METAL, new Vec3(0, 5, 3), new Vec3(.46, .97, 1.6), new Vec3(-.46, .97, 1.6),
                new Vec3(-.46, WELL_FLOOR, 1.6), new Vec3(.46, WELL_FLOOR, 1.6));
        for (double x : new double[]{-.22, .22}) {
            Vec3 n = new Vec3(0, .16, -.13).normalize().scale(.012);
            Vec3 c0 = new Vec3(x, 1.0, 1.63).add(n), c1 = new Vec3(x, 1.08, 1.73).add(n);
            quad(LAMPS, SCREEN, new Vec3(x, 0, 3), c0.add(.15, 0, 0), c0.add(-.15, 0, 0), c1.add(-.15, 0, 0), c1.add(.15, 0, 0));
        }
        // Seat backs and headrests: the pilot's ahead, two crew seats behind.
        box(PILOT_SEAT, FRAME_TILE, -.24, .24, WELL_FLOOR, 1.42, .36, .48);
        box(PILOT_SEAT, METAL, -.17, .17, 1.42, 1.68, .38, .46);
        for (int side : new int[]{-1, 1}) {
            box(CREW_SEATS, FRAME_TILE, side * .36 - .22, side * .36 + .22, WELL_FLOOR, 1.36, -1.1, -.98);
            box(CREW_SEATS, METAL, side * .36 - .15, side * .36 + .15, 1.36, 1.6, -1.08, -1.0);
        }
        canopy(edge);
    }

    /** A visor that meets the deck along the front and back of the opening, with a spine and two hoops. */
    private static void canopy(Rib[] edge) {
        // Glass sections: z, half width and deck height follow the opening, h is the height above the deck.
        double[][] sections = {{OPEN_FRONT, 0}, {1.2, .78}, {.6, 1.12}, {-.6, 1.2}, {-1.4, .84}, {OPEN_BACK, 0}};
        int steps = 8;
        Vec3[][] rings = new Vec3[sections.length][steps + 1];
        for (int i = 0; i < sections.length; i++) {
            double z = sections[i][0], h = sections[i][1];
            double hw = .6 * edgeAt(edge, z, 1), top = edgeAt(edge, z, 2);
            for (int k = 0; k <= steps; k++) {
                double a = Math.PI * k / steps;
                rings[i][k] = new Vec3(hw * Math.cos(a), top + h * Math.sin(a), z);
            }
        }
        for (int i = 0; i + 1 < sections.length; i++) {
            Vec3 core = new Vec3(0, .6, (sections[i][0] + sections[i + 1][0]) / 2);
            for (int k = 0; k < steps; k++)
                quad(GLASS, GLASS_TILE, core, rings[i][k], rings[i][k + 1], rings[i + 1][k + 1], rings[i + 1][k]);
            // The spine strut along the crown.
            Vec3 a = rings[i][steps / 2].add(0, .015, 0), b = rings[i + 1][steps / 2].add(0, .015, 0);
            quad(FRAME, FRAME_TILE, core, a.add(.035, 0, 0), a.add(-.035, 0, 0), b.add(-.035, 0, 0), b.add(.035, 0, 0));
        }
        // Hoops over the two tallest sections.
        for (int i : new int[]{2, 3}) {
            for (int k = 0; k < steps; k++) {
                Vec3 p = rings[i][k], q = rings[i][k + 1];
                Vec3 out = p.add(q).scale(.5).subtract(0, edgeAt(edge, p.z, 2), 0).normalize().scale(.015);
                quad(FRAME, FRAME_TILE, new Vec3(0, .6, p.z), p.add(out).add(0, 0, .035), q.add(out).add(0, 0, .035),
                        q.add(out).add(0, 0, -.035), p.add(out).add(0, 0, -.035));
            }
        }
    }

    /** Linear interpolation of the opening edge: field 1 is half width, 2 is the deck height. */
    private static double edgeAt(Rib[] edge, double z, int field) {
        for (int i = 0; i + 1 < edge.length; i++) {
            Rib a = edge[i], b = edge[i + 1];
            if (z <= a.z && z >= b.z) {
                double t = (a.z - z) / (a.z - b.z);
                return field == 1 ? Mth.lerp(t, a.w, b.w) : Mth.lerp(t, a.y1, b.y1);
            }
        }
        Rib last = z > edge[0].z ? edge[0] : edge[edge.length - 1];
        return field == 1 ? last.w : last.y1;
    }

    /** A raised fairing from the canopy back to the drive, an antenna and two sensor blocks. */
    private static void spine() {
        loft(BODY, 0, new int[]{TEAL, IVORY, IVORY, IVORY, TEAL, METAL, METAL, METAL}, true,
                new Rib(-1.95, .14, 1.08, 1.22), new Rib(-2.55, .22, 1.04, 1.42), new Rib(-3.18, .13, .95, 1.28));
        box(BODY, METAL, -.025, .025, 1.38, 2.05, -2.76, -2.71);
        box(LAMPS, RED, -.045, .045, 2.05, 2.13, -2.78, -2.69);
        for (int side : new int[]{-1, 1}) box(BODY, METAL, side * .17, side * .3, 1.08, 1.24, -2.4, -2.05);
    }

    /** An engine pod along the rear flank, with a flared bell, a recessed nozzle and its exhaust glow. */
    private static void pod(int side) {
        double x = side * 1.02;
        loft(BODY, x, new int[]{IVORY, TEAL, TEAL, TEAL, IVORY, UNDER, METAL, UNDER}, true,
                new Rib(-.35, .09, .67, .83), new Rib(-.8, .27, .5, 1.0), new Rib(-2.7, .3, .47, 1.03), new Rib(-3.08, .26, .52, .98));
        loft(BODY, x, uniform(METAL), false, new Rib(-3.05, .27, .51, .99), new Rib(-3.45, .34, .44, 1.06));
        loft(BODY, x, uniform(NOZZLE), false, new Rib(-3.44, .3, .48, 1.02), new Rib(-3.2, .2, .57, .93));
        face(GLOW, LIGHT, x - .19, x + .19, .6, .9, -3.22);
        // Intake ring at the nose of the pod and an amber tail lamp on top.
        loft(BODY, x, uniform(METAL), true, new Rib(-.3, .1, .66, .84), new Rib(-.42, .13, .63, .87));
        box(LAMPS, AMBER, x - .04, x + .04, 1.03, 1.08, -2.95, -2.85);
    }

    private static void wing(int side) {
        // Forward-swept fin with a light strip on the trailing edge.
        slab(side, 1, .72, -1.9, -.2, 3, .42, .3, 1.5, .1, .04, TEAL);
        // Wingtip pod, with a running lamp (red to port, green to starboard) and a canted winglet below it.
        loft(BODY, side * 3.02, uniform(METAL), true, new Rib(1.95, .03, .38, .46), new Rib(1.4, .12, .3, .56), new Rib(.15, .1, .32, .54));
        face(GLOW, LIGHT, side * 3.02 - .07, side * 3.02 + .07, .36, .5, .13);
        box(LAMPS, side > 0 ? RED : GREEN, side * 3.02 - .035, side * 3.02 + .035, .39, .45, 1.93, 2.0);
        slab(side, 3.0, .34, .35, 1.3, 3.28, .1, .55, 1.05, .03, .02, STRIPE);
        // Canards ahead of the cockpit.
        slab(side, .5, .78, 2.25, 2.95, 1.25, .74, 2.0, 2.3, .04, .02, TEAL);
    }

    // ------------------------------------------------------------------ builders

    private static int[] uniform(int tile) {
        return new int[]{tile, tile, tile, tile, tile, tile, tile, tile};
    }

    /** Joins consecutive ribs with an eight-sided skin, optionally closing both ends. */
    private static void loft(List<Quad> out, double x, int[] tiles, boolean caps, Rib... ribs) {
        for (int i = 0; i + 1 < ribs.length; i++) segment(out, x, tiles, ribs[i], ribs[i + 1], -1);
        if (!caps) return;
        cap(out, x, tiles[6], ribs[0], ribs[1]);
        cap(out, x, tiles[6], ribs[ribs.length - 1], ribs[ribs.length - 2]);
    }

    /**
     * Faces run: upper left side, left shoulder, top, right shoulder, upper right side, lower right, belly, lower left
     * ("left" is +x). The face numbered skip is left open.
     */
    private static void segment(List<Quad> out, double x, int[] tiles, Rib a, Rib b, int skip) {
        Vec3[] p = ring(a, x), q = ring(b, x);
        Vec3 core = middle(p).add(middle(q)).scale(.5);
        for (int k = 0; k < 8; k++)
            if (k != skip) quad(out, tiles[k], core, p[k], p[(k + 1) % 8], q[(k + 1) % 8], q[k]);
    }

    private static void cap(List<Quad> out, double x, int tile, Rib end, Rib inner) {
        Vec3[] p = ring(end, x);
        Vec3 core = middle(ring(inner, x));
        for (int k = 0; k < 8; k += 2) quad(out, tile, core, p[k], p[k + 1], p[(k + 2) % 8], middle(p));
    }

    private static Vec3[] ring(Rib r, double x) {
        double waist = Mth.lerp(.45, r.y0, r.y1), shoulder = Mth.lerp(.85, r.y0, r.y1);
        return new Vec3[]{new Vec3(x + r.w, waist, r.z), new Vec3(x + r.w * .88, shoulder, r.z), new Vec3(x + r.w * .6, r.y1, r.z),
                new Vec3(x - r.w * .6, r.y1, r.z), new Vec3(x - r.w * .88, shoulder, r.z), new Vec3(x - r.w, waist, r.z),
                new Vec3(x - r.w * .6, r.y0, r.z), new Vec3(x + r.w * .6, r.y0, r.z)};
    }

    private static Vec3 middle(Vec3[] p) {
        Vec3 sum = Vec3.ZERO;
        for (Vec3 v : p) sum = sum.add(v);
        return sum.scale(1d / p.length);
    }

    /** A fin between a root chord and a tip chord. */
    private static void slab(int side, double x0, double y0, double back0, double front0,
                             double x1, double y1, double back1, double front1, double half0, double half1, int skin) {
        Vec3[] top = {new Vec3(side * x0, y0 + half0, back0), new Vec3(side * x0, y0 + half0, front0),
                new Vec3(side * x1, y1 + half1, front1), new Vec3(side * x1, y1 + half1, back1)};
        Vec3[] low = {new Vec3(side * x0, y0 - half0, back0), new Vec3(side * x0, y0 - half0, front0),
                new Vec3(side * x1, y1 - half1, front1), new Vec3(side * x1, y1 - half1, back1)};
        Vec3 core = middle(top).add(middle(low)).scale(.5);
        quad(BODY, skin, core, top[0], top[1], top[2], top[3]);
        quad(BODY, UNDER, core, low[0], low[1], low[2], low[3]);
        quad(BODY, IVORY, core, top[1], top[2], low[2], low[1]);
        quad(BODY, METAL, core, top[2], top[3], low[3], low[2]);
        quad(GLOW, LIGHT, core, top[0], top[3], low[3], low[0]);
    }

    /** The drive: a segmented half hoop rooted in the engine pods, lit along its inner face, with emitter studs. */
    private static void arch() {
        int steps = 14;
        double cy = .7, front = -1.75, rear = -2.55;
        for (int i = 0; i < steps; i++) {
            Vec3[] p = new Vec3[8];
            for (int k = 0; k < 2; k++) {
                double a = Math.PI * (i + k) / steps, c = Math.cos(a), s = Math.sin(a);
                for (int m = 0; m < 4; m++) {
                    double r = m < 2 ? 1.5 : 1.78;
                    p[k * 4 + m] = new Vec3(c * r * .98, cy + s * r * 1.12, m % 2 == 0 ? front - (m < 2 ? .1 : 0) : rear + (m < 2 ? .1 : 0));
                }
            }
            Vec3 core = middle(p);
            int skin = i % 4 == 1 || i % 4 == 2 ? IVORY : TEAL;
            quad(GLOW, LIGHT, core, p[0], p[1], p[5], p[4]);
            quad(BODY, skin, core, p[2], p[3], p[7], p[6]);
            quad(BODY, METAL, core, p[0], p[2], p[6], p[4]);
            quad(BODY, METAL, core, p[1], p[3], p[7], p[5]);
            if (i % 2 == 1) {
                // A stud on the outer face at each joint.
                double a = Math.PI * (i + 1) / steps;
                Vec3 at = new Vec3(Math.cos(a) * 1.8 * .98, cy + Math.sin(a) * 1.8 * 1.12, (front + rear) / 2);
                box(BODY, METAL, at.x - .05, at.x + .05, at.y - .05, at.y + .05, at.z - .17, at.z + .17);
            }
        }
        // Pylons from the hull to the feet of the hoop.
        for (int side : new int[]{-1, 1}) slab(side, .7, .72, -2.6, -1.6, 1.8, .7, -2.55, -1.75, .13, .1, TEAL);
    }

    private static void box(List<Quad> out, int tile, double x0, double x1, double y0, double y1, double z0, double z1) {
        double ax = Math.min(x0, x1), bx = Math.max(x0, x1);
        Vec3 c = new Vec3((ax + bx) / 2, (y0 + y1) / 2, (z0 + z1) / 2);
        Vec3[] v = {new Vec3(ax, y0, z0), new Vec3(bx, y0, z0), new Vec3(bx, y0, z1), new Vec3(ax, y0, z1),
                new Vec3(ax, y1, z0), new Vec3(bx, y1, z0), new Vec3(bx, y1, z1), new Vec3(ax, y1, z1)};
        quad(out, tile, c, v[0], v[1], v[2], v[3]);
        quad(out, tile, c, v[4], v[5], v[6], v[7]);
        quad(out, tile, c, v[0], v[1], v[5], v[4]);
        quad(out, tile, c, v[1], v[2], v[6], v[5]);
        quad(out, tile, c, v[2], v[3], v[7], v[6]);
        quad(out, tile, c, v[3], v[0], v[4], v[7]);
    }

    private static void face(List<Quad> out, int tile, double x0, double x1, double y0, double y1, double z) {
        quad(out, tile, new Vec3((x0 + x1) / 2, (y0 + y1) / 2, z + 1), new Vec3(x0, y0, z), new Vec3(x1, y0, z), new Vec3(x1, y1, z), new Vec3(x0, y1, z));
    }

    /** Adds a quad whose normal points away from core. */
    private static void quad(List<Quad> out, int tile, Vec3 core, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        Vec3 n = c.subtract(a).cross(d.subtract(b));
        if (n.lengthSqr() < 1e-12) return;
        n = n.normalize();
        boolean flip = n.dot(a.add(b).add(c).add(d).scale(.25).subtract(core)) < 0;
        out.add(flip ? new Quad(d, c, b, a, n.reverse(), tile) : new Quad(a, b, c, d, n, tile));
    }

    public StarshipRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 2f;
    }

    @Override public ResourceLocation getTextureLocation(Starship ship) {
        return ship.isFalcon() ? FalconModel.ATLAS : TEXTURE;
    }

    @Override public boolean shouldRender(Starship entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                          double x,double y,double z) {
        return !DeckView.hiddenHangar(entity,x,y,z) && super.shouldRender(entity,frustum,x,y,z);
    }

    /** True when the camera is a crew member of this ship looking out in first person. */
    static boolean aboard(Starship ship) {
        var mc = Minecraft.getInstance();
        return mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() != null && mc.getCameraEntity().getVehicle() == ship;
    }

    @Override public void render(Starship ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean falcon=ship.isFalcon();
        // From the seat, the canopy glass and its frame would sit across the view.
        boolean inside=aboard(ship);
        shadowRadius=falcon ? 7.1f : ship.isShuttle() ? 3.3f : 2f;
        pose.pushPose();
        pose.translate(0, ship.pivot(), 0);
        pose.mulPose(ship.rotation(partial));
        pose.translate(0, -ship.pivot(), 0);
        if (falcon) pose.scale(2,2,2);

        float power = Mth.lerp(partial, ship.powerO, ship.power);
        float wear = .55f + .45f * ship.hull();
        float pulse = power * (.85f + .15f * Mth.sin((ship.tickCount + partial) * .6f));
        if (ship.model().nativeFighter()) {
            shadowRadius=ship.getBbWidth()*.48f;
            FighterModel.draw(ship,pose,buffers,light,wear,power,pulse,partial,inside);
        } else if (ship.fighter() && ExpansionHull.draw(ship,pose,buffers,light,power,wear)) {
            shadowRadius=ship.model()==Starship.Hull.XWING ? 3.8f : 2.6f;
        } else if (ship.isShuttle()) TernModel.draw(ship,pose,buffers,light,wear,pulse,inside);
        else if (falcon) FalconModel.draw(ship,pose,buffers,light,wear,pulse,inside);
        else {
            var solid = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            draw(BODY, pose, solid, light, wear, wear, wear, 1);
            if (!inside) draw(FRAME, pose, solid, light, wear, wear, wear, 1);
            // A seat directly behind the viewer only ever shows up as a block across the camera.
            boolean pilot = inside && Minecraft.getInstance().getCameraEntity() == ship.getControllingPassenger();
            if (!inside || !pilot) draw(PILOT_SEAT, pose, solid, light, wear, wear, wear, 1);
            if (!inside || pilot) draw(CREW_SEATS, pose, solid, light, wear, wear, wear, 1);
            draw(GLOW, pose, solid, LightTexture.FULL_BRIGHT, .3f + .7f * pulse, .3f + .7f * pulse, .35f + .65f * pulse, 1);
            draw(LAMPS, pose, solid, LightTexture.FULL_BRIGHT, 1, 1, 1, 1);
            if (!inside) draw(GLASS, pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light, .85f, .95f, 1, .5f);
        }
        pose.popPose();
        super.render(ship, yaw, partial, pose, buffers, light);
    }

    private static void draw(List<Quad> quads, PoseStack pose, VertexConsumer out, int light, float r, float g, float b, float a) {
        var last = pose.last();
        for (Quad q : quads) {
            float u0 = q.tile % 4 * .25f + .004f, v0 = q.tile / 4 * .25f + .004f;
            float u1 = u0 + (float) Math.min(1, Math.max(.12, q.a.distanceTo(q.b) / 3)) * .242f;
            float v1 = v0 + (float) Math.min(1, Math.max(.12, q.b.distanceTo(q.c) / 3)) * .242f;
            Vec3[] p = {q.a, q.b, q.c, q.d};
            for (int i = 0; i < 4; i++)
                out.vertex(last.pose(), (float) p[i].x, (float) p[i].y, (float) p[i].z).color(r, g, b, a)
                        .uv(i == 0 || i == 3 ? u0 : u1, i < 2 ? v0 : v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                        .normal(last.normal(), (float) q.normal.x, (float) q.normal.y, (float) q.normal.z).endVertex();
        }
    }
}

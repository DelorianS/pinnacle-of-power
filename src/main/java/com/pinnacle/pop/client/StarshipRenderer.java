package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * The Wayfarer, built from lofted cross sections: a tapered ivory hull, forward-swept teal fins and a half-hoop
 * drive that arches over the stern. Ship space is x left, y up, z forward, one unit per block.
 */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, value=Dist.CLIENT)
public final class StarshipRenderer extends EntityRenderer<Starship> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(PinnacleOfPower.MODID, "textures/entity/starship.png");
    // Tiles of the 64x64 atlas.
    private static final int IVORY = 0, TEAL = 1, METAL = 2, LIGHT = 3;

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, int tile) {}
    /** One hull cross section: position along z, half width, bottom and top. */
    private record Rib(double z, double w, double y0, double y1) {}

    private static final List<Quad> BODY = new ArrayList<>(), GLOW = new ArrayList<>(), GLASS = new ArrayList<>();

    static {
        loft(BODY, 0, new int[]{TEAL, IVORY, TEAL, TEAL, METAL, TEAL}, new Rib(3.7, .12, .55, .72), new Rib(2.7, .52, .4, .95),
                new Rib(1.7, .92, .26, 1.1), new Rib(-1.2, 1.14, .2, 1.15), new Rib(-2.6, .85, .32, 1.08), new Rib(-3.1, .6, .42, .98));
        int[] clear = {IVORY, IVORY, IVORY, IVORY, IVORY, IVORY};
        loft(GLASS, 0, clear, new Rib(1.8, .42, 1.02, 1.12), new Rib(1.05, .74, 1.02, 2.1), new Rib(-.2, .9, 1.02, 2.5),
                new Rib(-1.15, .82, 1.02, 2.2), new Rib(-1.9, .4, 1.02, 1.2));
        int[] dark = {METAL, METAL, METAL, METAL, METAL, METAL};
        for (int side : new int[]{-1, 1}) {
            // Engine nozzles.
            loft(BODY, side * .62, dark, new Rib(-2.3, .3, .45, 1.05), new Rib(-3.25, .24, .52, .98));
            face(GLOW, LIGHT, side * .62 - .17, side * .62 + .17, .6, .9, -3.27);
            // Forward-swept fins with a light strip on the trailing edge.
            slab(side, 1, .72, -1.9, -.2, 3, .42, .3, 1.5, .1, .04);
            loft(BODY, side * 3.02, dark, new Rib(1.95, .03, .38, .46), new Rib(1.4, .12, .3, .56), new Rib(.15, .1, .32, .54));
            face(GLOW, LIGHT, side * 3.02 - .07, side * 3.02 + .07, .36, .5, .13);
            // Landing skids.
            loft(BODY, side * .72, dark, new Rib(1.5, .08, .03, .1), new Rib(1.2, .1, 0, .1), new Rib(-1.7, .1, 0, .1));
            for (double z : new double[]{.9, -1.3}) loft(BODY, side * .72, dark, new Rib(z, .05, .08, .4), new Rib(z - .14, .05, .08, .4));
        }
        arch();
    }

    /** Joins consecutive ribs with a six-sided skin. Tiles run: left, top, right, lower right, belly, lower left. */
    private static void loft(List<Quad> out, double x, int[] tiles, Rib... ribs) {
        for (int i = 0; i + 1 < ribs.length; i++) {
            Vec3[] p = ring(ribs[i], x), q = ring(ribs[i + 1], x);
            Vec3 core = middle(p).add(middle(q)).scale(.5);
            for (int k = 0; k < 6; k++) quad(out, tiles[k], core, p[k], p[(k + 1) % 6], q[(k + 1) % 6], q[k]);
        }
        for (int end : new int[]{0, ribs.length - 1}) {
            Vec3[] p = ring(ribs[end], x);
            Vec3 core = middle(ring(ribs[end == 0 ? 1 : end - 1], x));
            quad(out, tiles[4], core, p[0], p[1], p[2], p[3]);
            quad(out, tiles[4], core, p[3], p[4], p[5], p[0]);
        }
    }

    private static Vec3[] ring(Rib r, double x) {
        double waist = Mth.lerp(.42, r.y0, r.y1), in = r.w * .58;
        return new Vec3[]{new Vec3(x + r.w, waist, r.z), new Vec3(x + in, r.y1, r.z), new Vec3(x - in, r.y1, r.z),
                new Vec3(x - r.w, waist, r.z), new Vec3(x - in, r.y0, r.z), new Vec3(x + in, r.y0, r.z)};
    }

    private static Vec3 middle(Vec3[] p) {
        Vec3 sum = Vec3.ZERO;
        for (Vec3 v : p) sum = sum.add(v);
        return sum.scale(1d / p.length);
    }

    /** A fin between a root chord and a tip chord. */
    private static void slab(int side, double x0, double y0, double back0, double front0,
                             double x1, double y1, double back1, double front1, double half0, double half1) {
        Vec3[] top = {new Vec3(side * x0, y0 + half0, back0), new Vec3(side * x0, y0 + half0, front0),
                new Vec3(side * x1, y1 + half1, front1), new Vec3(side * x1, y1 + half1, back1)};
        Vec3[] low = {new Vec3(side * x0, y0 - half0, back0), new Vec3(side * x0, y0 - half0, front0),
                new Vec3(side * x1, y1 - half1, front1), new Vec3(side * x1, y1 - half1, back1)};
        Vec3 core = middle(top).add(middle(low)).scale(.5);
        quad(BODY, TEAL, core, top[0], top[1], top[2], top[3]);
        quad(BODY, METAL, core, low[0], low[1], low[2], low[3]);
        quad(BODY, IVORY, core, top[1], top[2], low[2], low[1]);
        quad(GLOW, LIGHT, core, top[0], top[3], low[3], low[0]);
    }

    /** The drive: a segmented half hoop rooted in the hull sides, lit along its inner face. */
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
        }
        // Pylons from the hull to the feet of the hoop.
        for (int side : new int[]{-1, 1}) slab(side, .7, .72, -2.6, -1.6, 1.8, .7, -2.55, -1.75, .13, .1);
    }

    private static void face(List<Quad> out, int tile, double x0, double x1, double y0, double y1, double z) {
        quad(out, tile, new Vec3((x0 + x1) / 2, (y0 + y1) / 2, z + 1), new Vec3(x0, y0, z), new Vec3(x1, y0, z), new Vec3(x1, y1, z), new Vec3(x0, y1, z));
    }

    private static void quad(List<Quad> out, int tile, Vec3 core, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        Vec3 n = c.subtract(a).cross(d.subtract(b)).normalize();
        boolean flip = n.dot(a.add(b).add(c).add(d).scale(.25).subtract(core)) < 0;
        out.add(flip ? new Quad(d, c, b, a, n.reverse(), tile) : new Quad(a, b, c, d, n, tile));
    }

    public StarshipRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.6f;
    }

    @Override public ResourceLocation getTextureLocation(Starship ship) {
        return ship.isFalcon() ? FalconModel.ATLAS : TEXTURE;
    }

    // Crew sit inside the enclosed pressure hull. They must not poke through when banking.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void crew(RenderPlayerEvent.Pre event) {
        if (event.getEntity().getVehicle() instanceof Starship ship && ship.isFalcon()) event.setCanceled(true);
    }

    @Override public boolean shouldRender(Starship entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                          double x,double y,double z) {
        return !DeckView.hiddenHangar(entity,x,y,z) && super.shouldRender(entity,frustum,x,y,z);
    }

    @Override public void render(Starship ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean falcon=ship.isFalcon();
        var mc=Minecraft.getInstance();
        boolean inside=mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity()!=null
                && mc.getCameraEntity().getVehicle()==ship;
        shadowRadius=falcon ? 7.1f : 1.6f;
        if (falcon && inside) return;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, ship.yRotO, ship.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partial, ship.xRotO, ship.getXRot())));
        if (falcon) pose.scale(2,2,2);
        double bankAxis=falcon ? 1.4 : .8;
        pose.translate(0, bankAxis, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, ship.rollO, ship.roll)));
        pose.translate(0, -bankAxis, 0);

        float power = Mth.lerp(partial, ship.powerO, ship.power);
        float wear = .55f + .45f * ship.hull();
        float pulse = power * (.85f + .15f * Mth.sin((ship.tickCount + partial) * .6f));
        if (falcon) FalconModel.draw(ship,pose,buffers,light,wear,pulse);
        else {
            draw(BODY, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, wear, wear, wear, 1);
            draw(GLOW, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT,
                    .3f + .7f * pulse, .3f + .7f * pulse, .35f + .65f * pulse, 1);
            if (!inside) draw(GLASS, pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light, 1, .72f, .38f, .38f);
        }
        pose.popPose();
        super.render(ship, yaw, partial, pose, buffers, light);
    }

    private static void draw(List<Quad> quads, PoseStack pose, VertexConsumer out, int light, float r, float g, float b, float a) {
        var last = pose.last();
        for (Quad q : quads) {
            float u0 = q.tile % 2 * .5f + .008f, v0 = q.tile / 2 * .5f + .008f;
            float u1 = u0 + (float) Math.min(1, Math.max(.12, q.a.distanceTo(q.b) / 3)) * .484f;
            float v1 = v0 + (float) Math.min(1, Math.max(.12, q.b.distanceTo(q.c) / 3)) * .484f;
            Vec3[] p = {q.a, q.b, q.c, q.d};
            for (int i = 0; i < 4; i++)
                out.vertex(last.pose(), (float) p[i].x, (float) p[i].y, (float) p[i].z).color(r, g, b, a)
                        .uv(i == 0 || i == 3 ? u0 : u1, i < 2 ? v0 : v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                        .normal(last.normal(), (float) q.normal.x, (float) q.normal.y, (float) q.normal.z).endVertex();
        }
    }
}

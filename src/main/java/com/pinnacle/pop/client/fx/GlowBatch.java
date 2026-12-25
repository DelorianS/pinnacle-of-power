package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.List;

/** Full-bright entity geometry goes through the shader pack's own translucent pass. */
final class GlowBatch {
    static final boolean OCULUS = net.minecraftforge.fml.ModList.get().isLoaded("oculus");
    private static final RenderType GLOW_TYPE = RenderType.entityTranslucentEmissive(Decals.GLOW);
    private static final RenderType WHITE_TYPE = RenderType.entityTranslucentEmissive(InstinctLight.WHITE);
    private static final Vector3f SCRATCH_RIGHT = new Vector3f(), SCRATCH_UP = new Vector3f();
    private static final BlockPos.MutableBlockPos SCRATCH_POS = new BlockPos.MutableBlockPos();

    private static final class SpillCache {
        ClientLevel level;
        long gameTime;
        int bx, by, bz, count;
        final int[] xs = new int[25], ys = new int[25], zs = new int[25];
    }

    private static final SpillCache[] SPILL_CACHE = new SpillCache[8];
    private static int spillCursor;
    static {
        for (int i = 0; i < SPILL_CACHE.length; i++) SPILL_CACHE[i] = new SpillCache();
    }

    static void clear() {
        for (SpillCache c : SPILL_CACHE) {
            c.level = null;
            c.count = 0;
        }
    }

    private final MultiBufferSource.BufferSource buffers;
    private final Matrix4f pose;
    private final Vec3 camera;
    private final double camX, camY, camZ, rx, ry, rz, ux, uy, uz;
    private RenderType type;
    private VertexConsumer out;

    GlowBatch(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera) {
        this.buffers = buffers;
        this.pose = pose;
        this.camera = camera;
        this.camX = camera.x;
        this.camY = camera.y;
        this.camZ = camera.z;
        // Staged cameras turn the view without updating the camera's own rotation, so face the matrix itself.
        SCRATCH_RIGHT.set(pose.m00(), pose.m10(), pose.m20()).normalize();
        SCRATCH_UP.set(pose.m01(), pose.m11(), pose.m21()).normalize();
        rx = SCRATCH_RIGHT.x; ry = SCRATCH_RIGHT.y; rz = SCRATCH_RIGHT.z;
        ux = SCRATCH_UP.x; uy = SCRATCH_UP.y; uz = SCRATCH_UP.z;
    }

    private static final net.minecraft.resources.ResourceLocation BILLOW =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pinnacleofpower", "textures/fx/billow.png");
    // The shadow shader keeps pixels below 10% opacity, so clouds can thin out without a hard outline.
    private static final RenderType BILLOW_TYPE = OCULUS ? RenderType.entityTranslucentEmissive(BILLOW) : RenderType.entityShadow(BILLOW);

    void begin(boolean glow) {
        type = glow ? GLOW_TYPE : WHITE_TYPE;
        out = null;
    }

    /** Lumpy clouds for dust, spray and ash. */
    void beginBillows() {
        type = BILLOW_TYPE;
        out = null;
    }

    /** A screen-facing billow with its own roll, so neighbouring clouds never repeat. */
    void puff(double x, double y, double z, double radius, double roll, int rgb, float alpha) {
        x -= camX; y -= camY; z -= camZ;
        double near = x * x + y * y + z * z;
        if (alpha < .01f || near < .04) return;
        // Thin out clouds that would otherwise fill the screen as the camera passes through them.
        alpha *= (float) Mth.clamp(Math.sqrt(near) / radius - .5, 0, 1);
        double c = Math.cos(roll) * radius, s = Math.sin(roll) * radius;
        double ax = rx * c + ux * s, ay = ry * c + uy * s, az = rz * c + uz * s;
        double bx = ux * c - rx * s, by = uy * c - ry * s, bz = uz * c - rz * s;
        quad(x - ax, y - ay, z - az, x + ax, y + ay, z + az, bx, by, bz, rgb, Math.min(1, alpha));
    }

    void end() {
        if (out != null) {
            buffers.endBatch(type);
            out = null;
        }
    }

    void halo(Vec3 world, float radius, int rgb, float alpha) {
        halo(world,radius,radius,rgb,alpha);
    }

    void halo(Vec3 world, float radius, float height, int rgb, float alpha) {
        double cx = world.x - camX, cy = world.y - camY, cz = world.z - camZ;
        if (cx * cx + cy * cy + cz * cz < .04) return;
        double dx = rx * radius, dy = ry * radius, dz = rz * radius;
        double vx = ux * height, vy = uy * height, vz = uz * height;
        quad(cx - dx, cy - dy, cz - dz, cx + dx, cy + dy, cz + dz, vx, vy, vz, rgb, alpha);
    }

    void spray(Vec3 center, int rgb, float alpha) {
        double x = center.x - camX, y = center.y - camY, z = center.z - camZ;
        // World-space tangent perpendicular to the main swell's (.238, .128) direction.
        quad(x - 15.6, y, z + 29, x + 15.6, y, z - 29, 0, 8, 0, rgb, alpha);
    }

    // Camera-relative endpoints. Interpolate opacity both along and up the ribbon.
    void curtain(double x,double y,double z,double u,double v,double w,double height,float a,float b) {
        vertex(x,y-height*.14,z,0,1,0x46C8D9,0);
        vertex(u,v-height*.14,w,1,1,0x46C8D9,0);
        vertex(u,v,w,1,0,0x64FFBC,b);
        vertex(x,y,z,0,0,0x64FFBC,a);
        vertex(x,y,z,0,1,0x64FFBC,a);
        vertex(u,v,w,1,1,0x64FFBC,b);
        vertex(u,v+height,w,1,0,0x9274FF,0);
        vertex(x,y+height,z,0,0,0x9274FF,0);
    }

    /** A soft streak aligned with the projected wind, using the same batch as ground mist. */
    void streak(double x,double y,double z,double dx,double dy,double dz,float size,int color,float opacity) {
        double h=dx*rx+dy*ry+dz*rz, v=dx*ux+dy*uy+dz*uz;
        double scale=size/Math.sqrt(h*h+v*v+1e-8);
        double sx=(rx*v-ux*h)*scale, sy=(ry*v-uy*h)*scale, sz=(rz*v-uz*h)*scale;
        x-=camX; y-=camY; z-=camZ;
        quad(x-dx,y-dy,z-dz,x+dx,y+dy,z+dz,sx,sy,sz,color,opacity);
    }

    /** A world direction lying flat against the screen. */
    Vec3 across(double right, double up) {
        return new Vec3(rx * right + ux * up, ry * right + uy * up, rz * right + uz * up);
    }

    void arc(List<Vec3> points, float width, float alpha, int rgb) {
        if (points.size() < 2 || alpha <= .01f) return;
        Vec3 a = points.get(0).subtract(camera);
        Vec3 side = a.cross(points.get(1).subtract(camera)).normalize().scale(width);
        for (int i = 1; i < points.size(); i++) {
            Vec3 b = points.get(i).subtract(camera);
            Vec3 end = points.get(Math.min(i+1, points.size()-1)).subtract(camera);
            Vec3 next = b.cross(end.subtract(a)).normalize().scale(width);
            if (next.dot(side) < 0) next = next.scale(-1);
            strip(a,b,side,next,2.1,rgb,alpha*.18f);
            strip(a,b,side,next,1,rgb,alpha*.72f);
            strip(a,b,side,next,.36,0xFAF5FF,alpha);
            a = b;
            side = next;
        }
    }

    private void strip(Vec3 a, Vec3 b, Vec3 left, Vec3 right, double scale, int rgb, float alpha) {
        double lx = left.x * scale, ly = left.y * scale, lz = left.z * scale;
        double rrx = right.x * scale, rry = right.y * scale, rrz = right.z * scale;
        vertex(a.x - lx, a.y - ly, a.z - lz, 0, 1, rgb, alpha);
        vertex(b.x - rrx, b.y - rry, b.z - rrz, 1, 1, rgb, alpha);
        vertex(b.x + rrx, b.y + rry, b.z + rrz, 1, 0, rgb, alpha);
        vertex(a.x + lx, a.y + ly, a.z + lz, 0, 0, rgb, alpha);
    }

    /** Project the glow only onto exposed full block tops. Never place light blocks. */
    void spill(Vec3 center, int rgb, float power) {
        if (camera.distanceToSqr(center) > 256 || power <= .01f) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        double radius = 1.8;
        int bx = Mth.floor(center.x), by = Mth.floor(center.y), bz = Mth.floor(center.z);
        long now = level.getGameTime();
        SpillCache cached = null;
        for (SpillCache c : SPILL_CACHE) {
            if (c.level == level && c.bx == bx && c.by == by && c.bz == bz && now >= c.gameTime && now - c.gameTime <= 1) {
                cached = c;
                break;
            }
        }
        if (cached == null) {
            cached = SPILL_CACHE[(spillCursor++) & 7];
            cached.level = level;
            cached.gameTime = now;
            cached.bx = bx;
            cached.by = by;
            cached.bz = bz;
            int n = 0;
            int bottom = by - 3;
            for (int x = bx - 2; x <= bx + 2; x++) {
                for (int z = bz - 2; z <= bz + 2; z++) {
                    for (int y = by; y >= bottom; y--) {
                        SCRATCH_POS.set(x, y, z);
                        var state = level.getBlockState(SCRATCH_POS);
                        if (state.isAir()) continue;
                        if (state.isCollisionShapeFullBlock(level, SCRATCH_POS)) {
                            if (y < by) {
                                cached.xs[n] = x;
                                cached.ys[n] = y;
                                cached.zs[n] = z;
                                n++;
                            }
                            break;
                        }
                        if (state.getCollisionShape(level, SCRATCH_POS).isEmpty()) continue;
                        break;
                    }
                }
            }
            cached.count = n;
        }
        for (int i = 0; i < cached.count; i++) {
            int x = cached.xs[i], y = cached.ys[i], z = cached.zs[i];
            double height = center.y - y - 1;
            if (height < 0 || height > 2.8) continue;
            double x0 = Math.max(x, center.x - radius), x1 = Math.min(x + 1, center.x + radius);
            if (x1 <= x0) continue;
            double z0 = Math.max(z, center.z - radius), z1 = Math.min(z + 1, center.z + radius);
            if (z1 <= z0) continue;
            float alpha = power * (1 - (float) height / 3);
            floorVertex(x0, y, z0, center, radius, rgb, alpha);
            floorVertex(x0, y, z1, center, radius, rgb, alpha);
            floorVertex(x1, y, z1, center, radius, rgb, alpha);
            floorVertex(x1, y, z0, center, radius, rgb, alpha);
        }
    }

    private void floorVertex(double x, int y, double z, Vec3 center, double radius, int rgb, float alpha) {
        vertex(x - camX, y + 1.008 - camY, z - camZ, (float)(.5 + (x - center.x) / (2 * radius)),
                (float)(.5 + (z - center.z) / (2 * radius)), rgb, alpha);
    }

    /** Four world-space corners, with a light-to-dark gradient along the facet. */
    void facet(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int top, int bottom) {
        vertex(a.x-camX,a.y-camY,a.z-camZ,0,0,top,1);
        vertex(b.x-camX,b.y-camY,b.z-camZ,1,0,top,1);
        vertex(c.x-camX,c.y-camY,c.z-camZ,1,1,bottom,1);
        vertex(d.x-camX,d.y-camY,d.z-camZ,0,1,bottom,1);
    }

    /** Untextured full-bright strip. Endpoint opacity permits tapered tails and soft edges. */
    void fade(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double start,double end) {
        vertex(a.x-camX,a.y-camY,a.z-camZ,0,0,color,(float)start);
        vertex(b.x-camX,b.y-camY,b.z-camZ,1,0,color,(float)start);
        vertex(c.x-camX,c.y-camY,c.z-camZ,1,1,color,(float)end);
        vertex(d.x-camX,d.y-camY,d.z-camZ,0,1,color,(float)end);
    }

    private void quad(double ax, double ay, double az, double bx, double by, double bz,
                      double sx, double sy, double sz, int rgb, float alpha) {
        vertex(ax - sx, ay - sy, az - sz, 0, 1, rgb, alpha);
        vertex(bx - sx, by - sy, bz - sz, 1, 1, rgb, alpha);
        vertex(bx + sx, by + sy, bz + sz, 1, 0, rgb, alpha);
        vertex(ax + sx, ay + sy, az + sz, 0, 0, rgb, alpha);
    }

    private void vertex(double x, double y, double z, float u, float t, int rgb, float alpha) {
        if (out == null) out = buffers.getBuffer(type);
        out.vertex(pose, (float) x, (float) y, (float) z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int)(255 * alpha))
                .uv(u, t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0, 1, 0).endVertex();
    }
}

package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.List;

/** Full-bright entity geometry goes through the shader pack's own translucent pass. */
final class GlowBatch {
    static final boolean OCULUS = net.minecraftforge.fml.ModList.get().isLoaded("oculus");
    private final MultiBufferSource.BufferSource buffers;
    private final Matrix4f pose;
    private final Vec3 camera, right, up;
    private RenderType type;
    private VertexConsumer out;

    GlowBatch(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera) {
        this.buffers = buffers;
        this.pose = pose;
        this.camera = camera;
        var q = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        right = new Vec3(new Vector3f(1,0,0).rotate(q));
        up = new Vec3(new Vector3f(0,1,0).rotate(q));
    }

    void begin(boolean glow) {
        type = RenderType.entityTranslucentEmissive(glow ? Decals.GLOW : InstinctLight.WHITE);
        out = buffers.getBuffer(type);
    }

    void end() { buffers.endBatch(type); }

    void halo(Vec3 world, float radius, int rgb, float alpha) {
        Vec3 center = world.subtract(camera);
        if (center.lengthSqr() < .04) return;
        Vec3 u = right.scale(radius), v = up.scale(radius);
        quad(center.subtract(u), center.add(u), v, rgb, alpha);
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
        left = left.scale(scale);
        right = right.scale(scale);
        vertex(a.subtract(left),0,1,rgb,alpha);
        vertex(b.subtract(right),1,1,rgb,alpha);
        vertex(b.add(right),1,0,rgb,alpha);
        vertex(a.add(left),0,0,rgb,alpha);
    }

    /** Project the glow only onto exposed full block tops. Never place light blocks. */
    void spill(Vec3 center, int rgb, float power) {
        if (camera.distanceToSqr(center) > 256 || power <= .01f) return;
        var level = Minecraft.getInstance().level;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        double radius = 1.8;
        int bottom = (int)Math.floor(center.y) - 3;
        for (int x = (int)Math.floor(center.x-radius); x <= center.x+radius; x++) {
            for (int z = (int)Math.floor(center.z-radius); z <= center.z+radius; z++) {
                for (int y = bottom+3; y >= bottom; y--) {
                    pos.set(x,y,z);
                    var state = level.getBlockState(pos);
                    if (state.isAir() || state.getCollisionShape(level,pos).isEmpty()) continue;
                    double height = center.y-y-1;
                    if (height < 0 || height > 2.8 || !state.isCollisionShapeFullBlock(level,pos)) break;
                    float alpha = power * (1 - (float)height / 3);
                    double x0 = Math.max(x,center.x-radius), x1 = Math.min(x+1,center.x+radius);
                    double z0 = Math.max(z,center.z-radius), z1 = Math.min(z+1,center.z+radius);
                    floorVertex(x0,y,z0,center,radius,rgb,alpha);
                    floorVertex(x0,y,z1,center,radius,rgb,alpha);
                    floorVertex(x1,y,z1,center,radius,rgb,alpha);
                    floorVertex(x1,y,z0,center,radius,rgb,alpha);
                    break;
                }
            }
        }
    }

    private void floorVertex(double x, int y, double z, Vec3 center, double radius, int rgb, float alpha) {
        vertex(new Vec3(x,y+1.008,z).subtract(camera), (float)(.5 + (x-center.x)/(2*radius)),
                (float)(.5 + (z-center.z)/(2*radius)), rgb, alpha);
    }

    private void quad(Vec3 a, Vec3 b, Vec3 side, int rgb, float alpha) {
        vertex(a.subtract(side),0,1,rgb,alpha);
        vertex(b.subtract(side),1,1,rgb,alpha);
        vertex(b.add(side),1,0,rgb,alpha);
        vertex(a.add(side),0,0,rgb,alpha);
    }

    private void vertex(Vec3 v, float u, float t, int rgb, float alpha) {
        out.vertex(pose,(float)v.x,(float)v.y,(float)v.z)
                .color(rgb >> 16 & 255,rgb >> 8 & 255,rgb & 255,(int)(255 * alpha))
                .uv(u,t).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,1,0).endVertex();
    }
}

package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.naboo.NabooColumn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Moving sunlight on submerged block tops. The same wave field crosses block and chunk seams. */
final class LakeCaustics {
    private static final int RADIUS = 9, STEP = 4, STRIDE = STEP + 1;
    private final BlockPos[] tops = new BlockPos[(RADIUS * 2 + 1) * (RADIUS * 2 + 1)];
    private final int[] light = new int[STRIDE * STRIDE];
    private int count;

    void sample(ClientLevel level, Vec3 eye) {
        count = 0;
        if (eye.y < 1 || level.getSkyDarken(1) < .34f) return;
        // OCEAN_FLOOR is not synced to clients. Trace down from the open surface
        // within the loaded chunk, stopping at glass roofs as well as terrain.
        var pos = new BlockPos.MutableBlockPos();
        int cx = Mth.floor(eye.x), cz = Mth.floor(eye.z);
        int bottom = Math.max(8, Mth.floor(eye.y) - RADIUS - 1);
        for (int x = cx - RADIUS; x <= cx + RADIUS; x++) for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
            if (eye.distanceToSqr(x + .5, eye.y, z + .5) > 100 || !level.hasChunk(x >> 4, z >> 4)
                    || level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) != NabooColumn.SEA_Y + 1) continue;
            var chunk = level.getChunk(x >> 4, z >> 4);
            for (int y = NabooColumn.SEA_Y; y >= bottom; y--) {
                var state = chunk.getBlockState(pos.set(x, y, z));
                if (state.getFluidState().is(FluidTags.WATER)) continue;
                if (y < NabooColumn.SEA_Y && eye.distanceToSqr(x + .5, y + 1, z + .5) < 100
                        && state.isCollisionShapeFullBlock(level, pos)) tops[count++] = pos.above();
                break;
            }
        }
    }

    void render(RenderLevelStageEvent event, Vec3 eye, float time, float day) {
        if (count == 0 || day < .34f) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var type = RenderType.entityTranslucentEmissive(InstinctLight.WHITE);
        var out = buffers.getBuffer(type);
        var matrix = event.getPoseStack().last().pose();
        for (int i = 0; i < count; i++) {
            BlockPos p = tops[i];
            float x = (float)(p.getX() - eye.x), y = (float)(p.getY() - eye.y) + .008f, z = (float)(p.getZ() - eye.z);
            if (x*x + z*z + y*y > 81) continue;
            float sun = 76 * day * day * Mth.clamp((p.getY() - 8) / 42f, 0, 1);
            if (sun < 2) continue;
            for (int j = 0; j < light.length; j++) {
                float u = (j % STRIDE) / (float)STEP, v = (j / STRIDE) / (float)STEP;
                float fade = Mth.clamp((64 - (x+u)*(x+u) - (z+v)*(z+v) - y*y) / 33, 0, 1);
                light[j] = (int)(sun * fade * ripple(p.getX() + u, p.getZ() + v, time * .029f));
            }
            for (int u = 0; u < STEP; u++) for (int v = 0; v < STEP; v++) {
                int j = u + v * STRIDE;
                if (light[j] + light[j+1] + light[j+STRIDE] + light[j+STRIDE+1] < 5) continue;
                vertex(out, matrix, x, y, z, j);
                vertex(out, matrix, x, y, z, j + STRIDE);
                vertex(out, matrix, x, y, z, j + STRIDE + 1);
                vertex(out, matrix, x, y, z, j + 1);
            }
        }
        buffers.endBatch(type);
    }

    // The crossing troughs of two refracted waves collect light in narrow moving cells.
    private static float ripple(float x, float z, float t) {
        float a = Mth.sin(x * 1.7f + .6f * Mth.sin(z * 2.5f + t) + t)
                + .8f * Mth.sin(z * 1.6f + .4f * Mth.cos(x * 2.6f - t) - t * .78f);
        float b = Mth.cos(x * 1.6f - z * 1.1f + t) + .66f * Mth.cos(x * .56f + z * 1.7f + t * .6f);
        float line = Math.max(0, 1 - 2 * Math.abs(a * b));
        return line * line * line;
    }

    private void vertex(VertexConsumer out, Matrix4f matrix, float x, float y, float z, int i) {
        out.vertex(matrix, x + (i % STRIDE) / (float)STEP, y, z + (i / STRIDE) / (float)STEP)
                .color(186, 255, 245, light[i]).uv(.5f, .5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }
}

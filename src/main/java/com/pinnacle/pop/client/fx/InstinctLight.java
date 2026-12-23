package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tapered ribbons with a violet penumbra and a silver spine. All positions are camera-relative. */
final class InstinctLight {
    static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/fx/white.png");
    private static final List<Cut> cuts = new ArrayList<>();
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static final class Cut {
        final Vec3 at, axis, normal;
        final float radius;
        final int life;
        int age;

        Cut(Vec3 at, Vec3 forward, int side, float radius, int life) {
            this.at = at;
            this.radius = radius;
            this.life = life;
            float angle = Lode.range(.22f, 1.18f);
            axis = forward.cross(UP).scale(side * Math.cos(angle)).add(0, Math.sin(angle), 0);
            normal = forward;
        }
    }

    static void cut(Vec3 at, Vec3 forward, int side, float radius, int life) {
        if (cuts.size() >= 40) cuts.remove(0);
        cuts.add(new Cut(at, forward, side, radius, life));
    }

    static void tick() { cuts.removeIf(c -> ++c.age >= c.life); }
    static void clear() { cuts.clear(); }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera,
                       Map<Integer, InstinctFx.Aura> forms) {
        if (forms.isEmpty() && cuts.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (!forms.isEmpty()) {
            var glowType = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(Decals.GLOW));
            var glow = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(glowType)
                    .setLight(LightTexture.FULL_BRIGHT);
            for (var entry : forms.entrySet()) {
                var player = mc.level.getEntity(entry.getKey());
                if (player == null || player.isInvisible() || VoxelSwarms.isPlayerHidden(player.getId())
                        || (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) continue;
                Vec3 center = player.getPosition(partial).subtract(camera).add(0, player.getBbHeight() * .52, 0);
                if (center.lengthSqr() < 2.25 || center.lengthSqr() > 48 * 48) continue;
                var aura = entry.getValue();
                float time = player.tickCount + partial;
                float fade = Math.min(1, (aura.left - partial) / 14f);
                float strength = fade * (aura.ready() ? 1 : .74f);
                ps.pushPose();
                ps.translate(center.x, center.y, center.z);
                ps.mulPose(mc.gameRenderer.getMainCamera().rotation());
                // Keep the core behind the body. Twin flares climb in opposite phases along its edges.
                haze(glow, ps.last().pose(), 0, .16f, 1.8f + .1f * Mth.sin(time * .4f), 2.8f,
                        .06f, .65f, .28f, strength);
                for (int i = 0; i < 6; i++) {
                    float u = (time * .048f + i / 6f) % 1;
                    float x = (i % 2 == 0 ? 1 : -1) * (.36f + .20f * Mth.sin(Mth.PI * u));
                    float y = 2.4f * u - .95f;
                    haze(glow, ps.last().pose(), x, y, .75f - u * .3f, 1.52f,
                            .28f, .91f, .52f, strength * Mth.sin(u * Mth.PI));
                }
                ps.popPose();
            }
            buffers.endBatch(glowType);
        }
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(WHITE));
        var builder = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type)
                .setLight(LightTexture.FULL_BRIGHT);
        var brush = new Brush(builder, ps.last().pose());
        for (var entry : forms.entrySet()) {
            var player = mc.level.getEntity(entry.getKey());
            if (player == null || player.isInvisible() || VoxelSwarms.isPlayerHidden(player.getId())
                    || (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) continue;
            Vec3 pos = player.getPosition(partial).subtract(camera);
            if (pos.lengthSqr() > 48 * 48) continue;
            var aura = entry.getValue();
            float time = player.tickCount + partial;
            float fade = Math.min(1, (aura.left - partial) / 14f);
            int count = pos.lengthSqr() > 400 ? 6 : aura.ready() ? 16 : 11;
            for (int i = 0; i < count; i++) {
                float seed = i * 2.4f;
                float phase = (time * (.047f + .005f * (i % 4)) + i * .618f) % 1;
                float envelope = Mth.sin(phase * Mth.PI);
                float height = player.getBbHeight() * (.72f + .38f * envelope + .23f * phase);
                float spin = seed + time * .046f;
                float width = (.071f + .033f * (i % 3)) * envelope;
                float power = fade * envelope * (aura.ready() ? .94f : .62f);
                brush.begin();
                for (int j = 0; j <= 10; j++) {
                    float u = j / 10f;
                    float y = .02f + height * u + phase * phase * .53f;
                    float a = spin + u * .84f + .25f * Mth.sin(8 * u + seed - time * .34f);
                    float r = .37f + .24f * Mth.sin(u * Mth.PI) + .095f * Mth.sin(u * 11 - time * .41f + seed);
                    Vec3 pt = pos.add(r * Mth.cos(a), y, r * Mth.sin(a));
                    float taper = Mth.sin(Mth.PI * u) * (1 - .69f * u);
                    brush.point(pt, width * taper, power * (.95f - .64f * u));
                }
            }
            // Two offset, counter-rotating crescents trace the feet.
            for (int sign = -1; sign <= 1; sign += 2) {
                brush.begin();
                for (int j = 0; j <= 22; j++) {
                    float u = j / 22f, a = sign * (time * .15f + 4.1f * u);
                    float r = .88f + sign * .13f;
                    Vec3 pt = pos.add(r * Mth.cos(a), .08 + .33 * u * u, r * Mth.sin(a));
                    brush.point(pt, .021f * Mth.sin(Mth.PI * u), fade * .88f);
                }
            }
        }
        for (Cut c : cuts) {
            float t = (c.age + partial) / c.life;
            float extent = Math.min(1, .38f + t * 3);
            Vec3 center = c.at.subtract(camera);
            brush.begin();
            for (int i = 0; i <= 24; i++) {
                float u = i / 24f;
                float a = (u * extent - .5f + t * .18f) * 2.65f;
                float r = c.radius * (.66f + .54f * t);
                Vec3 pt = center.add(c.axis.scale(r * Mth.sin(a))).add(c.normal.scale(r * (.72 - Mth.cos(a))));
                float width = (.045f + c.radius * .033f) * Mth.sin(u * Mth.PI) * (1 - t);
                brush.point(pt, width, Math.min(1, (1 - t) * 1.8f));
            }
        }
        buffers.endBatch(type);
    }

    private static void haze(VFXBuilders.WorldVFXBuilder builder, Matrix4f pose, float x, float y, float w, float h,
                             float r, float g, float b, float alpha) {
        builder.setColorRaw(r, g, b).setAlpha(alpha).renderQuad(pose, new Vector3f[] {
                new Vector3f(x - w, y - h, -.12f), new Vector3f(x + w, y - h, -.12f),
                new Vector3f(x + w, y + h, -.12f), new Vector3f(x - w, y + h, -.12f)
        });
    }

    private static final class Brush {
        final VFXBuilders.WorldVFXBuilder builder;
        final Matrix4f pose;
        final Vector3f[] quad = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
        Vec3 prev, edge;

        Brush(VFXBuilders.WorldVFXBuilder builder, Matrix4f pose) {
            this.builder = builder;
            this.pose = pose;
        }

        void begin() { prev = null; edge = Vec3.ZERO; }

        void point(Vec3 p, float width, float power) {
            if (prev != null) {
                Vec3 next = p.subtract(prev).cross(p).normalize().scale(width);
                if (p.lengthSqr() > .65 && prev.lengthSqr() > .65 && power > .015f) {
                    layer(p, next, 3.6f, .06f, .69f, .27f, power * .15f);
                    layer(p, next, 1.65f, .35f, 1, .56f, power * .42f);
                    layer(p, next, .64f, .86f, 1, .89f, power);
                }
                edge = next;
            }
            prev = p;
        }

        void layer(Vec3 p, Vec3 next, float w, float r, float g, float b, float alpha) {
            vertex(0, prev, edge, -w);
            vertex(1, p, next, -w);
            vertex(2, p, next, w);
            vertex(3, prev, edge, w);
            builder.setColorRaw(r, g, b).setAlpha(alpha).renderQuad(pose, quad);
        }

        void vertex(int i, Vec3 center, Vec3 axis, float width) {
            quad[i].set((float) (center.x + axis.x * width), (float) (center.y + axis.y * width),
                    (float) (center.z + axis.z * width));
        }
    }

    private InstinctLight() {}
}

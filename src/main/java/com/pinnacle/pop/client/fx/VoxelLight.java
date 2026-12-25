package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.power.impl.VoxelSwarm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Additive prism energy layer for Voxel Swarm & Voxel Legion:
 * renders the player's command nexus aura, dash comet ribbons, hunting stream wakes,
 * player-to-stream energy conduits, and curved prism slash crescents.
 * All geometry is camera-relative in {@code AFTER_PARTICLES}.
 */
final class VoxelLight {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Map<Integer, Integer> AURAS = new HashMap<>();
    private static final List<Cut> CUTS = new ArrayList<>();
    private static final List<VoxelSwarms.DashTrail> DASH_TRAILS = new ArrayList<>();
    private static final List<VoxelSwarms.StreamTrail> STREAM_TRAILS = new ArrayList<>();

    private static final class Cut {
        final Vec3 at, axis, normal;
        final float radius;
        final int life;
        int age;

        Cut(Vec3 at, Vec3 forward, int side, float radius, int life) {
            this.at = at;
            this.radius = radius;
            this.life = Math.max(1, life);
            float angle = Lode.range(0.24f, 1.15f);
            Vec3 safeFwd = forward.lengthSqr() > 1e-4 ? forward.normalize() : new Vec3(0, 0, 1);
            Vec3 perp = safeFwd.cross(UP);
            if (perp.lengthSqr() < 1e-4) perp = safeFwd.cross(new Vec3(1, 0, 0));
            this.axis = perp.normalize().scale(side * Math.cos(angle)).add(0, Math.sin(angle), 0);
            this.normal = safeFwd;
        }
    }

    static void startAura(int casterId, int duration) {
        AURAS.put(casterId, Math.max(1, duration));
    }

    static void endAura(int casterId) {
        AURAS.remove(casterId);
    }

    static void cut(Vec3 at, Vec3 forward, int side, float radius, int life) {
        if (CUTS.size() >= 40) CUTS.remove(0);
        CUTS.add(new Cut(at, forward, side, radius, life));
    }

    static void tick() {
        CUTS.removeIf(c -> ++c.age >= c.life);
        AURAS.entrySet().removeIf(e -> {
            int next = e.getValue() - 1;
            if (next <= 0) return true;
            e.setValue(next);
            return false;
        });
    }

    static void clear() {
        AURAS.clear();
        CUTS.clear();
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        DASH_TRAILS.clear();
        STREAM_TRAILS.clear();
        VoxelSwarms.collectDashTrails(mc, partial, DASH_TRAILS);
        VoxelSwarms.collectStreamTrails(partial, STREAM_TRAILS);

        if (AURAS.isEmpty() && CUTS.isEmpty() && DASH_TRAILS.isEmpty() && STREAM_TRAILS.isEmpty()) return;

        // 1. Soft additive haze behind active legion commanders (third person / onlookers).
        if (!AURAS.isEmpty()) {
            var glowType = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(
                    RenderTypeToken.createCachedToken(Decals.GLOW));
            var glow = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(glowType)
                    .setLight(LightTexture.FULL_BRIGHT);
            for (var entry : AURAS.entrySet()) {
                Entity caster = mc.level.getEntity(entry.getKey());
                if (caster == null || caster.isInvisible() || isFirstPersonSelf(mc, caster)) continue;
                Vec3 center = caster.getPosition(partial).subtract(camera).add(0, caster.getBbHeight() * 0.52, 0);
                if (center.lengthSqr() < 2.25 || center.lengthSqr() > 64 * 64) continue;
                float time = caster.tickCount + partial;
                float fade = Math.min(1f, (entry.getValue() - partial) / 14f);
                ps.pushPose();
                ps.translate(center.x, center.y, center.z);
                ps.mulPose(mc.gameRenderer.getMainCamera().rotation());
                haze(glow, ps.last().pose(), 0f, 0.14f, 1.85f + 0.12f * Mth.sin(time * 0.38f), 2.75f,
                        0.07f, 0.82f, 0.33f, fade * 0.85f);
                ps.popPose();
            }
            buffers.endBatch(glowType);
        }

        // 2. Layered additive prism ribbons (auras, dash comet trails, stream wakes, conduits, slash cuts).
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(
                RenderTypeToken.createCachedToken(InstinctLight.WHITE));
        var builder = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type)
                .setLight(LightTexture.FULL_BRIGHT);
        var brush = new Brush(builder, ps.last().pose());

        // Command Nexus Aura ribbons & foot crescents
        for (var entry : AURAS.entrySet()) {
            Entity caster = mc.level.getEntity(entry.getKey());
            if (caster == null || caster.isInvisible()) continue;
            boolean selfFp = isFirstPersonSelf(mc, caster);
            Vec3 pos = caster.getPosition(partial).subtract(camera);
            if (pos.lengthSqr() > 64 * 64) continue;
            float time = caster.tickCount + partial;
            float fade = Math.min(1f, (entry.getValue() - partial) / 14f);

            if (!selfFp) {
                for (int i = 0; i < 8; i++) {
                    float seed = i * 2.1f;
                    float phase = (time * (0.048f + 0.005f * (i % 3)) + i * 0.618f) % 1f;
                    float env = Mth.sin(phase * Mth.PI);
                    float height = caster.getBbHeight() * (0.78f + 0.36f * env + 0.22f * phase);
                    float spin = seed + time * 0.055f;
                    float width = (0.068f + 0.028f * (i % 3)) * env;
                    float power = fade * env * 0.88f;
                    brush.begin();
                    for (int j = 0; j <= 10; j++) {
                        float u = j / 10f;
                        float y = 0.04f + height * u + phase * phase * 0.45f;
                        float a = spin + u * 0.9f + 0.22f * Mth.sin(7f * u + seed - time * 0.3f);
                        float r = 0.42f + 0.26f * Mth.sin(u * Mth.PI) + 0.09f * Mth.sin(u * 10f - time * 0.4f + seed);
                        Vec3 pt = pos.add(r * Mth.cos(a), y, r * Mth.sin(a));
                        float taper = Mth.sin(Mth.PI * u) * (1f - 0.65f * u);
                        brush.point(pt, width * taper, power * (0.95f - 0.6f * u));
                    }
                }
            }

            float ringR = selfFp ? 1.45f : 0.95f;
            for (int sign = -1; sign <= 1; sign += 2) {
                brush.begin();
                for (int j = 0; j <= 20; j++) {
                    float u = j / 20f;
                    float a = sign * (time * 0.16f + 4.2f * u);
                    float r = ringR + sign * 0.14f;
                    Vec3 pt = pos.add(r * Mth.cos(a), 0.08 + 0.30 * u * u, r * Mth.sin(a));
                    brush.point(pt, 0.026f * Mth.sin(Mth.PI * u), fade * (selfFp ? 0.55f : 0.9f));
                }
            }
        }

        // VoxelSwarm Comet Dash Ribbons
        for (VoxelSwarms.DashTrail d : DASH_TRAILS) {
            float uEnd = d.progress();
            float uStart = Math.max(0f, uEnd - 0.58f);
            if (uEnd - uStart < 0.02f) continue;
            float fade = uEnd < 0.85f ? 1f : Math.max(0f, (1f - uEnd) / 0.15f);
            brush.begin();
            for (int i = 0; i <= 14; i++) {
                float s = i / 14f;
                float u = Mth.lerp(s, uStart, uEnd);
                Vec3 rel = VoxelSwarm.evalPath(d.start(), d.dest(), d.arcHeight(), u).add(0, 0.9, 0).subtract(camera);
                if (d.firstPersonSelf() && rel.lengthSqr() < 1.15) continue;
                float env = Mth.sin(s * Mth.PI);
                brush.point(rel, 0.16f * env, fade * (0.35f + 0.65f * s));
            }
        }

        // VoxelLegion Fluid Stream Wakes & Player Command Conduits
        for (VoxelSwarms.StreamTrail st : STREAM_TRAILS) {
            if (st.count() >= 2) {
                brush.begin();
                for (int i = st.count() - 1; i >= 0; i--) {
                    float s = 1f - (float) i / Math.max(1, st.count() - 1);
                    Vec3 rel = st.points()[i].subtract(camera);
                    float w = (st.hunting() ? 0.095f : 0.055f) * Mth.sin(s * Mth.PI * 0.85f);
                    brush.point(rel, w, (st.hunting() ? 0.85f : 0.45f) * s);
                }
            }

            if (st.hunting() && st.count() >= 1) {
                Entity caster = mc.level.getEntity(st.casterId());
                if (caster != null && caster.isAlive()) {
                    boolean selfFp = isFirstPersonSelf(mc, caster);
                    Vec3 headRel = st.points()[0].subtract(camera);
                    Vec3 anchorWorld = selfFp
                            ? caster.getPosition(partial).add(0, 0.35, 0)
                            : caster.getPosition(partial).add(0, 1.05, 0);
                    Vec3 anchorRel = anchorWorld.subtract(camera);
                    if (anchorRel.distanceToSqr(headRel) > 2.25) {
                        Vec3 midRel = anchorRel.lerp(headRel, 0.5).add(0, 0.65, 0);
                        float time = caster.tickCount + partial;
                        brush.begin();
                        for (int i = 0; i <= 10; i++) {
                            float u = i / 10f;
                            float inv = 1f - u;
                            Vec3 pt = anchorRel.scale(inv * inv)
                                    .add(midRel.scale(2f * inv * u))
                                    .add(headRel.scale(u * u));
                            if (selfFp && pt.lengthSqr() < 1.1) continue;
                            float pulse = 0.65f + 0.35f * Mth.sin(time * 0.35f - u * 4.5f);
                            float w = 0.032f * Mth.sin(u * Mth.PI);
                            brush.point(pt, w, 0.48f * pulse * Mth.sin(u * Mth.PI));
                        }
                    }
                }
            }
        }

        // Prism Slash Crescents
        for (Cut c : CUTS) {
            float t = (c.age + partial) / c.life;
            float extent = Math.min(1f, 0.4f + t * 3f);
            Vec3 center = c.at.subtract(camera);
            brush.begin();
            for (int i = 0; i <= 20; i++) {
                float u = i / 20f;
                float a = (u * extent - 0.5f + t * 0.18f) * 2.6f;
                float r = c.radius * (0.68f + 0.52f * t);
                Vec3 pt = center.add(c.axis.scale(r * Mth.sin(a))).add(c.normal.scale(r * (0.72 - Mth.cos(a))));
                float width = (0.042f + c.radius * 0.032f) * Mth.sin(u * Mth.PI) * (1f - t);
                brush.point(pt, width, Math.min(1f, (1f - t) * 1.75f));
            }
        }

        buffers.endBatch(type);
    }

    private static boolean isFirstPersonSelf(Minecraft mc, Entity e) {
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    private static void haze(VFXBuilders.WorldVFXBuilder builder, Matrix4f pose, float x, float y, float w, float h,
                             float r, float g, float b, float alpha) {
        builder.setColorRaw(r, g, b).setAlpha(alpha).renderQuad(pose, new Vector3f[]{
                new Vector3f(x - w, y - h, -0.12f), new Vector3f(x + w, y - h, -0.12f),
                new Vector3f(x + w, y + h, -0.12f), new Vector3f(x - w, y + h, -0.12f)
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
                Vec3 seg = p.subtract(prev);
                Vec3 cross = seg.cross(p);
                Vec3 next = cross.lengthSqr() > 1e-6 ? cross.normalize().scale(width) : edge;
                if (p.lengthSqr() > 0.55 && prev.lengthSqr() > 0.55 && power > 0.015f) {
                    layer(p, next, 3.4f, 0.04f, 0.56f, 0.26f, power * 0.16f);
                    layer(p, next, 1.6f, 0.20f, 0.96f, 0.35f, power * 0.45f);
                    layer(p, next, 0.62f, 0.78f, 1.00f, 0.83f, power);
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

    private VoxelLight() {}
}

package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.util.ArrayList;
import java.util.List;

/** Flat, additive, animated textures laid on the ground (rune circles, shock rings, scorch glow). */
public final class Decals {
    public static final ResourceLocation RUNE = tex("rune_circle");
    public static final ResourceLocation RING = tex("shock_ring");
    public static final ResourceLocation GLOW = tex("radial_glow");

    private static final List<Decal> DECALS = new ArrayList<>();

    /** Animation callback: set radius/alpha/rotation/colour for normalised time {@code t} and age in ticks. */
    public interface Anim { void apply(Decal d, float t, float ageTicks); }

    public static final class Decal {
        final ResourceLocation tex;
        final Vec3 pos;
        final int life;
        final Anim anim;
        int age, delay;
        public float radius, alpha = 1, rot, r = 1, g = 1, b = 1;

        Decal(ResourceLocation tex, Vec3 pos, int life, int delay, Anim anim) {
            this.tex = tex; this.pos = pos; this.life = life; this.delay = delay; this.anim = anim;
        }

        public Decal color(float r, float g, float b) { this.r = r; this.g = g; this.b = b; return this; }
    }

    public static void add(ResourceLocation tex, Vec3 pos, int life, int delay, Anim anim) {
        DECALS.add(new Decal(tex, pos, life, delay, anim));
    }

    static void tick() {
        for (int i = DECALS.size() - 1; i >= 0; i--) {
            Decal d = DECALS.get(i);
            if (d.delay > 0) { d.delay--; continue; }
            if (++d.age > d.life) DECALS.remove(i);
        }
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial) {
        if (DECALS.isEmpty()) return;
        List<RenderType> used = new ArrayList<>();
        for (Decal d : DECALS) {
            if (d.delay > 0) continue;
            float age = d.age + partial;
            d.anim.apply(d, Math.min(1f, age / d.life), age);
            if (d.alpha <= 0.005f || d.radius <= 0.01f) continue;

            RenderType type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(d.tex));
            if (!used.contains(type)) used.add(type);
            var vfx = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type)
                    .setLight(LightTexture.FULL_BRIGHT).setColorRaw(d.r, d.g, d.b).setAlpha(Math.min(1f, d.alpha));

            ps.pushPose();
            ps.translate(d.pos.x, d.pos.y + 0.03, d.pos.z);
            ps.mulPose(Axis.YP.rotation(d.rot));
            float s = d.radius;
            // Counter-clockwise seen from above, so the quad faces up.
            vfx.renderQuad(ps.last().pose(), new Vector3f[]{
                    new Vector3f(-s, 0, -s), new Vector3f(-s, 0, s), new Vector3f(s, 0, s), new Vector3f(s, 0, -s)});
            ps.popPose();
        }
        for (RenderType t : used) buffers.endBatch(t);
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(PinnacleOfPower.MODID, "textures/fx/" + name + ".png");
    }

    static void clear() { DECALS.clear(); }

    private Decals() {}
}

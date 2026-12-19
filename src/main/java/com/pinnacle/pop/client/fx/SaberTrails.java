package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.Sabers.Design;
import com.pinnacle.pop.item.SaberStyle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.util.ArrayDeque;
import com.pinnacle.pop.item.SaberTuning.Dial;

/** Additive leading edges over Epic Fight's textured swing surfaces. */
final class SaberTrails {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/fx/white.png");
    private static final ArrayDeque<Segment> arcs = new ArrayDeque<>();
    private static int tick;
    record Tips(Vec3 front, Vec3 rear) {}
    private record Segment(Vec3 a, Vec3 b, int color, float thickness, int start, float subTick, float duration, int life) {}

    static void add(Design design, SaberStyle style, Tips from, Tips to, float subTick, float duration) {
        float thickness = (design == Design.CINDERWAKE ? .065f : .045f) * style.widthScale() * style.fine().scale(Dial.TRAIL);
        if (thickness == 0 || from.front.distanceToSqr(to.front)>2.25) return;
        while (arcs.size()>510) arcs.removeFirst();
        int life = style.fine().get(Dial.LINGER);
        arcs.addLast(new Segment(from.front, to.front, style.color(design), thickness, tick, subTick, duration, life));
        if (design == Design.VESPER)
            arcs.addLast(new Segment(from.rear, to.rear, style.edge(design), thickness, tick, subTick, duration, life));
    }

    static void clear() { arcs.clear(); }

    static void tick() {
        tick++;
        arcs.removeIf(arc -> tick - arc.start > arc.life);
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial) {
        if (arcs.isEmpty()) return;
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(WHITE));
        var vfx = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type).setLight(LightTexture.FULL_BRIGHT);
        Matrix4f pose = ps.last().pose();
        for (Segment arc : arcs) {
            float age = tick - arc.start + partial - arc.subTick;
            if (age <= -arc.duration || age >= arc.life) continue;
            Vec3 end = age < 0 ? arc.a.lerp(arc.b, 1 + age / arc.duration) : arc.b;
            double lengthSq = arc.a.distanceToSqr(end);
            if (lengthSq < .00001 || lengthSq > 2.25) continue;
            float fade = 1 - Mth.clamp(age / arc.life, 0, 1);
            float width = arc.thickness * fade * (.62f+.38f*fade);
            float r = (arc.color >> 16 & 255) / 255f, g = (arc.color >> 8 & 255) / 255f, b = (arc.color & 255) / 255f;
            vfx.setColorRaw(r, g, b).setAlpha(.09f * fade).renderBeam(pose, arc.a, end, width * 3.6f);
            vfx.setAlpha(.19f * fade).renderBeam(pose, arc.a, end, width * 2);
            vfx.setAlpha(.62f * fade).renderBeam(pose, arc.a, end, width);
            vfx.setColorRaw(1, 1, 1).setAlpha(.82f * fade * fade).renderBeam(pose, arc.a, end, width * .32f);
        }
        buffers.endBatch(type);
    }

    private SaberTrails() {}
}

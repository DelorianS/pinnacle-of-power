package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.compat.ChannelPose;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.power.impl.ForceSling;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

import static com.pinnacle.pop.client.fx.Lode.*;

public final class SlingFx {
    private static final int MINT = 0x59FFE1;
    private static final Color AQUA = new Color(MINT), BLUE = new Color(0x496BFF);
    private static final Color AMBER = new Color(0xFFB46B);
    private record Source(int caster, boolean heavy) {}
    private static final Map<Source, Fan> fans = new HashMap<>();
    private static final Vec3 UP = new Vec3(0,1,0);

    private static class Fan {
        final long start;
        final boolean heavy;
        final Stone[] slots;
        int target, stale;
        boolean holding;
        Fan(long start, int capacity, boolean heavy) {
            this.heavy = heavy;
            this.start = start;
            slots = new Stone[capacity];
        }
    }

    private static class Stone {
        Vec3 prev, pos, tail;
        int state, phase, age, stale;
        Stone(Vec3 at) { prev = pos = tail = at; }
        Vec3 at(float partial) { return prev.lerp(pos, stale > 1 ? 1 : partial); }
    }

    static void receive(ClientLevel level, double[] data, boolean heavy) {
        int id = (int)data[0];
        Source key = new Source(id, heavy);
        Fan fan = fans.get(key);
        if (fan == null || fan.start != (long)data[1]) {
            fan = new Fan((long)data[1], (int)data[2], heavy);
            fans.put(key, fan);
        }
        fan.stale = 0;
        fan.target = (int)data[3];
        boolean holding = data[4] > 0;
        if (fan.holding && !holding && Compat.epicFight()) ChannelPose.lift(level.getEntity(id), false);
        fan.holding = holding;
        Color tint = heavy ? AMBER : AQUA;
        boolean punched = false;
        for (int i = 5; i + 5 < data.length; i += 6) {
            int slot = (int)data[i];
            Vec3 pos = new Vec3(data[i+3],data[i+4],data[i+5]);
            var stone = fan.slots[slot];
            if (stone == null || stone.phase >= ForceSling.IMPACT) fan.slots[slot] = stone = new Stone(pos);
            stone.stale = 0;
            stone.state = (int)data[i+1];
            stone.phase = (int)data[i+2];
            stone.tail = stone.prev;
            stone.prev = stone.pos;
            stone.pos = pos;
            stone.age++;
            switch (stone.phase) {
                case ForceSling.LIFT -> {
                    if ((stone.age & 1) == 0) {
                        Vec3 dust = randomHorizontal().scale(heavy ? .73 : .27);
                        spark(level, pos.add(dust), dust.scale(-.17).add(0,.045,0), tint, BLUE, .16f, .013f, 6, 0);
                    }
                }
                case ForceSling.FLIGHT -> glow(level, pos, Vec3.ZERO, tint, BLUE, heavy ? .84f : .48f, 5, .44f);
                case ForceSling.IMPACT -> {
                    if (!punched) {
                        PowerFx.shake(pos, .105f, 4, .012f);
                        punched = true;
                    }
                    glow(level, pos, Vec3.ZERO, Color.WHITE, tint, .9f, 5, .83f);
                    for (int j = 0; j < 12; j++)
                        spark(level, pos, randomUnit().scale(range(.14f,.4f)), Color.WHITE, tint, .43f, .024f, 8, .75f);
                    Debris.burst(level, pos, heavy ? 14 : 6, heavy ? .39 : .23, .21, stone.state < 0 ? null : Block.stateById(stone.state));
                }
            }
        }
    }

    static void tick(ClientLevel level) {
        fans.entrySet().removeIf(entry -> {
            var fan = entry.getValue();
            var caster = level.getEntity(entry.getKey().caster);
            boolean stale = ++fan.stale > 4 || caster == null || !caster.isAlive();
            if (fan.holding && Compat.epicFight()) ChannelPose.lift(caster, !stale);
            for (int i = 0; i < fan.slots.length; i++) {
                Stone stone = fan.slots[i];
                if (stone != null && ++stone.stale > (stone.phase >= ForceSling.IMPACT ? 1 : 3)) fan.slots[i] = null;
            }
            return stale;
        });
    }

    static void clear() { fans.clear(); }

    static void solid(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 cam) {
        if (fans.isEmpty()) return;
        var renderer = Minecraft.getInstance().getBlockRenderer();
        for (Fan fan : fans.values()) for (int i = 0; i < fan.slots.length; i++) {
            var stone = fan.slots[i];
            // A real dropped stack already has a normal entity renderer.
            if (stone == null || stone.state < 0 || stone.phase == ForceSling.DROP) continue;
            Vec3 at = stone.at(partial).subtract(cam);
            float t = stone.age + partial;
            float s = (fan.heavy ? 1 : (.47f + .08f * (i % 3)) * Mth.clamp(t/3, 0, 1))
                    * Mth.clamp(((float)at.length() - .46f)*2, 0, 1);
            if (s < .01f) continue;
            ps.pushPose();
            ps.translate(at.x, at.y, at.z);
            if (fan.heavy) {
                float spin = (t-1) * 1.6f;
                ps.mulPose(Axis.YP.rotationDegrees(i == 0 ? -spin : spin));
                ps.mulPose(Axis.XP.rotationDegrees(spin * .67f));
                ps.scale(s, s, s);
            } else {
                ps.mulPose(Axis.YP.rotationDegrees(t * (i%2 == 0 ? 4 : -4) + i*72));
                ps.mulPose(Axis.XP.rotationDegrees(t*2.2f + i*47));
                ps.scale(s, s*.8f, s*.9f);
            }
            ps.translate(-.5,-.5,-.5);
            int light = fan.heavy ? LevelRenderer.getLightColor(Minecraft.getInstance().level,
                    BlockPos.containing(stone.pos.add(0, .6, 0))) : LightTexture.FULL_BRIGHT;
            renderer.renderSingleBlock(Block.stateById(stone.state), ps, buffers, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        buffers.endBatch();
    }

    static void halos(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial) {
        if (fans.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(InstinctLight.WHITE));
        var beam = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type).setLight(LightTexture.FULL_BRIGHT);
        for (var entry : fans.entrySet()) {
            var fan = entry.getValue();
            var pen = new ForceVisuals.Pen(beam, ps.last().pose(), fan.heavy ? AMBER.getRGB() : MINT, .88f);
            if (fan.holding && mc.player != null && mc.player.getId() == entry.getKey().caster
                    && mc.level.getEntity(fan.target) instanceof net.minecraft.world.entity.LivingEntity target) {
                Vec3 center = target.getPosition(partial).add(0, target.getBbHeight()*.52, 0);
                Vec3 axis = mc.player.getEyePosition(partial).subtract(center).normalize();
                double angle = (mc.player.tickCount + partial) * .075;
                for (int j = 0; j < 3; j++)
                    pen.ring(center, axis, .3 + target.getBbWidth()*.55, angle + j*2.094, .97, .024f);
            }
            for (int i = 0; i < fan.slots.length; i++) {
                Stone stone = fan.slots[i];
                if (stone == null || stone.phase == ForceSling.DROP) continue;
                Vec3 at = stone.at(partial);
                if (stone.phase == ForceSling.LIFT) {
                    if (stone.state < 0 && mc.level.getEntity(~stone.state) instanceof ItemEntity item) {
                        float bob = .1f * Mth.sin((item.getAge() + partial) * .1f + item.bobOffs);
                        at = item.getPosition(partial).add(0, .35 + bob, 0);
                    }
                    double phase = (stone.age + partial)*.19 + i*2.4;
                    Vec3 axis = new Vec3(.63*Math.sin(phase*.55), 1, .63*Math.cos(phase*.55)).normalize();
                    double radius = fan.heavy ? .78 : stone.state < 0 ? .27 : .44 + .04*(i%3);
                    pen.ring(at, axis, radius, phase, 3.9, .019f);
                    pen.ring(at, UP, radius*1.09, -phase, 2.15, .012f);
                } else {
                    pen.line(stone.tail.lerp(stone.prev, partial), at, .065f);
                    pen.line(stone.prev, at, .11f);
                }
            }
        }
        buffers.endBatch(type);
    }

    public static boolean hud(Minecraft mc, GuiGraphics g, int w, int h) {
        Fan fan = fans.get(new Source(mc.player.getId(), false));
        if (fan == null || !fan.holding) return false;
        int x = w/2 - (fan.slots.length*8-2)/2, y = h/2+13;
        for (int i = 0; i < fan.slots.length; i++, x+=8) {
            g.fill(x-1,y-1,x+7,y+4,0xBD071927);
            g.fill(x,y,x+6,y+3,fan.slots[i] == null ? 0xFF385666 : fan.target >= 0 ? 0xFFFFD777 : 0xFF59FFE1);
        }
        return true;
    }

    private SlingFx() {}
}

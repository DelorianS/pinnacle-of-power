package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.client.ClientState;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.impl.SilverInstinct;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.pinnacle.pop.client.fx.Lode.*;
import static com.pinnacle.pop.power.impl.SilverInstinct.*;

public final class InstinctFx {
    private static final Color SILVER = new Color(222, 255, 231);
    private static final Color ICE = new Color(102, 255, 154);
    private static final Color IRIS = new Color(27, 172, 78);
    private static final Map<Integer, Aura> forms = new HashMap<>();
    private static final List<Rush> rushes = new ArrayList<>();
    private static int flash, slipSide;

    static final class Aura {
        int left, focus;
        Vec3 previous;
        boolean ready() { return focus == MAX_FOCUS; }
    }

    private static final class Rush {
        final int caster, target;
        Vec3 point;
        int age;

        Rush(int caster, int target, Vec3 point) {
            this.caster = caster;
            this.target = target;
            this.point = point;
        }

        boolean tick(ClientLevel level) {
            Entity victim = level.getEntity(target);
            if (victim != null && victim.isAlive() && victim.distanceToSqr(point) < 36)
                point = victim.getBoundingBox().getCenter();
            double angle = age * 2.4;
            Vec3 dir = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            int side = (age & 1) == 0 ? 1 : -1;
            if (age % 2 == 0 || age >= 7) {
                punch(level.getEntity(caster), point, dir, side, 1.9);
                InstinctLight.cut(point, dir, side, 1.6f, 5);
                burst(level, point, 5, 0.37f);
            }
            return ++age >= RUSH_TICKS;
        }
    }

    static void state(ClientLevel level, int id, int left, int focus) {
        Entity player = level.getEntity(id);
        if (left <= 0) {
            forms.remove(id);
            if (player != null) {
                ring(player.position(), 2.2f, 12, 0, true);
                burst(level, player.position().add(0, 0.75, 0), 14, 0.16f);
            }
            return;
        }
        Aura aura = forms.computeIfAbsent(id, key -> new Aura());
        if (!aura.ready() && focus == MAX_FOCUS && player != null) {
            ring(player.position(), 2.6f, 9, 0, true);
            burst(level, player.position().add(0, 0.6, 0), 16, 0.33f);
        }
        aura.left = left;
        aura.focus = focus;
    }

    static void tick(ClientLevel level) {
        if (flash > 0) flash--;
        InstinctEchoes.tick();
        InstinctLight.tick();
        rushes.removeIf(r -> r.tick(level));
        forms.entrySet().removeIf(entry -> {
            Aura a = entry.getValue();
            Entity player = level.getEntity(entry.getKey());
            if (--a.left <= 0 || player != null && !player.isAlive()) return true;
            if (player == null || player.isInvisible() || VoxelSwarms.isPlayerHidden(player.getId())) return false;
            Vec3 at = player.position();
            if (near(at, 48)) {
                boolean self = firstPerson(player);
                for (int i = 0; i < (a.ready() ? 3 : 2); i++) {
                    Vec3 offset = randomHorizontal().scale(range(0.43f, 0.92f));
                    Vec3 base = at.add(offset).add(0, range(0.04f, 0.33f), 0);
                    Vec3 rise = new Vec3(-offset.z * 0.065, range(0.10f, 0.24f), offset.x * 0.065);
                    if (self && i > 0) break;
                    if (self) base = base.add(offset);
                    spark(level, base, rise, SILVER, i % 2 == 0 ? ICE : IRIS, .34f, .028f, self ? 5 : 11, 0);
                    if (!self) glow(level, base, rise.scale(.79), i == 0 ? ICE : SILVER, IRIS, .29f, 10, .4f);
                }
                if (!self && a.previous != null && at.distanceToSqr(a.previous) > .10 && player.tickCount % 2 == 0) {
                    InstinctEchoes.add(player, a.previous, Vec3.ZERO, player.getYRot(), 1, 5, false);
                }
                a.previous = at;
            }
            return false;
        });
    }

    private static boolean firstPerson(Entity e) {
        var mc = Minecraft.getInstance();
        return mc.getCameraEntity() == e && mc.options.getCameraType().isFirstPerson();
    }

    private static boolean near(Vec3 pos, double distance) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pos) < distance * distance;
    }

    static void awaken(ClientLevel level, Vec3 c) {
        ring(c, 4.8f, 6, 0, true);
        ring(c, 7, 13, 5, false);
        ring(c, 4.5f, 17, 7, false);
        // Collapse a shell of cold light into the caster, then vent it vertically.
        for (int i = 0; i < 38; i++) {
            Vec3 axis = randomHorizontal().scale(range(2.7f, 4.2f)).add(0, range(-.6f, 2.2f), 0);
            glow(level, c.add(0, .8, 0).add(axis), axis.scale(-.18), IRIS, SILVER, .22f, 6, .88f);
        }
        ClientTasks.after(level, 5, () -> {
            PowerFx.shake(c, .48f, 13, .105f);
            Debris.ripple(level, c, 4, .32f);
            for (int i = 0; i < 54; i++) {
                Vec3 h = randomHorizontal();
                Vec3 up = h.scale(range(.02f, .17f)).add(0, range(.3f, 1.1f), 0);
                spark(level, c.add(h.scale(range(1.1f, 2.2f))), up, SILVER, i % 2 == 0 ? ICE : IRIS,
                        1.3f, range(.025f, .093f), 9 + R.nextInt(7), .5f);
            }
            for (int i = 0; i < 4; i++)
                InstinctLight.cut(c.add(0, 1, 0), new Vec3(1, 0, 0).yRot(i * Mth.HALF_PI),
                        i < 2 ? 1 : -1, 3.4f, 10);
        });
    }

    static void slip(ClientLevel level, int id, Vec3 start, Vec3 end, float yaw, int side) {
        Entity player = level.getEntity(id);
        if (player == Minecraft.getInstance().player) {
            flash = 7;
            slipSide = side;
        }
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < .01) delta = Vec3.directionFromRotation(0, yaw + side * 90).scale(.76);
        for (int i = 0; i < 3; i++)
            InstinctEchoes.add(player, start.add(delta.scale(i * .28)), delta.scale(.15), yaw, side, 9 - i * 2, false);
        ring(start, 1.65f, 8, 0, false);
        for (int i = 0; i < 15; i++) {
            Vec3 p = start.add(0, range(.12f, 1.72f), 0).add(randomHorizontal().scale(.24));
            spark(level, p, delta.scale(range(-.47f, -.14f)), SILVER, IRIS, .84f, .036f, 6, 0);
        }
    }

    static void hit(ClientLevel level, int id, Vec3 at, boolean counter) {
        Entity caster = level.getEntity(id);
        Vec3 origin = caster == null ? at.add(0, 0, 1) : caster.getBoundingBox().getCenter();
        Vec3 delta = at.subtract(origin);
        Vec3 dir = delta.multiply(1, 0, 1).normalize();
        if (dir.lengthSqr() < .01) dir = randomHorizontal();
        int side = R.nextBoolean() ? 1 : -1;
        if (counter) {
            // Strike from the far side, leaving a clear view down the player's sight line.
            punch(caster, at, dir.yRot(.64f * side), side, 1.5);
            for (int i = 1; i < Math.min(42, delta.length() * 2); i++) {
                Vec3 point = origin.add(delta.normalize().scale(i * .5));
                if (!near(point, 1.2)) spark(level, point, delta.normalize().scale(.42), ICE, IRIS, .96f, .04f, 5, 0);
            }
        }
        InstinctLight.cut(at, dir, side, counter ? 2.1f : 1.45f, 7);
        burst(level, at, counter ? 19 : 11, counter ? .6f : .39f);
        PowerFx.shake(at, counter ? .18f : .10f, 5, counter ? .025f : .012f);
    }

    private static void punch(Entity caster, Vec3 point, Vec3 dir, int side, double offset) {
        float yaw = (float) Math.toDegrees(Math.atan2(dir.x, -dir.z));
        InstinctEchoes.add(caster, point.add(dir.scale(offset + .48)).add(0, -1.12, 0),
                dir.scale(.72 - offset), yaw, side, 8, true);
    }

    static void rush(ClientLevel level, int caster, int target, Vec3 at) {
        rushes.add(new Rush(caster, target, at));
        ring(at.add(0, -.8, 0), 5.5f, RUSH_TICKS, 0, true);
        PowerFx.shake(at, .18f, 8, .03f);
    }

    static void nova(ClientLevel level, Vec3 at) {
        var ground = Debris.surface(level, at.x, at.y, at.z);
        Vec3 foot = ground == null ? at.add(0, -.85, 0) : new Vec3(at.x, ground.getY() + 1, at.z);
        PowerFx.shake(at, .85f, 18, .14f);
        ring(foot, 9, 14, 0, false);
        ring(foot, 7, 17, 3, false);
        Debris.ripple(level, foot, 7, .57f);
        Debris.burst(level, foot, 16, .62, 1.7, null);
        burst(level, at, 42, 1.14f);
        for (int i = 0; i < 5; i++)
            InstinctLight.cut(at, randomHorizontal(), i % 2 == 0 ? 1 : -1, 3.2f + .55f * i, 9 + i);
        for (int i = 0; i < 36; i++) {
            Vec3 h = randomHorizontal();
            glow(level, foot.add(h.scale(range(2, 5))).add(0, .22, 0), h.scale(.075).add(0, range(.04f, .18f), 0),
                    SILVER, IRIS, range(.16f, .43f), 18 + R.nextInt(14), .85f);
        }
    }

    private static void burst(ClientLevel level, Vec3 at, int count, float speed) {
        if (!near(at, 2)) glow(level, at, Vec3.ZERO, SILVER, ICE, speed * 2.2f, 6, .88f);
        for (int i = 0; i < count; i++)
            spark(level, at, randomUnit().scale(range(.38f, 1) * speed), SILVER, i % 2 == 0 ? ICE : IRIS,
                    speed, range(.025f, .069f), 6 + R.nextInt(6), .25f);
    }

    private static void ring(Vec3 center, float radius, int life, int delay, boolean inward) {
        Decals.add(Decals.RING, center, life, delay, (d, t, age) -> {
            d.radius = .14f + radius * (inward ? (1 - t * t) : 1 - (1 - t) * (1 - t) * (1 - t));
            d.color(inward ? .42f : .83f, 1, .65f);
            d.alpha = inward ? Mth.sin(t * Mth.PI) : 1 - t;
        });
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera) {
        InstinctLight.render(ps, buffers, partial, camera, forms);
    }

    /** Return true if the form display replaces the selected power's normal cooldown label. */
    public static boolean hud(GuiGraphics g, int w, int h, Power power, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Aura aura = forms.get(mc.player.getId());
        if (aura == null) return false;
        boolean selected = power instanceof SilverInstinct;
        float pulse = .5f + .5f * Mth.sin((aura.left - partial) * .38f);
        int accent = aura.ready() ? Mth.color(0.63f + .2f * pulse, 1, .80f) | 0xFF000000 : 0xFFC3FFDB;
        int remaining = Mth.ceil(136f * (aura.left - partial) / DURATION);
        g.fillGradient(9, 9, 159, 46, 0xE3081C14, 0xBC11281E);
        g.fill(9, 9, 11, 46, accent);
        g.fill(17, 26, 153, 27, 0xFF345B47);
        g.fill(17, 26, 17 + remaining, 27, accent);
        Component name = aura.ready() ? Component.translatable("hud.pinnacleofpower.requiem")
                : Component.translatable("power.pinnacleofpower.silver_instinct");
        g.drawString(mc.font, name, 17, 15, accent);
        String time = Mth.ceil(aura.left / 20f) + "s";
        g.drawString(mc.font, time, 153 - mc.font.width(time), 15, 0xFFFFFFFF);
        int amount = Mth.floor(79 * Mth.clamp(ClientState.energy / ClientState.maxEnergy, 0, 1));
        g.fill(74, 34, 153, 39, 0xFF234833);
        g.fillGradient(74, 34, 74 + amount, 39, 0xFFD8FFE6, 0xFF49E780);
        for (int i = 0; i < MAX_FOCUS; i++) {
            int cx = 21 + 13 * i, y = 36;
            for (int dy = -4; dy <= 4; dy++) {
                int r = 4 - Math.abs(dy);
                g.fill(cx - r, y + dy, cx + r + 1, y + dy + 1, i < aura.focus ? 0xFF88FFBB : 0xFF719988);
                if (r > 0) g.fill(cx - r + 1, y + dy, cx + r, y + dy + 1,
                        i < aura.focus ? (dy < 1 ? 0xFFFFFFFF : accent) : 0xFF1D3629);
            }
        }
        if (flash > 0) {
            float t = (7 - flash + partial) / 7;
            int edge = slipSide > 0 ? 0 : w;
            for (int i = 0; i < 13; i++) {
                int sy = (i * 73 + 19) % h;
                int len = (int) (w * (.09 + .03 * (i % 5)) * (1 - t));
                g.fill(edge, sy, edge + slipSide * len, sy + 1, ((int) (155 * (1 - t)) << 24) | 0xB7FFCF);
            }
        }
        return selected;
    }

    static void clear() {
        forms.clear();
        rushes.clear();
        InstinctLight.clear();
        InstinctEchoes.clear();
        flash = 0;
    }

    private InstinctFx() {}
}

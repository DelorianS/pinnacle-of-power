package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.power.impl.OnlyTheForce;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Local light, rising sparks and twin orbits driven by the server's remaining time. */
public final class ForceAura {
    private static final int BLUE = 0x247AFF, ICE = 0x83E9FF;
    private static final Color SKY = new Color(ICE), DEEP = new Color(BLUE);
    private static final Map<Integer, Long> ends = new HashMap<>();

    public static int remaining() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return 0;
        Long end = ends.get(mc.player.getId());
        return end == null ? 0 : Math.max(0, (int)(end - mc.level.getGameTime()));
    }

    static void clear() { ends.clear(); }

    static void receive(ClientLevel level, int id, int left) {
        if (left <= 0) {
            ends.remove(id);
            return;
        }
        ends.put(id, level.getGameTime() + left);
        if (left != OnlyTheForce.DURATION || !(level.getEntity(id) instanceof Player p) || p.isInvisible()) return;
        Vec3 origin = p.position().add(0, .18, 0);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            Vec3 velocity = new Vec3(Math.cos(a), level.random.nextFloat() * 1.6, Math.sin(a));
            Lode.spark(level, origin, velocity.scale(.22 + .24 * level.random.nextFloat()),
                    Color.WHITE, SKY, .56f, .04f, 10 + i % 9, .04f);
        }
    }

    static void tick(ClientLevel level) {
        if (ends.isEmpty()) return;
        ends.entrySet().removeIf(entry -> {
            if (entry.getValue() <= level.getGameTime()
                    || !(level.getEntity(entry.getKey()) instanceof Player p) || !p.isAlive()) return true;
            if (!p.isInvisible() && !p.isSpectator() && p.distanceToSqr(Minecraft.getInstance().gameRenderer
                    .getMainCamera().getPosition()) < 48 * 48) {
                double a = level.random.nextDouble() * Math.PI * 2;
                Vec3 pos = p.position().add(.86 * Math.cos(a), level.random.nextFloat() * .65, .86 * Math.sin(a));
                Lode.glow(level, pos, new Vec3(0, .08 + .09 * level.random.nextFloat(), 0),
                        SKY, DEEP, .13f, 14, .85f);
            }
            return false;
        });
    }

    static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera) {
        if (ends.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        GlowBatch batch = new GlowBatch(buffers, pose.last().pose(), camera);
        for (var entry : ends.entrySet()) {
            if (!(mc.level.getEntity(entry.getKey()) instanceof Player p) || !p.isAlive()
                    || p.isInvisible() || p.isSpectator() || p.distanceToSqr(camera) > 96 * 96) continue;
            float left = entry.getValue() - mc.level.getGameTime() - partial;
            if (left <= 0) continue;
            float t = OnlyTheForce.DURATION - left;
            float fade = Math.min(1, left / 12);
            float burst = Math.max(0, 1 - t / 16);
            Vec3 feet = p.getPosition(partial);
            boolean first = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            batch.begin(true);
            batch.spill(feet.add(0, .25, 0), BLUE, (.85f + burst) * fade);
            if (!first) {
                float pulse = (.72f + .13f * (float)Math.cos(t * .26)) * fade;
                Vec3 center = feet.add(0, p.getBbHeight() * .52, 0);
                batch.halo(center, 1.48f + burst, 2.35f + burst, BLUE, pulse);
                // A second, narrower light catches the near side of the silhouette, including armor.
                Vec3 front = center.lerp(camera, Math.min(.38, .68 / center.distanceTo(camera)));
                batch.halo(front, .82f, 1.49f, BLUE, (.56f + .42f * burst) * pulse);
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6 + t * .036;
                    double h = (t * .046 + i * .618) % 1;
                    double r = .61 + .18 * Math.sin(a * 3);
                    Vec3 ray = feet.add(r * Math.cos(a), .08 + 1.94 * h, r * Math.sin(a));
                    batch.streak(ray.x, ray.y, ray.z, 0, .34 + burst, 0, .018f + .065f * burst,
                            ICE, (float)Math.sin(Math.PI * h) * pulse);
                }
                for (int i = 0; i < 2; i++) {
                    Vec3 tip = orbit(feet, t, i, fade);
                    batch.halo(tip, .42f, BLUE, fade);
                    batch.halo(tip, .16f, 0xE6FFFF, fade);
                    batch.streak(tip.x, tip.y, tip.z, 0, .24, 0, .019f, ICE, fade);
                }
            }
            batch.end();
            if (first && t >= 20) continue;
            batch.begin(false);
            var points = new ArrayList<Vec3>(49);
            for (int i = 0; i < 2; i++) {
                float u = (t - 4 * i) / 16;
                if (u >= 0 && u < 1) {
                    double radius = .45 + 4.4 * (1 - (1-u)*(1-u));
                    points.clear();
                    for (int n = 0; n <= 48; n++) {
                        double a = n * Math.PI / 24;
                        points.add(feet.add(radius * Math.cos(a), .11 + i * .26, radius * Math.sin(a)));
                    }
                    batch.arc(points, .058f, 1-u, i == 0 ? BLUE : ICE);
                }
                if (first) continue;
                points.clear();
                for (int n = 16; n >= 0; n--) points.add(orbit(feet, t - n * .65f, i, fade));
                batch.arc(points, .017f, .85f * fade, i == 0 ? BLUE : ICE);
            }
            batch.end();
        }
    }

    private static Vec3 orbit(Vec3 center, float t, int i, float fade) {
        double a = .155 * t + i * Math.PI;
        double r = (.85 + .12 * Math.cos(t * .1)) * fade;
        return center.add(Math.cos(a) * r, .95 + Math.sin(a * 1.34) * .74 * fade, Math.sin(a) * r);
    }
}

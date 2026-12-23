package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.net.CombatCue;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

/** A brief palm flare with two counter-rotating strands. Sample it at render time so it
 * stays attached through movement, camera changes and low frame rates. */
final class Witchfire {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int MIST = 0x118636, CORE = 0xE1FFAD;
    private static final Color SMOKE = new Color(0x38984F);

    // Only this eddy stays behind when the caster moves. Emit once per accepted cast.
    static void mist(Entity actor) {
        var camera = Minecraft.getInstance().getCameraEntity();
        if (actor == null || actor.isInvisible() || camera == null || actor.distanceToSqr(camera) > 24 * 24) return;
        for (int i = 0; i < 8; i++) {
            Vec3 radial = Vec3.directionFromRotation(0, i * 45);
            Vec3 drift = radial.yRot(1.1f).scale(.027).add(0, .022 + .009 * (i % 3), 0);
            Lode.smoke(actor.level(), actor.position().add(radial.scale(.44)).add(0, .18, 0),
                    drift, SMOKE, .65f, 14 + i, .36f);
        }
    }

    static void draw(GlowBatch g, Entity actor, Vec3 camera, float age, float partial, int tint, boolean fine) {
        if (!(actor instanceof Player player) || !player.isAlive() || player.isInvisible()) return;
        Vec3 origin = player.getPosition(partial);
        double distance = origin.distanceToSqr(camera);
        if (distance > 32 * 32) return;
        var mc = Minecraft.getInstance();
        boolean first = actor == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        float t = age / CombatCue.CONJURE.ticks;
        float fade = Mth.clamp(age * .55f, 0, 1) * (1 - t * t) * (1 - t * t);
        if (fade <= 0) return;
        fine &= distance < 16 * 16;
        Vec3 forward = Vec3.directionFromRotation(0, Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
        Vec3 side = forward.cross(UP);
        Vec3 rise = UP;
        if (first) {
            var view = mc.gameRenderer.getMainCamera();
            forward = new Vec3(view.getLookVector());
            rise = new Vec3(view.getUpVector());
            side = new Vec3(view.getLeftVector()).scale(-1);
            origin = camera.add(forward.scale(.82)).add(rise.scale(-.39));
        } else if (fine && distance < 100) {
            g.spill(origin.add(0, .6, 0), tint, .48f * fade);
        }

        for (int sign = -1; sign <= 1; sign += 2) {
            Vec3 palm = null;
            if (!first && fine && Compat.epicFight()) palm = wrist(player, origin, partial, sign);
            if (palm == null) {
                palm = first ? origin.add(side.scale(.52 * sign))
                        : origin.add(side.scale(.40 * sign)).add(forward.scale(.05)).add(0, player.getBbHeight() * .49, 0);
            }
            // Bring the surface light just beyond the sleeve. The depth test still hides
            // the far hand behind the torso and both hands behind walls.
            if (!first) palm = palm.add(camera.subtract(palm).normalize().scale(.17));
            flame(g, palm, rise, side, forward, age, sign, first ? .38f : 1.12f, fade, tint, fine);
        }
    }

    private static Vec3 wrist(Player player, Vec3 origin, float partial, int sign) {
        var matrix = SaberSockets.wrist(player, sign > 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, partial);
        return matrix == null ? null : origin.add(yesman.epicfight.api.utils.math.OpenMatrix4f.transform(matrix, Vec3.ZERO))
                .add(0, .09, 0);
    }

    private static void flame(GlowBatch g, Vec3 palm, Vec3 up, Vec3 side, Vec3 forward,
                              float age, int sign, float scale, float fade, int tint, boolean fine) {
        float pulse = scale * (1 + .1f * Mth.sin(age * 1.22f + sign));
        g.halo(palm, .58f * pulse, MIST, fade * .55f);
        g.halo(palm, .32f * pulse, tint, fade * .93f);
        int steps = fine ? 12 : 5;
        for (int strand = 0; strand < 2; strand++) {
            Vec3 last = palm;
            float phase = sign * (age * .43f + strand * Mth.PI);
            for (int i = 1; i <= steps; i++) {
                float u = (float) i / steps;
                float angle = phase - sign * u * (strand == 0 ? 6 : -5);
                float radius = scale * (.045f + .093f * Mth.sin(u * Mth.PI));
                Vec3 point = palm.add(up.scale(scale * u * (strand == 0 ? .62 : .44)))
                        .add(side.scale(radius * Mth.cos(angle) + sign * scale * u * u * .11))
                        .add(forward.scale(radius * Mth.sin(angle)));
                float w = pulse * (1 - .83f * u);
                float alpha = fade * (1 - u * u);
                if (i % 2 == 0) g.halo(point, w * .29f, w * .42f, MIST, alpha * .30f);
                Vec3 mid = last.lerp(point, .5);
                Vec3 d = point.subtract(last).scale(1.4);
                g.streak(mid.x, mid.y, mid.z, d.x, d.y, d.z, w * .095f, tint, alpha * .9f);
                if (fine) g.streak(mid.x, mid.y, mid.z, d.x, d.y, d.z, w * .032f, CORE, alpha * .75f);
                last = point;
            }
        }
        g.halo(palm, .15f * pulse, CORE, fade);
    }
}

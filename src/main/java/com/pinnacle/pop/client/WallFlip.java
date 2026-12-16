package com.pinnacle.pop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;

import java.util.WeakHashMap;

/** Rotate around the hips, independent of the view and the active Epic Fight animation layer. */
public final class WallFlip {
    private record Spin(int tick, Vec3 axis) {}
    private static final WeakHashMap<Player, Spin> spins = new WeakHashMap<>();

    public static void start(Player player) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        spins.put(player, new Spin(player.tickCount, forward.cross(new Vec3(0, 1, 0))));
    }

    static void render(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        var rotation = rotation(player, event.getPartialTick());
        if (rotation == null) return;
        var pose = event.getPoseStack();
        double pivot = pivot(player);
        pose.translate(0, pivot, 0);
        pose.mulPose(rotation);
        pose.translate(0, -pivot, 0);
    }

    private static float pivot(Player player) { return player.getBbHeight() * .53f; }

    // The robe is batched after entities, with its vertices already relative to the camera.
    static org.joml.Matrix4f robeMatrix(Player player, float partial, Vec3 origin, org.joml.Matrix4f view) {
        var rotation = rotation(player, partial);
        if (rotation == null) return view;
        return new org.joml.Matrix4f(view).rotateAround(rotation, (float)origin.x,
                (float)origin.y + pivot(player), (float)origin.z);
    }

    private static Quaternionf rotation(Player player, float partial) {
        Spin spin = spins.get(player);
        if (spin == null) return null;
        float t = (player.tickCount - spin.tick + partial) / 12f;
        if (t >= 1 || t < 0 || player.isPassenger() || !player.isAlive()) {
            spins.remove(player);
            return null;
        }
        var mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return null;
        if (mc.screen != null && (partial == 0 || partial == 1)) return null;
        float angle = (float)(Math.PI * 2 * t * t * (3 - 2 * t));
        return new Quaternionf().rotationAxis(angle, (float)spin.axis.x, 0, (float)spin.axis.z);
    }

    private WallFlip() {}
}

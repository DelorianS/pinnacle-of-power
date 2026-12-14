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
        Player player = event.getEntity();
        Spin spin = spins.get(player);
        if (spin == null) return;
        float t = (player.tickCount - spin.tick + event.getPartialTick()) / 12f;
        if (t >= 1 || t < 0 || player.isPassenger() || !player.isAlive()) {
            spins.remove(player);
            return;
        }
        var mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
        if (mc.screen != null && (event.getPartialTick() == 0 || event.getPartialTick() == 1)) return;
        var pose = event.getPoseStack();
        double pivot = player.getBbHeight() * .53;
        float angle = (float)(Math.PI * 2 * t * t * (3 - 2 * t));
        pose.translate(0, pivot, 0);
        pose.mulPose(new Quaternionf().rotationAxis(angle, (float)spin.axis.x, 0, (float)spin.axis.z));
        pose.translate(0, -pivot, 0);
    }

    private WallFlip() {}
}

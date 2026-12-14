package com.pinnacle.pop.util;

import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.net.FxPacket;
import com.pinnacle.pop.net.Network;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/** Server-side helpers for sending effects and sounds. */
public class Fx {
    /** Sends an effect to every player within {@code range} of {@code at}. */
    public static void send(ServerLevel level, Vec3 at, double range, int kind, double... data) {
        Network.CH.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(at.x, at.y, at.z, range, level.dimension())), new FxPacket(kind, data));
    }

    /** Camera shake + FOV punch (Lodestone screenshake on the client). */
    public static void impact(ServerLevel level, Vec3 pos, double radius, float shake, int ticks, float fovPunch) {
        send(level, pos, radius, FxKind.SHAKE, pos.x, pos.y, pos.z, shake, ticks, fovPunch);
    }

    public static void ring(ServerLevel l, ParticleOptions p, Vec3 c, double radius, int points, double yOff) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            l.sendParticles(p, c.x + Math.cos(a) * radius, c.y + yOff, c.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    public static void line(ServerLevel l, ParticleOptions p, Vec3 a, Vec3 b, double step) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        if (len < 1e-4) return;
        Vec3 dir = d.scale(1 / len);
        for (double t = 0; t <= len; t += step) {
            Vec3 q = a.add(dir.scale(t));
            l.sendParticles(p, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    public static void sound(ServerLevel l, Vec3 p, SoundEvent s, float vol, float pitch) {
        l.playSound(null, p.x, p.y, p.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    /** Sound with slight random pitch so repeated casts never sound identical. */
    public static void soundVar(ServerLevel l, Vec3 p, SoundEvent s, float vol, float pitch) {
        sound(l, p, s, vol, pitch * (0.92f + l.random.nextFloat() * 0.16f));
    }
}

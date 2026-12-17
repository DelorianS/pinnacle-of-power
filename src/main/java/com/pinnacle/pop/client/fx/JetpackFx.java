package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.client.jetpack.JetpackClientState;
import com.pinnacle.pop.entity.JetpackMissile;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

import static com.pinnacle.pop.client.fx.Lode.*;

/** Client-side Lodestone animations for jetpack missile launch, 2-stage booster flight, and detonation. */
public final class JetpackFx {
    private static final Color CORE_WHITE = new Color(255, 250, 232);
    private static final Color BOOST_GOLD = new Color(255, 168, 52);
    private static final Color BOOST_EMBER = new Color(255, 76, 20);
    private static final Color STEAM_LIGHT = new Color(214, 222, 232);
    private static final Color SMOKE_MID = new Color(108, 110, 118);
    private static final Color SOOT_DARK = new Color(46, 44, 48);

    private JetpackFx() {}

    public static void launch(ClientLevel level, int ownerId, Vec3 pos, Vec3 dir, int stage) {
        Vec3 forward = dir.lengthSqr() > 1e-6 ? dir.normalize() : new Vec3(0, 0, 1);
        Vec3 u = forward.cross(new Vec3(0, 1, 0));
        if (u.lengthSqr() < 1e-4) u = forward.cross(new Vec3(1, 0, 0));
        u = u.normalize();
        Vec3 v = forward.cross(u).normalize();

        if (stage == 0) {
            Entity owner = level.getEntity(ownerId);
            if (owner != null) {
                JetpackClientState.recordLaunch(ownerId, owner.tickCount);
            }
            // Dorsal ejection steam burst & collar spark ring
            glow(level, pos, forward.scale(0.06), CORE_WHITE, STEAM_LIGHT, 0.42f, 6, 0.65f);
            for (int i = 0; i < 8; i++) {
                double a = i * (Math.PI * 2.0 / 8.0);
                Vec3 ring = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
                smoke(level, pos.add(ring.scale(0.12)), ring.scale(0.06).add(0, 0.06, 0),
                        STEAM_LIGHT, range(0.28f, 0.44f), 14, 0.48f);
                spark(level, pos, ring.scale(range(0.10f, 0.18f)).add(forward.scale(-0.08)),
                        CORE_WHITE, BOOST_GOLD, 0.24f, 0.025f, 7, 0.02f);
            }
            PowerFx.shake(pos, 0.08f, 4, 0.012f);
        } else {
            // Stage 2 main rocket booster ignition
            glow(level, pos, Vec3.ZERO, CORE_WHITE, BOOST_GOLD, 0.95f, 7, 0.92f);
            glow(level, pos, Vec3.ZERO, BOOST_GOLD, BOOST_EMBER, 1.45f, 10, 0.58f);
            for (int i = 0; i < 16; i++) {
                double a = i * (Math.PI * 2.0 / 16.0);
                Vec3 ring = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
                smoke(level, pos, ring.scale(0.11).subtract(forward.scale(0.12)),
                        SMOKE_MID, range(0.36f, 0.55f), 16, 0.52f);
                spark(level, pos, ring.scale(range(0.16f, 0.30f)).subtract(forward.scale(0.22)),
                        CORE_WHITE, BOOST_EMBER, 0.45f, 0.032f, 9, 0.01f);
            }
            PowerFx.shake(pos, 0.12f, 5, 0.018f);
        }
    }

    public static void trail(JetpackMissile missile) {
        Vec3 vel = missile.getDeltaMovement();
        if (vel.lengthSqr() < 1e-6) return;
        Vec3 dir = vel.normalize();
        Vec3 u = dir.cross(new Vec3(0, 1, 0));
        if (u.lengthSqr() < 1e-4) u = dir.cross(new Vec3(1, 0, 0));
        u = u.normalize();
        Vec3 v = dir.cross(u).normalize();

        boolean boosted = missile.stage() == 1;
        Vec3 prevPos = new Vec3(missile.xo, missile.yo, missile.zo);
        Vec3 curPos = missile.position();

        for (int s = 0; s < 2; s++) {
            float t = (s + 0.5f) * 0.5f;
            float phase = (missile.tickCount + t) * (boosted ? 1.55f : 0.70f);
            double helixRad = boosted ? 0.075 : 0.025;
            Vec3 helix = u.scale(Math.cos(phase) * helixRad).add(v.scale(Math.sin(phase) * helixRad));

            Vec3 tail = prevPos.lerp(curPos, t).subtract(dir.scale(0.38)).add(helix);
            glow(missile.level(), tail, Vec3.ZERO,
                    boosted ? CORE_WHITE : BOOST_GOLD,
                    boosted ? BOOST_GOLD : BOOST_EMBER,
                    boosted ? 0.32f : 0.19f,
                    boosted ? 5 : 4,
                    boosted ? 0.88f : 0.62f);
            smoke(missile.level(), tail,
                    helix.scale(0.28).add(0, 0.016, 0).subtract(dir.scale(0.05)),
                    boosted ? SMOKE_MID : STEAM_LIGHT,
                    boosted ? range(0.30f, 0.44f) : range(0.20f, 0.30f),
                    boosted ? 18 : 12,
                    boosted ? 0.46f : 0.34f);
        }

        if (boosted && (missile.tickCount & 1) == 0) {
            Vec3 tail = curPos.subtract(dir.scale(0.38));
            spark(missile.level(), tail,
                    randomUnit().scale(0.09).subtract(dir.scale(0.22)),
                    CORE_WHITE, BOOST_EMBER, 0.40f, 0.024f, 6, 0.01f);
        }
    }

    public static void impact(ClientLevel level, Vec3 at, float radius, int variantOrd) {
        Color accent = variantOrd == 0 ? BOOST_GOLD : new Color(92, 224, 255);
        glow(level, at, Vec3.ZERO, CORE_WHITE, accent, 2.2f, 9, 0.96f);
        glow(level, at, Vec3.ZERO, BOOST_GOLD, BOOST_EMBER, 3.2f, 14, 0.65f);

        for (int i = 0; i < 28; i++) {
            Vec3 dir = i < 14 ? randomHorizontal() : randomUnit();
            float speed = range(0.22f, 0.56f);
            spark(level, at, dir.scale(speed).add(0, 0.08, 0),
                    CORE_WHITE, i % 3 == 0 ? accent : BOOST_EMBER,
                    range(0.45f, 0.85f), 0.036f, 10 + R.nextInt(5), 0.028f);
        }

        for (int i = 0; i < 14; i++) {
            Vec3 out = randomUnit().multiply(0.18, 0.14, 0.18).add(0, 0.08, 0);
            smoke(level, at.add(randomUnit().scale(0.35)), out,
                    i < 6 ? SMOKE_MID : SOOT_DARK,
                    range(0.65f, 1.15f), 22 + R.nextInt(10), 0.58f);
        }

        float shake = Mth.clamp(0.28f + radius * 0.04f, 0.30f, 0.50f);
        PowerFx.shake(at, shake, 12, 0.045f);
    }
}

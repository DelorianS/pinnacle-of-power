package com.pinnacle.pop.client.fx;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.registry.common.particle.LodestoneParticleRegistry;
import team.lodestar.lodestone.systems.easing.Easing;
import team.lodestar.lodestone.systems.particle.builder.WorldParticleBuilder;
import team.lodestar.lodestone.systems.particle.data.GenericParticleData;
import team.lodestar.lodestone.systems.particle.data.color.ColorParticleData;
import team.lodestar.lodestone.systems.particle.data.spin.SpinParticleData;
import team.lodestar.lodestone.systems.particle.render_types.LodestoneWorldParticleRenderType;
import team.lodestar.lodestone.systems.particle.world.behaviors.components.SparkBehaviorComponent;

import java.awt.Color;

/** Thin wrappers over Lodestone's particle builders, tuned for this mod's look. */
public final class Lode {
    public static final RandomSource R = RandomSource.create();

    /** Additive soft glow orb. */
    public static void glow(Level l, Vec3 p, Vec3 motion, Color from, Color to, float scale, int life, float alpha) {
        WorldParticleBuilder.create(LodestoneParticleRegistry.WISP_PARTICLE)
                .setScaleData(GenericParticleData.create(scale, scale * 0.6f, 0f).setEasing(Easing.QUAD_OUT, Easing.SINE_IN).build())
                .setTransparencyData(GenericParticleData.create(alpha, alpha * 0.7f, 0f).setEasing(Easing.SINE_OUT, Easing.QUAD_IN).build())
                .setColorData(ColorParticleData.create(from, to).setEasing(Easing.QUAD_OUT).build())
                .setSpinData(SpinParticleData.createRandomDirection(R, 0.1f, 0f).build())
                .setLifetime(life)
                .setMotion(motion)
                .enableNoClip()
                .setFullBrightLighting()
                .spawn(l, p.x, p.y, p.z);
    }

    /** Streak that stretches along its velocity. */
    public static void spark(Level l, Vec3 p, Vec3 vel, Color from, Color to, float length, float width, int life, float gravity) {
        WorldParticleBuilder.create(LodestoneParticleRegistry.SPARK_PARTICLE, new SparkBehaviorComponent(GenericParticleData.create(length, length * 0.5f, 0f).build()))
                .setScaleData(GenericParticleData.create(width, 0f).setEasing(Easing.QUAD_IN).build())
                .setTransparencyData(GenericParticleData.create(1f, 0.6f, 0f).setEasing(Easing.SINE_OUT, Easing.QUAD_IN).build())
                .setColorData(ColorParticleData.create(from, to).setEasing(Easing.QUAD_OUT).build())
                .setLifetime(life)
                .setMotion(vel)
                .setGravityStrength(gravity)
                .setFullBrightLighting()
                .spawn(l, p.x, p.y, p.z);
    }

    /** Soft, non-additive smoke/dust puff. */
    public static void smoke(Level l, Vec3 p, Vec3 vel, Color color, float scale, int life, float alpha) {
        WorldParticleBuilder.create(LodestoneParticleRegistry.SMOKE_PARTICLE)
                .setRenderType(LodestoneWorldParticleRenderType.TRANSPARENT)
                .setScaleData(GenericParticleData.create(scale * 0.4f, scale, scale * 1.25f).setEasing(Easing.QUAD_OUT, Easing.SINE_OUT).build())
                .setTransparencyData(GenericParticleData.create(0f, alpha, 0f).setEasing(Easing.QUAD_OUT, Easing.SINE_IN).build())
                .setColorData(ColorParticleData.create(color, color.darker()).build())
                .setSpinData(SpinParticleData.createRandomDirection(R, 0.04f, 0f).build())
                .setLifetime(life)
                .setMotion(vel)
                .setNaturalLighting()
                .spawn(l, p.x, p.y, p.z);
    }

    public static Vec3 randomUnit() {
        double z = R.nextDouble() * 2 - 1, a = R.nextDouble() * Math.PI * 2, r = Math.sqrt(1 - z * z);
        return new Vec3(r * Math.cos(a), z, r * Math.sin(a));
    }

    public static Vec3 randomHorizontal() {
        double a = R.nextDouble() * Math.PI * 2;
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    public static float range(float a, float b) { return a + R.nextFloat() * (b - a); }

    private Lode() {}
}

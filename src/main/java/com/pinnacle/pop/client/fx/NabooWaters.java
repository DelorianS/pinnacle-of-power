package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.naboo.NabooColumn;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** The Lake Country seen from below, including the view out through the bubble windows. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class NabooWaters {
    private static final int SEA = NabooColumn.SEA_Y;
    private static final List<Vec3> lamps = new ArrayList<>();
    private static final List<Ray> rays = new ArrayList<>();
    private static final List<Mote> bloom = new ArrayList<>();
    private static final LakeCaustics caustics = new LakeCaustics();
    private static ClientLevel observed;
    private static int refresh, chime;

    private static boolean visible(Camera camera) {
        var level = Minecraft.getInstance().level;
        if (level == null || !Naboo.WORLD.equals(level.dimension().location())) return false;
        if (camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return false;
        FogType fluid = camera.getFluidInCamera();
        if (fluid == FogType.WATER) return true;
        Vec3 eye = camera.getPosition();
        return fluid == FogType.NONE && eye.y < SEA && observed == level && !lamps.isEmpty()
                && Naboo.inLake(Mth.floor(eye.x), Mth.floor(eye.z));
    }

    private static float depth(Camera camera) {
        return Mth.clamp((SEA + 1 - (float)camera.getPosition().y) / 50, 0, 1);
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || !visible(event.getCamera())) return;
        // Water normally closes in as soon as the player dives. Let the farthest
        // bubbles dissolve into blue, staying inside the client's loaded horizon.
        float horizon = Minecraft.getInstance().options.getEffectiveRenderDistance() * 15;
        float far = Math.min(horizon, 132 - 24 * depth(event.getCamera()));
        event.setNearPlaneDistance(event.getType() == FogType.WATER ? -5 : far * .12f);
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void haze(ViewportEvent.ComputeFogColor event) {
        if (!visible(event.getCamera())) return;
        var level = Minecraft.getInstance().level;
        float day = level.getSkyDarken((float)event.getPartialTick());
        float deep = depth(event.getCamera());
        // Sunlit jade shallows to indigo at depth. Retain some vanilla adaptation.
        float mix = event.getCamera().getFluidInCamera() == FogType.WATER ? .9f : .97f;
        event.setRed(Mth.lerp(mix, event.getRed(), .018f + .023f * day));
        event.setGreen(Mth.lerp(mix, event.getGreen(), .052f + day * (.40f - .28f * deep)));
        event.setBlue(Mth.lerp(mix, event.getBlue(), .135f + day * (.41f - .26f * deep)));
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (observed != level && observed != null) {
            lamps.clear();
            rays.clear();
            bloom.clear();
            refresh = 0;
            chime = 0;
            observed = null;
        }
        if (level == null || mc.player == null || mc.isPaused() || !Naboo.WORLD.equals(level.dimension().location())) return;
        observed = level;
        var camera = mc.gameRenderer.getMainCamera();
        var eye = camera.getPosition();
        if (eye.y > SEA + 1) return;
        var particles = mc.options.particles().get();
        if (--refresh <= 0) {
            refresh = 10;
            lamps.clear();
            if (Naboo.inLake(Mth.floor(eye.x), Mth.floor(eye.z))) {
                // Existing chunks or a removed fixture must never glow on their own.
                for (BlockPos pos : Naboo.lamps()) {
                    if (pos.closerToCenterThan(eye, 140) && level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                            && mc.levelRenderer.isChunkCompiled(pos)
                            && level.getBlockState(pos).is(Blocks.OCHRE_FROGLIGHT)) lamps.add(Vec3.atCenterOf(pos));
                }
            }
            rays.clear();
            if (particles != ParticleStatus.MINIMAL && visible(camera)) sampleRays(level, eye);
        }
        if (!visible(camera)) return;
        if (!lamps.isEmpty() && --chime <= 0) {
            chime = 320 + level.random.nextInt(360);
            Vec3 nearest = null;
            double best = 16 * 16;
            for (Vec3 lamp : lamps) {
                double distance = lamp.distanceToSqr(eye);
                if (distance < best) {
                    best = distance;
                    nearest = lamp;
                }
            }
            if (nearest != null) level.playLocalSound(nearest.x, nearest.y, nearest.z,
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, .48f, .59f + level.random.nextFloat() * .2f, false);
        }
        if (particles == ParticleStatus.MINIMAL) return;
        long now = level.getGameTime();
        if (particles == ParticleStatus.ALL && refresh % 5 == 0) caustics.sample(level, eye);
        // Keep the field in world space as the camera turns. Swimmers stir up a
        // short-lived glow in the same pool of cells as the slower background drift.
        bloom.removeIf(m -> now - m.born >= m.life || eye.distanceToSqr(m.center) > 21 * 21);
        int limit = particles == ParticleStatus.ALL ? 210 : 85;
        var random = level.random;
        if (refresh % 5 == 0 && bloom.size() < limit) {
            for (var swimmer : level.getEntitiesOfClass(WaterAnimal.class, AABB.ofSize(eye, 32, 24, 32))) {
                if (bloom.size() >= limit) break;
                if (!swimmer.isInWater() || swimmer.distanceToSqr(swimmer.xo, swimmer.yo, swimmer.zo) < .001) continue;
                bloom.add(new Mote(swimmer.getBoundingBox().getCenter(), now, 22, random.nextFloat() * Mth.TWO_PI));
            }
        }
        for (int i = 0; i < 8 && bloom.size() < limit - 16; i++) {
            var p = eye.add(random.nextDouble() * 28 - 14, random.nextDouble() * 16 - 8, random.nextDouble() * 28 - 14);
            if (!wet(level, BlockPos.containing(p))) continue;
            bloom.add(new Mote(p, now, 55 + random.nextInt(85), random.nextFloat() * Mth.TWO_PI));
        }
    }

    private static boolean wet(ClientLevel level, BlockPos pos) {
        return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) && level.getFluidState(pos).is(FluidTags.WATER);
    }

    /** Trace a few slanted paths from the open surface, ending at the first roof or lake bed.
     * Water checks run twice per second, never per frame, and never request a chunk. */
    private static void sampleRays(ClientLevel level, Vec3 eye) {
        int cx = Mth.floor(eye.x) >> 4, cz = Mth.floor(eye.z) >> 4;
        var pos = new BlockPos.MutableBlockPos();
        for (int i = cx - 3; i <= cx + 3; i++) for (int j = cz - 3; j <= cz + 3; j++) {
            int seed = Math.floorMod(i * 7393 ^ j * 911 ^ i * j * 523, 8161);
            double x = i * 16 + (seed & 15) + .5, z = j * 16 + (seed >> 4 & 15) + .5;
            pos.set(x, SEA + 1, z);
            if (!level.hasChunk(i, j) || !level.canSeeSky(pos)) continue;
            int length = 0;
            for (; length < 54; length++) {
                pos.set(x + .31 * length, SEA - length, z + .13 * length);
                if (!wet(level, pos)) break;
            }
            if (length >= 4) rays.add(new Ray(x, z, length, seed));
        }
    }

    private record Ray(double x, double z, int length, int seed) {
        void draw(GlowBatch batch, Vec3 eye, float time, float sun, boolean detailed) {
            double d = length * .44;
            double u = x + .31 * d, v = SEA + .75 - d, w = z + .13 * d;
            double distance = Math.sqrt(eye.distanceToSqr(u, v, w));
            // Fade before a ribbon can intersect the near plane when swimming through it.
            double drop = Mth.clamp(SEA + .75 - eye.y, 0, length);
            double offset = Math.hypot(x + drop * .31 - eye.x, z + drop * .13 - eye.z);
            float fade = Mth.clamp((float)Math.min((48 - distance) / 16, (offset - 3) / 7), 0, 1);
            if (fade <= 0) return;
            float phase = seed + time * .021f;
            float light = sun * fade * (.72f + .28f * Mth.sin(phase));
            float width = Math.min(7, .45f * length);
            batch.streak(u, v, w, .31 * d, -d, .13 * d, width, 0x72E7EF, .155f * light);
            if (!detailed) return;
            for (int k = -1; k <= 1; k++) {
                double ripple = width * (k * .29 + .08 * Mth.sin(phase + k * 4));
                batch.streak(u + ripple, v, w - .7 * ripple, .31 * d, -d, .13 * d,
                        width * .18f, 0xCEFFF1, light * (.085f + .05f * Mth.cos(phase * 1.7f + k * 2)));
            }
        }
    }

    private record Mote(Vec3 center, long born, int life, float phase) {
        void draw(GlowBatch batch, Vec3 eye, double now, float strength) {
            float age = (float)(now - born);
            float t = age / life;
            if (t < 0 || t >= 1) return;
            float wave = phase + age * .045f;
            Vec3 p = center.add(age * .007 + .19 * Mth.sin(wave), age * .005, .29 * Mth.cos(wave));
            if (p.y > SEA + .85) return;
            float dist = (float)p.distanceTo(eye);
            float fade = Mth.clamp(Math.min((18 - dist) / 7, dist - 1), 0, 1);
            float pulse = strength * fade * Mth.sin(t * Mth.PI) * (.72f + .28f * Mth.cos(wave * 2));
            if (pulse < .035f) return;
            int color = phase < 1 ? 0xB3A1FF : phase < 2 ? 0x9BFFBA : 0x36E9FF;
            batch.halo(p, .28f, color, pulse * .45f);
            batch.halo(p, .072f, 0xE1FFF6, pulse);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !visible(event.getCamera())) return;
        var mc = Minecraft.getInstance();
        var particles = mc.options.particles().get();
        if (particles == ParticleStatus.MINIMAL || observed != mc.level) return;
        var eye = event.getCamera().getPosition();
        double now = mc.level.getGameTime() + (double)event.getPartialTick();
        float time = (float)(now % 240000);
        float day = mc.level.getSkyDarken(event.getPartialTick());
        if (particles == ParticleStatus.ALL) caustics.render(event, eye, time, day);
        var batch = new GlowBatch(mc.renderBuffers().bufferSource(), event.getPoseStack().last().pose(), eye);
        batch.begin(true);
        for (Ray ray : rays) ray.draw(batch, eye, time, day * day, particles == ParticleStatus.ALL);
        for (Mote mote : bloom) mote.draw(batch, eye, now, 1 - .33f * day);
        for (Vec3 lamp : lamps) {
            double distance = lamp.distanceTo(eye);
            if (distance < 3 || distance > 132) continue;
            float fade = Mth.clamp((float)(distance - 3) / 8, 0, 1);
            // Lift the centre clear of the emitting block, keeping the surrounding
            // architecture in the depth test. Gold light pools between nearby lamps.
            Vec3 point = lamp.lerp(eye, .88 / distance);
            float pulse = (.84f + .10f * Mth.sin(time * .035f + (float)lamp.y)) * fade;
            batch.halo(point, 5.8f, 4.3f, 0xFFAE59, .39f * pulse);
            batch.halo(point, 2.4f, 1.65f, 0xFFF0AE, .63f * pulse);
        }
        batch.end();
    }

    private NabooWaters() {}
}

package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Local presentation only. Never change the shared weather save or create damaging lightning. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class KaminoStorm {
    private static final Vec3[] MASTS = {
            new Vec3(.5, 131, -59.5), new Vec3(33.5, 132, -37.5), new Vec3(-31.5, 114, -31.5),
            new Vec3(39.5, 117, 34.5), new Vec3(-35.5, 126, 42.5)
    };
    private static List<Vec3> bolt = List.of();
    private static long struck = Long.MIN_VALUE;
    private static int echo;

    private static boolean here(ClientLevel level) {
        return level != null && TrialGenerator.KAMINO.equals(level.dimension().location());
    }

    private static boolean visible(Camera camera) {
        return here(Minecraft.getInstance().level) && camera.getFluidInCamera() == FogType.NONE
                && !(camera.getEntity() instanceof LivingEntity e &&
                    (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS)));
    }

    @SubscribeEvent public static void update(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) return;
        ClientLevel level = mc.level;
        if (!here(level)) {
            echo = 0;
            bolt = List.of();
            return;
        }
        // The shader pack and vanilla renderer both read these local intensities. Vanilla handles
        // rain occlusion, roof patter and splashes without a second full-screen particle system.
        long time = level.getGameTime();
        float surge = .5f + .5f*Mth.sin((time % 12000) * Mth.TWO_PI / 600);
        level.setRainLevel(.77f + .23f*surge);
        level.setThunderLevel(.65f + .34f*surge);

        // All observers see the same mast light up, with a sound delay proportional to distance.
        if (echo > 0 && --echo == 0 && !bolt.isEmpty()) {
            var hit = bolt.get(0);
            level.playLocalSound(hit.x, hit.y, hit.z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.WEATHER, 8f, .87f, false);
        }
        long period = time / 360;
        if (time % 360 != 45 + (period*137 % 211) || struck == time) return;
        Vec3 hit = MASTS[(int)(period % MASTS.length)];
        double distance = mc.gameRenderer.getMainCamera().getPosition().distanceTo(hit);
        if (distance > 122) return;
        struck = time;
        echo = 4 + (int)(distance*.19);
        Random random = new Random(time);
        bolt = new ArrayList<>(22);
        bolt.add(hit);
        for (int i=1; i<=21; i++) {
            Vec3 last = bolt.get(i-1);
            bolt.add(last.add(random.nextGaussian()*2.6, 2 + random.nextDouble()*4, random.nextGaussian()*2.6));
        }
        if (!mc.options.hideLightningFlash().get()) level.setSkyFlashTime(2);
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || !visible(event.getCamera())) return;
        float far = Math.min(150, event.getFarPlaneDistance());
        event.setNearPlaneDistance(Math.min(far*.34f, event.getNearPlaneDistance()));
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void haze(ViewportEvent.ComputeFogColor event) {
        if (!visible(event.getCamera())) return;
        event.setRed(Mth.lerp(.46f, event.getRed(), .25f));
        event.setGreen(Mth.lerp(.46f, event.getGreen(), .34f));
        event.setBlue(Mth.lerp(.46f, event.getBlue(), .43f));
    }

    @SubscribeEvent public static void storm(RenderLevelStageEvent event) {
        // Draw after water using the world view pose, outside the shader pack's terrain pass.
        if (event.getStage()==RenderLevelStageEvent.Stage.AFTER_PARTICLES && visible(event.getCamera())) {
            KaminoSurf.render(event,Minecraft.getInstance().level);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !visible(event.getCamera())) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = event.getCamera().getPosition();
        var batch = new GlowBatch(mc.renderBuffers().bufferSource(), event.getPoseStack().last().pose(), eye);
        float age = mc.level.getGameTime() - struck + event.getPartialTick();
        if (!bolt.isEmpty() && age >= 0 && age < 7 && !mc.options.hideLightningFlash().get()) {
            batch.begin(false);
            batch.arc(bolt, .18f, 1 - age / 7, 0x8EBEFF);
            batch.end();
        }
        if (eye.y > 155 || eye.y < 68 || mc.options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL) return;
        batch.begin(true);
        // Low banks of moving spray break up the space between the pilings.
        float t = (mc.level.getGameTime()%12000 + event.getPartialTick()) * Mth.TWO_PI / 1200;
        int cx = Mth.floor(eye.x / 32), cz = Mth.floor(eye.z / 32);
        for (int x = cx-3; x <= cx+3; x++) for (int z = cz-3; z <= cz+3; z++) {
            float phase = t + (x*43 + z*29) % 61;
            Vec3 center = new Vec3(32*x + 14*Mth.sin(phase), 73+3*Mth.cos(phase), 32*z + 6*Mth.sin(phase*2));
            double distance = center.distanceToSqr(eye);
            if (distance < 20*20 || distance > 110*110) continue;
            // Keep spray parallel to the wave fronts even when the camera pitches up.
            batch.spray(center, 0xAACAD9, .18f);
        }
        batch.end();
    }

    private KaminoStorm() {}
}

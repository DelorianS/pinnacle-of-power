package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.CantinaMusician;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Spatial looping Mos Eisley Cantina Band soundtrack anchored to any active Bith musician ensemble.
 * Smoothly swells as you enter the cantina, fades cleanly outside, and pauses if the stage jukebox plays a disc.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class CantinaBandAudio extends AbstractTickableSoundInstance {
    private static final double INNER_RANGE = 11.5;
    private static final double MAX_RANGE = 32.0;
    private static final SoundEvent EVENT = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "cantina_band"));

    private static CantinaBandAudio active;

    private Vec3 anchor;
    private float targetVol;
    private float currentVol;
    private int silentTicks;

    private CantinaBandAudio(Vec3 anchor) {
        super(EVENT, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.anchor = anchor;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.NONE;
        this.x = anchor.x;
        this.y = anchor.y;
        this.z = anchor.z;
        this.volume = 0.001f;
        this.pitch = 1.0f;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        if (active != this) {
            stop();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            stop();
            active = null;
            return;
        }
        x = anchor.x;
        y = anchor.y;
        z = anchor.z;
        currentVol += (targetVol - currentVol) * 0.14f;
        volume = Mth.clamp(currentVol, 0.001f, 0.78f);
        if (targetVol <= 0.002f && currentVol <= 0.01f) {
            if (++silentTicks > 15) {
                stop();
                active = null;
            }
        } else {
            silentTicks = 0;
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (mc.player.tickCount % 4 != 0) return;

        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        AABB box = new AABB(cam, cam).inflate(MAX_RANGE);
        var musicians = mc.level.getEntitiesOfClass(CantinaMusician.class, box,
                m -> m.isAlive() && m.isPlaying());

        if (musicians.isEmpty()) {
            if (active != null) active.targetVol = 0f;
            return;
        }

        // Compute average bandstand center & closest distance for smooth lounge falloff
        double sumX = 0, sumY = 0, sumZ = 0;
        double minDistSqr = Double.MAX_VALUE;
        for (CantinaMusician m : musicians) {
            sumX += m.getX();
            sumY += m.getY() + 1.2;
            sumZ += m.getZ();
            double d2 = m.position().distanceToSqr(cam);
            if (d2 < minDistSqr) minDistSqr = d2;
        }
        int count = musicians.size();
        Vec3 center = new Vec3(sumX / count, sumY / count, sumZ / count);
        double dist = Math.sqrt(minDistSqr);

        float falloff = dist <= INNER_RANGE ? 1.0f
                : (float) Mth.clamp(1.0 - (dist - INNER_RANGE) / (MAX_RANGE - INNER_RANGE), 0.0, 1.0);
        float vol = 0.74f * falloff * falloff;

        if (active == null || !mc.getSoundManager().isActive(active)) {
            if (vol > 0.02f) {
                active = new CantinaBandAudio(center);
                active.targetVol = vol;
                mc.getSoundManager().play(active);
            }
        } else {
            active.anchor = center;
            active.targetVol = vol;
        }
    }
}

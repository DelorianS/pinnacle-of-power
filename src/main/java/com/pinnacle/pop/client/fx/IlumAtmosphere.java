package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.PlanetProfile;
import com.pinnacle.pop.trials.Ilum;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Under the ice, the three crystals answer one another. The world clock keeps sound and light together. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class IlumAtmosphere {
    private static final int CYCLE = 560;
    private record Voice(BlockPos source, int color, int beat, float pitch) {}
    private static final Voice[] CHOIR = {
            new Voice(Ilum.FOCUS, 0xBFF7FF, 0, .75f),
            new Voice(Ilum.LEFT, 0x4EEAFF, 160, .75f),
            new Voice(Ilum.CENTER, 0xC889FF, 195, 1),
            new Voice(Ilum.RIGHT, 0xFFC459, 230, 1.125f)
    };

    // Glazed sun well, four staggered skylights, then the west windows of the two rotundas.
    private record Window(BlockPos pane, Vec3 ray, float width, boolean warm) {}
    private static final Window[] WINDOWS = {
            new Window(new BlockPos(0,110,20), new Vec3(3,-14,-2), 4.5f, false),
            slit(-7), slit(-16), slit(-25), slit(-34),
            west(143,9), west(143,19), west(145,-28), west(145,-20)
    };

    private static Window slit(int z) {
        return new Window(new BlockPos((int)(1.8*Math.sin(z*.37)),113,z), new Vec3(3,-16,-2), 2.4f, false);
    }

    private static Window west(int x, int z) {
        return new Window(new BlockPos(x,104,z), new Vec3(14,-8,-2), 3.1f, true);
    }

    private static boolean present(ClientLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).getLightEmission(level, pos) > 0;
    }

    @SubscribeEvent public static void sound(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (PlanetProfile.of(level) != PlanetProfile.ILUM || mc.player == null || mc.isPaused()
                || mc.screen != null || mc.player.isShiftKeyDown()) return;
        int beat = (int)(level.getGameTime() % CYCLE);
        var camera = mc.gameRenderer.getMainCamera();
        if (camera.getFluidInCamera() != FogType.NONE) return;
        for (var voice : CHOIR) {
            BlockPos pos = voice.source;
            if (beat != voice.beat || !pos.closerToCenterThan(camera.getPosition(), 16) || !present(level,pos)) continue;
            level.playLocalSound(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5, PlanetProfile.ILUM.call,
                    SoundSource.AMBIENT, .42f, voice.pitch, false);
        }
    }

    @SubscribeEvent public static void light(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (PlanetProfile.of(level) != PlanetProfile.ILUM) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        boolean cave = Math.abs(eye.x) < 26 && eye.z > -62 && eye.z < 44;
        boolean hall = Math.abs(eye.x-160) < 22 && eye.z > -45 && eye.z < 36;
        var particles = mc.options.particles().get();
        if ((!cave && !hall) || eye.y < 86 || eye.y > 118
                || camera.getFluidInCamera() != FogType.NONE || camera.getEntity() instanceof LivingEntity e
                && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return;
        double t = level.getGameTime() + event.getPartialTick();
        var batch = new GlowBatch(mc.renderBuffers().bufferSource(), event.getPoseStack().last().pose(), eye);
        if (cave && mc.player!=null && !mc.player.isSpectator() && !mc.player.isPassenger())
            KyberLight.draw(batch,mc.player,t);
        if (particles==ParticleStatus.MINIMAL) return;
        batch.begin(true);
        for (var window : WINDOWS) {
            if (window.warm != hall || !window.pane.closerToCenterThan(eye, 44) || !level.hasChunkAt(window.pane)) continue;
            if (!level.getBlockState(window.pane).is(hall ? Blocks.GLASS : Blocks.LIGHT_BLUE_STAINED_GLASS)) continue;
            shaft(batch, window, eye, t, cave ? 0 : particles == ParticleStatus.ALL ? 18 : 6);
        }
        if (cave) for (var voice : CHOIR) {
            if (!voice.source.closerToCenterThan(eye, 39) || !present(level,voice.source)) continue;
            double age = (t + CYCLE - voice.beat) % CYCLE;
            float pulse = (float)(Math.min(1,age/6) * Math.exp(-age/42));
            float glow = .36f + .12f*(float)Math.sin(t*.045+voice.beat) + .42f*pulse;
            Vec3 tip = Vec3.atCenterOf(voice.source).add(0, .48, 0);
            batch.halo(tip, 2.6f+pulse, voice.color, glow);
            batch.halo(tip, 1.4f, .11f, 0xFFFFFF, glow);
        }
        batch.end();
    }

    private static void shaft(GlowBatch batch, Window window, Vec3 eye, double t, int count) {
        Vec3 start = Vec3.atCenterOf(window.pane);
        Vec3 half = window.ray.scale(.5);
        Vec3 mid = start.add(half);
        float fade = Mth.clamp((float)(44-start.distanceTo(eye))/12, 0, 1);
        // Fade the projection when looking down the beam or standing in it.
        Vec3 view = eye.subtract(mid);
        double depth = Mth.clamp(view.dot(half) / half.lengthSqr(), -1, 1);
        float side = (float)Math.min(1, view.subtract(half.scale(depth)).length()/4);
        int hue = window.warm ? 0xFFD992 : 0x91DFFF;
        double phase = t*.019 + start.z;
        float strength = fade*side*(.19f + .035f*(float)Math.sin(phase));
        batch.streak(mid.x,mid.y,mid.z,half.x,half.y,half.z,window.width,hue,strength);
        batch.streak(mid.x,mid.y,mid.z+.5,half.x,half.y,half.z,window.width*.24f,hue,strength*.6f);

        // Different settling speeds keep the little flecks from falling in rows.
        for (int i = 0; i < count; i++) {
            double f = (t/(320+i*13) + i*.618 + start.z + 50) % 1;
            double a = phase*.55 + i*2.4;
            double r = window.width*(.11+.077*(i%7));
            Vec3 p = start.add(window.ray.scale(f)).add(r*Math.sin(a), .24*Math.cos(a*2), r*Math.cos(a));
            if (p.distanceToSqr(eye) < 1.5) continue;
            float shine = fade*(float)Math.sin(Math.PI*f)*(.56f+.36f*(float)Math.cos(a*3));
            batch.halo(p,.17f,hue,shine*.55f);
            batch.halo(p,.066f,0xFFFDF2,shine);
        }
    }

    private IlumAtmosphere() {}
}

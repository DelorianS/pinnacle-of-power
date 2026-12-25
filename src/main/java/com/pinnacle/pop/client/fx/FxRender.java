package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Drives every client-side effect system: ticking, rendering, cleanup. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class FxRender {

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        ClientTasks.tick();
        Debris.tick();
        VoxelSwarms.tick();
        VoxelLight.tick();
        Bolts.tick();
        Decals.tick();
        InstinctFx.tick(mc.level);
        ForceLightningFx.tick(mc.level);
        SaberFx.tick(mc.level);
        BladeLight.tick();
        ForceVisuals.tick();
        ForceAura.tick(mc.level);
        AbilityFx.tick(mc.level);
        SlingFx.tick(mc.level);
        Cataclysm.tick(mc.level);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        var stage = e.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            ForceVisuals.captureView(e.getPoseStack().last().pose());
            BladeLight.prepare(Minecraft.getInstance().level, e.getPartialTick(), e.getCamera().getPosition());
        }
        boolean solid = stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        boolean glow = stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if (!solid && !glow) return;

        var cam = e.getCamera().getPosition();
        var ps = e.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float partial = e.getPartialTick();
        ps.pushPose();
        if (solid) {
            LitBuffers.finish();
            BladeLight.draw(buffers, ps.last().pose(), cam);
            BladeLight.done();
            boolean needHalos = AbilityFx.active() || SaberFx.hasHalos() || ForceLightningFx.hasHalos() || BladeSparks.active() || BladeLight.flashing();
            boolean needEmissive = AbilityFx.active() || GlowBatch.OCULUS && (Bolts.hasActive() || ForceLightningFx.hasEmissive());
            if (needHalos || needEmissive) {
                var batch = new GlowBatch(buffers, ps.last().pose(), cam);
                if (needHalos) {
                    batch.begin(true);
                    AbilityFx.light(batch,partial,cam);
                    if (SaberFx.hasHalos()) SaberFx.halos(batch, partial);
                    if (BladeLight.flashing()) BladeLight.bursts(batch, partial);
                    if (BladeSparks.active()) BladeSparks.draw(batch, partial);
                    if (ForceLightningFx.hasHalos()) ForceLightningFx.halos(batch, ps, partial);
                    batch.end();
                }
                if (needEmissive) {
                    batch.begin(false);
                    AbilityFx.draw(batch,partial,cam);
                    if (Bolts.hasActive()) Bolts.emissive(batch, partial);
                    if (GlowBatch.OCULUS && ForceLightningFx.hasEmissive()) ForceLightningFx.emissive(batch, partial);
                    batch.end();
                }
            }
            Debris.render(ps, buffers, partial, cam);
            SlingFx.solid(ps, buffers, partial, cam);
            VoxelSwarms.render(ps, buffers, partial, cam);
            InstinctEchoes.render(ps, buffers, partial, cam);
            Cataclysm.renderSolid(ps, buffers, partial, cam);
        } else {
            ps.translate(-cam.x, -cam.y, -cam.z);
            Decals.render(ps, buffers, partial);
            if (!GlowBatch.OCULUS) Bolts.render(ps, buffers, partial);
            SaberFx.fans(ps, buffers, partial);
            ForceVisuals.render(ps, buffers, partial, cam);
            SlingFx.halos(ps, buffers, partial);
            Cataclysm.renderGlow(ps, buffers, partial, cam);
        }
        ps.popPose();
        if (glow) {
            InstinctFx.render(ps, buffers, partial, cam);
            VoxelLight.render(ps, buffers, partial, cam);
            if (!GlowBatch.OCULUS) ForceLightningFx.render(ps, buffers, partial, cam);
        }
    }

    // The opaque robe pass also runs after entities. Tint the robes once they have been drawn.
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void aura(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES)
            ForceAura.render(e.getPoseStack(), Minecraft.getInstance().renderBuffers().bufferSource(),
                    e.getPartialTick(), e.getCamera().getPosition());
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) {
            VoxelSwarms.clear();
            VoxelLight.clear();
            GlowBatch.clear();
            ForceAura.clear();
            ForceLightningFx.clear();
            InstinctFx.clear();
            SaberFx.clear(); BladeLight.clear(); ForceVisuals.clear(); SlingFx.clear(); AbilityFx.clear();
            Cataclysm.clear();
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientTasks.clear(); Debris.clear(); VoxelSwarms.clear(); VoxelLight.clear();
        GlowBatch.clear(); ForceLightningFx.clear(); Bolts.clear(); Decals.clear();
        Cataclysm.clear();
        InstinctFx.clear();
        SaberFx.clear(); BladeLight.clear(); ForceVisuals.clear(); SlingFx.clear(); AbilityFx.clear();
        com.pinnacle.pop.client.ClientState.channelingSent = false;
    }

    private FxRender() {}
}

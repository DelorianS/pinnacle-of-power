package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.net.OrbitalTraffic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A distant, depth-tested formation. Rotation follows the camera, translation never does. */
@Mod.EventBusSubscriber(modid="pinnacleofpower", value=Dist.CLIENT)
public final class NightFleet {
    private static OrbitalTraffic traffic;
    private static ClientLevel observed;
    private static long received;

    public static void receive(OrbitalTraffic packet) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(packet.surface())) return;
        observed = level;
        received = level.getGameTime();
        traffic = packet;
    }

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
        traffic = null;
        observed = null;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL || traffic==null) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level!=observed || level.getGameTime()-received>60) {
            traffic=null;
            observed=null;
            return;
        }
        if (traffic.carriers()+traffic.patrols()==0 || e.getCamera().getFluidInCamera()!=FogType.NONE) return;
        float partial=e.getPartialTick();
        float night=OrbitalTraffic.visibility(level.getTimeOfDay(partial));
        night *= 1-.48f*level.getRainLevel(partial)-.24f*level.getThunderLevel(partial);
        if (night<.012f) return;

        // Same late sky pass as CapitalSky. Keep terrain depth so towers and roofs hide ships.
        PoseStack pose=new PoseStack();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(new Quaternionf(e.getCamera().rotation()).conjugate());
        float far=mc.gameRenderer.getDepthFar();
        float start=RenderSystem.getShaderFogStart(), end=RenderSystem.getShaderFogEnd();
        float[] previous=RenderSystem.getShaderColor().clone();
        double ticks=level.getGameTime()+(double)partial;
        float phase=Math.floorMod(traffic.surface().hashCode(),360);
        try {
            RenderSystem.setShaderFogStart(far);
            RenderSystem.setShaderFogEnd(far*2);
            for (int i=0;i<traffic.patrols();i++) {
                // A close pair and a higher crossing lane, with a second pair in the Core.
                int lane=i/2;
                float bearing=phase+lane*137+(i%2)*12+(float)((ticks*(.019+lane*.005))%360);
                float altitude=22+lane*9+(i%2)*4+5*Mth.sin(bearing*Mth.DEG_TO_RAD);
                vessel(pose,far,bearing,altitude,false,night,ticks,i);
            }
            for (int i=0;i<traffic.carriers();i++) {
                float bearing=phase+60*i+(float)((ticks*.008)%360);
                float altitude=58+7*Mth.sin(bearing*Mth.DEG_TO_RAD)+(i%2)*6;
                vessel(pose,far,bearing,altitude,true,night,ticks,i);
            }
        } finally {
            RenderSystem.setShaderColor(previous[0],previous[1],previous[2],previous[3]);
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
        }
    }

    private static void vessel(PoseStack pose,float far,float bearing,float altitude,
                               boolean carrier,float night,double ticks,int slot) {
        var mc=Minecraft.getInstance();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(bearing));
        pose.mulPose(Axis.XP.rotationDegrees(-altitude));
        var direction=pose.last().pose().transformDirection(new Vector3f(0,0,1));
        // Cull before walking the detailed hull mesh. Allow for ultrawide FOVs.
        if (direction.z>.18f) {
            pose.popPose();
            return;
        }
        float distance=far*(carrier?.71f:.82f);
        pose.translate(0,0,distance);
        pose.mulPose(Axis.XP.rotationDegrees(altitude));
        pose.mulPose(Axis.YP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotationDegrees((slot%2==0?1:-1)*(carrier?13:19)));
        float scale=distance*(carrier?.00046f:.00027f);
        pose.scale(scale,scale,scale);

        var buffers=mc.renderBuffers().bufferSource();
        var hull=RenderType.entityTranslucent(FleetModels.ATLAS);
        var glow=RenderType.entityTranslucentEmissive(FleetModels.ATLAS);
        float light=carrier?.75f:.56f;
        RenderSystem.setShaderColor(light*.72f,light*.86f,light,night);
        var body=buffers.getBuffer(hull);
        boolean providence=carrier && slot<traffic.dreadnaughts();
        if (providence) ProvidenceHull.distant(pose.last().pose(),body,false);
        else if (carrier) VenatorHull.distant(pose.last().pose(),body,false);
        else FleetModels.patrol(pose.last().pose(),body,false);
        buffers.endBatch(hull);
        float pulse=.84f+.1f*(float)Math.sin(ticks*.09+slot);
        RenderSystem.setShaderColor(.85f,.95f,1,night*pulse);
        var jets=buffers.getBuffer(glow);
        if (providence) ProvidenceHull.distant(pose.last().pose(),jets,true);
        else if (carrier) VenatorHull.distant(pose.last().pose(),jets,true);
        else FleetModels.patrol(pose.last().pose(),jets,true);
        buffers.endBatch(glow);
        pose.popPose();
    }
}

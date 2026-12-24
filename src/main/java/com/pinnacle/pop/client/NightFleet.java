package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** World-space orbital lanes projected onto the sky before terrain and atmospheric scattering. */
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
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY || traffic==null) return;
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

        // Use the actual sky transform, including camera roll and view bob, exactly once.
        PoseStack pose=e.getPoseStack();
        Vec3 eye=e.getCamera().getPosition();
        float far=mc.gameRenderer.getDepthFar();
        float start=RenderSystem.getShaderFogStart(), end=RenderSystem.getShaderFogEnd();
        float[] previous=RenderSystem.getShaderColor().clone();
        double ticks=level.getGameTime()+(double)partial;
        float phase=Math.floorMod(traffic.surface().hashCode(),360);
        try {
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.setShaderFogStart(far);
            RenderSystem.setShaderFogEnd(far*2);
            for (int i=0;i<traffic.patrols();i++) {
                // A close pair and a higher crossing lane, with a second pair in the Core.
                int lane=i/2;
                float bearing=phase+lane*137+(i%2)*12+(float)((ticks*(.019+lane*.005))%360);
                float altitude=22+lane*9+(i%2)*4+5*Mth.sin(bearing*Mth.DEG_TO_RAD);
                vessel(pose,eye,far,bearing,altitude,false,night,ticks,i);
            }
            for (int i=0;i<traffic.carriers();i++) {
                float bearing=phase+60*i+(float)((ticks*.008)%360);
                float altitude=58+7*Mth.sin(bearing*Mth.DEG_TO_RAD)+(i%2)*6;
                vessel(pose,eye,far,bearing,altitude,true,night,ticks,i);
            }
        } finally {
            RenderSystem.setShaderColor(previous[0],previous[1],previous[2],previous[3]);
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
        }
    }

    private static void vessel(PoseStack pose,Vec3 eye,float far,float bearing,float altitude,
                               boolean carrier,float night,double ticks,int slot) {
        var mc=Minecraft.getInstance();
        // Every observer sees the same point on the orbit. Subtract in double precision
        // before compressing the whole ship into the camera's finite projection range.
        double radius=carrier ? 24576 : 12288;
        double az=bearing*Math.PI/180, el=altitude*Math.PI/180;
        double horizontal=radius*Math.cos(el);
        Vec3 offset=new Vec3(horizontal*Math.sin(az),radius*Math.sin(el),horizontal*Math.cos(az)).subtract(eye);
        double range=offset.length();
        if (range<1 || offset.y<=0) return;
        Vec3 ray=offset.scale(1/range);
        var direction=pose.last().pose().transformDirection(new Vector3f((float)ray.x,(float)ray.y,(float)ray.z));
        if (direction.z>.18f) return;
        float distance=far*.72f;
        float size=(float)Math.min(1.25,radius/range);
        float transmission=(float)Mth.smoothstep((float)Math.min(1,ray.y*3));
        float scale=distance*size*(carrier?.00032f:.00022f);
        pose.pushPose();
        try {
            pose.translate(ray.x*distance,ray.y*distance,ray.z*distance);
            pose.mulPose(Axis.YP.rotationDegrees(bearing+90));
            pose.mulPose(Axis.ZP.rotationDegrees((slot%2==0?1:-1)*(carrier?13:19)));
            pose.scale(scale,scale,scale);

            // Both layers are colour-only. Vale uses untouched sky depth to apply its
            // clouds, and vanilla can still draw distant terrain and glass over the fleet.
            var buffers=mc.renderBuffers().bufferSource();
            var hull=RenderType.entityTranslucentEmissive(FleetModels.ATLAS);
            float light=carrier?.54f:.44f;
            var body=tinted(buffers.getBuffer(hull),light,night*transmission*.87f);
            boolean providence=carrier && slot<traffic.dreadnaughts();
            if (providence) ProvidenceHull.distant(pose.last().pose(),body,false);
            else if (carrier) VenatorHull.distant(pose.last().pose(),body,false);
            else FleetModels.patrol(pose.last().pose(),body,false);
            buffers.endBatch(hull);
            float pulse=.84f+.1f*(float)Math.sin(ticks*.09+slot);
            var jets=tinted(buffers.getBuffer(hull),.84f,night*transmission*pulse*.78f);
            if (providence) ProvidenceHull.distant(pose.last().pose(),jets,true);
            else if (carrier) VenatorHull.distant(pose.last().pose(),jets,true);
            else FleetModels.patrol(pose.last().pose(),jets,true);
            buffers.endBatch(hull);
        } finally {
            pose.popPose();
        }
    }

    // Shader packs can skip the vanilla ColorModulator uniform. Bake the dusk
    // fade and atmospheric tint into vertices without changing the close-up models.
    private static VertexConsumer tinted(VertexConsumer out,float light,float fade) {
        return new VertexConsumerWrapper(out) {
            @Override public VertexConsumer color(int r,int g,int b,int a) {
                parent.color((int)(r*light*.72f),(int)(g*light*.86f),(int)(b*light),(int)(a*fade));
                return this;
            }
        };
    }
}

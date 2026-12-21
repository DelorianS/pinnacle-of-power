package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.entity.SaberOrbit;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class SaberOrbitRenderer extends EntityRenderer<SaberOrbit> {
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/fx/white.png");
    private static final SaberStyle VIOLET=new SaberStyle(3,2,1,1);

    public SaberOrbitRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public ResourceLocation getTextureLocation(SaberOrbit orbit) { return WHITE; }

    @Override public void render(SaberOrbit orbit,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var player=orbit.caster();
        if (player==null) return;
        Vec3 center=player.getPosition(partial);
        var cut=orbit.cut();
        float beat=(orbit.level().getGameTime()-cut.getLong("at"))+partial;
        float time=orbit.tickCount+partial;
        Vec3 offset=center.subtract(orbit.getPosition(partial));
        for (int i=0;i<3;i++) {
            float a=time*.078f+i*Mth.TWO_PI/3;
            float radius=1.72f+.12f*Mth.sin(time*.14f+i);
            Vec3 at=new Vec3(radius*Mth.sin(a),1.13+.48*Mth.cos(a*2),radius*Mth.cos(a));
            float swing=0, weight=0;
            if (!cut.isEmpty() && i==cut.getInt("blade") && beat>=0 && beat<SaberOrbit.BEAT) {
                Vec3 destination=new Vec3(cut.getDouble("x"),cut.getDouble("y"),cut.getDouble("z")).subtract(center);
                float u=Mth.clamp(beat/SaberOrbit.IMPACT,0,1);
                float v=Math.max(0,(beat-SaberOrbit.IMPACT)/(SaberOrbit.BEAT-SaberOrbit.IMPACT));
                weight=u*u*(1-v*v*(3-2*v));
                Vec3 arc=new Vec3(destination.z,0,-destination.x).normalize().scale((i==1?-1:1)*1.4);
                at=at.lerp(destination,weight).add(arc.scale(Mth.sin(weight*Mth.PI)));
                swing=Mth.TWO_PI*Mth.clamp((beat-5)/8,0,1);
            }
            pose.pushPose();
            Vec3 pos=offset.add(at);
            pose.translate(pos.x,pos.y,pos.z);
            pose.mulPose(Axis.YP.rotation(a));
            pose.mulPose(Axis.XP.rotation(.25f+.65f*weight));
            pose.mulPose(Axis.ZP.rotation(1.1f+.4f*Mth.sin(a)+swing));
            SaberRenderer.renderSaber(pose,buffers,Design.SOLSTICE,VIOLET,time,1,Math.min(1,time/5),0,false,LightTexture.FULL_BRIGHT);
            ReturningSaberRenderer.fan(buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)),
                    pose.last().pose(),1.54f,VIOLET.color(Design.SOLSTICE),.25f+1.75f*weight);
            pose.popPose();
        }
    }
}

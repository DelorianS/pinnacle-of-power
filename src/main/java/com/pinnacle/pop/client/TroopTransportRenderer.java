package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.fleet.TroopTransport;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The same timeline drives the airframe, both sliding doors, the steps and the four dismounts. */
public final class TroopTransportRenderer extends EntityRenderer<TroopTransport> {
    private static final TransportModel MODEL = new TransportModel();
    private static final ResourceLocation BLUE = CloneCrewRenderer.uniform("bridge");
    private static final ResourceLocation GOLD = CloneCrewRenderer.uniform("marshal");
    private final CloneCrewRenderer.CrewModel<FieldClone> passenger = new CloneCrewRenderer.CrewModel<>();

    public TroopTransportRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 2.6f;
    }

    @Override public ResourceLocation getTextureLocation(TroopTransport ship) { return FleetModels.ATLAS; }

    static void project(PoseStack ps,MultiBufferSource buffers) {
        var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(FleetModels.ATLAS));
        var mat=ps.last().pose();
        MODEL.hull.draw(mat,out,155);
        MODEL.forwardDoor.draw(mat,out,135);
        MODEL.aftDoor.draw(mat,out,135);
        MODEL.lights.draw(mat,out,225);
    }

    private static float smooth(float tick,float start,float end) {
        float u=Mth.clamp((tick-start)/(end-start),0,1);
        return u*u*(3-2*u);
    }

    @Override public void render(TroopTransport ship,float yaw,float partial,PoseStack ps,MultiBufferSource buffers,int light) {
        float t=ship.age()+partial;
        float approach=1-smooth(t,20,77);
        float climb=smooth(t,TroopTransport.LIFTOFF,TroopTransport.END-16);
        float thrust=.18f+.38f*approach+.76f*climb;
        float doors=smooth(t,63,84)-smooth(t,127,148);
        float steps=smooth(t,74,86)-smooth(t,118,130);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180+approach*14));
        ps.mulPose(Axis.XP.rotationDegrees(approach*11-22*climb+.45f*Mth.sin(t*.087f)));
        ps.mulPose(Axis.ZP.rotationDegrees(-12*approach+9*climb+.61f*Mth.cos(t*.107f)));

        var out=buffers.getBuffer(VenatorHull.Skin.SOLID);
        MODEL.hull.draw(ps.last().pose(),out,255,light);
        MODEL.lights.draw(ps.last().pose(),out,255);
        ps.pushPose();
        ps.translate(0,0,2.25*doors);
        MODEL.forwardDoor.draw(ps.last().pose(),out,255,light);
        ps.translate(0,0,-4.5*doors);
        MODEL.aftDoor.draw(ps.last().pose(),out,255,light);
        ps.popPose();

        for(int index=0;index<2;index++) {
            int s=2*index-1;
            ps.pushPose();
            ps.translate(s*1.62,.245,-.22);
            ps.mulPose(Axis.ZP.rotationDegrees(s*(-171+152*steps)));
            MODEL.steps[index].draw(ps.last().pose(),out,255,light);
            ps.popPose();
        }
        if (t>=61 && t<TroopTransport.DEPLOY) {
            for(int seat=0;seat<4;seat++) {
                int s=seat<2 ? 1 : -1;
                float move=smooth(t,84+seat,100);
                float fall=Mth.clamp((t-93)/7,0,1);
                ps.pushPose();
                ps.translate(s*(.78+move*2.22),.365-2.405*fall*fall,seat%2==0 ? 1 : -1);
                ps.mulPose(Axis.YP.rotationDegrees(-90*s));
                ps.scale(-1,-1,1);
                ps.translate(0,-1.5,0);
                passenger.ride(t,seat);
                passenger.renderToBuffer(ps,buffers.getBuffer(RenderType.entityCutoutNoCull(seat<2?BLUE:GOLD)),
                        light,OverlayTexture.NO_OVERLAY,1,1,1,1);
                ps.popPose();
            }
        }
        ps.translate(0,0,-4.89);
        ps.scale(1,1,thrust+.05f*Mth.sin(t*.96f));
        ps.translate(0,0,4.89);
        MODEL.plume.draw(ps.last().pose(),buffers.getBuffer(RenderType.entityTranslucentEmissive(FleetModels.ATLAS)),
                (int)(105+103*thrust));
        ps.popPose();
        super.render(ship,yaw,partial,ps,buffers,light);
    }
}

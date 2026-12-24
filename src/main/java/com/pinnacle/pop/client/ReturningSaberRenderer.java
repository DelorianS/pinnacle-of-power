package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberTuning.Dial;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** A tapered sweep in the spinning blade plane, using the same emitter dimensions as the handheld mesh. */
public final class ReturningSaberRenderer extends EntityRenderer<ReturningSaber> {
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/fx/white.png");

    public ReturningSaberRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public ResourceLocation getTextureLocation(ReturningSaber flight) { return WHITE; }

    @Override public void render(ReturningSaber flight,float yaw,float partial,PoseStack ps,MultiBufferSource buffers,int light) {
        if(!(flight.model().getItem() instanceof SaberItem item)) return;
        var style=SaberStyle.read(flight.model());
        float t=flight.tickCount+partial;
        ps.pushPose();
        ps.mulPose(Axis.YP.rotation(t*.082f));
        ps.mulPose(Axis.XP.rotation(.79f+.22f*Mth.sin(t*.27f)));
        ps.mulPose(Axis.ZP.rotation(t*1.09f));
        SaberRenderer.renderSaber(ps,buffers,item.design,style,t,1,1,0,item.form==com.pinnacle.pop.item.SaberForm.MERIDIAN,light);
        var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        float length=style.fine().scale(Dial.LENGTH);
        float tip=switch(item.design) {
            case SOLSTICE, DARKSABER -> .245f+1.30f*length;
            case CINDERWAKE -> .325f+1.52f*length;
            case VESPER -> .445f+1.13f*length;
        };
        int tint=style.color(item.design);
        fan(out,ps.last().pose(),tip,tint,flight.returning()?2.9f:2.2f);
        if(item.design==Design.VESPER) fan(out,ps.last().pose(),-tip,style.edge(item.design),2.15f);
        ps.popPose();
    }

    static void fan(VertexConsumer out,Matrix4f pose,float tip,int tint,float extent) {
        for(int i=0;i<18;i++) {
            float a=i/18f,b=(i+1)/18f;
            for(int band=0;band<2;band++) {
                float r=band==0?.26f:.914f, end=band==0?.914f:.96f;
                point(out,pose,a,extent,r*tip,tint,band==0?0:192);
                point(out,pose,a,extent,end*tip,tint,band==0?170:100);
                point(out,pose,b,extent,end*tip,tint,band==0?170:100);
                point(out,pose,b,extent,r*tip,tint,band==0?0:192);
            }
        }
    }

    private static void point(VertexConsumer out,Matrix4f pose,float t,float extent,float r,int rgb,int strength) {
        r*=1-.19f*t;
        out.vertex(pose,r*Mth.sin(t*extent),r*Mth.cos(t*extent),0)
                .color(rgb>>16&255,rgb>>8&255,rgb&255,(int)(strength*(1-t)*(1-t)))
                .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,0,1).endVertex();
    }
}

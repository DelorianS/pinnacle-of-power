package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.geonosis.Acklay;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import static com.pinnacle.pop.geonosis.Acklay.Move.*;

/** Draw the actual hit areas on the flat arena floor, even with particles turned off. */
public final class AcklayRenderer extends GeoEntityRenderer<Acklay> {
    private static final RenderType INK = RenderType.entityTranslucentEmissive(
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/fx/white.png"));
    private static final int GOLD = 0xFFAB24, RED = 0xFF401D, IVORY = 0xFFF2A8;

    public AcklayRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AcklayModel());
        shadowRadius = 1.9f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override public void render(Acklay beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        var move = beast.action();
        if (!beast.isAlive() || move != BRACE && move != REAR && move != WAVE && move != RAKE) return;
        double progress = Math.min(1, (beast.elapsed()+partial)/move.ticks);
        int color = progress > .68 ? RED : GOLD;
        var ink = new Sand(pose.last(), buffers.getBuffer(INK), beast.forward());
        if (move == BRACE) {
            double w = beast.getBbWidth()*.5+.6;
            double end = Acklay.STEP*RUSH.ticks + w;
            ink.strip(-w,0,w,end,color,40);
            ink.strip(-w,0,-w+.12,end,color,225);
            ink.strip(w-.12,0,w,end,color,225);
            ink.strip(-w,end-.12,w,end,color,225);
            for (double d=2+(progress*9)%3; d<end-1; d+=3) {
                ink.quad(-1,d,0,d+.65,0,d+.88,-1,d+.23,IVORY,185);
                ink.quad(0,d+.65,1,d,1,d+.23,0,d+.88,IVORY,185);
            }
        } else if (move == RAKE) {
            ink.arc(.1,Acklay.REACH,Acklay.ARC,color,43);
            ink.arc(Acklay.REACH-.15,Acklay.REACH,Acklay.ARC,color,245);
            ink.arc(Acklay.REACH-.1,Acklay.REACH,Acklay.ARC*progress,IVORY,230);
        } else if (move == REAR) {
            ink.arc(10.85,11,Math.PI,color,155);
            double radius = 10*(1-progress)+1;
            ink.arc(radius-.14,radius,Math.PI,IVORY,210);
        } else {
            double radius = progress*11;
            ink.arc(Math.max(0,radius-.62),radius+.62,Math.PI,RED,115);
            ink.arc(radius,radius+.17,Math.PI,IVORY,235);
        }
    }

    private record Sand(PoseStack.Pose transform, VertexConsumer buffer, Vec3 direction) {
        void arc(double inner, double outer, double halfAngle, int color, int alpha) {
            int parts = 64;
            for (int i=0; i<parts; i++) {
                double a = halfAngle*(2.*i/parts-1), b = a+2*halfAngle/parts;
                double ax = Math.sin(a), az = Math.cos(a), bx = Math.sin(b), bz = Math.cos(b);
                quad(inner*ax,inner*az,outer*ax,outer*az,outer*bx,outer*bz,inner*bx,inner*bz,color,alpha);
            }
        }

        void strip(double x0, double z0, double x1, double z1, int color, int alpha) {
            quad(x0,z0,x0,z1,x1,z1,x1,z0,color,alpha);
        }

        void quad(double ax,double az,double bx,double bz,double cx,double cz,double dx,double dz,int color,int alpha) {
            point(ax,az,color,alpha);
            point(bx,bz,color,alpha);
            point(cx,cz,color,alpha);
            point(dx,dz,color,alpha);
        }

        void point(double across, double along, int color, int alpha) {
            float x = (float)(direction.x*along+direction.z*across);
            float z = (float)(direction.z*along-direction.x*across);
            buffer.vertex(transform.pose(),x,.045f,z).color(color>>16,(color>>8)&255,color&255,alpha)
                    .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                    .normal(transform.normal(),0,1,0).endVertex();
        }
    }
}

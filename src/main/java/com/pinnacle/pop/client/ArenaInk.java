package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** World-space attack warnings shared by both arenas, independent of particle settings. */
record ArenaInk(PoseStack.Pose transform, VertexConsumer buffer, Vec3 direction) {
    private static final RenderType INK = RenderType.entityTranslucentEmissive(
            ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/fx/white.png"));

    ArenaInk(PoseStack pose, MultiBufferSource buffers, Vec3 direction) {
        this(pose.last(), buffers.getBuffer(INK), direction);
    }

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

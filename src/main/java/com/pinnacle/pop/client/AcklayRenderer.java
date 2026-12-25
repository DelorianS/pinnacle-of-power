package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.geonosis.Acklay;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import static com.pinnacle.pop.geonosis.Acklay.Move.*;

/** Draw the actual hit areas on the flat arena floor, even with particles turned off. */
public final class AcklayRenderer extends GeoEntityRenderer<Acklay> {
    private static final int GOLD = 0xFFAB24, RED = 0xFF401D, IVORY = 0xFFF2A8;

    public AcklayRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AcklayModel());
        shadowRadius = 1.9f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override public void render(Acklay beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        var move = beast.action();
        if (!beast.isAlive() || move != BRACE && move != REAR && move != WAVE && move != RAKE && move != STUN) return;
        double progress = Math.min(1, (beast.elapsed()+partial)/move.ticks);
        int color = progress > .68 ? RED : GOLD;
        var ink = new ArenaInk(pose, buffers, beast.forward());
        if (move == STUN) {
            double r=beast.getBbWidth()*.5+.45;
            ink.arc(r-.14,r,Math.PI,0x36CDE4,65);
            ink.arc(r-.14,r,Math.PI*(1-progress),0x64FAFF,235);
            // Four inward-facing chevrons signal the exposed flank even without particles.
            for (int i=0;i<4;i++) {
                var side=new ArenaInk(pose,buffers,beast.forward().yRot(i*(float)Math.PI/2));
                double d=r+.24+.13*Math.cos(progress*Math.PI*8);
                side.quad(-.35,d+.25,0,d,0,d+.11,-.35,d+.36,0xBAFFFF,215);
                side.quad(.35,d+.25,0,d,0,d+.11,.35,d+.36,0xBAFFFF,215);
            }
        } else if (move == BRACE) {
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
}

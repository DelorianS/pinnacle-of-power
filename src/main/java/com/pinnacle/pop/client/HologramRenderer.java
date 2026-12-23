package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.holonet.Holocast;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Dedicated models so a transmission never mutates the renderer of a real player. */
public final class HologramRenderer extends EntityRenderer<Holocast> {
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/fx/white.png");
    private static PlayerModel<Player> wide,slim,liveWide,liveSlim;

    public HologramRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        wide=new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER),false);
        slim=new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM),true);
        liveWide=new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER),false);
        liveSlim=new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM),true);
    }
    @Override public ResourceLocation getTextureLocation(Holocast cast) { return WHITE; }

    private static void figure(PoseStack pose,MultiBufferSource buffers,String name,Player live,float time,float partial,float opacity) {
        var info=Minecraft.getInstance().getConnection().getPlayerInfo(name);
        var id=info==null?UUIDUtil.createOfflinePlayerUUID(name):info.getProfile().getId();
        var skin=info==null?DefaultPlayerSkin.getDefaultSkin(id):info.getSkinLocation();
        boolean thin="slim".equals(info==null?DefaultPlayerSkin.getSkinModelName(id):info.getModelName());
        PlayerModel<Player> model;
        if (live!=null) {
            model=thin?liveSlim:liveWide;
            model.crouching=live.isCrouching();
            model.attackTime=live.getAttackAnim(partial);
            model.setupAnim(live,live.walkAnimation.position(partial),live.walkAnimation.speed(partial),
                    live.tickCount+partial,live.getYHeadRot()-live.yBodyRot,live.getViewXRot(partial));
        } else {
            model=thin?slim:wide;
            model.head.yRot=.16f*(float)Math.sin(time*.04);
            model.hat.copyFrom(model.head);
            model.leftArm.zRot=-.09f-.025f*(float)Math.cos(time*.09);
            model.rightArm.zRot=-model.leftArm.zRot;
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightSleeve.copyFrom(model.rightArm);
        }
        model.young=false;
        pose.translate(0,-1.5,0);
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityTranslucentEmissive(skin)),
                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.38f,.95f,1,opacity*.84f);
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)),
                LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.08f,.77f,1,opacity*.12f);
    }

    static void portrait(GuiGraphics g,String name,int x,int foot,int height,float time,float turn,boolean relay) {
        int radius=Math.max(10,height/3);
        g.fillGradient(x-radius,foot-height,x+radius,foot,0x0015E9FF,0x3023C9FF);
        for (int i=0;i<120;i++) {
            double a=i*Math.PI/60+time*.025;
            int dx=(int)Math.round(radius*Math.cos(a)),dy=(int)Math.round(radius*.19*Math.sin(a));
            g.fill(x+dx,foot+dy,x+dx+1,foot+dy+1,i%30<4?0xFFFFCB72:0xCA58DAFF);
        }
        g.flush();
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,foot,relay?10:80);
        float s=height*.5f;
        pose.scale(s,s,-s);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        figure(pose,g.bufferSource(),name,null,time,0,1);
        g.flush();
        pose.popPose();
        pose.pushPose();
        pose.translate(0,0,relay?20:150);
        for (int y=foot-height;y<foot;y+=4) g.fill(x-radius,y,x+radius,y+1,0x3030DFFF);
        int y=foot-(int)(time*.85f%height);
        g.fill(x-radius,y,x+radius,y+1,0x9087FDFF);
        g.fillGradient(x-radius,y+1,x+radius,Math.min(foot,y+6),0x2926CBFF,0x0026CBFF);
        g.flush();
        pose.popPose();
    }

    @Override public void render(Holocast cast,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var player=cast.owner();
        if (player==null || player.isInvisible() || player.isSpectator()) return;
        float t=cast.age()+partial;
        float fade=Math.max(0,Math.min(1,Math.min(t,Holocast.DURATION-t)/10));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180-yaw));
        pose.translate(0,.105+.018*Math.sin(t*.12),0);
        pose.scale(-.91f*fade,-.91f,.91f*fade);
        figure(pose,buffers,player.getScoreboardName(),player,t,partial,fade);
        pose.popPose();
        var out=buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        ring(pose,out,.014f,.62f,.045f,t*.03f,fade);
        ring(pose,out,.021f,.48f,.016f,-t*.05f,fade);
        ring(pose,out,.07f+1.9f*(t%50)/50,.51f,.045f,0,.52f*fade);
        for (int i=1;i<17;i++) ring(pose,out,.026f+i*.12f,.46f,.022f,0,.12f*fade);
    }
    private static void ring(PoseStack pose,VertexConsumer out,float y,float r,float width,float angle,float alpha) {
        for (int i=0;i<48;i++) {
            if (angle!=0 && i%12<2) continue;
            double a=angle+i*Math.PI/24,b=a+Math.PI/24;
            point(pose,out,a,y,r,alpha);
            point(pose,out,b,y,r,alpha);
            point(pose,out,b,y,r-width,alpha);
            point(pose,out,a,y,r-width,alpha);
        }
    }
    private static void point(PoseStack pose,VertexConsumer out,double angle,float y,float radius,float alpha) {
        out.vertex(pose.last().pose(),radius*(float)Math.cos(angle),y,radius*(float)Math.sin(angle))
                .color(.16f,.88f,1f,alpha).uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(pose.last().normal(),0,1,0).endVertex();
    }
}

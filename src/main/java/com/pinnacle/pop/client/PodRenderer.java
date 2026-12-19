package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.racing.Pod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;

public final class PodRenderer extends EntityRenderer<Pod> {
    private static final Block[] PAINT={RED_CONCRETE,BLUE_CONCRETE,YELLOW_CONCRETE,LIME_CONCRETE,ORANGE_CONCRETE,PURPLE_CONCRETE};
    public PodRenderer(EntityRendererProvider.Context c) { super(c); shadowRadius=1.1f; }
    @Override public ResourceLocation getTextureLocation(Pod e) { return InventoryMenu.BLOCK_ATLAS; }

    private static void part(PoseStack m, MultiBufferSource out,int light,Block b,
                             float x,float y,float z,float w,float h,float length) {
        m.pushPose();
        m.translate(x,y,z);
        m.scale(w,h,length);
        m.translate(-.5,-.5,-.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(b.defaultBlockState(),m,out,light,OverlayTexture.NO_OVERLAY);
        m.popPose();
    }

    @Override public void render(Pod pod,float yaw,float partial,PoseStack m,MultiBufferSource out,int light) {
        m.pushPose();
        m.mulPose(Axis.YP.rotationDegrees(-yaw));
        Block paint=PAINT[pod.color()];
        int glow=LightTexture.FULL_BRIGHT;
        part(m,out,light,GRAY_CONCRETE,0,.28f,0,1.14f,.5f,1.6f);
        part(m,out,light,paint,0,.55f,-.72f,1.1f,.76f,.25f);
        part(m,out,light,BLACK_CONCRETE,0,.62f,.64f,.95f,.38f,.36f);
        part(m,out,glow,SEA_LANTERN,0,.8f,.58f,.52f,.045f,.18f);
        if (pod.getCustomName()!=null && pod.isCustomNameVisible()) {
            part(m,out,light,paint,0,.87f,0,.58f,.72f,.46f);
            part(m,out,light,SMOOTH_QUARTZ,0,1.43f,0,.55f,.5f,.55f);
            part(m,out,light,BLACK_CONCRETE,0,1.46f,.26f,.54f,.18f,.09f);
        }
        for (int s:new int[]{-1,1}) {
            part(m,out,light,paint,s*.55f,.51f,.08f,.15f,.4f,1.38f);
            m.pushPose();
            m.translate(s*.5f,.45f,.48f);
            m.mulPose(Axis.YP.rotationDegrees(s*23));
            part(m,out,light,BLACK_CONCRETE,0,0,.81f,.08f,.08f,1.7f);
            m.popPose();
            float x=s*1.16f;
            part(m,out,light,SMOOTH_QUARTZ,x,.52f,3,.74f,.75f,2.55f);
            part(m,out,light,paint,x,.52f,3.6f,.83f,.84f,.72f);
            part(m,out,light,GRAY_CONCRETE,x,.52f,4.25f,.9f,.89f,.43f);
            part(m,out,light,BLACK_CONCRETE,x,.52f,4.47f,.67f,.66f,.04f);
            part(m,out,light,paint,x+s*.48f,.59f,2.21f,.38f,.11f,1.14f);
            part(m,out,light,GRAY_CONCRETE,x,.52f,1.85f,.8f,.8f,.46f);
            part(m,out,glow,SEA_LANTERN,x,.52f,1.6f,.54f,.54f,.12f);
            if (pod.boosting()) part(m,out,glow,LIGHT_BLUE_CONCRETE,x,.52f,1.05f,.34f,.34f,1.1f);
        }
        part(m,out,glow,SEA_LANTERN,0,.5f,3.12f,1.74f,.08f,.1f);
        m.popPose();
        super.render(pod,yaw,partial,m,out,light);
    }
}

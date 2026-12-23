package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.city.LiftCar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;

public final class LiftRenderer extends EntityRenderer<LiftCar> {
    public LiftRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public ResourceLocation getTextureLocation(LiftCar car) { return InventoryMenu.BLOCK_ATLAS; }
    @Override public void render(LiftCar car,float yaw,float partial,PoseStack pose,MultiBufferSource out,int light) {
        var rim=car.eclipse()?Blocks.REDSTONE_BLOCK:car.cloud()?Blocks.WAXED_OXIDIZED_COPPER:car.residential()?Blocks.GOLD_BLOCK:Blocks.CUT_COPPER;
        var deck=car.cloud()||car.residential()?Blocks.SMOOTH_QUARTZ:Blocks.POLISHED_DEEPSLATE;
        for(int i=0;i<2;i++) {
            pose.pushPose();
            float width=i==0?.994f:.81f;
            pose.translate(-width/2,i==0?-.29:-.06,-width/2);
            pose.scale(width,i==0?.27f:.06f,width);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock((i==0?rim:deck).defaultBlockState(),
                    pose,out,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}

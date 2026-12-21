package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.Assassin;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class AssassinRenderer extends HumanoidMobRenderer<Assassin,HumanoidModel<Assassin>> {
    private static final ResourceLocation SUIT=ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/entity/rift_scout.png");

    public AssassinRenderer(EntityRendererProvider.Context context) {
        super(context,new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)),.5f);
    }

    @Override public ResourceLocation getTextureLocation(Assassin mob) { return SUIT; }

    @Override public void render(Assassin mob,float yaw,float partial,com.mojang.blaze3d.vertex.PoseStack pose,
                                 net.minecraft.client.renderer.MultiBufferSource buffers,int light) {
        model.rightArmPose=HumanoidModel.ArmPose.CROSSBOW_HOLD;
        super.render(mob,yaw,partial,pose,buffers,light);
    }
}

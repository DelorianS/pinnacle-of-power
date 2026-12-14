package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.SaberDuelist;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class DuelistRenderer extends HumanoidMobRenderer<SaberDuelist, HumanoidModel<SaberDuelist>> {
    private static final ResourceLocation SCOUT = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/entity/rift_scout.png");
    private static final ResourceLocation ASH = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/entity/ash_knight.png");
    private static final ResourceLocation TIDE = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/entity/tide_duelist.png");

    public DuelistRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), .5f);
    }

    @Override public ResourceLocation getTextureLocation(SaberDuelist mob) { return mob.scout() ? SCOUT : mob.heavy() ? ASH : TIDE; }
}

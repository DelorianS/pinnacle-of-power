package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.kessel.PitWarden;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

final class PitWardenRenderer extends GeoEntityRenderer<PitWarden> {
    PitWardenRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "pit_warden")));
        shadowRadius = .42f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}

package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.MeteorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** GeckoLib renderer: spinning basalt core with full-bright molten cracks (meteor_glowmask.png). */
public class MeteorRenderer extends GeoEntityRenderer<MeteorEntity> {
    public MeteorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<>(new ResourceLocation(PinnacleOfPower.MODID, "meteor")));
        withScale(1.9f);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        this.shadowRadius = 0;
    }

    @Override
    protected int getBlockLightLevel(MeteorEntity entity, BlockPos pos) { return 15; }
}

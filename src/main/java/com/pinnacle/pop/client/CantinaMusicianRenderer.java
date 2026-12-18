package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.CantinaMusician;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class CantinaMusicianRenderer extends GeoEntityRenderer<CantinaMusician> {
    public CantinaMusicianRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CantinaMusicianModel());
        this.shadowRadius = 0.42f;
    }
}

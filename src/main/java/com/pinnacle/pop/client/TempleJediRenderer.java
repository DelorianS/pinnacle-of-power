package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.TempleJedi;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class TempleJediRenderer extends HumanoidMobRenderer<TempleJedi,PlayerModel<TempleJedi>> {
    private static final ResourceLocation[] SKINS = java.util.Arrays.stream(TempleJedi.Resident.values())
            .map(role -> ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,
                    "textures/entity/temple/"+role.skin+".png")).toArray(ResourceLocation[]::new);

    public TempleJediRenderer(EntityRendererProvider.Context context) {
        super(context,new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER),false),.45f);
    }

    @Override public ResourceLocation getTextureLocation(TempleJedi mob) {
        return SKINS[mob.role()];
    }
}

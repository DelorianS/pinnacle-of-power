package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bounty.Jabba;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class JabbaRenderer extends GeoEntityRenderer<Jabba> {
    public JabbaRenderer(EntityRendererProvider.Context context) {
        super(context,new CourtModel());
        withScale(.85f);
        shadowRadius = 1.05f;
    }

    // Resolve complete sets on renderer creation (also on resource reload). No dependency
    // on Expansion classes, and a partial resource pack cannot mix incompatible skeletons.
    private static final class CourtModel extends GeoModel<Jabba> {
        private final ResourceLocation model, skin, animation;

        CourtModel() {
            var resources = Minecraft.getInstance().getResourceManager();
            var mesh = ResourceLocation.fromNamespaceAndPath("star_wars_expansion","geo/hutt.geo.json");
            var texture = ResourceLocation.fromNamespaceAndPath("star_wars_expansion","textures/entities/hutt.png");
            var idle = ResourceLocation.fromNamespaceAndPath("star_wars_expansion","animations/hutt.animation.json");
            boolean installed = resources.getResource(mesh).isPresent() && resources.getResource(texture).isPresent()
                    && resources.getResource(idle).isPresent();
            model = installed ? mesh : ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"geo/entity/jabba.geo.json");
            skin = installed ? texture : ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/entity/jabba.png");
            animation = installed ? idle : ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"animations/entity/jabba.animation.json");
        }

        @Override public ResourceLocation getModelResource(Jabba actor) { return model; }
        @Override public ResourceLocation getAnimationResource(Jabba actor) { return animation; }
        @Override public ResourceLocation getTextureResource(Jabba actor) { return skin; }
    }
}

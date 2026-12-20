package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.kessel.WookieeMiner;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

final class WookieeMinerRenderer extends GeoEntityRenderer<WookieeMiner> {
    WookieeMinerRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .54f;
    }

    private static final class Model extends DefaultedEntityGeoModel<WookieeMiner> {
        private static final ResourceLocation[] COATS = {coat(""), coat("_1"), coat("_2")};

        private static ResourceLocation coat(String suffix) {
            return ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "textures/entity/wookiee_miner" + suffix + ".png");
        }

        Model() { super(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "wookiee_miner")); }

        @Override public ResourceLocation getTextureResource(WookieeMiner miner) {
            return COATS[miner.index()];
        }

        @Override public void setCustomAnimations(WookieeMiner miner, long id, AnimationState<WookieeMiner> state) {
            super.setCustomAnimations(miner, id, state);
            getAnimationProcessor().getBone("pick").setHidden(miner.free());
            getAnimationProcessor().getBone("collar").setHidden(miner.free());
        }
    }
}

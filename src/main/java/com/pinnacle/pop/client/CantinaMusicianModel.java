package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.CantinaMusician;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/** GeckoLib model for the Bith Cantina Band musicians with per-member instrument selection and rhythmic sway. */
public final class CantinaMusicianModel extends GeoModel<CantinaMusician> {
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "geo/entity/cantina_musician.geo.json");
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "textures/entity/cantina_musician.png");
    private static final ResourceLocation ANIM = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID, "animations/entity/cantina_musician.animation.json");

    @Override public ResourceLocation getModelResource(CantinaMusician animatable) { return GEO; }
    @Override public ResourceLocation getTextureResource(CantinaMusician animatable) { return TEX; }
    @Override public ResourceLocation getAnimationResource(CantinaMusician animatable) { return ANIM; }

    @Override
    public void setCustomAnimations(CantinaMusician entity, long instanceId, AnimationState<CantinaMusician> state) {
        super.setCustomAnimations(entity, instanceId, state);
        int inst = entity.instrument();
        setHidden("inst_kloo_horn", inst != CantinaMusician.KLOO_HORN);
        setHidden("inst_fanfar", inst != CantinaMusician.FANFAR);
        setHidden("inst_bandfill", inst != CantinaMusician.BANDFILL);

        // Stagger subtle groove phase per band member so the 5-piece ensemble feels genuinely alive.
        if (entity.isPlaying()) {
            float phase = (entity.tickCount + state.getPartialTick()) * 0.28f + (entity.getId() * 1.17f);
            CoreGeoBone head = getAnimationProcessor().getBone("head");
            if (head != null) {
                head.setRotY(head.getRotY() + Mth.sin(phase * 0.5f) * 0.09f);
                head.setRotX(head.getRotX() + Mth.cos(phase) * 0.05f);
            }
        }
    }

    private void setHidden(String boneName, boolean hidden) {
        CoreGeoBone bone = getAnimationProcessor().getBone(boneName);
        if (bone != null) bone.setHidden(hidden);
    }
}

package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.campaigns.FrontTrooper;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class FrontRenderers {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FrontTrooper.DROID.get(),context->
                new HumanoidMobRenderer<FrontTrooper,DroidModel<FrontTrooper>>(context,
                        new DroidModel<>(context.bakeLayer(DroidModel.LAYER)),.35f) {
                    @Override public ResourceLocation getTextureLocation(FrontTrooper droid) {
                        return DroidRenderer.TEXTURE;
                    }
                });
        event.registerEntityRenderer(FrontTrooper.CLONE.get(),context->
                new MobRenderer<FrontTrooper,CloneCrewRenderer.CrewModel<FrontTrooper>>(context,
                        new CloneCrewRenderer.CrewModel<>(),.39f) {
                    private final ResourceLocation blue=CloneCrewRenderer.uniform("bridge");
                    private final ResourceLocation gold=CloneCrewRenderer.uniform("marshal");
                    @Override public ResourceLocation getTextureLocation(FrontTrooper clone) {
                        return clone.isCustomNameVisible() ? gold : blue;
                    }
                });
    }
}

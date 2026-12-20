package com.pinnacle.pop.client;

import com.pinnacle.pop.registry.ModEntities;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;

public final class DuelistRenderCompat {
    public static void register(IEventBus bus) { bus.addListener(DuelistRenderCompat::renderers); }

    private static void renderers(PatchedRenderersEvent.Add event) {
        for (var type : ModEntities.duelists())
            event.addPatchedEntityRenderer(type, t -> new PHumanoidRenderer<>(Meshes.BIPED, event.getContext(), t));
    }
}

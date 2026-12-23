package com.pinnacle.outland;

import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.PathPackResources;

/** Give the new models priority over Expansion's sprites even when mods are discovered in a different order. */
@Mod(Outland.ID)
@Mod.EventBusSubscriber(modid = Outland.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Outland {
    static final String ID = "outland_arsenal";

    @SubscribeEvent public static void packs(AddPackFindersEvent event) {
        var path = ModList.get().getModFileById(ID).getFile().findResource("outland");
        var title = Component.literal("Outland Arsenal");
        event.addRepositorySource(sink -> sink.accept(Pack.create(ID + ":weapons", title, true,
                id -> new PathPackResources(id, true, path),
                new Pack.Info(title, 15, 15, FeatureFlagSet.of(), true), event.getPackType(),
                Pack.Position.TOP, false, PackSource.BUILT_IN)));
    }
}

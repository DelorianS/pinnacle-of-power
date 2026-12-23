package com.pinnacle.pop.compat;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.PathPackResources;

/** Layer new models above the expansion's sprites. No replacement items or registry remapping. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ExpansionArsenal {
    @SubscribeEvent public static void packs(AddPackFindersEvent event) {
        var mods = ModList.get();
        if (!mods.isLoaded("star_wars_expansion")) return;
        var type = event.getPackType();
        if (type == PackType.SERVER_DATA && !mods.isLoaded("epicfight")) return;
        var path = mods.getModFileById(PinnacleOfPower.MODID).getFile().findResource("outland");
        var title = Component.literal("Outland Arsenal");
        event.addRepositorySource(sink -> sink.accept(Pack.create("pinnacleofpower:outland", title, true,
                id -> new PathPackResources(id, true, path),
                new Pack.Info(title, 15, 15, FeatureFlagSet.of(), true), type,
                Pack.Position.TOP, false, PackSource.BUILT_IN)));
    }

    private ExpansionArsenal() {}
}

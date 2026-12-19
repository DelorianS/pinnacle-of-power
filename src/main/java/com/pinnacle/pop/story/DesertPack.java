package com.pinnacle.pop.story;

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

/** Supply the same town feature and destination ID on standalone Forge installs only. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DesertPack {
    @SubscribeEvent public static void packs(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA || ModList.get().isLoaded("swplanets")) return;
        var path = ModList.get().getModFileById(PinnacleOfPower.MODID).getFile().findResource("twin_suns");
        var title = Component.literal("Twin Suns");
        e.addRepositorySource(sink -> sink.accept(Pack.create("pinnacleofpower:twin_suns", title, true,
                id -> new PathPackResources(id, true, path),
                new Pack.Info(title, 15, 15, FeatureFlagSet.of(), true), PackType.SERVER_DATA,
                Pack.Position.BOTTOM, false, PackSource.BUILT_IN)));
    }
    private DesertPack() {}
}

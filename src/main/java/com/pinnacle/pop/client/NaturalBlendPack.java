package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.PathPackResources;

/**
 * Natural Blend, an optional resource pack of connected textures for the planet terrain (tools/gen_natural_blend.py).
 * It is listed under Available in the Resource Packs screen and stays off until the player turns it on.
 * Its rules are read by Continuity, so it is offered only when Continuity is installed.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NaturalBlendPack {
    @SubscribeEvent public static void packs(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.CLIENT_RESOURCES || !ModList.get().isLoaded("continuity")) return;
        var path = ModList.get().getModFileById(PinnacleOfPower.MODID).getFile().findResource("natural_blend");
        var title = Component.literal("Natural Blend");
        var description = Component.literal("Seamless planet ground with soft edges between soils");
        e.addRepositorySource(sink -> sink.accept(Pack.create("pinnacleofpower:natural_blend", title, false,
                id -> new PathPackResources(id, true, path),
                new Pack.Info(description, 15, 15, FeatureFlagSet.of(), false), PackType.CLIENT_RESOURCES,
                Pack.Position.TOP, false, PackSource.BUILT_IN)));
    }
    private NaturalBlendPack() {}
}

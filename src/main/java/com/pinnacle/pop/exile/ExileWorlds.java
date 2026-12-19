package com.pinnacle.pop.exile;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Both approaches face north down a processional way to a clear ritual circle. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ExileWorlds {
    private ExileWorlds() {}

    public static final ResourceKey<Level> DATHOMIR = planet("dathomir");
    public static final ResourceKey<Level> MORABAND = planet("moraband");

    private static ResourceKey<Level> planet(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, path));
    }

    public static BlockPos landing(ResourceKey<Level> planet) {
        return shrine(planet).south(40);
    }

    public static BlockPos shrine(ResourceKey<Level> planet) {
        if (planet != DATHOMIR && planet != MORABAND) throw new IllegalArgumentException("No shrine in " + planet);
        return new BlockPos(0, 81, 0);
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.CHUNK_GENERATOR, ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "exile"),
                () -> ExileGenerator.CODEC);
    }
}

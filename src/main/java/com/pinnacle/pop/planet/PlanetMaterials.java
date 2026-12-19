package com.pinnacle.pop.planet;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;

/** Resolve after registration, when a generator first requests its palette. */
public final class PlanetMaterials {
    public static final Block QUAY = expansion("naboo_stone", Blocks.CUT_SANDSTONE);
    static final Block SNOW = expansion("hoth_snow", Blocks.SNOW_BLOCK);
    static final Block REDWOOD = expansion("redwood_log", Blocks.SPRUCE_LOG);
    static final Block OCHRE = expansion("tatooine_sandstone", Blocks.SANDSTONE);
    static final Block CRATE = expansion("modern_crate", Blocks.BROWN_TERRACOTTA);
    static final Block LAMP = expansion("cantina_light", Blocks.SHROOMLIGHT);
    static final Block GRILLE = expansion("grid_metal_block", Blocks.POLISHED_DEEPSLATE);
    static final Block VAPORATOR = expansion("moisture_vaporator", Blocks.LIGHTNING_ROD);

    private static Block expansion(String path, Block fallback) {
        var block = ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("star_wars_expansion", path));
        return block == null || block == Blocks.AIR ? fallback : block;
    }

    private PlanetMaterials() {}
}

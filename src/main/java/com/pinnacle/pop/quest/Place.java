package com.pinnacle.pop.quest;

import net.minecraft.resources.ResourceLocation;

/** Where a quest happens. An unmarked place only names the world. */
public record Place(ResourceLocation world, String planet, String site, int x, int z, boolean marked) {
    static Place at(ResourceLocation world, String planet, String site, int x, int z) {
        return new Place(world, planet, site, x, z, true);
    }

    static Place on(ResourceLocation world, String planet) { return new Place(world, planet, planet, 0, 0, false); }
}

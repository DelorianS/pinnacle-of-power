package com.pinnacle.pop.compat;

import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

/**
 * Optional Ad Astra layer. Ad Astra is not a compile dependency: the integration is data plus
 * dimension checks, so nothing here touches Ad Astra classes.
 *
 * <ul>
 *   <li>{@code data/ad_astra/tags/entity_types/*}: battle droids need no oxygen and ignore space,
 *       cold and heat hazards.</li>
 *   <li>{@code pinnacleofpower:battle_droid_worlds} biome tag (optional entries) plus a biome
 *       modifier: droid squads garrison the Moon, Mars, Venus, Mercury and Glacio.</li>
 *   <li>{@link #offWorld}: lets droids spawn at any light level on those worlds.</li>
 * </ul>
 */
public final class AdAstraCompat {
    public static final String MODID = "ad_astra";
    private static Boolean loaded;

    public static boolean loaded() {
        if (loaded == null) loaded = ModList.get().isLoaded(MODID);
        return loaded;
    }

    /** True in any Ad Astra dimension (planets, moons and orbits). */
    public static boolean offWorld(Level level) {
        return loaded() && MODID.equals(level.dimension().location().getNamespace());
    }

    private AdAstraCompat() {}
}

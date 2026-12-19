package com.pinnacle.pop.compat;

import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

/**
 * Optional Ad Astra layer. Mostly data plus dimension checks. The few direct API calls live in
 * {@link AdAstraLifeSupport}, which only loads when Ad Astra is installed.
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

    /** Keeps starship crews alive in hazardous atmospheres. */
    public static void register() {
        if (!loaded()) return;
        try { AdAstraLifeSupport.register(); }
        catch (LinkageError ex) { warn("cabin life support", ex); }
    }

    /** Dimension ids switched off in Ad Astra's own config. */
    public static java.util.Set<String> hiddenWorlds() {
        if (!loaded()) return java.util.Set.of();
        try {
            String list = AdAstraLifeSupport.hidden();
            if (list == null || list.isBlank()) return java.util.Set.of();
            return java.util.Arrays.stream(list.split(",")).map(String::trim).collect(java.util.stream.Collectors.toSet());
        } catch (LinkageError ex) {
            warn("planet filter", ex);
            return java.util.Set.of();
        }
    }

    private static void warn(String what, Throwable ex) {
        org.slf4j.LoggerFactory.getLogger("pinnacleofpower").warn("Ad Astra {} disabled", what, ex);
    }

    private AdAstraCompat() {}
}

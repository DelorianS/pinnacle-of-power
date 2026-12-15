package com.pinnacle.pop.compat;

import com.pinnacle.pop.entity.Starship;
import earth.terrarium.adastra.api.events.AdAstraEvents;
import earth.terrarium.adastra.common.config.AdAstraConfig;

/** Direct Ad Astra calls. Only {@link AdAstraCompat} may load this class, after checking the mod is present. */
final class AdAstraLifeSupport {
    /** The sealed cabin shields its crew from vacuum, temperature and acid rain. */
    static void register() {
        AdAstraEvents.OxygenTickEvent.register((level, entity) -> !(entity.getVehicle() instanceof Starship));
        AdAstraEvents.TemperatureTickEvent.register((level, entity) -> !(entity.getVehicle() instanceof Starship));
        AdAstraEvents.AcidRainTickEvent.register((level, entity) -> !(entity.getVehicle() instanceof Starship));
    }

    static String hidden() { return AdAstraConfig.disabledPlanets; }

    private AdAstraLifeSupport() {}
}

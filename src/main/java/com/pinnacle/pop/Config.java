package com.pinnacle.pop;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MAX_ENERGY, ENERGY_REGEN_PER_TICK, DAMAGE_MULT, COOLDOWN_MULT;

    static {
        var b = new ForgeConfigSpec.Builder();
        MAX_ENERGY = b.comment("Maximum Resolve (power energy)").defineInRange("maxEnergy", 100.0, 10.0, 10000.0);
        ENERGY_REGEN_PER_TICK = b.comment("Resolve regenerated per tick").defineInRange("energyRegenPerTick", 0.15, 0.0, 100.0);
        DAMAGE_MULT = b.comment("Global damage multiplier. Raise this if your Epic Fight weapons out-damage powers.")
                .defineInRange("damageMultiplier", 1.0, 0.0, 100.0);
        COOLDOWN_MULT = b.comment("Global cooldown multiplier").defineInRange("cooldownMultiplier", 1.0, 0.0, 100.0);
        SPEC = b.build();
    }
}

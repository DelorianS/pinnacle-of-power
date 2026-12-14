package com.pinnacle.pop;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MAX_ENERGY, ENERGY_REGEN_PER_TICK, DAMAGE_MULT, COOLDOWN_MULT;
    public static final ForgeConfigSpec.BooleanValue SKILL_TREE, CATACLYSM_TERRAIN, FORCE_PUSH_TERRAIN;
    public static final ForgeConfigSpec.IntValue SKILL_POINTS_PER_LEVEL;

    static {
        var b = new ForgeConfigSpec.Builder();
        MAX_ENERGY = b.comment("Maximum Resolve (power energy)").defineInRange("maxEnergy", 100.0, 10.0, 10000.0);
        ENERGY_REGEN_PER_TICK = b.comment("Resolve regenerated per tick").defineInRange("energyRegenPerTick", 0.15, 0.0, 100.0);
        DAMAGE_MULT = b.comment("Global damage multiplier. Raise this if your Epic Fight weapons out-damage powers.")
                .defineInRange("damageMultiplier", 1.0, 0.0, 100.0);
        COOLDOWN_MULT = b.comment("Global cooldown multiplier").defineInRange("cooldownMultiplier", 1.0, 0.0, 100.0);
        SKILL_TREE = b.comment("Lock powers behind the skill tree. When false every power is available to everyone.")
                .define("skillTree", true);
        SKILL_POINTS_PER_LEVEL = b.comment("Skill points earned each time a player reaches a new highest XP level")
                .defineInRange("skillPointsPerLevel", 1, 0, 100);
        CATACLYSM_TERRAIN = b.comment("Cosmic and God tier spells (Starfall Lance, Event Horizon) destroy terrain.",
                        "Blocks with block entities (chests, furnaces...) and unbreakable blocks are always spared.")
                .define("cataclysmTerrain", true);
        FORCE_PUSH_TERRAIN = b.comment("Allow enemies launched by Force Push to break common wall blocks.")
                .define("forcePushTerrain", true);
        SPEC = b.build();
    }
}

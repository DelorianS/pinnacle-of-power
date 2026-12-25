package com.pinnacle.pop;

import net.minecraftforge.common.ForgeConfigSpec;

public class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue MAX_ENERGY, ENERGY_REGEN_PER_TICK, DAMAGE_MULT, COOLDOWN_MULT;
    public static final ForgeConfigSpec.BooleanValue SKILL_TREE, CATACLYSM_TERRAIN, FORCE_PUSH_TERRAIN;
    public static final ForgeConfigSpec.IntValue SKILL_POINTS_PER_LEVEL;

    public static final ForgeConfigSpec.DoubleValue BOUNTY_MULT, FARE_MULT, CHART_MULT;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> EXCHANGE_GOODS, EXCHANGE_STOCK, EXCHANGE_IMPORTS, EXCHANGE_SALVAGE;

    public static final ForgeConfigSpec.IntValue HOME_CHEAP, HOME_LUXURY;

    public static final ForgeConfigSpec.IntValue LANDING_RADIUS, STARTUP_BUDGET, PLANET_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue FLIGHT_TRANSITIONS, ADAPTIVE_PLANET_LODS;

    static {
        var b = new ForgeConfigSpec.Builder();
        MAX_ENERGY = b.comment("Maximum Resolve (power energy)").defineInRange("maxEnergy", 100.0, 10.0, 10000.0);
        ENERGY_REGEN_PER_TICK = b.comment("Resolve regenerated per tick").defineInRange("energyRegenPerTick", 0.15, 0.0, 100.0);
        DAMAGE_MULT = b.comment("Global damage multiplier. Raise this if your Epic Fight weapons out-damage powers.")
                .defineInRange("damageMultiplier", 1.0, 0.0, 100.0);
        COOLDOWN_MULT = b.comment("Global cooldown multiplier").defineInRange("cooldownMultiplier", 1.0, 0.0, 100.0);
        SKILL_TREE = b.comment("Charge points for skill-tree unlocks. Campaign and Dathomir requirements still apply.")
                .define("skillTree", true);
        SKILL_POINTS_PER_LEVEL = b.comment("Skill points per new Galactic level and per new highest Minecraft XP level")
                .defineInRange("skillPointsPerLevel", 1, 0, 100);
        CATACLYSM_TERRAIN = b.comment("Cosmic and God tier spells (Starfall Lance, Event Horizon, Force Hurl) destroy terrain.",
                        "Blocks with block entities (chests, furnaces...) and unbreakable blocks are always spared.")
                .define("cataclysmTerrain", true);
        FORCE_PUSH_TERRAIN = b.comment("Allow enemies launched by Force Push to break common wall blocks.")
                .define("forcePushTerrain", true);
        b.push("flight");
        LANDING_RADIUS = b.comment("Pregenerate this many chunks around each landing site once per save. 0 disables.")
                .defineInRange("landingRadius", 3, 0, 6);
        STARTUP_BUDGET = b.comment("Milliseconds for landing site generation at startup. Remaining work runs in the background.")
                .defineInRange("startupBudgetMs", 2000, 0, 10000);
        ADAPTIVE_PLANET_LODS = b.comment("Limit the extra DH distance requested by this mod to useful surface views.",
                        "Uses your normal DH radius in orbit and on third-party terrain. Disable for the fixed minimum.")
                .define("adaptivePlanetLods", true);
        PLANET_DISTANCE = b.comment("Upper limit for the mod's DH distance boost, or fixed minimum with adaptivePlanetLods off.",
                        "0 disables the boost. A larger radius chosen in DH always wins.")
                .defineInRange("planetLodRadius", 384, 0, 1024);
        FLIGHT_TRANSITIONS = b.comment("Blend the view during starship and story arrivals on planets.")
                .define("seamlessFlight", true);
        b.pop();
        b.push("credits");
        BOUNTY_MULT = b.comment("Credits paid for hostile kills. 0 disables bounties").defineInRange("bountyMultiplier", 1.0, 0.0, 100.0);
        FARE_MULT = b.comment("Starship jump cost. 0 makes travel free").defineInRange("fareMultiplier", 1.0, 0.0, 100.0);
        CHART_MULT = b.comment("Credits for a first visit to a world").defineInRange("chartRewardMultiplier", 1.0, 0.0, 100.0);
        EXCHANGE_GOODS = b.comment("Goods players can sell, as item=credits. Items from missing mods are ignored.")
                .defineListAllowEmpty(java.util.List.of("goods"), () -> java.util.List.of(
                        "pinnacleofpower:raw_spice=6",
                        "minecraft:copper_ingot=1", "minecraft:iron_ingot=3", "minecraft:gold_ingot=8",
                        "minecraft:emerald=30", "minecraft:diamond=60", "minecraft:netherite_ingot=400",
                        "ad_astra:steel_ingot=6", "ad_astra:desh_ingot=18", "ad_astra:ostrum_ingot=28",
                        "ad_astra:calorite_ingot=40", "swplanets:kyber_crystal=75", "swplanets:beskar=90"), o -> o instanceof String);
        EXCHANGE_STOCK = b.comment("Goods players can buy, as item=credits. Keep prices above the sell list to avoid loops.")
                .defineListAllowEmpty(java.util.List.of("stock"), () -> java.util.List.of(
                        "pinnacleofpower:starship=2500", "pinnacleofpower:kestrel=600", "pinnacleofpower:mana_elixir=90",
                        "ad_astra:space_helmet=200", "ad_astra:space_suit=300", "ad_astra:space_pants=250",
                        "ad_astra:space_boots=150", "ad_astra:gas_tank=120",
                        "minecraft:golden_apple=120", "minecraft:ender_pearl=25"), o -> o instanceof String);
        EXCHANGE_IMPORTS = b.comment("Extra Exchange stock. Existing stock prices take priority. Clear to disable imports.")
                .defineListAllowEmpty(java.util.List.of("imports"), () -> java.util.List.of(
                        "pinnacleofpower:e11_blaster=950", "pinnacleofpower:dl44_blaster=1250",
                        "pinnacleofpower:westar34_blaster=1650", "pinnacleofpower:dlt19x_sniper=2900",
                        "pinnacleofpower:z6_jetpack=4800", "pinnacleofpower:tern_shuttle=4250",
                        "pinnacleofpower:jedi_cloak=720", "swplanets:kyber_crystal=480"), o -> o instanceof String);
        EXCHANGE_SALVAGE = b.comment("Additional items brokers buy. Existing goods prices take priority.")
                .defineListAllowEmpty(java.util.List.of("salvage"), () -> java.util.List.of(
                        "pinnacleofpower:carbon_cotton=7", "pinnacleofpower:plastoid=18",
                        "pinnacleofpower:acklay_scales=95"), o -> o instanceof String);
        HOME_CHEAP = b.comment("Price of a Lower Works flat on Coruscant").defineInRange("cheapApartmentPrice", 1500, 0, 999_999_999);
        HOME_LUXURY = b.comment("Price of a Skyline Penthouse on Coruscant").defineInRange("luxuryApartmentPrice", 12000, 0, 999_999_999);
        b.pop();
        SPEC = b.build();
    }
}

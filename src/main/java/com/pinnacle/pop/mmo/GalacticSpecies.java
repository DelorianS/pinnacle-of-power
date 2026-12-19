package com.pinnacle.pop.mmo;

import java.util.Locale;

/**
 * Playable Galactic species that populate the Chain Code ID card and grant subtle,
 * balanced Star Wars passive traits across combat, Force energy, and galactic standing.
 */
public enum GalacticSpecies {
    HUMAN(
            "human", "Human", 0xFF6CE6FF,
            "Adaptable Core Worlder",
            "+10% Faction Reputation  •  +10% Credit Payouts",
            0.0, 0.0, 0.0, 0.0, 0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.10f, 1.10f, 0, 0f
    ),
    MANDALORIAN(
            "mandalorian", "Mandalorian", 0xFF4CA8FF,
            "Armored Clan Warrior",
            "+2 Armor Toughness  •  +10% Blaster Damage  •  15% Jetpack Fuel Save",
            0.0, 2.0, 0.0, 0.0, 0f, 1.0f, 1.0f, 1.10f, 1.0f, 1.0f, 1.0f, 0, 0.15f
    ),
    TWILEK(
            "twilek", "Twi'lek", 0xFF48F0C4,
            "Agile Outer Rim Native",
            "+8% Move Speed  •  +12% Mana Regen  •  -8% Customs Risk",
            0.0, 0.0, 0.08, 0.0, 0f, 1.12f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, -8, 0f
    ),
    ZABRAK(
            "zabrak", "Zabrak", 0xFFFF6848,
            "Resilient Iridonian Duelist",
            "+2 Hearts Max Health  •  +10% Melee & Saber Damage",
            4.0, 0.0, 0.0, 0.0, 0f, 1.0f, 1.0f, 1.0f, 1.10f, 1.0f, 1.0f, 0, 0f
    ),
    TOGRUTA(
            "togruta", "Togruta", 0xFFFFA64C,
            "Force-Attuned Shili Hunter",
            "+15 Max Mana  •  -8% Power Cooldowns",
            0.0, 0.0, 0.0, 0.0, 15f, 1.0f, 0.92f, 1.0f, 1.0f, 1.0f, 1.0f, 0, 0f
    ),
    CHISS(
            "chiss", "Chiss", 0xFF5C86FF,
            "Ascendancy Precision Tactician",
            "+12% Blaster & Sniper Damage  •  +8% Faction Reputation",
            0.0, 0.0, 0.0, 0.0, 0f, 1.0f, 1.0f, 1.12f, 1.0f, 1.08f, 1.0f, 0, 0f
    ),
    MIRIALAN(
            "mirialan", "Mirialan", 0xFF6CF07A,
            "Disciplined Force Mystic",
            "+18% Mana Regen  •  +12% Jedi Order Reputation",
            0.0, 0.0, 0.0, 0.0, 0f, 1.18f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 0, 0f
    ),
    WOOKIEE(
            "wookiee", "Wookiee", 0xFFD99B52,
            "Kashyyyk Vanguard",
            "+3 Hearts Max Health  •  +20% Knockback Resist  •  +12% Melee Damage",
            6.0, 0.0, 0.0, 0.20, 0f, 1.0f, 1.0f, 1.0f, 1.12f, 1.0f, 1.0f, 0, 0f
    );

    public final String id;
    public final String displayName;
    public final int color;
    public final String tagline;
    public final String perkSummary;

    public final double maxHealthBonus;
    public final double armorToughnessBonus;
    public final double speedBonus;
    public final double knockbackResist;
    public final float maxManaBonus;
    public final float manaRegenMult;
    public final float cooldownMult;
    public final float blasterDamageMult;
    public final float meleeDamageMult;
    public final float repGainMult;
    public final float creditMult;
    public final int customsRiskDelta;
    public final float jetpackFuelSaveChance;

    GalacticSpecies(
            String id, String displayName, int color, String tagline, String perkSummary,
            double maxHealthBonus, double armorToughnessBonus, double speedBonus, double knockbackResist,
            float maxManaBonus, float manaRegenMult, float cooldownMult,
            float blasterDamageMult, float meleeDamageMult, float repGainMult, float creditMult,
            int customsRiskDelta, float jetpackFuelSaveChance
    ) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.tagline = tagline;
        this.perkSummary = perkSummary;
        this.maxHealthBonus = maxHealthBonus;
        this.armorToughnessBonus = armorToughnessBonus;
        this.speedBonus = speedBonus;
        this.knockbackResist = knockbackResist;
        this.maxManaBonus = maxManaBonus;
        this.manaRegenMult = manaRegenMult;
        this.cooldownMult = cooldownMult;
        this.blasterDamageMult = blasterDamageMult;
        this.meleeDamageMult = meleeDamageMult;
        this.repGainMult = repGainMult;
        this.creditMult = creditMult;
        this.customsRiskDelta = customsRiskDelta;
        this.jetpackFuelSaveChance = jetpackFuelSaveChance;
    }

    public static GalacticSpecies byId(String id) {
        if (id == null || id.isEmpty()) return null;
        String norm = id.trim().toLowerCase(Locale.ROOT);
        for (GalacticSpecies s : values()) {
            if (s.id.equals(norm) || s.displayName.toLowerCase(Locale.ROOT).equals(norm)) return s;
        }
        return null;
    }
}

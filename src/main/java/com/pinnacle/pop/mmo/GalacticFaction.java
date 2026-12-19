package com.pinnacle.pop.mmo;

import java.util.Locale;

/**
 * Galactic factions with persistent MMO reputation standing, dynamic ranks that populate
 * the player's Chain Code ID card, rival alignment tension, and scaling pledged perks.
 */
public enum GalacticFaction {
    JEDI_ORDER(
            "jedi_order", "Jedi Order", "Jedi", 0xFF4CE8FF, "sith_covenant",
            "Guardians of peace, Ilum trials, and Light Side mastery",
            new String[]{"Initiate", "Padawan", "Jedi Knight", "Jedi Master", "Council Master"}
    ),
    SITH_COVENANT(
            "sith_covenant", "Sith Covenant", "Sith", 0xFFFF3A4E, "jedi_order",
            "Masters of Dark Side power, ambition, and ruthless combat",
            new String[]{"Acolyte", "Apprentice", "Sith Marauder", "Sith Lord", "Dark Lord"}
    ),
    BOUNTY_GUILD(
            "bounty_guild", "Bounty Hunters' Guild", "Guild", 0xFFFFA838, "",
            "Licensed trackers taking live-capture and elimination contracts",
            new String[]{"Tracker", "Guild Hunter", "Marksman", "Prime Hunter", "Guild Master"}
    ),
    GALACTIC_AUTHORITY(
            "galactic_authority", "Galactic Authority", "Authority", 0xFF5CA4FF, "crimson_syndicate",
            "Planetary defense, fleet order, and charting frontier worlds",
            new String[]{"Cadet", "Trooper", "Lieutenant", "Commander", "Admiral"}
    ),
    CRIMSON_SYNDICATE(
            "crimson_syndicate", "Crimson Syndicate", "Syndicate", 0xFFD85CFF, "galactic_authority",
            "Outer Rim smugglers, spice fixers, and underworld powerbrokers",
            new String[]{"Runner", "Smuggler", "Fixer", "Capo", "Crime Lord"}
    );

    public static final int MIN_REP = -1000;
    public static final int MAX_REP = 3000;
    public static final int HOSTILE_THRESHOLD = -300;
    public static final int[] RANK_THRESHOLDS = {0, 150, 450, 1000, 2000};

    public enum Standing {
        HOSTILE("Hostile", 0xFFFF4C4C),
        UNFRIENDLY("Unfriendly", 0xFFFF964C),
        NEUTRAL("Neutral", 0xFFB4CBD8),
        FRIENDLY("Friendly", 0xFF66E8A6),
        HONORED("Honored", 0xFF4CE4FF),
        REVERED("Revered", 0xFFA28CFF),
        EXALTED("Exalted", 0xFFFFD85A);

        public final String label;
        public final int color;

        Standing(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    public final String id;
    public final String displayName;
    public final String shortName;
    public final int color;
    public final String rivalId;
    public final String tagline;
    private final String[] ranks;

    GalacticFaction(String id, String displayName, String shortName, int color,
                    String rivalId, String tagline, String[] ranks) {
        this.id = id;
        this.displayName = displayName;
        this.shortName = shortName;
        this.color = color;
        this.rivalId = rivalId;
        this.tagline = tagline;
        this.ranks = ranks;
    }

    public GalacticFaction rival() {
        return byId(rivalId);
    }

    /** 0..4 progression rank index based on positive reputation thresholds. */
    public int rankIndex(int rep) {
        int idx = 0;
        for (int i = 1; i < RANK_THRESHOLDS.length; i++) {
            if (rep >= RANK_THRESHOLDS[i]) idx = i;
        }
        return idx;
    }

    public String rankTitle(int rep) {
        return ranks[rankIndex(rep)];
    }

    public int currentFloor(int rep) {
        if (rep < 0) return rep < HOSTILE_THRESHOLD ? MIN_REP : HOSTILE_THRESHOLD;
        return RANK_THRESHOLDS[rankIndex(rep)];
    }

    public int nextThreshold(int rep) {
        if (rep < HOSTILE_THRESHOLD) return HOSTILE_THRESHOLD;
        if (rep < 0) return 0;
        int idx = rankIndex(rep);
        return idx + 1 < RANK_THRESHOLDS.length ? RANK_THRESHOLDS[idx + 1] : MAX_REP;
    }

    public Standing standing(int rep) {
        if (rep < HOSTILE_THRESHOLD) return Standing.HOSTILE;
        if (rep < 0) return Standing.UNFRIENDLY;
        if (rep < RANK_THRESHOLDS[1]) return Standing.NEUTRAL;
        if (rep < RANK_THRESHOLDS[2]) return Standing.FRIENDLY;
        if (rep < RANK_THRESHOLDS[3]) return Standing.HONORED;
        if (rep < RANK_THRESHOLDS[4]) return Standing.REVERED;
        return Standing.EXALTED;
    }

    /** Human-readable active perk line for a given rank index (0..4). */
    public String perkSummary(int rankIdx) {
        int tier = Math.max(0, Math.min(4, rankIdx));
        return switch (this) {
            case JEDI_ORDER -> String.format("+%d%% Mana Regen  •  -%d%% Power Cooldowns",
                    6 + tier * 5, 3 + tier * 3);
            case SITH_COVENANT -> String.format("+%d%% Melee & Force Damage  •  +%d Mana on Kill",
                    5 + tier * 4, 4 + tier * 2);
            case BOUNTY_GUILD -> String.format("+%d%% Bounty & Kill Credits  •  +%d%% Blaster Damage",
                    8 + tier * 5, 4 + tier * 3);
            case GALACTIC_AUTHORITY -> String.format("+%d Armor  •  +%d%% Charting & Droid Credits",
                    1 + tier, 10 + tier * 5);
            case CRIMSON_SYNDICATE -> String.format("-%d%% Customs Risk  •  +%d%% Smuggling Payouts",
                    3 + tier * 3, 8 + tier * 5);
        };
    }

    public static GalacticFaction byId(String id) {
        if (id == null || id.isEmpty()) return null;
        String norm = id.trim().toLowerCase(Locale.ROOT);
        for (GalacticFaction f : values()) {
            if (f.id.equals(norm) || f.shortName.toLowerCase(Locale.ROOT).equals(norm)
                    || f.displayName.toLowerCase(Locale.ROOT).equals(norm)) {
                return f;
            }
        }
        return null;
    }
}

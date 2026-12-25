package com.pinnacle.pop.quest;

import java.util.Arrays;
import java.util.List;

/** A quest series. Claiming every quest in one pays {@link #bonus} more holocrons. */
public enum Line {
    ECHOES(Kind.JEDI, "Echoes of the Order", "Ilum and Kamino", true, 3),
    STAR_CHART(Kind.JEDI, "The Stolen Chart", "Coruscant, Geonosis and Ilum", true, 2),
    ASHEN_GATE(Kind.JEDI, "The Ashen Gate", "Moraband", true, 2),
    REPUBLIC(Kind.JEDI, "Republic Command", "Moraband to orbit", true, 3),
    HUNTER(Kind.HUNTER, "A Hunter’s Mark", "Tatooine", true, 3),
    SITH(Kind.SITH, "The Price of Power", "Moraband and beyond", true, 3),
    LIVING_FORCE(Kind.JEDI, "The Living Force", "Any world", false, 2),
    CHAIN_CODE(Kind.WORLD, "A Name in the Stars", "The Core and Mid Rim", false, 2),
    TWIN_SUNS(Kind.WORLD, "Under Twin Suns", "Tatooine", false, 2),
    IRON_HIVE(Kind.WORLD, "The Iron Hive", "Geonosis", false, 2),
    GUILD_LEDGER(Kind.CONTRACT, "The Guild Ledger", "Tatooine", true, 2),
    QUIET_TRADE(Kind.CONTRACT, "The Quiet Trade", "Naboo and Coruscant", true, 2),
    LAST_TAUNG(Kind.WORLD, "The Last Taung", "Mandalore", true, 3),
    NIGHT_SHIFT(Kind.WORLD, "The Night Shift", "Kessel", true, 2),
    DAWN(Kind.JEDI, "The Beacon of Hope", "From the Senate to Wild Space", true, 4),
    CROWN(Kind.SITH, "The Iron Crown", "From Moraband to Wild Space", true, 4),
    VANGUARD(Kind.GEAR, "Vanguard", "From first posting to Siege", true, 4),
    MASSASSI(Kind.WORLD, "The Last Echo", "Yavin 4", true, 3),
    DOCKWIRE(Kind.CONTRACT, "Scum and Villainy", "Port markets", false, 2),
    MANIFEST(Kind.WORLD, "Echoes of the Force", "Ilum, Bespin, Kessel and Coruscant", false, 2),
    PRISM(Kind.WORLD, "The Prism Vigil", "Jedi Temple, Coruscant", true, 2);

    public enum Kind {
        JEDI("Jedi Quests"), HUNTER("Bounty Hunter"), SITH("Sith"), WORLD("World Quests"), CONTRACT("Contracts"), GEAR("Gear");
        public final String title;
        Kind(String title) { this.title = title; }
    }

    public final Kind kind;
    public final String title, region;
    /** Each quest waits for the one before it. Otherwise the whole series is open at once. */
    public final boolean ordered;
    public final int bonus;

    Line(Kind kind, String title, String region, boolean ordered, int bonus) {
        this.kind = kind;
        this.title = title;
        this.region = region;
        this.ordered = ordered;
        this.bonus = bonus;
    }

    public List<Quest> quests() { return Arrays.stream(Quest.values()).filter(q -> q.line == this).toList(); }
}

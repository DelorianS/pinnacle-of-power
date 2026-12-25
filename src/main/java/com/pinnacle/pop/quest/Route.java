package com.pinnacle.pop.quest;

import com.pinnacle.pop.story.Campaign.Stage;

import java.util.List;

import static com.pinnacle.pop.quest.Quest.*;

/** Career timelines reuse the original quest IDs. Shared training can only be paid once. */
public enum Route {
    JEDI("Jedi", 0xFF80E4FF, CALL_OF_KYBER, BLADE_OF_YOUR_OWN, THREE_LESSONS, BEFORE_THE_COUNCIL,
            ARCHIVE_HEIST, RED_SAND, SHATTERPOINT, CHART_MORABAND, RED_ECHOES, ANSWER_KAMINO, STORM_OVER_KAMINO, LAST_VIGIL, LINE_OF_BATTLE,
            ALLIANCES, FALLEN_FRIEND, SIEGE, MASTER_OF_DAWN, A_NEW_DAWN),
    HUNTER("Bounty Hunter", 0xFFFFC66D, SIGN_THE_LEDGER, FIRST_FEE, MATCHED_PAIR, LIVING_PROOF),
    SITH("Sith", 0xFFFF907E, CALL_OF_KYBER, BLADE_OF_YOUR_OWN, THREE_LESSONS, BEFORE_THE_COUNCIL,
            ARCHIVE_HEIST, RED_SAND, SHATTERPOINT, CHART_MORABAND, RED_ECHOES, ASHFALL, SILENCE, IRON_GRIP, STORM_CALLER, NO_MASTERS,
            OBSIDIAN, MAGMA, ECLIPSE, LORD_OF_ASH, IRON_CROWN),
    GEAR("Vanguard", 0xFF75E7BB, FIRST_POSTING, FIELD_TEST, SHELL_ARMOR, BREAKTHROUGH, IRON_LEGACY, SPEARHEAD),
    WEAPONS("Weapons",0xFFFFAE72,FIRST_POSTING,FIELD_TEST,MATCHED_PAIR,STEADY_ROUTE,SHIELD_BREAKER,
            STORM_OVER_KAMINO,NO_MASTERS,PRISON_BREAK,IRON_LEGACY,SPEARHEAD),
    ARTS("Field abilities",0xFFBCA2FF,FIRST_POSTING,FIELD_TEST,MATCHED_PAIR,SHIELD_BREAKER,
            STORM_OVER_KAMINO,NO_MASTERS,PRISON_BREAK,IRON_LEGACY,SPEARHEAD);

    public final String title;
    public final int color;
    public final List<Quest> beats;

    Route(String title, int color, Quest... beats) {
        this.title = title;
        this.color = color;
        this.beats = List.of(beats);
    }

    public static Route current(Stage stage) {
        return switch (stage) {
            case INITIATE, PADAWAN, KNIGHT, LIGHT, MASTER -> JEDI;
            case HUNTER -> HUNTER;
            case SITH -> SITH;
            default -> null;
        };
    }

    public boolean closed(Stage stage) {
        if (this == GEAR || this == WEAPONS || this == ARTS) return false;
        return switch (stage) {
            case LEGACY, CALL -> false;
            case RUNAWAY, HUNTER -> this != HUNTER;
            case INITIATE, PADAWAN, KNIGHT -> this == HUNTER;
            case LIGHT, MASTER -> this != JEDI;
            case SITH -> this != SITH;
            case SMUGGLER, WITCH -> true;
        };
    }
}

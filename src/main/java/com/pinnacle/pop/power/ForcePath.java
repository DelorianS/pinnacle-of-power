package com.pinnacle.pop.power;

import com.pinnacle.pop.story.Campaign;
import net.minecraft.world.entity.player.Player;

/** Story training is independent of the experience invested in each technique. */
public enum ForcePath {
    LEGACY("Free study"), UNTRAINED("Untrained"), INITIATE("Initiate"), PADAWAN("Padawan"),
    KNIGHT("Knight"), MASTER("Master"), SITH("Sith"), TEST("Testing");

    public final String title;
    static final String TEST_SELECTION = "force_test_selection";

    ForcePath(String title) { this.title = title; }

    public static ForcePath current(Player player) {
        return Playtest.active(player) || PowerData.root(player).contains(TEST_SELECTION) ? TEST : earned(player);
    }

    /** Quest counters must never record ranks borrowed from the test command. */
    public static ForcePath earned(Player player) {
        if (!Campaign.active(player)) return LEGACY;
        if (Campaign.sith(player)) return SITH;
        return switch (Campaign.forceRank(player)) {
            case 1 -> INITIATE;
            case 2 -> PADAWAN;
            case 3 -> KNIGHT;
            case 4 -> MASTER;
            default -> UNTRAINED;
        };
    }

    // A lesson can belong to both paths without introducing a new saved player rank.
    public enum Lesson {
        INITIATE("Initiate"), PADAWAN("Padawan"), KNIGHT("Knight"), MASTER("Master"), SITH("Sith"),
        HURL("Master or Sith"), TRIAD("Master or Sith  ·  Galactic Lv. 25"),
        CEASE("Galactic Lv. 35"), DRAIN("Galactic Lv. 40"),
        UNITY("Jedi  ·  Galactic Lv. 50");

        public final String title;
        Lesson(String title) { this.title=title; }
    }

    /** Shared high-rank techniques cannot be bought through free study. */
    public static boolean requiresTraining(Power power) {
        return power == Powers.FORCE_HURL || power == Powers.SABER_TRIAD || power == Powers.ONLY_THE_FORCE
                || power == Powers.FORCE_CEASE || power == Powers.FORCE_DRAIN;
    }

    public static Lesson requirement(Power power) {
        if (power == Powers.FORCE_CEASE) return Lesson.CEASE;
        if (power == Powers.FORCE_DRAIN) return Lesson.DRAIN;
        if (power == Powers.ONLY_THE_FORCE) return Lesson.UNITY;
        if (power == Powers.FORCE_HURL) return Lesson.HURL;
        if (power == Powers.SABER_TRIAD) return Lesson.TRIAD;
        if (power == Powers.FORCE_PUSH) return Lesson.INITIATE;
        if (power == Powers.FORCE_PULL) return Lesson.PADAWAN;
        if (power == Powers.FORCE_SLING) return Lesson.KNIGHT;
        if (power == Powers.FORCE_AEGIS || power == Powers.FORCE_RESTRAIN || power == Powers.EMERALD_LIGHTNING)
            return Lesson.MASTER;
        if (power == Powers.FORCE_CRUSH || power == Powers.FORCE_CHOKE || power == Powers.FORCE_LIGHTNING)
            return Lesson.SITH;
        throw new IllegalArgumentException("Missing Force lesson for " + power.id);
    }

    public boolean grants(Power power) {
        if (!power.isForce()) return false;
        if (this == TEST) return true;
        return switch (requirement(power)) {
            case INITIATE -> this == INITIATE || this == PADAWAN || this == KNIGHT || this == MASTER || this == SITH;
            case PADAWAN -> this == PADAWAN || this == KNIGHT || this == MASTER || this == SITH;
            case KNIGHT -> this == KNIGHT || this == MASTER || this == SITH;
            case MASTER -> this == MASTER;
            case SITH -> this == SITH;
            case CEASE, DRAIN -> this != UNTRAINED;
            case UNITY -> this == INITIATE || this == PADAWAN || this == KNIGHT || this == MASTER;
            case HURL, TRIAD -> this == MASTER || this == SITH;
        };
    }

    public static String instruction(Power power) {
        if (!power.isForce()) return "Complete your initiation on Dathomir to awaken Sorcery.";
        return switch (requirement(power)) {
            case INITIATE -> "Follow the Jedi to learn Force Push.";
            case PADAWAN -> "Earn the rank of Padawan.";
            case KNIGHT -> "Take the oath of a Jedi Knight.";
            case MASTER -> "Remain with the Jedi and become a Master.";
            case SITH -> "Answer the Sith spirits on Moraband as a Knight.";
            case HURL -> "Become a Jedi Master or join the Sith.";
            case CEASE, DRAIN -> "Train in the Force and reach " + requirement(power).title + ".";
            case UNITY -> "Reach Galactic Level 50 as a Jedi.";
            case TRIAD -> "Reach Galactic Level 25 as a Jedi Master or Sith.";
        };
    }
}

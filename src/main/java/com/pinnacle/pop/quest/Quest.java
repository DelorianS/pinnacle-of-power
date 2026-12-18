package com.pinnacle.pop.quest;

import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.racing.Circuit;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.trials.JediTrials.Stage;
import com.pinnacle.pop.trials.JediTrials;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

import java.util.function.ToIntFunction;

import static com.pinnacle.pop.mmo.GalacticFaction.*;
import static com.pinnacle.pop.planet.TatooineTowns.*;

/**
 * Both sides share this list, so only progress crosses the network. Saves use the constant names.
 * A quest pays one Jedi Holocron unless it says otherwise.
 */
public enum Quest {
    CALL_OF_KYBER(Line.ECHOES, "The Call of Kyber", "Draw a kyber crystal on Ilum",
            "Follow the Jedi in /story to reach Ilum. Listen beneath the ice, then cross the chasm and draw kyber. Free study characters can depart from the Overworld with a Trial Holocron.",
            trial(Stage.FORGE).at(Place.on(TrialGenerator.ILUM, "Ilum"))),
    BLADE_OF_YOUR_OWN(Line.ECHOES, "A Blade of Your Own", "Build a lightsaber at the Ilum forge",
            "The crystal chose you. Take it to the workbench in the training hall and pick the hilt that will carry it.",
            trial(Stage.STRIKE).at(Place.on(TrialGenerator.ILUM, "Ilum")).rep(JEDI_ORDER, 25)),
    THREE_LESSONS(Line.ECHOES, "Three Lessons", "Pass the training remote's lessons",
            "Strike, guard, return. The remote in the training ring has outlasted better students than you.",
            state(3, p -> Mth.clamp(JediTrials.progress(p) - Stage.STRIKE.ordinal(), 0, 3))
                    .at(Place.on(TrialGenerator.ILUM, "Ilum")).credits(150)),
    BEFORE_THE_COUNCIL(Line.ECHOES, "Before the Council", "Take the oath of a Jedi Knight",
            "Choose a scout to travel with you, then stand at the seal. The council is waiting for your answer.",
            trial(Stage.DEFENCE).at(Place.on(TrialGenerator.ILUM, "Ilum")).holocrons(2)),
    STORM_OVER_KAMINO(Line.ECHOES, "Storm over Kamino", "Hold the platform on Kamino",
            "Answer Kamino in /story. Keep the platform standing against eight droids, or restore all three evacuation beacons in Peaceful.",
            state(1, p -> com.pinnacle.pop.story.Campaign.defended(p) ? 1 : 0).at(Place.on(TrialGenerator.KAMINO, "Kamino")).holocrons(3).credits(250)),

    FIRST_LIGHT(Line.LIVING_FORCE, "First Light", "Learn three techniques",
            "Learn three powers through Jedi training or study in the skill tree. Studying a Jedi Holocron grants a skill point.",
            state(3, Quest::learned)),
    DEEPER_STUDY(Line.LIVING_FORCE, "Deeper Study", "Raise a Force power to rank 3",
            "Knowing a technique isn't the same as understanding it. Keep returning to one Force power until it answers without being asked.",
            state(3, Quest::bestRank).holocrons(2)),
    CROSSED_BLADES(Line.LIVING_FORCE, "Crossed Blades", "Defeat saber duelists",
            "Ash Knights and Tide Duelists walk the Overworld looking for a worthy opponent. Be one.",
            deed(Deed.DUELIST, 3).holocrons(2)),

    FACE_ON_FILE(Line.CHAIN_CODE, "A Face on File", "Register your species",
            "The bio-registry has a blank line where you should be. Open Standing on your Player ID and fill it in. The first registration is free.",
            state(1, p -> GalacticProfile.species(p) != null ? 1 : 0)),
    CHOOSING_SIDES(Line.CHAIN_CODE, "Choosing Sides", "Pledge to a faction",
            "Nobody crosses the galaxy alone. Open Standing and choose who answers when you call, and who comes looking when you don't.",
            state(1, p -> GalacticProfile.pledged(p) != null ? 1 : 0)),
    SOMETHING_THAT_FLIES(Line.CHAIN_CODE, "Something That Flies", "Own a starship",
            "Any hull will do, so long as it holds air. Build a Wayfarer, or put credits down on something with more history.",
            state(1, p -> PlayerIdentity.ownsShip(p) ? 1 : 0).credits(100)),
    HEART_OF_THE_GALAXY(Line.CHAIN_CODE, "Heart of the Galaxy", "Visit Coruscant and Naboo",
            "One world never sleeps. The other seldom raises its voice. See both before you decide which is home.",
            state(2, p -> Quests.visited(p, Coruscant.CITY) + Quests.visited(p, Naboo.WORLD))
                    .at(Place.on(Coruscant.CITY, "Coruscant and Naboo")).holocrons(2).rep(GALACTIC_AUTHORITY, 40)),

    WRETCHED_HIVE(Line.TWIN_SUNS, "A Wretched Hive", "Reach Mos Eisley",
            "Set down on Tatooine and walk into Mos Eisley. Watch your credits, and don't stare at anyone in the cantina.",
            reach(Place.at(WORLD, "Tatooine", "Mos Eisley", EISLEY, LATITUDE), 80)),
    BOONTA_NIGHTS(Line.TWIN_SUNS, "Boonta Nights", "Finish a podrace at Mos Espa",
            "The grid forms at the Mos Espa finish line and entry is free. Nobody is asking you to win. Cross the line in one piece.",
            deed(Deed.POD_RACE, 1).at(Place.at(WORLD, "Tatooine", "Mos Espa track", Circuit.X, Circuit.Z)).holocrons(2)),
    AN_AUDIENCE(Line.TWIN_SUNS, "An Audience", "Enter Jabba's palace",
            "The palace stands north of Mos Eisley. Walk in as if you were invited.",
            reach(Place.at(WORLD, "Tatooine", "Jabba's palace", EISLEY, COURT_Z), 28).rep(CRIMSON_SYNDICATE, 40)),

    PETRANAKI_SANDS(Line.IRON_HIVE, "The Petranaki Sands", "Stand on the arena floor",
            "Follow the paved road north from the port pad, through the tunnel and out onto the red sand. The stands are empty. Probably.",
            reach(Place.at(Geonosis.WORLD, "Geonosis", "Petranaki arena", 0, 0), 24)),
    SCRAP_VALUE(Line.IRON_HIVE, "Scrap Value", "Destroy B1 battle droids",
            "The foundries still run, and what they make still shoots. Bring down ten battle droids on any world.",
            deed(Deed.BATTLE_DROID, 10).rep(GALACTIC_AUTHORITY, 40)),
    SHIELD_BREAKER(Line.IRON_HIVE, "Shield Breaker", "Destroy a Droideka",
            "It rolls in, unfolds and raises a shield. You have about as long as it takes to read this.",
            deed(Deed.DROIDEKA, 1).holocrons(2)),

    FIRST_CONTRACT(Line.GUILD_LEDGER, "First Contract", "Complete a bounty contract",
            "Gingar keeps a place inside the Mos Eisley cantina. Take a file, find the name on it and come back with proof.",
            state(1, Bounties::wins).at(Place.at(WORLD, "Tatooine", "Mos Eisley cantina", EISLEY - 16, LATITUDE + 25))),
    RELIABLE_HANDS(Line.GUILD_LEDGER, "Reliable Hands", "Complete bounty contracts",
            "One job is luck. Three is a reputation.",
            state(3, Bounties::wins).at(Place.at(WORLD, "Tatooine", "Mos Eisley cantina", EISLEY - 16, LATITUDE + 25))
                    .holocrons(2).credits(200)),
    PALACE_BUSINESS(Line.GUILD_LEDGER, "Palace Business", "Complete a palace contract",
            "Jabba's court pays better because fewer hunters come back. Ask there for a harder name.",
            deed(Deed.PALACE_BOUNTY, 1).at(Place.at(WORLD, "Tatooine", "Jabba's palace", EISLEY, COURT_Z - 6))
                    .holocrons(3).rep(BOUNTY_GUILD, 60)),

    OFF_THE_BOOKS(Line.QUIET_TRADE, "Off the Books", "Deliver a spice shipment",
            "The Freight Fixer in Theed doesn't ask questions and would like the same from you. Clear customs, then make the handover.",
            state(1, Smuggling::deliveries).at(Place.at(Naboo.WORLD, "Naboo", "Theed Freight Fixer", -6, 44))),
    STEADY_ROUTE(Line.QUIET_TRADE, "A Steady Route", "Deliver spice shipments",
            "Run it three times and the fixers stop checking the seals. Customs, sadly, do not.",
            state(3, Smuggling::deliveries).at(Place.at(Coruscant.CITY, "Coruscant", "Coruscant Freight Fixer", 86, 30))
                    .holocrons(2).rep(CRIMSON_SYNDICATE, 40));

    public final Line line;
    public final String title, objective, brief;
    public final int need, holocrons, credits, rep;
    public final GalacticFaction faction;
    public final Place place;
    /** Exactly one of these drives progress. */
    final Deed deed;
    final ToIntFunction<ServerPlayer> state;

    Quest(Line line, String title, String objective, String brief, Spec spec) {
        this.line = line;
        this.title = title;
        this.objective = objective;
        this.brief = brief;
        need = spec.need;
        holocrons = spec.holocrons;
        credits = spec.credits;
        rep = spec.rep;
        faction = spec.faction;
        place = spec.place;
        deed = spec.deed;
        state = spec.state;
    }

    public static Quest byName(String name) {
        for (var q : values()) if (q.name().equalsIgnoreCase(name)) return q;
        return null;
    }

    private static final class Spec {
        int need = 1, holocrons = 1, credits, rep;
        GalacticFaction faction;
        Place place;
        Deed deed;
        ToIntFunction<ServerPlayer> state;

        Spec at(Place p) { place = p; return this; }
        Spec holocrons(int n) { holocrons = n; return this; }
        Spec credits(int n) { credits = n; return this; }
        Spec rep(GalacticFaction f, int n) { faction = f; rep = n; return this; }
    }

    private static Spec deed(Deed deed, int need) {
        var s = new Spec();
        s.deed = deed;
        s.need = need;
        return s;
    }

    private static Spec state(int need, ToIntFunction<ServerPlayer> read) {
        var s = new Spec();
        s.state = read;
        s.need = need;
        return s;
    }

    private static Spec trial(Stage stage) {
        return state(1, p -> JediTrials.progress(p) >= stage.ordinal() ? 1 : 0);
    }

    private static Spec reach(Place to, int radius) {
        return state(1, p -> p.level().dimension().location().equals(to.world())
                && Mth.square(p.getX() - to.x()) + Mth.square(p.getZ() - to.z()) <= (double) radius * radius ? 1 : 0).at(to);
    }

    private static int learned(ServerPlayer p) {
        int n = 0;
        for (Power power : Powers.all()) if (!power.starter && SkillTree.learned(p, power)) n++;
        return n;
    }

    private static int bestRank(ServerPlayer p) {
        int best = 0;
        for (Power power : Powers.all())
            if (SkillTree.canRank(power) && SkillTree.learned(p, power)) best = Math.max(best, SkillTree.trainedRank(p, power));
        return best;
    }
}

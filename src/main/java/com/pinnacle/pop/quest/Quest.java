package com.pinnacle.pop.quest;

import com.pinnacle.pop.yavin.Yavin;
import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.campaigns.Campaigns;
import com.pinnacle.pop.campaigns.Briefing;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.geonosis.AcklayScales;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.power.SkillTree;
import com.pinnacle.pop.racing.Circuit;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.story.Starlight;
import com.pinnacle.pop.story.StorySite;
import com.pinnacle.pop.story.ArchiveHeist;
import com.pinnacle.pop.story.RedSand;
import com.pinnacle.pop.story.Shatterpoint;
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
            "Reach Ilum through /story. Follow the three lights, still your reflection, draw kyber and choose what to save. Free study keeps the direct crystal pull.",
            trial(Stage.FORGE).at(Place.on(TrialGenerator.ILUM, "Ilum"))),
    BLADE_OF_YOUR_OWN(Line.ECHOES, "A Blade of Your Own", "Build a lightsaber at the Ilum forge",
            "Use /trials at the dais or south font to enter the hall. Choose your hilt at the workbench and keep a slot free. Forging earns Padawan and Force Pull.",
            trial(Stage.STRIKE).at(Place.on(TrialGenerator.ILUM, "Ilum")).rep(JEDI_ORDER, 25)),
    THREE_LESSONS(Line.ECHOES, "Three Lessons", "Pass the training remote's lessons",
            "Strike, guard, return. The remote in the training ring has outlasted better students than you.",
            state(3, p -> Mth.clamp(JediTrials.progress(p) - Stage.STRIKE.ordinal(), 0, 3))
                    .at(Place.on(TrialGenerator.ILUM, "Ilum")).credits(150)),
    BEFORE_THE_COUNCIL(Line.ECHOES, "Before the Council", "Take the oath of a Jedi Knight",
            "Build a scout at the south bench. Use the north font and stand beside it with a free slot for your cloak. The oath grants knighthood and Force Sling.",
            trial(Stage.DEFENCE).at(Place.on(TrialGenerator.ILUM, "Ilum")).holocrons(2)),
    STORM_OVER_KAMINO(Line.ECHOES, "Storm over Kamino", "Hold the platform on Kamino",
            "Hold for up to 90 seconds. After 8 team kills, each relay saves 10 seconds. In Peaceful restore 3 beacons. Earn command of one Venator.",
            state(1, p -> Campaign.defended(p) ? 1 : 0).at(Place.on(TrialGenerator.KAMINO, "Kamino")).holocrons(3).credits(250)),

    ARCHIVE_HEIST(Line.STAR_CHART, "The Archive Heist", "Recover the Temple recording",
            "After knighthood, join Sera on Coruscant through /story. Read the crystal, replay the thief’s code and trace the missing chart back to the port.",
            state(ArchiveHeist.STEPS,ArchiveHeist::progress).at(Place.on(Coruscant.CITY,"Coruscant")).credits(150)),
    RED_SAND(Line.STAR_CHART, "Red Sand", "Bring Vex back to the landing pad",
            "Find Vex with Rook via /story. Destroy a sentry to draw out Kesh of Praxis or jam both to slip past. Carry Vex south past the scanners.",
            state(RedSand.STEPS,RedSand::progress).at(Place.on(Geonosis.WORLD,"Geonosis")).holocrons(2).credits(200)),
    SHATTERPOINT(Line.STAR_CHART, "The Shatterpoint", "Discover who diverted the rescue tug",
            "Bring the log to Ilum via /story. Hear Dova, Seli and Irin in the north rotunda. Reconstruct the order at the seal and choose who gets a copy.",
            state(5,Shatterpoint::progress).at(Place.on(TrialGenerator.ILUM,"Ilum")).holocrons(2)),

    CHART_MORABAND(Line.ASHEN_GATE, "A Voice in the Static", "Travel to Moraband",
            "Resolve the stolen chart at the Ilum council. Then open /story to follow the signal on Jori’s token into the valley.",
            state(1, p -> p.level().dimension() == ExileWorlds.MORABAND || Campaign.echoes(p) > 0 ? 1 : 0)
                    .at(Place.on(ExileWorlds.MORABAND.location(), "Moraband"))),
    RED_ECHOES(Line.ASHEN_GATE, "The Buried Signal", "Listen to three red echoes",
            "As a Jedi Knight, chart Moraband in /story. Hold Sneak at each red light. Answer the voices in /story before moving on. Your final oath waits at the gate.",
            state(3, Campaign::echoes).at(Place.on(ExileWorlds.MORABAND.location(), "Moraband"))),
    ANSWER_KAMINO(Line.REPUBLIC, "The Distress Call", "Keep your Jedi oath",
            "Open /story beside the spirits and answer Kamino. This choice closes the Sith path. Save the platform to earn your first Venator.",
            state(1, p -> Campaign.stage(p) == Campaign.Stage.LIGHT || Campaign.stage(p) == Campaign.Stage.MASTER ? 1 : 0)
                    .at(Place.at(ExileWorlds.MORABAND.location(), "Moraband", "Ashen Gate", 0, 0))),
    LAST_VIGIL(Line.REPUBLIC, "The Fourth Cup", "Kneel at the Ilum council font",
            "After saving Kamino, return via /story. Hold Sneak at the seal for four seconds. A Jedi Master carries Daybreak and commands three Venators.",
            state(1, p -> Campaign.stage(p) == Campaign.Stage.MASTER ? 1 : 0)
                    .at(Place.at(TrialGenerator.ILUM, "Ilum", "Council font", 160, -26)).holocrons(3).rep(JEDI_ORDER, 100)),
    LINE_OF_BATTLE(Line.REPUBLIC, "Line of Battle", "Win an orbital engagement",
            "Fly a solo Wayfarer into orbit. Use /venator board and take the white helm. F starts the battle. Use G to direct your formation through all three waves.",
            deed(Deed.FLEET_VICTORY, 1).holocrons(3).credits(600)),

    SIGN_THE_LEDGER(Line.HUNTER, "Berth Seven", "Sign the Guild ledger",
            "Slip away from Irin in /story. Choose Bounty Hunter at the night docks to receive a Westar and jetpack. Your career starts with a clean ledger.",
            state(1, p -> Campaign.stage(p) == Campaign.Stage.HUNTER ? 1 : 0).at(Place.on(WORLD, "Tatooine"))),
    FIRST_FEE(Line.HUNTER, "Money Home", "Turn in your first new file",
            "Find Gingar in the Mos Eisley cantina. Take a live or elimination job, then bring proof back to the issuer. Your family sends 350 credits.",
            state(1, Campaign::jobs).at(Place.at(WORLD, "Tatooine", "Mos Eisley cantina", EISLEY - 16, LATITUDE + 25))),
    MATCHED_PAIR(Line.HUNTER, "Matched Pair", "Clear three career contracts",
            "Gingar has a second Westar in the safe. Finish three jobs since signing the ledger, including your first. Older work stays in Jobs.",
            state(3, Campaign::jobs).at(Place.at(WORLD, "Tatooine", "Mos Eisley cantina", EISLEY - 16, LATITUDE + 25))
                    .rep(BOUNTY_GUILD, 50)),
    LIVING_PROOF(Line.HUNTER, "Living Proof", "Return a live palace target",
            "Take a live file at Jabba's palace. Approach unseen from behind. Right-click empty-handed and stay close for up to 2.5 seconds. Return for payment.",
            deed(Deed.LIVE_PALACE, 1).at(Place.at(WORLD, "Tatooine", "Jabba's palace", EISLEY, COURT_Z - 6))
                    .credits(450).holocrons(2)),

    ASHFALL(Line.SITH, "A Throne of Ash", "Take the spirits' power",
            "Open /story beside the spirits and take their power. The Sith oath grants Ashfall and the dark arts. Command three Providence dreadnaughts with /providence board.",
            state(1, p -> Campaign.sith(p) ? 1 : 0).at(Place.at(ExileWorlds.MORABAND.location(), "Moraband", "Ashen Gate", 0, 0))),
    SILENCE(Line.SITH, "A Stolen Breath", "Use Force Choke on a target",
            "Veyr asks for silence. Equip Force Choke in your power menu, face a living enemy and catch them in your grip.",
            deed(Deed.CHOKE, 1).rep(SITH_COVENANT, 30)),
    IRON_GRIP(Line.SITH, "Bend the Iron", "Cast Force Crush twice",
            "Ossar remembers the engine you held aloft. Show him what those hands can do now. Use Force Crush successfully twice.",
            deed(Deed.CRUSH, 2).rep(SITH_COVENANT, 40)),
    STORM_CALLER(Line.SITH, "The Storm Within", "Unleash Force Lightning",
            "Equip Force Lightning. Release the storm, then take your blade back to the Overworld for the final test.",
            deed(Deed.LIGHTNING, 1).holocrons(2)),
    NO_MASTERS(Line.SITH, "No Masters", "Defeat a saber duelist",
            "Hunt a duelist in the Overworld or join Praxis in /campaigns separatists. Capture one post and defeat the Jedi who answers.",
            deed(Deed.DUELIST, 1).at(Place.on(com.pinnacle.pop.space.Galaxy.HOME, "Overworld")).holocrons(3).rep(SITH_COVENANT, 100)),

    FIRST_LIGHT(Line.LIVING_FORCE, "First Light", "Learn three techniques",
            "Learn three powers through Jedi training or study in the skill tree. Studying a Jedi Holocron grants a skill point.",
            state(3, Quest::learned)),
    DEEPER_STUDY(Line.LIVING_FORCE, "Deeper Study", "Raise a Force power to rank 3",
            "Knowing a technique isn't the same as understanding it. Keep returning to one Force power until it answers without being asked.",
            state(3, Quest::bestRank).holocrons(2)),
    CROSSED_BLADES(Line.LIVING_FORCE, "Crossed Blades", "Defeat saber duelists",
            "Hunt duelists in the Overworld or open /campaigns. Each first capture draws a Praxis fighter or a Jedi.",
            deed(Deed.DUELIST, 3).holocrons(2)),

    FACE_ON_FILE(Line.CHAIN_CODE, "A Face on File", "Register your species",
            "The bio-registry has a blank line where you should be. Open Standing on your datapad and choose Species. The first registration is free.",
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
    SCRAP_VALUE(Line.IRON_HIVE, "Scrap Value", "Destroy B1 or B2 battle droids",
            "The foundries still run, and what they make still shoots. Bring down ten battle droids on any world.",
            deed(Deed.BATTLE_DROID, 10).rep(GALACTIC_AUTHORITY, 40)),
    SHIELD_BREAKER(Line.IRON_HIVE, "Shield Breaker", "Destroy a Droideka",
            "It rolls in, unfolds and raises a shield. You have about as long as it takes to read this.",
            deed(Deed.DROIDEKA, 1).holocrons(2)),

    CHITIN_GUARD(Line.IRON_HIVE, "Under the Carapace", "Use 3 Acklay Scales together",
            "Bait the Acklay into a pillar and jump its shockwave. Claim the scales with /spoils. Use 3 together to gain +2 armor forever.",
            state(1, p -> AcklayScales.hardened(p) ? 1 : 0)
                    .at(Place.at(Geonosis.WORLD, "Geonosis", "Petranaki arena", 0, 9)).credits(400).holocrons(3)),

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
                    .holocrons(2).rep(CRIMSON_SYNDICATE, 40)),

    THREE_OATHS(Line.LAST_TAUNG, "Oaths in Iron", "Kneel at each oath seal",
            "Fly to Mandalore in the Outer Rim. Walk north from the landing strip. Hold Sneak for two seconds in each blue flame, west, east, then beneath the mask.",
            state(3, Mandalore::oaths).at(Place.at(Mandalore.WORLD, "Mandalore", "West seal", -13, 0))),
    RAISE_MANDALORE(Line.LAST_TAUNG, "A Name Carried Forward", "Revive Mandalore the Ultimate",
            "The clans gave him a name. Give him a voice. Hold Sneak for three seconds at the centre of the court. His spirit will answer whenever you call.",
            state(1, p -> Mandalore.awake(p) ? 1 : 0).at(Place.at(Mandalore.WORLD, "Mandalore", "Heart seal", 0, 0)).holocrons(2)),
    ULTIMATE_DUEL(Line.LAST_TAUNG, "The Weight of the Mask", "Win the spirit duel",
            "Sneak-use the heart seal empty-handed or type /mandalore duel. Circle his shield and jump the wave. Every win can drop Last Word. See /spoils.",
            state(1, Mandalore::wins).at(Place.at(Mandalore.WORLD, "Mandalore", "Heart seal", 0, 0))
                    .holocrons(4).credits(750)),

    PRISON_BREAK(Line.NIGHT_SHIFT, "Prison Break", "Lead three Wookiees out of the Spice Mines",
            "Follow the lamps down the south ramp. Speak to a miner at the amber seam, cut both collar relays and lead the crew back to the blue gate. Plate armor with Phrik at an anvil.",
            deed(Deed.PRISON_BREAK, 4).at(Place.at(Kessel.WORLD, "Kessel", "Spice Mines",
                    Kessel.FACE.getX(), Kessel.FACE.getZ())).holocrons(2)),

    ALLIANCES(Line.DAWN, "Fractured Alliances", "Protect the Alderaanian convoy",
            "After the vigil, answer Sera in /story. Disarm the bomb on the Senate approach, stop the assassin and decide where the hospital ships will go.",
            state(4,p -> Starlight.progress(p,0)).at(Place.on(Coruscant.CITY,"Coruscant")).credits(250)),
    FALLEN_FRIEND(Line.DAWN, "The Fallen Friend", "Bring Daren back from the storm",
            "Carry the old oath between the stones on Tython. Confront the deserter at the warblade. The ice on Ilum remembers your choice.",
            state(4,p -> Starlight.progress(p,1)).at(Place.on(StorySite.TYTHON,"Tython")).holocrons(2)),
    SIEGE(Line.DAWN, "The Last Bulkhead", "Hold the siege deck",
            "Board the captured Eclipse. Repel Captain Orra of Praxis and jump the shock waves between holds. Rook has one last tractor beam. Choose who gets it.",
            state(3,p -> Starlight.progress(p,2)).at(Place.on(StorySite.ECLIPSE,"Eclipse")).holocrons(2)),
    MASTER_OF_DAWN(Line.DAWN, "Master of the Dawn", "Purify the Vault",
            "Tune the three seals in Wild Space. Break Vaelis’s guard, escape his storm and stop the overload. Return to the heart of the ring.",
            state(7,p -> Starlight.progress(p,3)).at(Place.on(StorySite.VAULT,"Starlight Vault")).holocrons(4)),
    A_NEW_DAWN(Line.DAWN, "A New Dawn", "Answer the Council",
            "Open /story at the heart. Take your seat or leave with Sera. Your title and three skill points are permanent.",
            state(1,p -> Starlight.progress(p,4)).at(Place.on(StorySite.VAULT,"Starlight Vault")).rep(JEDI_ORDER,150)),

    OBSIDIAN(Line.CROWN, "Blood and Obsidian", "Survive Ryn’s ambush",
            "After the oath, follow Vaelis in /story. Defeat your rival at the Ashen Gate. Decide who may follow you and what to do with Sera’s signal.",
            state(3,p -> Starlight.progress(p,0)).at(Place.on(ExileWorlds.MORABAND.location(),"Moraband")).credits(250)),
    MAGMA(Line.CROWN, "The Throne of Magma", "Seize the foundry",
            "Reach the cooling locks on Mustafar, vent both furnaces and break Leviathan. Read Vaelis’s sealed production order at the north terminal.",
            state(5,p -> Starlight.progress(p,1)).at(Place.on(StorySite.MUSTAFAR,"Mustafar")).holocrons(2)),
    ECLIPSE(Line.CROWN, "The Rule of Power", "Take the bridge of the Eclipse",
            "Confront your old master in the hangar. Decide her fate, then take your new master’s place on the bridge.",
            state(3,p -> Starlight.progress(p,2)).at(Place.on(StorySite.ECLIPSE,"Eclipse")).holocrons(2)),
    LORD_OF_ASH(Line.CROWN, "Lord of the Ash", "Ignite the Vault",
            "Break the seals. Hold the core against Sera and Daren as they trade places. Ignite the beacon before the Republic can bury it.",
            state(5,p -> Starlight.progress(p,3)).at(Place.on(StorySite.VAULT,"Starlight Vault")).holocrons(4)),
    IRON_CROWN(Line.CROWN, "The Iron Crown", "Decide the fleet’s course",
            "Open /story at the heart. Challenge the Empire or vanish beyond the Rim. Your title and three skill points are permanent.",
            state(1,p -> Starlight.progress(p,4)).at(Place.on(StorySite.VAULT,"Starlight Vault")).rep(SITH_COVENANT,150)),

    FIRST_POSTING(Line.VANGUARD, "First Posting", "Earn your Trail Boots",
            "Choose a path in /story. Forge a saber, finish one job or bind the three threads. Wear your boots into Patrol.",
            state(1, Quest::firstPosting)),
    FIELD_TEST(Line.VANGUARD, "Under Fire", "Win a Patrol or higher",
            "Open /campaigns on flat ground. Capture two posts, beat the duelist and officer. Deal 8 damage for credit. Plate your boots with the salvage at an anvil.",
            state(1, Campaigns::wins)),
    SHELL_ARMOR(Line.VANGUARD, "The Red Pit", "Use three Acklay Scales",
            "Fly to Geonosis. Bait a charge into a pillar, then attack. Jump the wave. Collect scales in /spoils and use three together.",
            state(1, p -> AcklayScales.hardened(p) ? 1 : 0)
                    .at(Place.at(Geonosis.WORLD, "Geonosis", "Petranaki arena", 0, 9))),
    BREAKTHROUGH(Line.VANGUARD, "Breakthrough", "Win Assault or Siege",
            "Select Assault in /campaigns. Capture a third post for its perk before facing the officer. Save Durasteel salvage for a free plating slot.",
            state(1, p -> Campaigns.best(p, Briefing.Tier.ASSAULT) > 0 || Campaigns.best(p, Briefing.Tier.SIEGE) > 0 ? 1 : 0)),
    IRON_LEGACY(Line.VANGUARD, "The Last Mask", "Defeat Mandalore the Ultimate",
            "Kneel at three blue flames, then the heart seal. Use /mandalore duel. Circle the shield. Jump his wave. These boots replace your first pair.",
            state(5, p -> Mandalore.wins(p)>0 ? 5 : Mandalore.awake(p) ? 4 : Mandalore.oaths(p))
                    .at(Place.at(Mandalore.WORLD, "Mandalore", "Heart seal", 0, 0)).holocrons(2)),
    SPEARHEAD(Line.VANGUARD, "Spearhead", "Earn S rank in Siege",
            "Win three operations to unlock Siege. Take all posts and grab the cipher before both leaders fall. No speed bonus needed.",
            state(90, p -> Campaigns.best(p, Briefing.Tier.SIEGE)).holocrons(3).credits(600)),

    JUNGLE_STAIR(Line.MASSASSI, "Stone Above the Trees", "Find the summit seal",
            "Land on Yavin 4. Follow the stone path north and climb the south stair of the Massassi temple. Look for blue fire.",
            state(1, p -> Yavin.discovered(p) ? 1 : 0).at(Place.at(Yavin.WORLD, "Yavin 4", "Summit seal", 0, 14))),
    BANISH_KUN(Line.MASSASSI, "The Last Echo", "Banish the spirit of Exar Kun",
            "Use the seal empty-handed. Dodge both cuts, sidestep the charge and leave the lightning marks. Run into the eye of the nova.",
            state(1, p -> Yavin.defeated(p) ? 1 : 0).at(Place.at(Yavin.WORLD, "Yavin 4", "Summit seal", 0, 14)).holocrons(3)),

    BERTH(Line.DOCKWIRE, "The Living Galaxy", "Settle a shift at any market",
            "Ask a dock hand for work or open Dockwire on the HoloNet at a market. Clear the berth, then decide who gets the codes.",
            state(1, com.pinnacle.pop.holonet.Dockwire::jobs).credits(80)),
    FREIGHT(Line.DOCKWIRE, "Bills of Passage", "Deliver a sealed consignment",
            "Use Dockwire at a market to buy a load. Fly to the buyer and hand it over at the destination market through Freight.",
            state(1, com.pinnacle.pop.holonet.Dockwire::runs).credits(100)),
    LOST_FREQUENCY(Line.MANIFEST, "Voices in the Static", "Recover the three lost recordings",
            "Open The Quiet Manifest in Dockwire. Tune in on Ilum, Bespin and Kessel. Trace any recording for a landmark and coordinates.",
            state(3, com.pinnacle.pop.holonet.Dockwire::echoes).credits(160)),
    QUIET_MANIFEST(Line.MANIFEST, "The Quiet Manifest", "Decide the fate of the missing shift",
            "With all three recordings, take the Coruscant Night Line to Coil & Coupler. Inside the shop, use Dockwire to splice the recordings.",
            state(1, p -> com.pinnacle.pop.holonet.Dockwire.decision(p)>0?1:0)
                    .at(Place.at(Coruscant.CITY, "Coruscant", "Coil & Coupler", 0, 14)).holocrons(3)),

    QUIET_LIGHT(Line.PRISM, "A Quiet Light", "Kneel on the south star for three seconds",
            "Inside the Jedi Temple, stand on the gold star south of the crystal. Look up at its lower tip and hold Sneak. Use your prismatic holocron here to wish for a cosmetic.",
            deed(Deed.PRISM_FOCUS,1).at(PrismVigil.SOUTH)),
    FOUR_REFLECTIONS(Line.PRISM, "Four Reflections", "Awaken the four stars around the crystal",
            "Begin east of the crystal. On each star, face the crystal and hold Sneak until the star answers. Continue north, west and south. Navigate to follow the next star.",
            deed(Deed.PRISM_STAR,4).at(PrismVigil.star(0))),
    PRISM_SENTINEL(Line.PRISM, "The Crystal Guard", "Defeat twelve B1 or B2 battle droids",
            "Protect the Temple supply line. Hunt battle droids on Geonosis or in operations on any world. After claiming the series, repeat this patrol for another wish.",
            deed(Deed.BATTLE_DROID,12));

    private static int firstPosting(ServerPlayer p) {
        return switch (Campaign.stage(p)) {
            case HUNTER, SMUGGLER -> Campaign.jobs(p);
            case WITCH -> Campaign.sorcery(p) ? 1 : 0;
            case LEGACY -> Briefing.contract(p) != Briefing.Contract.LOCKED ? 1 : 0;
            case INITIATE -> JediTrials.progress(p) >= Stage.STRIKE.ordinal() ? 1 : 0;
            case PADAWAN, KNIGHT, LIGHT, MASTER, SITH -> 1;
            default -> 0;
        };
    }

    public int galacticXp() { return 40 * holocrons; }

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

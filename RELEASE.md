# Building Pinnacle of Power from multiple worktrees

Each checkout builds its own files. A successful build in an agent checkout can omit changes that exist only on another branch. The profile loads whichever JAR is in its mods folder.

1. Have each agent commit inside its own checkout and report the branch and SHA. Review the changes in the main checkout with `git log --oneline main..branch-name` and `git diff main...branch-name`.
2. Merge reviewed branches into `main`. Check the saved power indices, tree positions, effect IDs, and packet registration order when resolving conflicts. Bump the network version when packet formats change.
3. From the main checkout with Java 17 run `.\gradlew.bat -PinstinctTests runGameTestServer`, then `.\tools\Build-Release.ps1`. The script warns about unmerged branches and pending work in linked checkouts, runs the normal Gradle build and checks the versioned JAR for missing power classes and test fixtures.
4. With Minecraft closed, back up the previous JAR outside the mods folder. Install only the reported file from `build/libs` on both client and server. Check its SHA-256 against the script output. Avoid copies from agent worktrees and temporary test builds.

## 1.6.2

Trade blasters, jetpacks and shuttles on the [Galactic Exchange](FLIGHT.md#galactic-exchange). Collect named weapons and equip [field abilities](QUESTS.md#weapons-and-field-abilities). Explore Otoh Gunga, tame a Dathomir rancor or join an orbital battle in one of six new starfighters.

Elite duelists resist high burst damage. The Starlight campaign tests cover all four endings under those defenses. Lift checks now ride the moving cars through Coruscant and Cloud City. Nix and Pell can regroup on the landing side when the opposite platform is blocked.

[Download the standalone Forge JAR](https://github.com/DelorianS/pinnacle-of-power/releases/download/v1.6.2/pinnacleofpower-1.6.2.jar). Back up worlds before upgrading. Use Minecraft 1.20.1, Forge 47.4.0 and Java 17. Install 1.6.2 on both client and server for protocol 79.

## 1.5.0

Open [Dockwire](DOCKWIRE.md) on the HoloNet to take port jobs, recruit a shipmate and investigate the missing shift. Explore Coruscant’s expanded underworld and Republic Prison, follow the lantern trail on Ilum, and challenge the spirit of Exar Kun on Yavin 4.

[Saber duels](LIGHTSABERS.md) add timed ripostes, flurries and finishing cuts. [Force Relics](RELICS.md) now include Bell of the Lost and Sixteen Voices.

[Download the standalone Forge JAR](https://github.com/DelorianS/pinnacle-of-power/releases/download/v1.5.0/pinnacleofpower-1.5.0.jar). Install 1.5.0 on both client and server for protocol 77.

## 1.4.0

[Saber duels](LIGHTSABERS.md#saber-duels) now reward managing poise, timing parries and winning blade binds. Bounty Hunters can learn four [Assassin arts](ASSASSINS.md#assassin-arts). Both campaigns also feature recurring encounters with Praxis.

[Download the standalone JAR or Swass profile](https://github.com/DelorianS/pinnacle-of-power/releases/tag/v1.4.0). The profile already includes the 1.4.0 JAR. Install matching client and server builds for protocol 73.

## 1.3.0

Jedi Masters and Sith can use [Force Hurl](LIGHTSABERS.md#force-hurl) to lift and throw up to three boulders. Install matching builds on the client and server for protocol 71.

[Blaster combat](BLASTERS.md) adds weapon-specific recoil, aimed bursts, precision hits and timed cooling.

[Force Relics](RELICS.md#force-relics) adds 30 relics, level-based equipment slots and passive imprints to the datapad.

[Starship flight](FLIGHT.md) adds orbital terrain and advance loading for landings. Explore the rebuilt Jedi Temple and Mos Eisley cantina, launch [Clone Wars campaigns](CAMPAIGNS.md), upgrade [armor](ARMOR.md) and unlock Saber Triad. See the [full release notes](https://github.com/DelorianS/pinnacle-of-power/releases/tag/v1.3.0).

## 1.2.0

[Five Tusken guards](TATOOINE.md#tusken-camps) defend each new desert camp. The update also adds the Night Line, apartment tours, courier work, street performances, new residents, flight maneuvers, the Tern shuttle and expanded bounty contracts. Install the same 1.2.0 JAR on both sides.

[The Starlight Vault](CHRONICLE.md#the-starlight-vault) adds ten quests across two routes and four endings. Eight [port markets](PLANET_LIFE.md#port-markets) carry quick meals and regional supplies. The built-in story sites use separate dimensions for Tython, the Mustafar foundry, the Eclipse and the Vault. Back up worlds before upgrading.

## 1.1.0

[The Gathering](JEDI_TRIALS.md#listen-to-the-ice) adds a personal vision and a rescue decision to Ilum. [The Stolen Chart](CHRONICLE.md#the-stolen-chart) follows knighthood with missions on Coruscant, Geonosis and Ilum before the Moraband oath. Existing oath choices and trial checkpoints carry forward. Hunters and smugglers earn Varo’s escort after three jobs. Witches must complete their initiation.

Install the same 1.1.0 JAR on both client and server for protocol 54. Back up existing worlds before upgrading.

## 0.38.0

Adds a quest journal. Press **U** and choose **Quests** on your Player ID. Seven series cover the Jedi trials, planets, bounties and spice runs. Quests pay Jedi Holocrons, and studying one grants a skill point. See the [quest guide](QUESTS.md). Update both client and server to protocol 43.

## 0.37.4

Naboo, Coruscant and Tatooine each have eight numbered ship bays and one Venator strip. Fly in from orbit or hyperspace for automatic descent. The first arrival may hover while the pier is built. Use `/dock cancel` for manual flight or `/dock` on a high approach to request a new bay. Use `/spaceport` on foot to travel between the bays and the local landing plaza.

Aboard your Venator in a secure orbit, run `/venator land`. After touchdown use `/venator leave`. Return to the gold gate and right-click it or use `/venator board`, then `/venator takeoff` to lift the carrier. The block exterior is a 1:6 adaptation of the supplied Venator world. The hatch leads to the existing flight deck. Keep the strip clear during operations. Install protocol 41 on both client and server.

## 0.36.2

Core and Mid Rim patrols, passing Venators and ordinary visitors now stay on public routes. Kamino is hidden. Native creatures, named palace staff and bounty contacts stay in place. Look for lake terns over Naboo by day and breaking waves on Kamino. The optional AmbientSounds basic engine gets quiet zones for space, ship interiors and selected planets. Update both sides for the new bird entity.

## 0.36.1

Look up after dark for patrols over Core and Mid Rim worlds. Player Venators fly higher and appear larger than the escorts. A carrier moves to its new sky when the jump completes and remains visible after the captain disembarks. Each surface shows up to six carriers. Both client and server require protocol 39.

## 0.36.0

Adds Droidekas, updated human villagers, bounty contracts and Jabba's rebuilt palace. The bounty board changes packet IDs. Update both client and server to protocol 38.

## 0.35.0

Combines the Venator command deck and deployments, planetary residents and patrols, dual blasters, jetpack pose and missile effects, updated weapon textures and Force Choke reactions. Client and server both require protocol 37.

## 0.34.0

Grounded saber combat adds a snap kick, turning heel, thrust kick and Obi-Ani backspin. See the [combo inputs](LIGHTSABERS.md#kick-chains-and-the-obi-ani-backspin). Update both client and server for protocol 36.

## 0.33.0

Theed has a fixed upper city, two canals, market houses, bell towers, the Solleu Gate and a concert hall.
Land at the royal plaza and head north through the palace to the promenade. The canals run along X ±88.
New construction appears in newly generated chunks. Use a fresh world for a continuous city. Existing chunks
and player builds are left in place. No changes to protocol 35.

## 0.32.1

- Ilum and Kamino have globe art, orbital skies and separate Surface and Orbit routes on the starship chart. Venators use Jump to orbit.
- Ilum's choir has softer mineral colors and faceted tips. Newly generated sanctuary chunks also get asymmetric outcrops.

## 0.32.0

**Jedi Trials** adds the Ilum crystal crossing, a saber forge, three training lessons, a Kestrel companion, knighting and a shared defence on Kamino. Open `/trials` to begin. [See the field guide](JEDI_TRIALS.md) for the recipe, controls and co-op rules. This build adds two galaxy destinations, their orbits and two journal messages. Both client and server need network protocol 35.

## 0.31.0

Pilot the Venator from its bridge. Invite passengers with `/venator invite <player>` and share battle and hyperspace views through the bridge and bow windows. **F** starts the encounter. **G** assigns escort orders and **R** deploys the fighter wing. See the [flight manual](VENATOR.md) for multiplayer and helm controls. The fleet packet now includes the active order. Clients and servers need protocol 34.

## 0.30.0

The Wayfarer, Falcon, Venator and Kites gain rechargeable thrusters and braking. Hold **Ctrl + W** to boost and **W + S** to slow down. Walk to the bridge or bow to see the planet and your orbital coordinates. Existing decks keep their layout. See the [flight manual](VENATOR.md) for controls. Network protocol 33 requires matching client and server versions.

## 0.29.0

Saber duels gain buffered heavy cuts and parries, directional footwork, aimed projectile returns, blade contact audio and four new finishing attacks. Press **H** when the gold prompt appears on a weakened opponent. See the [combat guide](LIGHTSABERS.md) for the controls and timing. Use Epic Fight battle mode for the full move set. Network protocol 32 requires this build on both the server and clients.

## 0.28.0

Naboo joins the galaxy with Theed Royal Palace, and the galaxy map is a new spiral. Coruscant gains a Grand Docking Portal, a taller distant skyline and a bigger Jedi Temple. Venator jumps render hyperspace around the ship. Meridian's five-cut combo is reanimated as one continuous motion, and the DL-44 is a quarter smaller in hand. Network protocol 28 requires matching client and server versions.

Tatooine, Hoth and Endor (from Star Wars Planets) gain five landmarks each, native plants, fog, drifting particles and ambient sound. Landmarks and plants appear only in newly generated chunks. Existing chunks are never edited. Fog, particles and sound apply everywhere on those worlds at once. Both client and server need this version.

Tatooine's suns stay at least 13 degrees apart all day, with or without Complementary Reimagined at its default sun style. Its **Sun/Moon Style** options 2 and 3 replace every custom sun with one sun of the pack's own, which a mod cannot change. Keep that option on default or 1.

`python tools/preview_planets.py out.png` draws every landmark without starting the game. `tools/gen_planets.py` rebuilds the plants, audio and world data.

## 0.27.0

The Venator now jumps between planetary orbits. Press **M** at the helm, choose a destination and select **Jump to orbit**. Launch your Wayfarer from the center pad and use `/venator locate` to find the carrier later. See the [flight manual](VENATOR.md) for docking and existing saves. Network protocol 27 requires matching client and server versions.

## 0.26.0

The Venator refit adds directional hull shading, a connected 500-block interior, rotating tactical holograms, 22 new crew stations and a seven-stop tram. The original placards are gone. See the [flight manual](VENATOR.md) for the route. Existing protected decks rebuild once in place. Back up worlds with custom ship edits before updating.

## 0.25.0

Coruscant's lower levels have Star Wars graffiti, street detail and passing speeders you can hear. Back up existing worlds first: untouched lower-street chunks are furnished once. Adds E-11 and DL-44 blasters, new blaster and alien audio and a Classic saber ignition. Both client and server need this version.

Forged Helmets now fit around the outer skin layer. In the workshop, **Ctrl+Z** undoes the last edit and **Ctrl+Y** or **Ctrl+Shift+Z** redoes it. One slider drag counts as one edit. History holds up to 64 edits until you close the workshop. **Apply** saves the design.

Operators can prepare distant terrain with `/pop seedgen <planet> <x> <z> <radiusChunks>`. Use a planet surface dimension ID and absolute block coordinates. For example, `/pop seedgen pinnacleofpower:coruscant -100001 120000 4` prepares a 9 by 9 square centered on chunk (-6251, 7500). Radius 0 loads one chunk and radius 32 loads up to 4,225. Minecraft may also generate neighboring terrain.

Generation uses the existing world seed and generator. Existing chunks keep their builds. Only one job runs at a time. Use `/pop seedgen status` to check progress or `/pop seedgen cancel` to stop scheduling chunks. Completed terrain stays in the world. After a restart, repeat the command to finish an interrupted area.

## 0.24.0

The Venator adds a 500-block capital ship, two walkable hangars, eight flyable Kites, 15 clone crew and a three-wave orbital battle. Use **M → Board Venator** in a solo Wayfarer in orbit or **/venator board** in Creative. See the [flight manual](VENATOR.md) for controls and world behavior. Adds a deck dimension and changes the network protocol. Update both client and server.

## 0.23.0

Press **X** to throw an ignited saber, then press again to recall it early. Select **J → Forms → Meridian → Apply** with an empty offhand for the five-step two-handed combo. Both client and server need this version.

## 0.22.0

Use a Jedi cloak to wear it over armor. **N** toggles the hood. **Sneak + N** opens the robe atelier. Choose between full robes, sleeveless robes and the original cape cut. The merged Forged Helmet workshop opens with **J** when holding the helmet or wearing it without a saber in hand. Use **Sneak + Use** on a held Forged Helmet to open its workshop directly.

Force Choke now follows your aim. Scroll to adjust distance, attack to throw or release to drop. Install matching versions on both client and server for the new network messages.

## 0.21.0

Press **O** to select Force or Sorcery, then click a learned power to equip it. Force Lightning now follows Force Sling. Previously learned powers and saved selections carry over. See [Jedi cloaks](LIGHTSABERS.md#jedi-cloaks) for the three recipes.

In Coruscant, walk north or south from the landing pad at X 96 to reach the markets between Z 35 and 56 or Z -35 and -56. Existing saves get a one-time upgrade only where the arcade section in a chunk matches the original blocks from Y 84 through 92. Edited sections are skipped.

## 0.5.0

**O** opens the skill tree. Rebind it in Controls if needed. Earn points by reaching a new highest XP level. Force Lightning follows Chain Lightning. Hold the cast key to channel, then release for a discharge after a second. Starfall Lance follows Meteor Call. Event Horizon requires Starfall Lance, Voxel Legion and Silver Instinct.

An operator can use `/pop powers grant all` to test the full set. Set `skillTree = false` in the common config to make all powers available without progression. Starfall Lance and Event Horizon can destroy terrain by default. Set `cataclysmTerrain = false` to turn this off.

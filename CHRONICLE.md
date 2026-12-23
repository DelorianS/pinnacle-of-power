# Twin Suns · Pinnacle of Power

A freighter engine falls in the yard at Mos Eisley. Everyone walks away. A Jedi wants to know who held it up.

## Starting a story

A new character starts outside the south gate on Tatooine. The family conversation opens after arrival. Press Space to reveal a line, then click a reply, use a number key, or navigate with the arrows and Enter. Escape closes the book without choosing. Press **.** (period) to return to your last opening page, even after signing back in. You can rebind **Resume story** in Controls, open **Player ID → Story** (default **U**) or type `/story`.

The twin suns in the upper left show which of the three opening pages you reached and what to do next. Use the Story key to make your choice in the book. The guide follows your active lesson, ritual, contract or oath. It hands off to the trials on Ilum and during the Kamino battle. Use `/story guide` to hide or restore it. The story book always shows the objective. Look for the blue crystal beside Master Irin’s name and the twin suns beside Mara and Jori.

Existing characters keep their location, items and training. Use `/story` to enter the campaign on Tatooine, or stay in free study and visit Dathomir for Sorcery. Starting the campaign changes which techniques are available. Earlier purchases and Jedi trial progress stay on file. The choice of career and the oath on Moraband are permanent per character. Rank, ritual checkpoints and mission rewards survive death. Normal inventory rules still apply.

## Flying a story route

Choose **Chart** in Story or the Jedi journal. The first course supplies a Wayfarer if you need one. Deploy it outside, take the pilot seat and climb six blocks above the rooftops. Press **.** to reopen Story and choose **Engage hyperdrive**, or use `/story fly`. Stay aboard during the charge. Fly the approach and disembark to continue. Clear an unused plan with `/story clear`. Finish combat, custody and active bounty or freight contracts before plotting a route. Existing characters start the campaign at the Mos Eisley south gate after landing.

The yard recorder plays six fragments starting at 0:40, 3:20, 6:00, 8:40, 11:20 and 14:00 of active story time. An incoming fragment waits while you are aboard a vehicle, sleeping or recovering from an attack. Follow the spark, reach cover, duck, jump, trace two signals and kneel to transmit. Each fragment pays 25 credits. Recover at least four to earn another 100 at the end. Missing one leaves the main story intact.

Stand on a cyan lift and use it to board. Sneak with an empty hand and use it to reverse direction. At the Coruscant skyport, the lifts at **96, 84, ±26** descend to the Works and then the Night Line. Look for gold trim in the residents’ lobby at **96, 84, −96**, copper along public shafts and teal in Cloud City. On the Eclipse, land on the roof, walk south to **0, 112, 26** and ride the red lift to the hangar.


## Galactic levels

Open **Story** or the skill tree to see your Galactic level and XP bar. Use `/level` for lifetime XP. Everyone starts at level 1 when this feature is installed. Existing careers, skill points and Minecraft XP stay intact. Death, enchanting and spending skill points leave Galactic XP untouched.

Your first level costs **100 XP**. At level *L* the next step costs `round(100 × 1.08^(L − 1))` XP. Unused XP carries over, even across several levels at once. Each level gives one skill point by default, subject to the server’s `skillPointsPerLevel` setting. Every fifth level also pays **250 credits**. Story choices still determine which powers you can learn. No chapter requires grinding levels.

| Level reached | Lifetime XP | XP to next level |
| --- | ---: | ---: |
| 1 | 0 | 100 |
| 2 | 100 | 108 |
| 5 | 451 | 136 |
| 10 | 1,249 | 200 |
| 25 | 6,678 | 634 |
| 49 | 49,018 | 4,021 |
| 50 | 53,039 | Maximum |

| Activity | Base Galactic XP |
| --- | ---: |
| Choose your career | 35 |
| Ilum lesson | 25, or 80 for forging and knighthood |
| Each thread on Dathomir or echo on Moraband | 20, 20, 50 in order |
| Decide the oath at the Ashen Gate | 100 |
| First Kamino defence victory or all three rescue beacons | 120 |
| Last vigil on Ilum | 120 |
| Claim a quest | 40 per base reward holocron |
| Complete a bounty | 90, or 135 for a palace job |
| Deliver a shipment | 95 |
| Finish a pod race | 60 |
| Win a fleet battle | 180 |
| Defeat a hostile enemy | 5 to 45 for ordinary enemies and duelists |
| Defeat the Acklay, Mandalore’s spirit or Bane | 180, 250 or 350 respectively |

Long missions scale with the XP needed for your current level. You get the greater of the base award or a share of the full level cost rounded up. The minimum is 6% for a race, 8% for freight or a local bounty, 12% for a palace job, 15% for the Acklay or a fleet victory, 20% for Mandalore and 25% for Bane. A successful skill bonus adds half the mission award, rounded down, at handover.

Reading pages, traveling and repeating a claim give no Galactic XP. Enemy spawners do not pay Galactic XP. The [progression design notes](PROGRESSION.md) explain the evidence and tuning.

## The Order

| Milestone | What to do | Reward |
| --- | --- | --- |
| Initiate | Leave with Irin. Chart Ilum and fly there. | Trial Holocron, Push, 1 skill point |
| Padawan | Complete [the Gathering](JEDI_TRIALS.md#listen-to-the-ice), choose what to save and forge a blade. | Pull, 2 points |
| Knight | Finish the three remote lessons, build a scout and take the council oath. | Dawn cloak, Sling, 3 points |
| The Stolen Chart | Help Sera on Coruscant, recover Vex on Geonosis and bring the evidence to Ilum. | Passage to Moraband |
| Moraband | Chart Moraband in Story. Answer the first two echoes in the book before proceeding north to the Ashen Gate. Hold Sneak for two seconds on each, or release as the gold flash and chime arrive for 15 extra XP. | A private audience with two Sith spirits |
| Sith Lord | Accept the offer at the gate. | Ashfall, an ash cloak, Choke, Crush, Lightning and 4 points |
| Republic Army General | Reject the offer and save Kamino. | Command of one [Venator](VENATOR.md) |
| Jedi Master | Kneel at the Ilum council font at 160, 96, -26. | Daybreak, a cloak, Aegis, Force Restrain, Emerald Lightning, 4 points and a three-Venator formation |

At the Ashen Gate, your decision changes what happens next. Follow the call to Kamino, then return for the vigil. Take Ashfall instead and Ossar will teach you Choke, Crush and Lightning. Fleet victories and the Sith duelist lesson give advantages in the next chapters. You can also go straight to the first mission in Story. Journal rewards can wait.

Use `/trials` for the [Ilum lessons and Kamino defence](JEDI_TRIALS.md). On Easy or higher, activate the south font on Kamino. Stay on the platform for up to 90 seconds. After eight team kills, run to the cyan relays to cut up to 30 seconds off the defence and earn 60 extra XP for the crew. In Peaceful, hold Sneak at each of the three evacuation beacons instead. The last vigil on Ilum takes four seconds.

Daybreak and Ashfall are separate workshop-compatible sabers. Your first lightsaber remains yours. The Standing menu measures faction reputation. Pledging to a faction cannot replace a story oath.

## The Starlight Vault

Open **Story** after the Ilum vigil or the Sith oath. Existing Masters and Sith Lords can continue from their current saves. The book charts each mission for your pilot. A trip to the tomb pauses the campaign until you choose Resume.

* **The Beacon of Hope** starts with Sera on Coruscant. Protect the Alderaanian delegation, carry the old oath across Tython and hold the Eclipse against a boarding party. Who got the rescue recording affects the bomb timer. Daren remembers which hand you extended on Ilum. Your last order on the gun deck determines who reaches the ring.
* **The Iron Crown** starts with Ryn at the Ashen Gate. Answer Sera, take the Mustafar foundry and discover what Vaelis ordered his engineers to build. During the boarding action you decide what becomes of your old master before facing your new one.

Hold Sneak at a pulse and let go on gold. At the bulkhead, hold between surges and jump as the red ring closes. If a spark fades, relight it at the gold marker. In Peaceful, match the pulses to resolve duels. Leaving a fight restarts that encounter. Finished steps and decisions survive death and logout.

The three seals in Wild Space lead to a different encounter on each path. Evade the marked ground during the storm. In the paired duel, attack the glowing fighter. Kneel at the core, then open Story there to choose one of two permanent endings for your path. The ending grants a title and three skill points. The book keeps your epilogue and return passage.

## Praxis and the stolen chart

Praxis has crossed out of the Unknown Regions. This dark side order lends saber fighters to Separatist battalions in exchange for flight logs. Vex has a recording that could tell the Order which pilots they are hunting.

On Kamino, Nera boards with the second wave. If the pad is clear of duelists, Vorr follows on wave four. You still need eight droid kills to activate the evacuation relays. Later, Captain Orra leads the boarding party on the Eclipse. On the Sith route, a Praxis guard can intercept you on the south bridge of the foundry.

For repeatable saber encounters, open [Campaigns](CAMPAIGNS.md) on open ground. Capture one post to draw out a duelist. This works for existing characters who have already finished the story.

## The Stolen Chart

Your first assignment as a Knight begins in **Story**. Use **U → Quests → Jedi** to pin a destination. The next mission opens as soon as you complete the previous one. You can claim journal rewards later.

1. **The Archive Heist** takes you to Coruscant. At X 180 Z 0, look east and up at the Temple crystal and hold Sneak. Continue east around the crystal to X 225 Z 0. Face east and tap Sneak once on each light in the order Sera gives you. Return to X 170 Z 0. Walk west on blue, slow down on amber and stand still on red. The scanner at X 151 saves your progress. At X 132 head back to the skyport at X 96. Face west and track the moving signal while holding Sneak.
2. **Red Sand** starts at the Geonosis port. Follow the road north. Look up and hold Sneak under the west lamp at X −3 Z 126, then the east lamp at X 3 Z 108. Destroy either sentry to face Kesh of Praxis before the reboot. To avoid his twin blades, jam both sentries by aiming at each up close and holding Sneak. On Peaceful, aim at the sparks. Reboot Vex at X 0 Z 82, before the arena. Head back south. Duck at Z 99, jump at Z 117 and duck at Z 135. Reach the landing pad at Z 152.
3. **The Shatterpoint** brings you back to Ilum. In the north rotunda, hear Dova, Seli and Irin in order. Right-click each witness or open Story beside their seat. Open Story at the central seal to reconstruct the rescue order. You can replay the evidence. Decide who gets the recording. This affects the voices in the valley. The Jedi or Sith oath comes later.

Beyond Moraband’s ritual approach, a low howl warns of an **Ash Hound**. Each five-by-ten chunk region has one possible den. A den needs open ground and can produce one hound per Minecraft day. Keep your distance from the tusks and dodge the leap. For testing, use the Ash Hound spawn egg or `/summon pinnacleofpower:ash_hound`.

Existing characters who have already heard an echo, or who saved as Knights in the valley, can continue from Moraband. Characters who have already sworn their final oath keep it. Knights who have yet to start the valley follow Sera’s transmission.

## The night crew

Run away to choose one of three careers.

* **Smuggler** — Deploy the Wayfarer in open space and press **M** while piloting. Travel to Theed on Naboo. Take a contract from the Freight Fixer at -6, 124, 44, pack the cargo and fly to Coruscant. Three new [deliveries](SPICE.md) earn a Falcon.
* **Bounty hunter** — Collect your Westar and jetpack. Meet Gingar in the Mos Eisley cantina at X -2056, Z 1057. Turn in three new live or elimination contracts for matched Westars.
* **Witch** — Fly to Dathomir. Kneel in the green wisps at X 0, Z 28, 14 and 0, in order. Hold Sneak for two seconds at each, or track the moving gold wisp while sneaking for a faster finish and 15 extra XP per thread. The Veil Tree grants Sorcery, an ash cloak and four skill points. After initiation you can use Sorcery off-world.

Your first new freight or hunting job earns an additional 350 credits. Story counts completed contracts from the day you chose that career. The [quest journal](QUESTS.md) tracks the current career under Hunter and lifetime contracts under Jobs. After earning the matched pair, return a live palace target to Jabba to complete the Hunter route.

### Field training

Between jobs, open **Story → Field training** as a hunter or smuggler. Each skill has three permanent ranks costing 1, 2 and 3 skill points. The book only offers ranks you can afford. **Blaster cooling** reduces heat by one per shot per rank on both routes.

* **Hunters** can learn **Quick binders** to shorten a capture by 0.2 seconds per rank. For 15% more credits and 50% more mission XP, crouch through a [silent capture](TATOOINE.md#live-capture) or land a killing shot from at least 16 blocks away on an elimination job.
* **Smugglers** can learn **Signal masking**. A [matched transmission](SPICE.md) during inspection reduces seizure risk by 50% normally, then 60%, 70% and 80% with training. A matched delivery pays 50% more mission XP at any rank.

## Darth Bane’s tomb

The tomb is available in free study, after the Jedi investigation or after the witch initiation. **Smugglers and bounty hunters** must finish three career jobs, then choose **Meet Varo in Mos Eisley** in the book and accept the corrupt Jedi’s escort for each crossing. He leaves you at the landing. During the visit, Story shows the tomb objective. Choose **Resume** to return to your current chapter, or chart a course home. Free study visitors can chart the Overworld. Walk north past the three echoes and through the Ashen Gate. Under the eclipse, stand beside the sarcophagus and **sneak + right-click** the glowing rune at **0, 83, -27** with an empty main hand. The optional solo duel is available on Easy or higher. It leaves the oath at the gate untouched.

Bane has 420 health and starts chaining two attacks at 280 health and three at 140. Sidestep the lightning lane, leave the triangular death mark and move behind his raised claw. For the **Rule of Two**, step outside the four-block ring for the Master, then rush inside for the Apprentice. Each hit he lands with the ring restores 8 health. Dodge both to expose him for 1.8 seconds and deal 75% extra damage. If he knocks you into the doorway, get back inside within three seconds.

Touch the rune again for a rematch. Each victory rolls each relic separately. Claim [boss spoils](RELICS.md) with **Comma** or `/spoils`.

| Relic | Chance | Use |
| --- | ---: | --- |
| Sith Holocron | 30% | Learn Veil Step permanently. Each book grants two skill points. |
| Dark Essence | 80% | Vanish and recover half your maximum mana, or sneak-use for Veil Step. |
| Darth Bane’s Helmet | 5% | Wear this numbered mask to mark a rival at range and steal life in melee. |

## Testing

Level 2 operators can use `/restrictions remove` to playtest their own character. Check `/restrictions status` or use `/restrictions restore` to return to normal. The shorter `/restricts` spelling works too. Testing ends on death, disconnect or loss of operator permissions.

Testing opens Force techniques at rank V, Sorcery, meditation and your own carrier. Power mana costs, power cooldowns and starship fares are waived. Watch pursuit, custody and customs trade restrictions pause. Restoring restrictions resumes outstanding warrants and custody. Your saved training, selection and criminal record remain separate from the override.

Use a test world. Normal play still changes the world, spends credits on purchases and advances quests. Story decisions, ownership checks and flight safety rules remain in effect.

Operators with permission level 2 can use `/forceall` or `/forceall on` for all nine Jedi and Sith techniques at rank V. Use **O** to equip them. `/forceall off` restores normal progression and your previous selection if it is available. This override leaves Sorcery locked until the Dathomir ritual. The same rule applies in Creative and with the skill tree disabled.

Star Wars Planets supplies the full desert when installed. Standalone Forge uses a small built-in data pack with a flat desert and the mod's existing town and palace generation. Dathomir and Moraband are dedicated story destinations reached from the book. Keep both client and server on protocol 67. Back up worlds before upgrading.

## Reproducing the checks

Use Java 17 and the Windows wrapper. Run `.\gradlew.bat -PinstinctTests runGameTestServer` in a fresh test world. The chronicle batch covers the opening, careers, training, the two oaths, the three threads, death, reload, replayed packets and the operator override. The architecture batch checks both approaches. For a client smoke test set `POP_STORY_PREVIEW` to `jedi` or `witch` and run `.\gradlew.bat -PinstinctTests runClient`. Each preview creates its own disposable Survival world and writes screenshots. Remove the environment variable before normal play. Use `.\gradlew.bat build` without test properties for distribution.

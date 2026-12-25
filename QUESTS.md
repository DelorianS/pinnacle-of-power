# Quests

Press **U** for the datapad, then choose **Quests** or press **2**. `/quests` opens the same menu. A gold diamond on the button means a reward is waiting.

Quests need no accepting. Every open quest watches what you already do, and progress made before this update counts where the save recorded it. Finish a quest, select it and choose **Claim Rewards**. The reward panel shows the [Galactic XP](CHRONICLE.md#galactic-levels) paid on that first claim.

| Control | Action |
| --- | --- |
| Q / E | Move between Active, Gear, Weapons, Abilities, Jedi, Hunter, Sith, World, Jobs and Done |
| ↑ / ↓ or click | Choose a quest |
| F | Navigate, cancel navigation, claim, collect or equip |
| Route progress bar | Click a segment to inspect that step |
| Open Story | Resume the conversation or book passage from a route tab |
| Quest Overview | Include locked and completed quests outside the route tabs |

Navigating pins a quest to the left of the screen with its progress. When its marker is in your world you also get a distance and an arrow. Straight up means dead ahead. In another world it names the planet to travel to.

## Choose a path

The three route tabs show the full journey. Gold marks a reward waiting for you. The route total includes every finished step, even if you have yet to claim it. The diamond follows the selected step. The numbered list shows what you can do now, what comes later and which choices closed another path. Clicking a tab never commits you to a career.

* **Jedi** — Go with Irin, forge a saber and earn your knighthood on Ilum. Investigate [The Stolen Chart](CHRONICLE.md#the-stolen-chart) before following the three red echoes on Moraband. Choose the distress call to keep your oath. Save Kamino to become a Republic Army General and unlock [one Venator](VENATOR.md). Finish the vigil on Ilum to command three as a Jedi Master. Win a three-wave orbital battle for fleet support. Join Sera in Story to begin [The Beacon of Hope](CHRONICLE.md#the-starlight-vault).
* **Bounty Hunter** — Slip away, sign the ledger and meet Gingar at the Mos Eisley cantina. The first new job pays an extra 350 credits. Three earn matched Westars. Then bring a live palace target back to Jabba. Jobs still tracks lifetime contracts separately.
* **Sith** — Follow Irin through knighthood, the stolen chart investigation and the three echoes. Choose the spirits' power at the Ashen Gate. Use Choke on a target, cast Crush twice, channel Lightning and defeat a saber duelist. The Sith oath unlocks [Providence fleet command](VENATOR.md#sith-fleet-command) and permanently closes Republic command. Take on Ryn in Story to begin [The Iron Crown](CHRONICLE.md#the-starlight-vault).

Hunters and smugglers can spend their skill points in [Field training](CHRONICLE.md#field-training) between jobs. Silent captures, long shots and matched transmissions add 50% Galactic XP at handover. They are optional for all journal objectives.

The Jedi and Sith routes share their opening steps and rewards. The tracker can guide you from one echo to the next, from the current lesson to the council, or from a bounty target back to its issuer. Freight guidance follows your manifest from packing through inspection to the receiving fixer. When you claim a pinned quest, navigation continues to the next open objective.

Jedi, Hunter and Sith tabs each have a distinct sound. Opening, selection, pinning, completion and claiming have separate cues. The final claim in a series plays a longer cadence. The files are synthesized by `tools/gen_quest_sounds.py`.

## The Prism Vigil

Open **`/quests wishes`** or choose **World → The Prism Vigil**. All careers can earn a **Prismatic Jedi Holocron** in addition to the usual quest rewards. The first two wishes require no combat.

1. **A Quiet Light** takes you to the Jedi Temple on Coruscant. From the skyport, go east to the hanging crystal. Stand on the southern star at **192, 85, 12**, face the crystal’s lower tip and hold Sneak for three seconds.
2. **Four Reflections** follows the east, north, west and south stars around the crystal. Pin the quest to find the next one. Look at the tip and hold Sneak for a second and a half at each star.
3. **The Crystal Guard** asks you to defeat twelve B1 or B2 battle droids. After you claim all three rewards you can repeat this patrol. Each new set of twelve pays another wish. The series bonus pays once.

Claim a reward, then use the prismatic holocron near the crystal. The south star gives a clear view. Choose your reward and hover over the rarities to preview their colors. Click the gold button or press Enter to spend one holocron. Escape closes the menu for free. Nearby players can watch the reveal.

| Reward | Worn appearance | Return to inventory |
| --- | --- | --- |
| Guard Mask | The ivory and gold faceplate of a Jedi Temple Guard follows your gaze. | `/wish remove mask` |
| Twin Sabers | Two projected blades ignite in sequence on a magnetic back harness. A jetpack or elytra hides the harness. | `/wish remove sabers` |
| Probe Droid | A hovering scout sweeps its photoreceptor from side to side beside your shoulder. | `/wish remove droid` |

| Rarity | Finish | Chance |
| --- | --- | ---: |
| Rare | Ilum | 55% |
| Epic | Umbara | 27% |
| Exalted | Felucia | 12% |
| Mythic | Dathomir | 5% |
| Celestial | High Republic | 1% |

Each cosmetic has a pattern from 000 to 999 and an independent wear float from 0.000000 to 0.999999. The pattern determines which facets catch the light. Higher wear exposes more dark metal. Factory New starts at 0, Minimal Wear at 0.07, Field-Tested at 0.15, Well-Worn at 0.38 and Battle-Scarred at 0.45. Wearing a piece never changes its float.

Right-click a reward to equip it. A second piece of the same kind swaps with the first. You can wear all three together over armor and a cloak. They have no combat or flight effects. Use **`/wish`** to see or remove worn cosmetics. If your inventory fills during a wish, free a slot to receive your item. Disconnecting keeps the original roll.

Existing crowns, wings and wisps become masks, twin sabers and probe droids respectively, including items already equipped. Each keeps its rarity, float and pattern.

## Dockwire

Open **HoloNet → Dockwire** on foot. The two **Scum and Villainy** contracts track your first dock job and your first freight delivery. **Echoes of the Force** follows three recordings across Ilum, Bespin and Kessel to a final transmission in the Coruscant underworld. See the [Dockwire guide](DOCKWIRE.md) for the crew, prices and clues.

## Weapons and field abilities

Try **First Posting** first. Claim the quest for Trail Boots, collect Dust Cutter in **/quests weapons**, then equip Breakaway in **/quests abilities**. Hit a fresh target with the blade, use Breakaway to get out of reach, then bring the Plastoid from your first Patrol to an anvil. Fitting it to the boots cuts Breakaway's recovery from 12 seconds to 10.8.

Select **View quest** for directions. Claiming the quest unlocks its rewards, even if you claimed it in an earlier version. Closed careers stay visible for comparison and don't count toward your unlock total. Each weapon's first copy is free. Leave one inventory slot open. **Reissue** shows a price and asks for a second press. Replacements have the original specifications.

Equip one field ability. The default key is **semicolon**. Pressing it with an empty slot opens Abilities. Change the binding under **Pinnacle of Power → Use field ability**. You can swap during recovery, but you still wait for the original cooldown. Death preserves your selection. These abilities work on foot alongside your existing powers.

| Quest | Named weapon | Field ability and base recovery |
| --- | --- | --- |
| First Posting | **Dust Cutter** deals 3 extra damage on a full-health foe | **Breakaway** grants Speed III and Jump Boost II for 4s. 12s |
| Under Fire | **Picket Line**, an E-11 that builds 3 less heat per shot | **Field Dressing** clears poison and heals 3 hearts. 24s |
| Matched Pair | **Dead Letter** gives Slow Falling for 5s when you cast with it in your main hand | **Ghost Walk** hides you for 6s. Crouch and empty your hand to restrain a live mark. 35s |
| A Steady Route | **False Bottom** adds 4 damage to a cold DL-44 shot | — |
| Shield Breaker | **Static Rod** slows foes for 2s | **Echo Sweep** reveals visible hostiles within 16 blocks for 8s and slows them for 3s. 15s |
| Storm over Kamino | **Rainkeeper** restores 3 mana on a lit strike, once per second | **Shelter** extinguishes your squad and grants fire resistance and Resistance II for 7s. 30s |
| No Masters | **Quietus** deals 4 extra damage with a lit blade against foes below 30% health | **Hollow Grasp** deals 4 magic damage to up to three visible foes within 6 blocks and heals a heart per hit. 26s |
| Prison Break | **Shift Change** banks a fully charged Aurora shot off one surface | **Second Wind** restores 30 mana and grants Regeneration II for 4s. 22s |
| The Last Mask | **Clan's Reckoning** adds 5 melee damage with no other hostile within 6 blocks | **Hold the Line** knocks back visible foes within 5 blocks and grants Resistance II for 6s. 32s |
| Spearhead | **Last Horizon** adds 6 damage against mobs beyond 18 blocks at full aim | **Rally Beacon** heals 3 hearts and grants Speed II and Resistance I for 8s. 45s |

Look for amber brackets when Echo Sweep reveals a target. Blue panels mark protection, gold chevrons mark a rally, and red trails flow from enemies hit by Hollow Grasp. On Minimal particles, field boundaries and enemy attack warnings remain visible.

Shelter and Rally Beacon include you, scoreboard allies and fellow campaign participants within 10 blocks. [Plating links](ARMOR.md#field-ability-links) trigger on successful casts.

With **Star Wars Expansion** installed, Dust Cutter uses a vibroblade, Dead Letter uses an EE-3 and Static Rod uses a MagnaGuard staff. Without it you get an iron sword, a DL-44 and a diamond sword. Clan's Reckoning uses the **SW Planets** Darksaber when available and a netherite sword otherwise. The named perks and quest requirements stay the same.

## Vanguard gear

Open **/quests gear** to see the six pieces you can earn. Hover over a piece to inspect its plates, enchantment and set bonuses. Select any step on the timeline to plan ahead. Press **F** to pin a destination or claim a finished step. Your first gear claim starts tracking the next open step if you have no other pin.

| Stage | Goal | Reward |
| --- | --- | --- |
| Scout | Forge your first saber, turn in your first career bounty or freight job, or bind the witch threads. In free play, pledge to a combat faction or forge a saber. | Trail Boots with Feather Falling II |
| Scout | Win a Patrol or harder operation. Fight from cover and regroup after the first post. | Rally Guards with Projectile Protection II |
| Veteran | Lure the Acklay into a pillar on Geonosis. Claim scales in /spoils and use three together. | Acklay Carapace with Protection II |
| Veteran | Win an Assault or Siege operation. | Breach Visor with Protection II |
| Mythic | Kneel at the three seals and the heart on Mandalore. Win the spirit duel. | Taung Spurs with Feather Falling IV |
| Mythic | Earn 90 points in one Siege. Recover the cipher and take all three posts before defeating both leaders. | Siege Crown with Protection IV and 600 credits |

**Build around your play style.** Scout and Veteran gear each count for one point. Mythic pieces count for two. A hostile kill grants Speed II for four seconds at two points, also heals one heart at three, and also grants two temporary absorption hearts at four if you have no shield. The effects share an eight-second cooldown. Spawner mobs and players give no bonus. Wear the Spurs and Crown together to free your chest and leg slots.

All pieces are Durasteel. Repair them with iron, or add different [plates](ARMOR.md) at an anvil. If a piece breaks or gets lost, **/vanguard** offers replacements for 350 credits or 900 for Mythic. Replacements have the original enchantment and plates. Custom upgrades stay on the old item.

Campaigns require Easy or higher. Older saves keep their recorded job, victory, scale and duel progress. Older campaign records combined all difficulties, so earn a fresh Assault or Siege result for the tier-specific steps. Gear progression is optional and leaves story choices intact.

## The Iron Hive

Open **World → Under the Carapace** to track the [Acklay hunt](GEONOSIS.md#the-acklay) on Geonosis. Claim your [boss spoils](RELICS.md) with `/spoils`. Your tracker counts scales in your inventory. Hold three in one stack and use them to permanently gain two armor points. Claim three Jedi Holocrons and 400 credits in the journal. All careers can earn this upgrade.

## The Night Shift

Fly to [Kessel](KESSEL.md) and track **World → Prison Break**. Follow the lamps down the pit and speak to the Wookiees. Disable both collar relays, then lead the miners up to the blue gate. Claim four Phrik and combine each with armor at an anvil for lightsaber and blaster resistance.

## The Last Taung

All three paths can fly to **Mandalore** in the Outer Rim. Open **World → Oaths in Iron** and select **Navigate**. From the landing strip, walk north toward the mask. Type `/mandalore` for your next step.

1. Hold Sneak for two uninterrupted seconds in the blue flame at each oath seal. Follow the memories west, east and north.
2. Kneel for three seconds on the central diamond at X 0, Z 0. Reviving Mandalore the Ultimate permanently unlocks the challenge for that character.
3. Stand on the heart seal. Sneak and right-click the glowing centre block with an empty main hand, click **[Challenge]** in chat or use `/mandalore duel`. The court hosts one solo duel at a time on Easy or harder. Leaving the court, boarding a vehicle, dying or disconnecting ends your attempt. Return to the seal for an immediate rematch.

Sidestep the spear and the two aimed shots. Circle the shield to hit the blue side. A frontal hit draws a riposte, while flanking opens a short window for 60% extra damage. Jump the spreading shockwave. Below half health, expect a cleave after each rush.

The first win unlocks four Jedi Holocrons and 750 credits in the journal. Rematches count toward your wins and pay the usual hostile bounty. They do not reset quest claims. Every victory also has a 6% chance to drop [Last Word](RELICS.md), a numbered pistol that can bank shots around cover.

## Rewards

Click **[Claim]** in the turquoise quest completion message to open the journal. Select **Claim Rewards** to collect your payout. A blue receipt in chat lists the holocrons, credits and standing you received. A gold medal marks a series bonus. Hover over a bounty payment to check your lifetime contract count.

Every quest pays at least one **Jedi Holocron**. Use one to study it and gain a skill point. Harder quests pay more, or add credits and faction reputation. Claiming every quest in a series pays a bonus. Holocrons that don't fit in your inventory drop at your feet.

| Series | Where | Order | Bonus |
| --- | --- | --- | ---: |
| Echoes of the Order | Ilum and Kamino | In order | 3 |
| The Stolen Chart | Coruscant, Geonosis and Ilum | In order | 2 |
| The Ashen Gate | Moraband | In order | 2 |
| Republic Command | Moraband, Ilum and orbit | In order | 3 |
| A Hunter’s Mark | Tatooine | In order | 3 |
| The Price of Power | Moraband and beyond | In order | 3 |
| The Living Force | Any world | Any | 2 |
| A Name in the Stars | The Core and Mid Rim | Any | 2 |
| Under Twin Suns | Tatooine | Any | 2 |
| The Iron Hive | Geonosis | Any | 2 |
| The Last Taung | Mandalore | In order | 3 |
| The Night Shift | Kessel | In order | 2 |
| The Guild Ledger | Tatooine | In order | 2 |
| The Quiet Trade | Naboo and Coruscant | In order | 2 |

Open [Story](CHRONICLE.md) from Player ID or use `/story` for the branching campaign. Use protocol 67 on the client and server. Star Wars Planets supplies Tatooine when installed. Standalone servers get a fallback desert with the same towns.

## Operators

`/quests complete <player> <quest>` finishes an open quest and leaves the reward to claim. `/quests reset <player>` clears the journal, including claims, so its rewards can be earned again. Neither command changes your actual story oath, Army commission or fleet size.

## Adding a quest

Add a constant to `Quest.java` and it appears in the menu. It pays one holocron unless you chain `.holocrons(n)`, `.credits(n)` or `.rep(faction, n)`.

- `state(need, reader)` reads something the save already knows, such as bounties completed. Progress never falls.
- `deed(Deed.X, need)` counts an event. Add the value to `Deed.java` and call `Quests.record(player, Deed.X)` where it happens.
- `reach(place, radius)` completes on arrival.

Saves use the constant names, so renaming one resets it. The connection protocol includes the quest count. Bump the version in `Network.java` for a reorder or replacement that leaves the count unchanged, because packets index quests by position.

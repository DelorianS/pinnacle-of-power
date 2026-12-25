# The Last Echo

A Jedi came to Yavin 4 in search of forbidden knowledge. The Sith Lord he became still holds the summit of the Hollow Eye.

## Reach the temple

Open the galaxy chart from your ship and select **Yavin 4** in the **Yavin System**. Choose **Surface** for the clearing at X 0, Z 69. For an orbital approach, descend over those coordinates. The red gas giant hangs above the northern horizon.

Land, dismount and follow the stone path north. Climb the broad south stair. A pair of blue flames circles the lodestone at **X 0, Y 100, Z 14**. Right-click it with an empty main hand to wake Exar Kun. You can also stand beside it and run `/yavin awaken`. Use `/yavin` for directions and open the **World** tab in `/quests` to track **The Last Echo**.

Fight on foot in Survival or Adventure on Easy or higher. Bring allies, armor and healing supplies. Everyone who wants the reward needs to land a hit and survive inside the summit circle.

## Read the duel

Aim for **Galactic level 40**. Each fighter’s damage scales with their own level from 5 to 40. Strong hits can deal more damage during a guard break or recovery.

Exar Kun has 720 health, 16 armor and 7 toughness. He cannot be damaged as he rises or changes phase. At two-thirds and one-third health, blue wisps gather at the center and draw him back to his binding. Each phase leaves a shorter opening.

| Cue | Response |
| --- | --- |
| Twin cuts | Face him with a lit saber and tap **Z** just before contact. A perfect parry interrupts the combo. If you retreat, stay out until both cuts pass. |
| Phantom lance | Sidestep the arrow lane or parry as his blade reaches you. |
| Temple storm | Leave the marked circles. The storm grows from one target to three, then five. From phase two, prepare for a sweep or dash immediately afterward. |
| Soul drain | Get inside the blue eye or clear the outer ring. Each hit heals him for 14 in phase two and 18 in phase three. In the final phase, expect a melee follow-up. |
| Guard down | Spend your strongest attacks here. He takes 55% more incoming damage before armor. |

Attack from the flank while he commits his staff, or counter when the bar says **Guard down**. During a storm or soul drain, his blade is open. Dodge the ground effect even if your saber is raised.

On your first victory, earn **The Last Echo**, an ice-blue double-bladed Dominion Vesper, 2,500 credits, a Galactic XP award starting at 500, and the **Silence on the Summit** advancement. Claim the two journal entries and the series bonus for seven holocrons.

An empty arena resets after five seconds. Following a victory the temple needs one minute to recharge. Subsequent victories pay 600 credits and 125 Galactic XP per eligible fighter. Normal bounties and level bonuses are separate.

## Development

The game uses the same terrain columns for the flight mesh and the jungle. Rebuild the temple with `python tools/yavin.py`, the sky with `python tools/gen_yavin_sky.py`, and the spirit and clips with `python tools/gen_exar_kun.py`. Review regenerated assets before committing. The attack beats in `ExarKun.Move` and the contact frames in `ExarKun` also drive the floor markings and renderer.

The two appended quests change the journal packet length. Clients and servers must both use protocol 75.

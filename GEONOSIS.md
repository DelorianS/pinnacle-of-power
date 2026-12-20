# Geonosis field guide

Choose **Geonosis** in the Outer Rim on the ship's galaxy map. A direct jump lands you over the port pad south of the Petranaki arena, facing north. Descending from Geonosis orbit keeps your horizontal coordinates.

| Destination | X | Y | Z | What to look for |
| --- | ---: | ---: | ---: | --- |
| Port pad | 0 | 73 | 152 | A round pad ringed by mud-brick walls and lanterns. A paved road leads north into a gorge. |
| Arena gate | 0 | 73 | 74 | The gorge narrows to a ribbed stone portal. The lamp-lit tunnel runs under the southern stands. |
| Arena floor | 0 | 73 | 0 | An oval of red sand with three execution pillars on the centre line, at x -9, 0 and 9. |
| Royal box | 0 | 92 | -31 | The tower in the northern stands has a loggia with thrones. |

## Finding your way around the arena

- **Floor:** The great gates on the east and west sides sit under ribbed hoods. Twelve smaller barred gates ring the podium wall, and the south gate leads back to the tunnel.
- **Stands:** Side passages branch off the tunnel. Stairs at x 9 to 11 climb north to the promenade at y 91. From the promenade you can reach both tiers, the lamp pylons and the arcade under the rock lip.
- **Massif:** The whole bowl is cut into a mesa with banded cliffs, gullies and spires up to 72 blocks above the floor.

## The Acklay

Enter the sand on foot in Survival or Adventure, on Easy or above. The Acklay appears away from the first challenger. Everyone on the floor shares one fight and can read the attack on the boss bar. The crest shows the Acklay’s remaining health. The pale trail shows recent damage. The center notch marks half health. Watch for red **Frenzy** and blue **Exposed** phases, with the current move and counter below the bar. You can watch safely from the stands. Shots fired from there cannot hurt the boss.

| Tell | Counter |
| --- | --- |
| A short rattle and a gold fan | Run behind the raised scythes or back out of the fan before they sweep. |
| A low rattle and a lane of chevrons | Get between the Acklay and an execution pillar. As soon as the lane appears, move sideways. A crash stuns it for 3¼ seconds and it takes 75% more damage. |
| Both claws rise and a pale ring contracts | Jump as the **outgoing** red shockwave reaches you. Solid cover also blocks it. |
| A second roar and a red health bar | At half health the Acklay opens with a sandquake, moves faster, recovers sooner and hits harder. |

With mob loot enabled the player who lands the killing blow receives **3–5 Acklay Scales**. Open [boss spoils](RELICS.md) with `/spoils` to collect them. Hold at least three together and use them to unlock **Chitin Guard**. It adds two permanent armor points, survives death and completes **Under the Carapace** under **World → The Iron Hive** in your journal. After that, using a single scale purges poison and slowness, repels nearby hostiles and grants Resistance I for 15 seconds with a 30-second cooldown.

After a kill the next hunt opens in five minutes of server time, even if the arena unloads. Leaving the floor empty for 15 seconds ends an unfinished fight without loot. The boss and its attacks never alter the arena blocks.

## The badlands

Away from the arena, new chunks generate:

- sheer mesas and buttes in red, orange, ochre and grey bands, darkened in vertical streaks by desert varnish
- steep-walled gorges and craters
- termite-mound spires and hoodoo needle fields
- boulder scatter
- smoking droid-foundry stacks

The ground is red sand, rock pavement and orange hardpan, with dead bushes scattered across it. Dust blows on the wind.

B1 battle droids spawn in the dark on Geonosis, as they do on the other droid worlds.

## Worlds and saves

Use protocol 52 on both client and server. Geonosis is a new dimension, `pinnacleofpower:geonosis`, so existing worlds get it with no changes to explored chunks. The arena always generates at the origin from `data/pinnacleofpower/geonosis_arena.plan.gz`.

To change the arena, edit `tools/gen_geonosis.py`, then run these from `tools/`:

- `python gen_geonosis.py preview` renders the arena to `build/buildkit/petranaki_arena`.
- `python gen_geonosis.py bake` rewrites the plan file.
- `python gen_geonosis.py globe` redraws the planet texture and the orbit sky.

`.\gradlew.bat -PbuildkitTests "-Psurvey=pinnacleofpower:geonosis:x0:z0:x1:z1:name" runGameTestServer` generates a region of real terrain in a throwaway world under `build/buildkitSurveyWorld`. It exports the region to `build/buildkitSurvey/name.nbt`, which `python -m buildkit render` can draw.

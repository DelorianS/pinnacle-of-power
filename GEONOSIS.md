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

Geonosis is a new dimension, `pinnacleofpower:geonosis`, so existing worlds get it with no changes to explored chunks. The arena always generates at the origin from `data/pinnacleofpower/geonosis_arena.plan.gz`.

To change the arena, edit `tools/gen_geonosis.py`, then run these from `tools/`:

- `python gen_geonosis.py preview` renders the arena to `build/buildkit/petranaki_arena`.
- `python gen_geonosis.py bake` rewrites the plan file.
- `python gen_geonosis.py globe` redraws the planet texture and the orbit sky.

`.\gradlew.bat -PbuildkitTests "-Psurvey=pinnacleofpower:geonosis:x0:z0:x1:z1:name" runGameTestServer` generates a region of real terrain in a throwaway world under `build/buildkitSurveyWorld`. It exports the region to `build/buildkitSurvey/name.nbt`, which `python -m buildkit render` can draw.

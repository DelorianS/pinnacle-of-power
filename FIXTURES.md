# Fine-tuning a build in Minecraft

Use a creative test world with commands enabled, or operator level 2 on a test server. Previews place real blocks and stay in that world. A flat, open area is easiest. Face north and fly a few blocks off the ground.

## Start with a copy

Run `/fixture preview cantina`. The copy appears three blocks north of you at your feet's height. If anything is in the way, move and try again. The command selects the exact bounds automatically.

| Preview | What it contains |
| --- | --- |
| `/fixture preview cantina` | Mos Eisley bar, sign, dome, bandstand and booths |
| `/fixture preview desert_court` | Palace including the space below the floor |
| `/fixture preview starport` | Eight bays and the capital strip |
| `/fixture preview docked_venator` | Ship exterior, retractable stairs and landing gear |

The previews show the architecture. NPCs, destinations and travel triggers are tied to their real locations. Leave enough loaded terrain north of you for the entire structure. For the largest previews use at least 12 chunks of view distance on both server and client.

## Save a version

1. Edit with ordinary Minecraft blocks or your preferred building tools. Check `/fixture bounds` for the inclusive corners and dimensions. Changes beyond those corners need a larger selection.
2. Run `/fixture save cantina_v1`. The chat message gives the file location. Existing names are protected. Use `cantina_v2` for the next revision.
3. Move to another clear area and run `/fixture open cantina_v1` to compare your version. Tab completion lists saved drafts in this world.

Drafts are in `<world>/generated/pinnacleofpower/structures/drafts/`. On multiplayer the files live on the server. Send the selected `.nbt` file with the fixture name and a note about any entrances or special spots you moved. Saving a draft leaves generation unchanged. Remove private items and messages before sharing. Containers and signs carry block data. Entities are excluded.

## Capture any other structure

Aim at one corner block and run `/fixture first`, then aim at the diagonally opposite corner and run `/fixture second`. Include the bottom of the floor and the highest roof ornament. Either command accepts coordinates, including relative ones such as `/fixture first ~ ~-1 ~`. Use `/fixture save bridge_v1` and open the draft in clear space to edit a copy. This works with procedurally generated structures too. For a large city, select individual buildings. Both horizontal sides must be at most 512 blocks, with no more than 1,200,000 blocks of total selection volume, including air.

## Mos Eisley reference points

The cantina centre is at X −2064, Z 1057 in new Mos Eisley chunks. Existing chunks keep their buildings. To preserve its placement, keep the preview's 25 × 14 × 28 selection. Measured from the minimum corner, Gingar stands at (18, 1, 14), the jukebox sits at (3, 2, 16) and the band stands at (4, 2, 14), (4, 2, 12), (3, 2, 15), (3, 2, 13) and (3, 2, 11). Moving these is fine if you flag them for integration.

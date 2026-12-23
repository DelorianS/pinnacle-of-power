# Nano droids and protected sites

Equip a Nano Droid in the offhand and carry the building materials in ordinary inventory slots. Removing the droid stops work. One controller deploys two small welders. They work from the bottom up and return automatically when the job ends.

## Crafting

| Left | Middle | Right |
|---|---|---|
| Empty | Durasteel | Empty |
| Redstone dust | Ender pearl | Redstone dust |
| Copper ingot | Gold ingot | Copper ingot |

## Building

- **/nano** shows access, site status and prepaid credit.
- **/nano fill ~2 ~ ~2 ~6 ~1 ~2** builds a five-wide, two-high wall using the block in your main hand. Ten stone bricks cost one credit. Move the coordinates to suit your site.
- **/nano cancel** stops the job. Completed blocks stay in place.
- With Axiom 6.2.0 for 1.20.1 and Connector, use builder tools that send single-block or block-buffer placements. The mod intercepts these requests on the server. Axiom must already be enabled on that server and allow the relevant build permission. Carrying the controller does not grant operator status or access to creative inventory. Use the fill command without Axiom.

Use one job at a time, up to 512 blocks in loaded chunks within 48 blocks of you. Stay near the construction. Only empty, unoccupied space is eligible. Destructive edits, clearing air, replacing existing blocks, pasting block entities and editing biomes are unsupported. A blueprint with unsupported entries will be refused. Build outside finished Coruscant apartment buildings. Ordinary apartment deed rules still apply to hand building.

## Costs

Each placement consumes **one matching plain block** from your inventory. Named items and items with custom data do not count. Only the listed building materials are accepted. Ores, storage blocks, machines, containers, explosives and spawners are excluded.

| Credits each | Materials |
|---|---|
| 0.05 | Stone, cobblestone, cobbled deepslate |
| 0.10 | Stone bricks, bricks, mud bricks, sandstone, smooth sandstone, deepslate bricks, polished andesite, polished diorite, polished granite, polished blackstone bricks, plain or dyed terracotta, concrete |
| 0.20 | Glass and stained glass |

The credit wallet stores whole credits. A droid draws one credit when needed and keeps the remainder on your player for future placements, even across jobs. There is no fee for a refused or unbuilt block. Mining a finished block follows normal drops and never returns the construction fee.

## Protected sites

Protection covers all heights except where indicated. It blocks direct breaking, placement, tool edits, bucket actions, piston movement and explosion damage to blocks. It applies in creative too. NPC interactions and ordinary travel remain available.

- Overworld spawn has a 24-block radius.
- Each of the eight planetary markets has a 48-block radius around its landing site.
- Kamino and Ilum have 64-block central reserves. Geonosis and Naboo have 80-block central reserves. The Coruscant portal has a 32-block reserve.
- The [Republic Prison](PLANET_LIFE.md#republic-prison) has a 60-block reserve around X 96, Z 768 from Y 81 upward in chunks generated with its foundation. The lower streets stay open.
- Tatooine uses its existing town boundaries in addition to the port radius.

The server enforces these rules through Forge events and the two Axiom placement handlers. Administrative world commands and mods that directly replace world data without firing events are outside this protection.

# Outland Arsenal

Use the original Star Wars Expansion 4.3.0 items with Epic Fight 20.15.2 on Minecraft Forge 1.20.1. Equip a weapon and enter Epic Fight battle mode. Existing items keep their durability, enchantments, recipes and use actions.

| Item | Epic Fight moves | Handling |
| --- | --- | --- |
| Vibroblade | Dagger | Fast cuts. Pair two for the dual dagger combo. |
| Stun Baton | Sword | Short blue arcs and the expansion’s on-hit Slowness and Nausea. |
| Vibro-Axe | Axe | Heavy armor penetration with a short amber edge trail. |
| Force Pike | Spear | Leave the other hand empty for two-handed sweeps or equip a shield for one-handed thrusts. |
| Magnaguard Staff | Longsword | Two-handed combinations. The violet trail marks the striking end. |
| Gaderffii Stick | Greatsword | Slow swings with the most impact and the widest crowd control of the six. |

The thermal detonator has a new model. Use it as usual to throw it. The expansion still controls the projectile and blast. Shields, tools, blasters and lightsabers keep their existing behavior.

## Installation

Choose one version and use it on both client and server.

* **Pinnacle of Power with Outland built in** loads the models with Star Wars Expansion. The combat data loads when Epic Fight is also installed.
* **Older Pinnacle of Power installations** can use `outland-arsenal-1.0.0.jar` in the mods folder alongside both required mods. Remove that add-on when upgrading to the integrated version.

## Rebuild

Run `python tools/gen_outland.py` with NumPy and Pillow to regenerate the models, material atlas, LabPBR maps, trails and capabilities. Run `./gradlew -p tools/outland build` to build the standalone add-on from those files. The Forge build includes the integrated version. Neither output bundles the other mods.

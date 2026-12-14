# Lightsabers

Find all three in the **Combat** creative tab, or pick up a netherite ingot to unlock the recipes. Equip a saber to ignite it. Switch to Epic Fight's battle mode and use third person to see the full stances and trails. Your selected power stays available. **B** is the alternate cast key.

| Loadout | Fighting style | Epic Fight innate skill |
| --- | --- | --- |
| Solstice | Five quick cuts with a cyan dueling blade | Rushing Tempo |
| Solstice in both hands | Five alternating cuts with a spinning finish | Dancing Edge |
| Cinderwake | Five heavy two-handed swings with a vented crossguard | Steel Whirlwind |
| Vesper | Six thrusts and sweeps with a violet and pink twinblade | Grasping Spire |

Use Epic Fight's normal attack, sprint attack, aerial attack and innate skill controls. Land the last hit of a ground combo to send rings across the ground and recover 12% of maximum stamina per target. Cinderwake also kicks up a wave of debris.

Equip a compatible guard skill to block. A timed parry with a parry skill produces a brighter ring of sparks, a higher clash tone and a 15% stamina refund. The sabers use Epic Fight's own guard checks.

### Projectile returns

Equip Epic Fight’s **Parrying** skill and raise guard just before a shot hits from the front. All four loadouts can send arrows (including tipped and spectral), fireballs, wither skulls, thrown potions, snowballs and llama spit back toward a living shooter. A white flash, twin streams in your crystal colors and a descending ricochet mark a return. Time a fresh parry for the next shot. Holding guard does not keep reflecting shots.

Ownerless shots, allied shooters and tridents are excluded. Silver Instinct’s automatic arrow dodge takes priority while active.

## First-person controls

**J** opens the saber workshop while holding a saber. Pick a crystal, hilt finish, blade effect and grip. When wielding two sabers, click the hand selector to switch between them. **Apply** saves both designs on their items. **Reset** restores the current hand's defaults. **Cancel** or Escape discards the preview. The world keeps running while you customize.

**H** tosses and spins the blades in first person. The gauntlets catch them as the light rings collapse. Attacking or blocking takes priority over the flourish. Choose **Floating** under First-person grip to hide the gauntlets. Rebind either key under Controls → Pinnacle of Power.

The grip affects the first-person pose. Crystal, finish and blade effects also show up on the item in third person. These settings are cosmetic. Epic Fight still controls damage, reach and hit timing. Without Epic Fight, the sabers use normal sword attacks.

## Crafting

Read each pattern as a crafting table viewed from above. A dot marks an empty slot.

```text
Solstice     Cinderwake     Vesper
. . D        . B .          I P .
. A G        C A C          E A E
N I .        I N I          . N P
```

- **A** amethyst shard, **I** iron ingot, **N** netherite ingot
- **D** diamond, **G** gold ingot
- **B** blaze rod, **C** copper ingot
- **P** ender pearl, **E** echo shard

## Development

Use Java 17 and Epic Fight 20.15.2 for Forge 1.20.1. Run `.\gradlew.bat -PinstinctTests runGameTestServer` to check the four weapon loadouts and Silver Instinct. Run `.\gradlew.bat build` separately for a release JAR without test fixtures. Use the same Pinnacle of Power version on the client and server.

The generated assets are included. To regenerate the nineteen mono Vorbis sounds and three trail masks, run `python tools/gen_saber_assets.py` with NumPy, SoundFile and Pillow installed.

# Lightsabers

Find all three in the **Combat** creative tab, or pick up a netherite ingot to unlock the recipes. Equip a saber to ignite it. Switch to Epic Fight's battle mode and use third person to see the full stances and trails. Your selected power stays available. **B** is the alternate cast key.

| Loadout | Fighting style | Epic Fight innate skill |
| --- | --- | --- |
| Solstice | Three quick cuts with a cyan dueling blade | Rushing Tempo |
| Solstice in both hands | High and low guards with alternating cuts | Dancing Edge |
| Cinderwake | Heavy two-handed swings with a vented crossguard | Steel Whirlwind |
| Vesper | Four thrusts and sweeps with a violet and pink twinblade | Grasping Spire |

Use Epic Fight's normal attack, sprint attack, aerial attack and innate skill controls. Land the last hit of a ground combo to send rings across the ground and recover 12% of maximum stamina per target. Cinderwake also kicks up a wave of debris.

Equip a compatible guard skill to block. A timed parry with a parry skill produces a brighter ring of sparks, a higher clash tone and a 15% stamina refund. The sabers use Epic Fight's own guard checks.

The custom first-person view keeps the blade visible at rest. Without Epic Fight you can still craft, equip and swing the sabers as swords.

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

The generated assets are included. To regenerate the eight mono Vorbis sounds and three trail masks, run `python tools/gen_saber_assets.py` with NumPy, SoundFile and Pillow installed.

# Silver Instinct

Use **V** or **C** to cycle to Silver Instinct. From Gravity Slam, press **C** once.
With Epic Fight installed, **B** casts the selected power without toggling combat mode.
The original **R** binding still works. Rebind either under Controls → Pinnacle of Power.

## Combat

- Spend 55 Resolve for 16 seconds of Silver Instinct. The 32-second cooldown starts on cast.
- Move 32% faster and gain 45% attack speed. Melee hits deal 1.375 times their usual damage plus 3 at default settings.
- Let enemies attack. You evade incoming combat hits and slip sideways when the ground is clear. Crouch to stay in place. Falls, lava and other environmental hazards still hurt.
- A visible attacker within 28 blocks takes a 12-damage counter. A volley within six ticks produces one counter. With Epic Fight, activating restores full stamina. Each dodge or qualifying melee hit restores 22%.
- Fill the four diamonds with evades and landed melee hits. When **Requiem · Strike now** appears, land another melee hit. Four rapid echoes deal 2.5 damage each, followed by a 22.5-damage finishing blow and a seven-block shockwave that deals 16 to nearby hostiles. You can charge it again while the form lasts.

The upper line counts down the form. The blue bar beside the diamonds shows Resolve. Switching powers keeps the form active. Death, dimension changes and logout end it.

## Development

Use Java 17. Run `gradlew.bat -PinstinctTests runGameTestServer` for the Forge combat test with Epic Fight. Run `gradlew.bat build` separately to create the release JAR without the test fixtures.

The seven original mono Vorbis cues are included. To regenerate them, run `python tools/gen_instinct_sounds.py` with NumPy and SoundFile installed.

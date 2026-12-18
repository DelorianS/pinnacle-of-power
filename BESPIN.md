# Bespin and Cloud City

Choose **Bespin** in the starship galaxy map under the Outer Rim. **Surface** brings the ship in over the south landing platform facing north. **Orbit** takes you above the planet. Descend to Y 48 to enter the atmosphere or climb to Y 480 to leave it. Keep your ship over the city when landing. Open sky surrounds the platforms.

For a quick visit with commands enabled, use the following command on foot.

```mcfunction
/execute in pinnacleofpower:bespin run tp @s 0.5 224 568.5 180 0
```

## Walking tour

| Destination | X | Y | Z | What to look for |
| --- | ---: | ---: | ---: | --- |
| South landing platform | 0 | 224 | 568 | Follow the white bridge north through the illuminated gateway. |
| Sunset Gallery | 0 | 224 | 500 | Turn east or west for the window seats and a walk around the entire rim. |
| South Concourse | 0 | 224 | 442 | Walk around the illuminated centerpiece and continue north. |
| Plaza of Light | 0 | 224 | 36 | Look up at the radial skylight and the white sculpture beneath it. |
| Intake lift | 8 | 224 | 31 | Use the glowing floor pad to descend to the Tibanna intake at Y 193. |
| East tower | 84 | 224 | 28 | Ride the center lift up to the lounge overlooking the plaza. |
| Ivory Archives | 440 | 224 | 0 | Reading alcoves and paired book stacks line the hall. |
| West Gardens | -442 | 224 | 0 | Walk under the flowering canopy. |
| Tibanna Exchange | 0 | 224 | -398 | Explore the four copper trading counters. |

Right-click a glowing transit pad to go up. Sneak and right-click with an empty hand to go down. Each lift cycles through its stops. The four cardinal avenues meet at the Plaza of Light, and the four landing platforms are connected by the rim promenade.

The dimension uses a fixed late-afternoon sky. The city generates a chunk at a time, with optional Distant Horizons support for wider views. The orbital globe and drifting cloud textures can be regenerated with `python tools/gen_bespin.py` using NumPy and Pillow.

## Interior details and developer tour

Find the Cloud City Shell Chair, Cloud City Tea Table and Cloud City Opal Pendant under Functional Blocks. The observation lounge at the top of the east tower has all three. To get there in one hop, sneak and right-click the lobby pad with an empty hand.

For a fresh Creative tour from the Plaza of Light, run the following in PowerShell with Java 17. The opt-in helper is excluded from the release JAR. It captures the arrival in `run/screenshots/bespin-arrival.png` and leaves the game open.

```powershell
$env:POP_BESPIN_PREVIEW = '1'
.\gradlew.bat -PinstinctTests runClient
```

Run `python tools/gen_bespin_fittings.py` to regenerate the three block models, textures, blockstates, item models and drops.

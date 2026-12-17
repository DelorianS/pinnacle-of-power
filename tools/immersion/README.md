# Vale

Personal Overworld shader edits for [Complementary Reimagined](https://www.complementary.dev/) r5.10.1 by EminGT. The original pack and its textures are supplied locally. This tool runs independently of the Forge mod.

## Build

From the repository root, run the following with Python 3.10 or newer.

```powershell
$packs = 'D:\Modrinth\profiles\Swass\shaderpacks'
python tools\immersion\build.py "$packs\ComplementaryReimagined_r5.10.1.zip" build\Vale_r5.10.1.zip
```

The builder checks the source ZIP hash and each insertion point before writing the output. Keep the original ZIP and its settings. Install the new ZIP alongside it. To carry over the same performance options, copy the original `.zip.txt` once to `Vale_r5.10.1.zip.txt` beside the new ZIP.

## Tune

Select Vale in Oculus and open **Shader Pack Settings → Immersion**. The master switch preserves the individual controls. All eight effects start enabled.

- **Sun & Shade** and **High Wisps** affect daylight and sunset. Wisps are independent of the main clouds.
- **Valley Mist** responds to terrain depth, altitude, weather and time of day. Lower its density to see distant terrain more clearly.
- **Wind Gusts** follow the existing leaf and foliage waving switches. **Rain Ripples** disturb nearby water reflections where there is rain and strong skylight.
- **Fireflies** appear on clear nights in outdoor areas in biomes that receive rain. **Starlight** uses the existing star amount. **Shooting Stars** cross a random part of the sky at the selected interval.

For a quick comparison, stand by a lake with grass and trees in a test world. Check clear sunrise, midday rain and a clear night. Look across the water for mist, downward for rings and up for meteors. Toggle the master switch without changing the performance profile. Try disabling mist and fireflies first if frame time increases.

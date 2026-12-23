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

Select Vale in Oculus and open **Shader Pack Settings → Immersion**. The master switch preserves the individual controls. All nine effects start enabled. Local Colored Light needs the optional client add-on below.

- **Sun & Shade** and **High Wisps** affect daylight and sunset. Wisps are independent of the main clouds.
- **Valley Mist** responds to terrain depth, altitude, weather and time of day. Lower its density to see distant terrain more clearly.
- **Wind Gusts** follow the existing leaf and foliage waving switches. **Rain Ripples** disturb nearby water reflections where there is rain and strong skylight.
- **Fireflies** appear on clear nights in outdoor areas in biomes that receive rain. **Starlight** uses the existing star amount. **Shooting Stars** cross a random part of the sky at the selected interval.

For a quick comparison, stand by a lake with grass and trees in a test world. Check clear sunrise, midday rain and a clear night. Look across the water for mist, downward for rings and up for meteors. Toggle the master switch without changing the performance profile. Try disabling mist and fireflies first if frame time increases.

## Vale Neon and Coruscant

Build Vale as above using `Vale-Neon.zip` for the output. For the lightweight
preset, place a copy of [Flight's settings](presets/Vale-Flight.zip.txt)
beside it as `Vale-Neon.zip.txt`. To build the companion with Java 17, run
`.\gradlew.bat -p tools\immersion\bridge build` from the repository root.
This also tests color mixing, walls, corners and removal of stale light.
Copy `tools/immersion/bridge/build/libs/vale-light.jar` to the client's
`mods` folder. Select Vale Neon in Oculus and use **Immersion → Local Colored
Light** and **Color Strength** to tune the effect.

The client samples a 48 × 32 × 48 region of already loaded blocks. Nearby
signs, windows, lamps, fire and several other emitters spread color through
open cells for up to seven steps. Opaque cells block propagation. Partial
blocks use their occlusion flag. The shader filters the grid at the surface
and keeps the game's lightmap for brightness. Color fades near the edge of
the grid. This approximation uses no compute shaders or ray tracing and
leaves server light levels and spawning unchanged. The grid refreshes every
six ticks or after four blocks of movement and skips unchanged uploads.
Selecting a shader without the volume sampler stops further scans.

The sign models ship with the main mod. Existing cyan, pink and orange signs
pick one of three designs per color using Minecraft's position seed. Run
`python tools/gen_neon.py` with Pillow and NumPy to regenerate the models,
textures and LabPBR maps. Check them with `python tools/gen_metal_pbr.py --check`.
For a night check, visit Coruscant's market around X 98, Y 85 and Z ±39.
Look toward the stalls on the east side and compare the light on the metal
counter with Local Colored Light on and off.

## Lightsaber materials in Integrated PBR

Build the ZIP above with the name `Vale-Alloy.zip` and place it alongside
[presets/Vale-Alloy.zip.txt](presets/Vale-Alloy.zip.txt) in the profile's
`shaderpacks` folder. Select **Vale-Alloy** in Oculus. It uses Dusk's quality
settings and Integrated PBR+. Flight uses Basic materials and skips the effect.

The hand and entity shaders read the hilt's LabPBR normal and specular maps
directly from the mod through Iris or Oculus. The mapped normal replaces
generated surface detail on the hilt, even if Generated Normals is enabled.
The material strips control polished metal, matte wraps and glowing inserts.
Other textures keep Vale's usual lighting. No global LabPBR switch is needed.

Use a mod build containing `textures/fx/hilt_n.png` and `hilt_s.png` such as
1.3.0. Older builds without these maps keep their original shading. Check a
Phrik Mirror saber in daylight in first person and on an armor stand. The
workshop preview uses separate GUI lighting.

## Flight and Dusk presets

With Minecraft closed, make two copies of the Vale r5.10.1 ZIP in the profile's
`shaderpacks` folder. Name them `Vale-Flight.zip` and `Vale-Dusk.zip`. Copy the
two [settings files](presets/) into that same folder, keeping the full
`.zip.txt` extension. Select either copy in Oculus. Each copy has independent
settings, so switching back to the original Vale restores its previous look.

Both presets keep Vale's atmospheric effects, Reimagined clouds, night nebulae,
water reflections and 64-block terrain shadows. They reduce bloom to 0.10 and
skip the extra FXAA pass.

| Setting | Flight | Dusk |
| --- | --- | --- |
| Materials | Basic | Integrated PBR+ |
| Terrain shadows | Very low | Low |
| Light shafts | Off | Low |
| Block reflections | Off | Low |

Start with Flight for travel. Dusk adds depth to sunset lighting and reflective
surfaces. For maximum frame rate, turn shaders off in Oculus.

### Naboo benchmark

A local Forge 1.20.1 test used an Apple A18 Pro, Oculus, Embeddium and Pinnacle
of Power 0.37.5. The camera was stationary in Theed at (22, 139, 102), yaw 165°,
pitch 17°, time 10900. Render and simulation distances were six chunks.
The 1920 × 1200 run used a 260 FPS cap with VSync off and sampled ten seconds
per setting after ten seconds of warmup. The Distant Horizons renderer had
stopped after a generic object error in this run.

| Setting | Approx. FPS | Median frame time | 95th percentile |
| --- | ---: | ---: | ---: |
| Saved Vale with generated normals and coated textures | 36 | 28.0 ms | 41.7 ms |
| Flight | 46 | 19.7 ms | 35.6 ms |
| Dusk | 39 | 24.3 ms | 41.4 ms |
| Shaders off | 123 | 7.5 ms | 15.7 ms |

These short samples compare presets at one viewpoint. They exclude the
repository's separate planet shader optimization. Flight through new chunks,
combat, weather and fullscreen resolution can change the results.

### Distant Horizons on this Mac

With Distant Horizons 3.4.1, the client reported a null
`IDhApiGenericObjectShaderProgram` in `GlGenericObjectRenderer.preRender`.
For this specific error, close the game, back up `config/DistantHorizons.toml`
and set `enableGenericRendering = false` under
`[client.advanced.graphics.genericRendering]`. This skips distant objects such
as beacon beams and DH clouds. The terrain renderer stays enabled. Restore the
backup to undo the workaround.

In a separate 2304 × 1400 run with that workaround and a 96-chunk distant
terrain radius, Flight averaged about 27 FPS on both passes. The saved Vale
settings averaged 23 FPS between those passes. The error did not recur.

With the same workaround and a 32-chunk distant terrain radius, an 800 × 500
window on the Retina display produced a 1600 × 1000 framebuffer. Flight
averaged 49.6 and 49.0 FPS, with Dusk at 42.1 FPS between passes. The profile
keeps its normal 60 FPS cap outside the benchmark.

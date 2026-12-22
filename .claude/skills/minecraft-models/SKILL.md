# Designing 3D Models, Textures & Character and Gameplay Animation

Use this guide whenever creating or revising Minecraft JSON item/block models, GeckoLib `.geo.json` entity rigs, mob textures, or player, weapon, creature, vehicle and procedural animations in **Pinnacle of Power**.

## 1. Always Preview Before Shipping (`tools/modelkit`)

Never ship a 3D model or texture nobody has visually inspected:

```powershell
# 4-angle textured contact sheet (3/4 Hero, Side Profile, Front, 3/4 Rear) + structural checks
python tools/modelkit/render_model.py src/main/resources/assets/pinnacleofpower/models/item/<name>.json -o preview.png

# GeckoLib filmstrip example using the full animation key
python tools/modelkit/render_model.py src/main/resources/assets/pinnacleofpower/geo/entity/droideka.geo.json --texture src/main/resources/assets/pinnacleofpower/textures/entity/droideka.png --anim src/main/resources/assets/pinnacleofpower/animations/entity/droideka.animation.json --clip animation.droideka.deployed --frames 9 -o strip.png
```

Open the rendered PNG in an image viewer and fix any of the following issues.
- Floating / disconnected parts (`[WARN] Model has N disconnected bounding-box groups`)
- Degenerate cubes or out-of-range UVs
- Flat silhouettes or washed-out contrast

## 2. Avoiding Flat Textures

- Do **not** use tiny 16×16 flat solid-color swatches for multi-part 3D weapons or creatures.
- Use **256×256 procedural material atlases** (64×64 per tile, e.g. `tools/gen_arsenal.py`) or dedicated per-part UV islands on `64×64` / `128×128` entity textures with:
  - Directional brushed metal grain, beveled edge highlights/creases, rivets, panel seams, and subtle edge wear
  - Distinct material contrast (matte knurled polymer or grained wood vs. brushed steel vs. multi-coated optic glass vs. emissive cores)
  - Companion **LabPBR 1.3** maps (`<name>_s.png` smoothness/F0 metallic + `<name>_n.png` micro-bevel normal & AO)

## 3. Procedural Mob Animation Patterns

- **Vanilla / `ModelPart` rigs**: Drive `setupAnim` from velocity, `ageInTicks` breathing, 2-bone limb IK, head tracking, and spring-damped secondary motion (see `CitizenModel.java`, `CloneCrewRenderer.java`, `ChokePose.java`).
- **GeckoLib hybrid rigs**: Define clean hierarchical bone pivots (`root -> pelvis -> torso -> head`, `shoulder -> upper_arm -> forearm`, `hip -> thigh -> shin`) in `.geo.json`, pair with `.animation.json` clips, and layer procedural aim/recoil/lean in `setCustomAnimations(...)`.
- **Epic Fight patched entities**: Layer IK/joint overrides cleanly via `EpicWeaponPose.apply(...)` and `GripSolver.arm(...)` without breaking melee action layers.

## 4. Plan the motion before posing

1. Identify the source of truth for each beat. Record the input, authoritative server tick, visible contact, recovery and earliest cancel or repeat. At 20 ticks per second a two-tick wall jump cooldown is 100 ms. A new kick can interrupt the previous flip. Test that transition directly.
2. Sketch the silhouette at rest, anticipation, contact, follow-through and recovery. View it from the gameplay camera. A player should read the direction and weight of the action with particles and trails disabled.
3. Move the center of mass over the supporting foot. Lead a strike with the hips and let the shoulders, elbow and weapon follow. Brake the body before the tip settles. Keep the eyes on the target. Give heavy forms longer settling motion and agile forms a quick return to guard within their existing timing.
4. Give different bodies different mechanics. A B1 turns its optic before its chassis and kicks back from the firing shoulder. A clone bends its knees and braces the stock. A rolling droid folds its limbs clear of the ground before spinning. Check the pivots with the shell hidden.
5. Space poses unevenly. Hold anticipation long enough to read, accelerate into contact and ease into recovery. Match both position and velocity at loop boundaries. Use a short overshoot only where inertia calls for one.

## 5. Choose the right authoring path

- **Blender and Epic Fight.** For guard reactions, run the commands in `tools/bake_guard.py` using Blender in background mode. The editable scene lives at `build/motion/guard.blend`. The exporter samples local XYZ rotations in radians at 40 Hz and writes `GuardClip.java`. Frames 1 and 21 must be neutral. Bake the saved scene again and compare outputs. Keep the generator reproducible when editing keys. This exporter handles guard controls only.
- **Melee and movement.** Review `FormStrike.modifyPose`, `Meridian`, `SaberStance` and `EpicWeaponPose`. Keep weapon contact aligned across client and server. Preserve the base clip’s root motion, hit windows and recovery. Apply torso offsets before solving both hands on the same rigid grip. Check left and right leads, paired blades, staff spacing and transitions out of a clash. Keep optional Epic Fight classes behind existing compatibility checks.
- **Blockbench and GeckoLib.** Edit the parent pivots and clips together. Use the GeckoLib plugin when available or edit the source generator and export JSON directly. For example, run `python -c "from tools.gen_droideka import generate_animations; generate_animations()"` to rebuild just the droid clips. Verify the full clip key exists in the exported file and the controller selects it. Check both directions of each blend, including interrupted deployment and idle to target lock.
- **Procedural movement.** Base cadence on distance or velocity and interpolate with partial ticks. Clamp target angles and two-link reach. Keep planted soles steady on flat ground, slopes and steps. Skip ground probes in flight and while seated. Avoid accumulating offsets between frames or leaking one entity’s pose into the next. Profile a crowd before adding per-frame terrain queries.
- **Effects.** Trigger recoil, sound, trails and impact from the same attack or shot. Keep effects attached to the muzzle, blade or contact point as the camera moves. Avoid duplicating gameplay events on the client.

## 6. Review and handoff

- Render the affected GeckoLib clips using section 1. Sample fast contacts on both sides of the hit. Verify that the frames actually change. A misspelled clip key can produce a static strip. For Java poses, capture the live game because the offline renderer cannot evaluate Java, equipment layers or terrain probes.
- In a disposable test world, check normal speed and frame steps from front, side and rear. Check first person for camera snaps, reticle drift and clipping. Check third person for floating grips, detached knees, foot sliding, broken silhouettes and abrupt resets. Try a rapid repeat, an interrupted action, a weapon swap and two nearby actors in different states.
- For movement and combat changes, test a success, rejection and recovery on the server. Check that hit timing, damage, cooldowns and fall behavior match the intended rules. Check remote playback when multiplayer is available.
- Rebuild, inspect the packaged assets, and record the tested clips, preview paths and any remaining gaps. Separate structural checks, automated gameplay tests and visual observations in the handoff.

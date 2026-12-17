# Designing 3D Models, Textures & Procedural Mob Animations

Use this guide whenever creating or revising Minecraft JSON item/block models, GeckoLib `.geo.json` entity rigs, mob textures, or procedural animations in **Pinnacle of Power**.

## 1. Always Preview Before Shipping (`tools/modelkit`)

Never ship a 3D model or texture nobody has visually inspected:

```powershell
# 4-angle textured contact sheet (3/4 Hero, Side Profile, Front, 3/4 Rear) + structural checks
python tools/modelkit/render_model.py src/main/resources/assets/pinnacleofpower/models/item/<name>.json -o preview.png

# GeckoLib entity rig + optional animation filmstrip
python tools/modelkit/render_model.py src/main/resources/assets/pinnacleofpower/geo/entity/<name>.geo.json --texture src/main/resources/assets/pinnacleofpower/textures/entity/<name>.png --anim src/main/resources/assets/pinnacleofpower/animations/entity/<name>.animation.json --clip walk --frames 4 -o strip.png
```

Inspect the rendered PNG with `read_file` and fix any:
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

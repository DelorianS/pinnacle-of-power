"""
Generate the Droideka GeckoLib model (.geo.json), animations (.animation.json),
and high-detail 128x128 weathered bronze & brushed-steel textures (+ glowmask & LabPBR maps).
"""
from __future__ import annotations
from pathlib import Path
import json
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/pinnacleofpower"


# ---------------------------------------------------------------------------
# 128x128 Procedural Material Atlas (4x4 grid of 32x32 tiles)
# ---------------------------------------------------------------------------
TILE = 32
ATLAS = TILE * 4  # 128x128


def hex_rgb(h: str) -> np.ndarray:
    b = bytes.fromhex(h)
    return np.array([b[0], b[1], b[2]], dtype=np.float32)


def fbm(rng, freq=6):
    g = rng.random((freq + 1, freq + 1)).astype(np.float32)
    return np.asarray(Image.fromarray((g * 255).astype(np.uint8)).resize((TILE, TILE), Image.BICUBIC), dtype=np.float32) / 255.0


def tile_grid():
    u = (np.arange(TILE, dtype=np.float32) + 0.5) / TILE
    v = (np.arange(TILE, dtype=np.float32) + 0.5) / TILE
    return np.meshgrid(u, v)


def make_bronze_tile(base_hex, dark_hex, highlight_hex, ribbed=False, seed=1):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    dark = hex_rgb(dark_hex)
    hi = hex_rgb(highlight_hex)

    mottle = fbm(rng, 6) * 0.6 + fbm(rng, 14) * 0.4
    streaks = rng.normal(0, 1, (TILE, 1)).astype(np.float32) * 0.08
    mix = np.clip(mottle + streaks, 0.0, 1.0)
    alb = dark + (base - dark) * (0.45 + 0.75 * mix[..., None])

    if ribbed:
        band = np.sin(vv * np.pi * 8.0) * 0.5 + 0.5
        alb *= 0.80 + 0.28 * band[..., None]

    edge = np.minimum(np.minimum(uu, 1.0 - uu), np.minimum(vv, 1.0 - vv))
    top_left = np.clip((0.10 - np.minimum(uu, vv)) / 0.10, 0.0, 1.0)
    bot_right = np.clip((0.10 - np.minimum(1.0 - uu, 1.0 - vv)) / 0.10, 0.0, 1.0)
    alb = alb * (1.0 - bot_right[..., None] * 0.30) + hi * (top_left[..., None] * 0.25)

    # Subtle weathered metallic edge scratches
    wear = np.clip((0.09 - edge) / 0.09, 0.0, 1.0) * np.clip((fbm(rng, 12) - 0.52) * 2.2, 0.0, 0.55)
    alb = alb * (1.0 - wear[..., None]) + hi * wear[..., None]

    sm = np.clip(170.0 + mottle * 35.0 + wear * 45.0, 0, 255)
    f0 = np.full((TILE, TILE), 255.0, dtype=np.float32)
    ao = np.clip(1.0 - np.clip((0.09 - edge) / 0.09, 0, 1) * 0.20, 0.4, 1.0)
    return alb, sm, f0, ao, np.zeros((TILE, TILE, 3), dtype=np.float32)


def make_steel_tile(base_hex, dark_hex, ribbed=False, vents=False, seed=10):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    dark = hex_rgb(dark_hex)
    mottle = fbm(rng, 8)
    streaks = rng.normal(0, 1, (TILE, 1)).astype(np.float32) * 0.10
    alb = dark + (base - dark) * np.clip(0.55 + 0.55 * mottle + streaks, 0.0, 1.15)[..., None]

    if ribbed:
        # Articulated pale-steel spine segments
        seg = np.sin(vv * np.pi * 10.0)
        alb *= 0.78 + 0.28 * (seg[..., None] * 0.5 + 0.5)

    if vents:
        slat = np.sin(uu * np.pi * 8.0) * 0.5 + 0.5
        alb *= 0.65 + 0.40 * slat[..., None]

    edge = np.minimum(np.minimum(uu, 1.0 - uu), np.minimum(vv, 1.0 - vv))
    top_left = np.clip((0.09 - np.minimum(uu, vv)) / 0.09, 0.0, 1.0)
    bot_right = np.clip((0.09 - np.minimum(1.0 - uu, 1.0 - vv)) / 0.09, 0.0, 1.0)
    alb = alb * (1.0 - bot_right[..., None] * 0.25) + top_left[..., None] * 26.0

    sm = np.clip(185.0 + mottle * 30.0, 0, 255)
    f0 = np.full((TILE, TILE), 255.0, dtype=np.float32)
    ao = np.clip(1.0 - np.clip((0.09 - edge) / 0.09, 0, 1) * 0.18, 0.4, 1.0)
    return alb, sm, f0, ao, np.zeros((TILE, TILE, 3), dtype=np.float32)


def make_eye_tile(core_hex="FF242C", rim_hex="3B1418"):
    uu, vv = tile_grid()
    r = np.hypot(uu - 0.5, vv - 0.5)
    core = hex_rgb(core_hex)
    rim = hex_rgb(rim_hex)
    glow_m = np.clip(1.0 - r / 0.45, 0.0, 1.0)
    alb = rim + (core - rim) * (glow_m[..., None] ** 0.7) + np.exp(-(r / 0.20) ** 2)[..., None] * 120.0
    sm = np.full((TILE, TILE), 240.0, dtype=np.float32)
    f0 = np.full((TILE, TILE), 80.0, dtype=np.float32)
    ao = np.ones((TILE, TILE), dtype=np.float32)
    emissive = np.clip(alb * (glow_m[..., None] ** 0.4), 0, 255)
    return alb, sm, f0, ao, emissive


def generate_textures():
    # Tile palette slots (0..7 used via per-face UV in droideka.geo.json):
    # 0: Weathered bronze carapace (main dorsal shell & pelvis outer)
    # 1: Dark recessed bronze / copper panel (shell undersides & trim)
    # 2: Ribbed bronze carapace stripes (segmented curved backplate)
    # 3: Brushed pale-silver structural steel (legs, shoulder bar, forearms)
    # 4: Articulated ribbed silver spine (inner curved spine)
    # 5: Darker gunmetal joints & blaster barrels (elbows, knees, muzzles)
    # 6: Glowing crimson photoreceptor eyes (emissive in glowmask)
    # 7: Glowing red blaster muzzle bore (emissive in glowmask)
    tiles = {
        0: make_bronze_tile("9A5932", "5A2E17", "CF8A5B", ribbed=False, seed=11),
        1: make_bronze_tile("713B1E", "3D1D0D", "A6663E", ribbed=False, seed=12),
        2: make_bronze_tile("A36138", "5E3118", "D89464", ribbed=True, seed=13),
        3: make_steel_tile("B8B4BC", "7C7782", ribbed=False, seed=21),
        4: make_steel_tile("A9A5AE", "696570", ribbed=True, seed=22),
        5: make_steel_tile("6F6D75", "3C3A42", vents=True, seed=23),
        6: make_eye_tile("FF2028", "461216"),
        7: make_eye_tile("FF3A24", "2D1414"),
    }

    diff = np.zeros((ATLAS, ATLAS, 3), dtype=np.uint8)
    glow = np.zeros((ATLAS, ATLAS, 4), dtype=np.uint8)
    spec = np.zeros((ATLAS, ATLAS, 4), dtype=np.uint8)
    norm = np.zeros((ATLAS, ATLAS, 4), dtype=np.uint8)
    spec[..., 3] = 255
    norm[..., 0] = 128
    norm[..., 1] = 128
    norm[..., 2] = 255
    norm[..., 3] = 255

    for idx, (alb, sm, f0, ao, em) in tiles.items():
        x0 = (idx % 4) * TILE
        y0 = (idx // 4) * TILE
        diff[y0:y0 + TILE, x0:x0 + TILE] = np.clip(alb, 0, 255).astype(np.uint8)
        spec[y0:y0 + TILE, x0:x0 + TILE, 0] = np.clip(sm, 0, 255).astype(np.uint8)
        spec[y0:y0 + TILE, x0:x0 + TILE, 1] = np.clip(f0, 0, 255).astype(np.uint8)
        norm[y0:y0 + TILE, x0:x0 + TILE, 2] = np.clip(ao * 255, 0, 255).astype(np.uint8)
        if np.max(em) > 5:
            glow[y0:y0 + TILE, x0:x0 + TILE, :3] = np.clip(em, 0, 255).astype(np.uint8)
            glow[y0:y0 + TILE, x0:x0 + TILE, 3] = 255
            spec[y0:y0 + TILE, x0:x0 + TILE, 3] = 215

    out = ASSETS / "textures/entity"
    out.mkdir(parents=True, exist_ok=True)
    Image.fromarray(diff, "RGB").save(out / "droideka.png")
    Image.fromarray(glow, "RGBA").save(out / "droideka_glowmask.png")
    Image.fromarray(spec, "RGBA").save(out / "droideka_s.png")
    Image.fromarray(norm, "RGBA").save(out / "droideka_n.png")


# ---------------------------------------------------------------------------
# GeckoLib Geometry (.geo.json) matching the 5 voxel turnaround references
# ---------------------------------------------------------------------------
def face_uv(slot: int, face_overrides: dict[str, int] | None = None) -> dict:
    def rect(s: int):
        u = (s % 4) * TILE + 1
        v = (s // 4) * TILE + 1
        return {"uv": [u, v], "uv_size": [TILE - 2, TILE - 2]}

    uv = {}
    for fn in ("north", "south", "east", "west", "up", "down"):
        s = face_overrides.get(fn, slot) if face_overrides else slot
        uv[fn] = rect(s)
    return uv


def cube(origin, size, slot, rot=None, pivot=None, overrides=None, inflate=0.0):
    c = {
        "origin": [round(float(x), 3) for x in origin],
        "size": [round(float(x), 3) for x in size],
        "uv": face_uv(slot, overrides),
    }
    if inflate != 0.0:
        c["inflate"] = inflate
    if rot is not None:
        c["rotation"] = [round(float(x), 3) for x in rot]
    if pivot is not None:
        c["pivot"] = [round(float(x), 3) for x in pivot]
    return c


def strut(x, z, dx, dz):
    # Overlapping links keep the hip and knee connected on both mirrored
    # axes, independent of how the renderer converts cube-local rotations.
    for i in range(6):
        r = .94 if i in (0, 5) else .83
        yield cube([x + i*dx - r, 8.65 - i, z + i*dz - r],
                   [2*r, 1.84, 2*r], 5 if i in (0, 5) else 3)


def generate_geo():
    bones = []

    # 1. Wheel root at center of rolling circle (y=12)
    bones.append({"name": "wheel_root", "pivot": [0, 11.5, 0], "cubes": []})

    # 2. Central bronze shield-generator pod / pelvis (rounded stepped bronze hub)
    pelvis_cubes = [
        # Core bronze generator orb
        cube([-3.5, 6.2, -3.5], [7.0, 6.6, 7.0], 0),
        # Lower tapered bronze keel
        cube([-2.5, 5.2, -2.5], [5.0, 1.2, 5.0], 1),
        # Side bronze cheek housings
        cube([-4.3, 7.0, -2.4], [1.0, 4.6, 4.8], 1),
        cube([3.3, 7.0, -2.4], [1.0, 4.6, 4.8], 1),
        # Front bronze plate + silver recessed vent grille
        cube([-2.4, 7.2, -4.1], [4.8, 4.6, 0.9], 1),
        cube([-1.6, 7.6, -4.35], [3.2, 3.8, 0.5], 4),
        # Rear socket collar for back tripod leg
        cube([-2.0, 8.2, 3.3], [4.0, 3.4, 1.1], 3),
        # Top silver collar base where spine emerges
        cube([-2.6, 12.6, -2.4], [5.2, 1.2, 4.8], 3),
    ]
    bones.append({"name": "pelvis", "parent": "wheel_root", "pivot": [0, 10.0, 0], "cubes": pelvis_cubes})

    # 3. Three Spider-Like Tripod Legs (Front-Left, Front-Right, Rear)
    # Front-Left leg
    bones.append({
        "name": "leg_fl_upper",
        "parent": "pelvis",
        "pivot": [3.8, 10.2, -2.2],
        "rotation": [0, -38, 0],
        "cubes": [
            cube([3.2, 9.2, -3.2], [2.2, 2.0, 2.0], 3),  # hip knuckle
            *strut(4.8, -2.2, 1, 0),
        ],
    })
    bones.append({
        "name": "leg_fl_lower",
        "parent": "leg_fl_upper",
        "pivot": [10.0, 4.7, -2.2],
        "cubes": [
            cube([9.0, 3.9, -3.2], [2.1, 2.1, 2.0], 5),  # knee joint cuff
            cube([9.4, 0.0, -2.8], [1.3, 4.5, 1.3], 3, rot=[0, 0, 8], pivot=[10.0, 4.5, -2.2]),
            cube([9.7, 1.4, -2.6], [1.2, 2.5, 1.0], 4, rot=[0, 0, -6], pivot=[10.0, 4.0, -2.2]),
        ],
    })

    # Front-Right leg (mirror of FL)
    bones.append({
        "name": "leg_fr_upper",
        "parent": "pelvis",
        "pivot": [-3.8, 10.2, -2.2],
        "rotation": [0, 38, 0],
        "cubes": [
            cube([-5.4, 9.2, -3.2], [2.2, 2.0, 2.0], 3),
            *strut(-4.8, -2.2, -1, 0),
        ],
    })
    bones.append({
        "name": "leg_fr_lower",
        "parent": "leg_fr_upper",
        "pivot": [-10.0, 4.7, -2.2],
        "cubes": [
            cube([-11.1, 3.9, -3.2], [2.1, 2.1, 2.0], 5),
            cube([-10.7, 0.0, -2.8], [1.3, 4.5, 1.3], 3, rot=[0, 0, -8], pivot=[-10.0, 4.5, -2.2]),
            cube([-10.9, 1.4, -2.6], [1.2, 2.5, 1.0], 4, rot=[0, 0, 6], pivot=[-10.0, 4.0, -2.2]),
        ],
    })

    # Rear leg (straight back along +Z)
    bones.append({
        "name": "leg_back_upper",
        "parent": "pelvis",
        "pivot": [0, 10.0, 3.8],
        "cubes": [
            cube([-1.0, 9.1, 3.4], [2.0, 2.0, 2.0], 3),
            *strut(0, 4.7, 0, 1),
        ],
    })
    bones.append({
        "name": "leg_back_lower",
        "parent": "leg_back_upper",
        "pivot": [0, 4.7, 9.8],
        "cubes": [
            cube([-1.1, 3.9, 8.8], [2.2, 2.1, 2.0], 5),
            cube([-0.65, 0.0, 9.2], [1.3, 4.6, 1.3], 3, rot=[8, 0, 0], pivot=[0, 4.6, 9.8]),
        ],
    })

    # 4. Articulated Ribbed Silver Spine (curving back & up like images 1, 2, 4, 5)
    bones.append({
        "name": "spine_lower",
        "parent": "pelvis",
        "pivot": [0, 13.0, 0.2],
        "cubes": [
            cube([-1.9, 13.0, -0.8], [3.8, 6.2, 2.4], 4, rot=[16, 0, 0], pivot=[0, 13.0, 0.2]),
            cube([-1.7, 18.6, 0.6], [3.4, 5.2, 2.1], 4, rot=[8, 0, 0], pivot=[0, 18.6, 1.6]),
        ],
    })

    # 5. Upper Spine, Shoulder Crossbar & Twin Blaster Arms
    bones.append({
        "name": "spine_upper",
        "parent": "spine_lower",
        "pivot": [0, 23.2, 1.8],
        "cubes": [
            # Upper curved silver ribs meeting top arch
            cube([-1.6, 22.8, -1.6], [3.2, 4.6, 3.8], 4, rot=[-28, 0, 0], pivot=[0, 23.2, 1.4]),
            # Front chest sensor block
            cube([-1.8, 21.8, -3.3], [3.6, 2.8, 2.2], 3),
            cube([-0.9, 20.6, -3.5], [1.8, 1.4, 1.4], 5),
            # Wide horizontal silver shoulder crossbar
            cube([-6.0, 22.7, -2.5], [12.0, 1.7, 1.8], 3),
        ],
    })

    # Left Blaster Arm (shoulder -> upper arm -> elbow -> twin horizontal laser barrels)
    bones.append({
        "name": "arm_l",
        "parent": "spine_upper",
        "pivot": [5.8, 23.5, -1.6],
        "cubes": [
            cube([5.2, 22.4, -2.6], [1.9, 2.2, 2.0], 5),  # shoulder socket
            cube([6.1, 22.6, -2.8], [1.1, 2.6, 2.4], 0, rot=[0, 0, -16], pivot=[6.2, 23.5, -1.6]),  # bronze pauldron
            cube([5.8, 15.8, -2.4], [1.5, 7.2, 1.6], 3, rot=[0, 0, -14], pivot=[6.0, 23.0, -1.6]),  # upper arm
        ],
    })
    bones.append({
        "name": "forearm_l",
        "parent": "arm_l",
        "pivot": [7.2, 16.0, -1.6],
        "cubes": [
            cube([6.2, 14.9, -2.8], [2.2, 2.1, 2.2], 3),  # elbow cuff
            # Twin forward-pointing parallel blaster barrels!
            cube([5.9, 15.1, -8.8], [1.1, 1.1, 6.2], 5),
            cube([7.3, 15.1, -8.8], [1.1, 1.1, 6.2], 5),
            cube([6.1, 15.3, -9.4], [0.7, 0.7, 0.7], 7),  # glowing red left emitter 1
            cube([7.5, 15.3, -9.4], [0.7, 0.7, 0.7], 7),  # glowing red left emitter 2
        ],
    })

    # Right Blaster Arm (mirror)
    bones.append({
        "name": "arm_r",
        "parent": "spine_upper",
        "pivot": [-5.8, 23.5, -1.6],
        "cubes": [
            cube([-7.1, 22.4, -2.6], [1.9, 2.2, 2.0], 5),
            cube([-7.2, 22.6, -2.8], [1.1, 2.6, 2.4], 0, rot=[0, 0, 16], pivot=[-6.2, 23.5, -1.6]),
            cube([-7.3, 15.8, -2.4], [1.5, 7.2, 1.6], 3, rot=[0, 0, 14], pivot=[-6.0, 23.0, -1.6]),
        ],
    })
    bones.append({
        "name": "forearm_r",
        "parent": "arm_r",
        "pivot": [-7.2, 16.0, -1.6],
        "cubes": [
            cube([-8.4, 14.9, -2.8], [2.2, 2.1, 2.2], 3),
            cube([-7.0, 15.1, -8.8], [1.1, 1.1, 6.2], 5),
            cube([-8.4, 15.1, -8.8], [1.1, 1.1, 6.2], 5),
            cube([-6.8, 15.3, -9.4], [0.7, 0.7, 0.7], 7),
            cube([-8.2, 15.3, -9.4], [0.7, 0.7, 0.7], 7),
        ],
    })

    # 6. Curved Segmented Bronze Dorsal Carapace (3 vertical bronze ribs with narrow spine slots like Back view #3!)
    shell_cubes = [
        # Smooth upper-crest bronze arch bridging head stalk to dorsal shell
        cube([-2.8, 27.4, -0.6], [5.6, 1.4, 3.6], 2, rot=[-6, 0, 0], pivot=[0, 27.8, 1.0]),
        # Upper rear curved shoulder arch (joins spine top to rear bronze ribs)
        cube([-3.2, 26.0, 2.0], [6.4, 1.6, 4.6], 2, rot=[-28, 0, 0], pivot=[0, 27.0, 2.0]),
        # Three distinct curved rear bronze ribs wrapping down behind the spine
        cube([-3.2, 19.6, 5.4], [1.5, 6.8, 1.5], 0, rot=[-14, 0, 0], pivot=[-2.4, 26.0, 6.0]),
        cube([-0.75, 19.2, 5.6], [1.5, 7.2, 1.5], 2, rot=[-14, 0, 0], pivot=[0, 26.0, 6.2]),
        cube([1.7, 19.6, 5.4], [1.5, 6.8, 1.5], 0, rot=[-14, 0, 0], pivot=[2.4, 26.0, 6.0]),
        # Lower rear bronze carapace curving inward toward pelvis
        cube([-3.2, 13.2, 4.4], [1.5, 6.8, 1.4], 1, rot=[14, 0, 0], pivot=[-2.4, 19.6, 5.4]),
        cube([-0.75, 12.8, 4.6], [1.5, 7.0, 1.4], 0, rot=[14, 0, 0], pivot=[0, 19.4, 5.6]),
        cube([1.7, 13.2, 4.4], [1.5, 6.8, 1.4], 1, rot=[14, 0, 0], pivot=[2.4, 19.6, 5.4]),
    ]
    bones.append({"name": "dorsal_shell", "parent": "spine_upper", "pivot": [0, 27.0, 1.8], "cubes": shell_cubes})

    # 7. Forward-Arching Bronze Head Crest & Twin Glowing Crimson Photoreceptors
    head_cubes = [
        # Arching bronze forehead canopy reaching forward
        cube([-2.2, 27.2, -3.8], [4.4, 1.3, 5.6], 2, rot=[14, 0, 0], pivot=[0, 27.6, 1.6]),
        cube([-2.4, 26.0, -7.8], [4.8, 1.2, 4.4], 0, rot=[6, 0, 0], pivot=[0, 26.8, -3.6]),
        # Flat pale-steel underside sensor plate
        cube([-2.0, 25.2, -8.4], [4.0, 0.9, 4.0], 3),
        # Twin wide-set glowing red photoreceptor eye pods (images #1, #5!)
        cube([1.1, 25.0, -9.6], [1.5, 1.4, 2.2], 5, overrides={"north": 6}),
        cube([-2.6, 25.0, -9.6], [1.5, 1.4, 2.2], 5, overrides={"north": 6}),
        # Central antenna snout rib
        cube([-0.7, 25.3, -9.2], [1.4, 0.9, 1.6], 1),
    ]
    bones.append({"name": "head_stalk", "parent": "spine_upper", "pivot": [0, 27.2, 1.2], "cubes": head_cubes})

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.droideka",
                    "texture_width": ATLAS,
                    "texture_height": ATLAS,
                    "visible_bounds_width": 3.0,
                    "visible_bounds_height": 3.0,
                    "visible_bounds_offset": [0, 1.2, 0],
                },
                "bones": bones,
            }
        ],
    }

    out = ASSETS / "geo/entity/droideka.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")


def generate_animations():
    # Keyframed GeckoLib animations (procedural Java in DroidekaModel adds continuous wheel roll,
    # smooth deploy morph, head aim, and alternating twin-blaster recoil!)
    anims = {
        "format_version": "1.8.0",
        "animations": {
            "animation.droideka.deployed": {
                "loop": True,
                "animation_length": 4.0,
                "bones": {
                    # The optic leads each sweep, then the chassis follows on its swivel.
                    "head_stalk": {"rotation": {
                        "0.0": [0, 0, 0], "0.4": [-5, 19, 2], "0.95": [-2, 8, 0],
                        "1.55": [1, 8, 0], "2.15": [4, -20, -3], "2.8": [2, -7, 0],
                        "3.4": [0, -7, 0], "3.85": [1, 2, 0], "4.0": [0, 0, 0]}},
                    "spine_upper": {"rotation": {
                        "0.0": [0, 0, 0], "0.32": [0, 0, 0], "0.9": [3, 10, 0],
                        "1.65": [2, 10, 0], "2.75": [-2, -10, 0], "3.4": [-2, -10, 0],
                        "4.0": [0, 0, 0]}},
                    **{arm: {"rotation": {
                        "0.0": [0, 0, 0], "0.6": [6, 0, sign*3], "1.1": [2, 0, 0],
                        "2.5": [-5, 0, sign*2], "3.3": [-2, 0, 0], "4.0": [0, 0, 0]}}
                       for arm, sign in [("arm_l", 1), ("arm_r", -1)]},
                },
            },
            "animation.droideka.lock": {
                "loop": True, "animation_length": 0.8,
                "bones": {
                    "spine_upper": {"rotation": {"0.0": [4, 0, 0], "0.4": [5, 0, 0], "0.8": [4, 0, 0]}},
                    "head_stalk": {"rotation": [-4, 0, 0]},
                    "arm_l": {"rotation": [-4, 0, 3]},
                    "arm_r": {"rotation": [-4, 0, -3]},
                },
            },
            "animation.droideka.roll": {
                "loop": True,
                "animation_length": 0.6,
                "bones": {
                    "wheel_root": {
                        "position": [0, -2.5, 0],
                        "rotation": {
                            "0.0": [0, 0, 0],
                            "0.3": [-180, 0, 0],
                            "0.6": [-360, 0, 0],
                        },
                    },
                    "spine_lower": {"rotation": [54, 0, 0]},
                    "spine_upper": {"rotation": [46, 0, 0]},
                    "dorsal_shell": {"rotation": [-18, 0, 0]},
                    "head_stalk": {"rotation": [36, 0, 0]},
                    "arm_l": {"rotation": [36, 0, 28]},
                    "forearm_l": {"rotation": [-95, 0, 0]},
                    "arm_r": {"rotation": [36, 0, -28]},
                    "forearm_r": {"rotation": [-95, 0, 0]},
                    "leg_fl_upper": {"rotation": [-16, 62, 62]},
                    "leg_fl_lower": {"rotation": [0, 0, -112]},
                    "leg_fr_upper": {"rotation": [-16, -62, -62]},
                    "leg_fr_lower": {"rotation": [0, 0, 112]},
                    "leg_back_upper": {"rotation": [-52, 0, 0]},
                    "leg_back_lower": {"rotation": [-88, 0, 0]},
                },
            },
        },
    }
    out = ASSETS / "animations/entity/droideka.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(anims, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    generate_textures()
    generate_geo()
    generate_animations()
    print("Generated Droideka model, animations, and 128x128 textures (+ glowmask & LabPBR).")

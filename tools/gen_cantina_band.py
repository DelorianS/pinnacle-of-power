"""Generate Mos Eisley Cantina Band audio (from uploaded MP3) and GeckoLib Bith musician model/textures/animations."""
from pathlib import Path
import json
import numpy as np
import soundfile as sf
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/pinnacleofpower"
UPLOADED_CANTINA = Path(
    r"C:\Users\Blake\.gemini\antigravity\brain\5077fb41-e555-4c9c-90d3-644955cb91e7\.user_uploaded\uploaded_media_1797533061984.mp3"
)

TEX_W, TEX_H = 128, 128


def convert_cantina_audio():
    out = ASSETS / "sounds/city/cantina_band.ogg"
    out.parent.mkdir(parents=True, exist_ok=True)
    if not UPLOADED_CANTINA.is_file():
        raise FileNotFoundError(f"Missing uploaded cantina band audio: {UPLOADED_CANTINA}")

    sr_target = 44100
    y, sr = sf.read(UPLOADED_CANTINA, dtype="float64")
    # Convert to mono so Minecraft 3D positional audio attenuates & pans accurately inside the Cantina
    mono = y.mean(axis=1) if y.ndim > 1 else y
    if sr != sr_target:
        t_old = np.linspace(0.0, len(mono) / sr, len(mono), endpoint=False)
        t_new = np.arange(int(len(mono) * sr_target / sr)) / sr_target
        mono = np.interp(t_new, t_old, mono)

    # Trim dead silence at very start/end for crisp looping
    peak = max(1e-5, float(np.max(np.abs(mono))))
    nz = np.flatnonzero(np.abs(mono) > peak * 0.004)
    start = max(0, int(nz[0]) - int(sr_target * 0.01)) if len(nz) else 0
    end = min(len(mono), int(nz[-1]) + int(sr_target * 0.08)) if len(nz) else len(mono)
    sig = mono[start:end].copy()

    # Smooth loop fades
    fi = min(len(sig), int(sr_target * 0.02))
    fo = min(len(sig), int(sr_target * 0.12))
    sig[:fi] *= np.linspace(0.0, 1.0, fi)
    sig[-fo:] *= np.linspace(1.0, 0.0, fo)
    sig *= 0.78 / max(1e-5, float(np.max(np.abs(sig))))
    sig32 = sig.astype(np.float32)

    with sf.SoundFile(out, "w", samplerate=sr_target, channels=1, format="OGG", subtype="VORBIS") as f:
        blk = 16384
        for i in range(0, len(sig32), blk):
            f.write(sig32[i:i + blk])
    d, dsr = sf.read(out)
    assert d.ndim == 1 and dsr == sr_target and float(np.max(np.abs(d))) < 1.0
    print(f"Converted cantina band audio -> {out.name} ({len(d)/sr_target:.2f}s, mono 44.1kHz, peak={np.max(np.abs(d)):.3f})")


def hex_rgb(h: str):
    b = bytes.fromhex(h)
    return np.array([b[0], b[1], b[2]], dtype=np.float32)


def make_bith_textures():
    """Paint 128x128 organic Bith musician skin, tailored black-charcoal band suit, and brushed brass/chrome instruments."""
    rng = np.random.default_rng(7711)
    diff = np.zeros((TEX_H, TEX_W, 3), dtype=np.float32)
    spec = np.zeros((TEX_H, TEX_W, 4), dtype=np.uint8)
    spec[..., 3] = 255

    def fill_region(x0, y0, w, h, base_hex, grain=6.0, smooth=90, f0=40, vertical_shade=0.14):
        yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
        u = (xx + 0.5) / max(1, w)
        v = (yy + 0.5) / max(1, h)
        base = hex_rgb(base_hex)
        noise = rng.normal(0.0, grain, (h, w, 1)).astype(np.float32)
        shade = (1.0 + vertical_shade * (0.5 - v))[..., None]
        edge = np.minimum(np.minimum(u, 1.0 - u), np.minimum(v, 1.0 - v))
        bevel = np.clip((0.12 - edge) / 0.12, 0.0, 1.0)[..., None]
        col = np.clip(base * shade * (1.0 - bevel * 0.16) + noise, 0, 255)
        diff[y0:y0 + h, x0:x0 + w] = col
        spec[y0:y0 + h, x0:x0 + w, 0] = smooth
        spec[y0:y0 + h, x0:x0 + w, 1] = f0

    # Tile layout (each 32x32 quadrant or 16x16 band):
    # (0, 0) 32x32: Bith pale peach-ochre cranium skin with subtle brow/lobe pores
    fill_region(0, 0, 32, 32, "D8B394", grain=5.5, smooth=78, f0=36, vertical_shade=0.18)
    # Subtle warm cranial crease lines
    for y in (6, 14, 22):
        diff[y:y + 1, 2:30] *= 0.88

    # (32, 0) 32x32: Bith lower face with recessed vocal folds & shadow creases
    fill_region(32, 0, 32, 32, "C89E7D", grain=4.8, smooth=74, f0=34, vertical_shade=0.22)
    for x in (40, 44, 48, 52, 56):
        diff[12:28, x:x + 1] *= 0.72
    diff[18:24, 44:52] *= 0.78

    # (64, 0) 16x16: Glossy obsidian-black Bith almond eyes with subtle blue-white catchlight
    fill_region(64, 0, 16, 16, "0C0E14", grain=1.2, smooth=248, f0=120, vertical_shade=0.05)
    diff[3:6, 68:71] = np.array([175, 205, 235], dtype=np.float32)
    diff[5:7, 70:72] = np.array([95, 125, 160], dtype=np.float32)

    # (80, 0) 16x16: Bith slender pale hands
    fill_region(80, 0, 16, 16, "CEAA8C", grain=4.0, smooth=72, f0=34)

    # (0, 32) 32x32: Modal Nodes black turtleneck & tailored charcoal lounge jacket
    fill_region(0, 32, 32, 32, "1C1F26", grain=3.2, smooth=62, f0=32, vertical_shade=0.14)
    # Subtle ribbed turtleneck texture & pinstripe sheen
    for x in range(2, 30, 4):
        diff[34:62, x:x + 1] *= 1.12

    # (32, 32) 32x32: Tailored deep slate waistcoat / lapel trim
    fill_region(32, 32, 32, 32, "2D3340", grain=3.8, smooth=85, f0=42, vertical_shade=0.16)
    diff[36:60, 46:50] = hex_rgb("14171D")

    # (64, 32) 32x32: Lounge trousers & polished dark boots
    fill_region(64, 32, 32, 32, "16181E", grain=2.8, smooth=70, f0=36)
    fill_region(96, 32, 32, 32, "101115", grain=2.0, smooth=155, f0=52)

    # (0, 64) 32x32: Brushed warm Star Wars Kloo Horn brass/gold metal
    fill_region(0, 64, 32, 32, "D6A84E", grain=7.5, smooth=215, f0=255, vertical_shade=0.20)
    # Anisotropic lathe rings
    for y in range(66, 94, 4):
        diff[y:y + 1, 1:31] *= 0.86

    # (32, 64) 32x32: Polished chrome/silver reed flute & valve keys
    fill_region(32, 64, 32, 32, "BCC7D4", grain=6.0, smooth=232, f0=255, vertical_shade=0.22)
    for y in range(66, 94, 5):
        diff[y:y + 1, 33:63] *= 0.84

    # (64, 64) 32x32: Aged bronze-copper Bandfill resonator body
    fill_region(64, 64, 32, 32, "9B5C34", grain=8.0, smooth=196, f0=250, vertical_shade=0.20)
    for y in range(66, 94, 4):
        diff[y:y + 1, 65:95] *= 0.85

    # (96, 64) 32x32: Dark anodized mouthpiece / inner bell shadow
    fill_region(96, 64, 32, 32, "181A20", grain=2.5, smooth=145, f0=210)

    out_dir = ASSETS / "textures/entity"
    out_dir.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(diff, 0, 255).astype(np.uint8), "RGB").save(out_dir / "cantina_musician.png")
    Image.fromarray(spec, "RGBA").save(out_dir / "cantina_musician_s.png")
    print("Generated 128x128 Bith musician textures + LabPBR specular map.")


def box(origin, size, uv_tile, pivot=None, rot=None):
    """Create a GeckoLib cube with explicit per-face UV sampling inside a clean texture tile (u, v, w, h)."""
    u, v, tw, th = uv_tile
    face = {"uv": [u + 1, v + 1], "uv_size": [tw - 2, th - 2]}
    c = {
        "origin": [round(x, 3) for x in origin],
        "size": [round(x, 3) for x in size],
        "uv": {d: face for d in ("north", "south", "east", "west", "up", "down")},
    }
    if pivot is not None:
        c["pivot"] = [round(x, 3) for x in pivot]
    if rot is not None:
        c["rotation"] = [round(x, 3) for x in rot]
    return c


def build_bith_geo():
    """Build 128x128-textured GeckoLib Bith musician rig with Kloo Horn, Fanfar Flute, and Bandfill Horn bones."""
    T_SKIN = (0, 0, 32, 32)
    T_FACE = (32, 0, 32, 32)
    T_EYE = (64, 0, 16, 16)
    T_HAND = (80, 0, 16, 16)
    T_SUIT = (0, 32, 32, 32)
    T_VEST = (32, 32, 32, 32)
    T_PANTS = (64, 32, 32, 32)
    T_BOOT = (96, 32, 32, 32)
    T_BRASS = (0, 64, 32, 32)
    T_CHROME = (32, 64, 32, 32)
    T_BRONZE = (64, 64, 32, 32)
    T_DARK = (96, 64, 32, 32)

    bones = [
        {"name": "root", "pivot": [0, 0, 0]},

        # Legs & polished boots (ground y=0..12)
        {
            "name": "left_leg", "parent": "root", "pivot": [2.0, 12.0, 0.0],
            "cubes": [
                box([0.3, 3.0, -1.7], [3.4, 9.2, 3.4], T_PANTS),
                box([0.2, 0.0, -2.5], [3.6, 3.2, 4.4], T_BOOT),
            ],
        },
        {
            "name": "right_leg", "parent": "root", "pivot": [-2.0, 12.0, 0.0],
            "cubes": [
                box([-3.7, 3.0, -1.7], [3.4, 9.2, 3.4], T_PANTS),
                box([-3.8, 0.0, -2.5], [3.6, 3.2, 4.4], T_BOOT),
            ],
        },

        # Torso: slim lounge suit + turtleneck + lapel waistcoat (y=12..24)
        {
            "name": "torso", "parent": "root", "pivot": [0.0, 12.0, 0.0],
            "cubes": [
                box([-3.8, 11.8, -2.1], [7.6, 12.2, 4.2], T_SUIT),
                # Tailored waistcoat lapels & belt trim
                box([-4.0, 14.0, -2.35], [2.4, 9.2, 4.7], T_VEST),
                box([1.6, 14.0, -2.35], [2.4, 9.2, 4.7], T_VEST),
                box([-4.0, 12.2, -2.35], [8.0, 1.4, 4.7], T_BOOT),
                box([-1.1, 12.1, -2.55], [2.2, 1.5, 0.6], T_CHROME),
                # High black turtleneck collar
                box([-2.2, 23.6, -2.0], [4.4, 2.0, 4.0], T_SUIT),
            ],
        },

        # Iconic Bith Head: large twin-lobed pale cranium, glossy almond eyes, recessed mouth folds (y=25..34.5)
        {
            "name": "head", "parent": "torso", "pivot": [0.0, 25.0, 0.0],
            "cubes": [
                # Neck & lower vocal-fold face
                box([-1.8, 24.4, -1.7], [3.6, 1.8, 3.4], T_FACE),
                box([-3.2, 25.6, -3.4], [6.4, 3.6, 6.2], T_FACE),
                # Upper main cranium
                box([-4.2, 28.8, -4.0], [8.4, 4.2, 7.6], T_SKIN),
                # Signature twin Bith cranial domes (left + right lobes)
                box([-4.4, 31.8, -3.4], [4.1, 2.4, 6.8], T_SKIN),
                box([0.3, 31.8, -3.4], [4.1, 2.4, 6.8], T_SKIN),
                # Rounded crown ridge bridge between lobes
                box([-2.8, 32.8, -2.8], [5.6, 1.6, 5.6], T_SKIN),
                # Prominent overhanging brow ridge
                box([-4.1, 30.0, -4.5], [8.2, 1.5, 1.4], T_SKIN),
                # Deep recessed glossy black almond eyes (facing -Z front)
                box([-3.5, 28.1, -4.35], [2.2, 2.2, 1.2], T_EYE),
                box([1.3, 28.1, -4.35], [2.2, 2.2, 1.2], T_EYE),
                # Cheekbones & recessed mouth membrane
                box([-1.6, 26.1, -3.85], [3.2, 1.8, 0.9], T_FACE),
            ],
        },

        # Left arm raised & angled inward to grip the instrument cleanly
        {
            "name": "left_arm", "parent": "torso", "pivot": [4.4, 22.8, 0.0],
            "cubes": [
                box([3.6, 17.4, -1.6], [2.8, 6.2, 3.2], T_SUIT),
            ],
        },
        {
            "name": "left_forearm", "parent": "left_arm", "pivot": [5.0, 17.8, 0.0],
            "cubes": [
                box([3.7, 16.4, -6.6], [2.5, 2.5, 7.2], T_SUIT, [5.0, 17.8, 0.0], [0, -28, 0]),
                box([3.8, 16.6, -8.4], [2.2, 2.2, 2.2], T_HAND, [5.0, 17.8, 0.0], [0, -28, 0]),
            ],
        },

        # Right arm raised & angled inward to grip the instrument cleanly
        {
            "name": "right_arm", "parent": "torso", "pivot": [-4.4, 22.8, 0.0],
            "cubes": [
                box([-6.4, 17.4, -1.6], [2.8, 6.2, 3.2], T_SUIT),
            ],
        },
        {
            "name": "right_forearm", "parent": "right_arm", "pivot": [-5.0, 17.8, 0.0],
            "cubes": [
                box([-6.2, 16.4, -6.6], [2.5, 2.5, 7.2], T_SUIT, [-5.0, 17.8, 0.0], [0, 28, 0]),
                box([-6.0, 16.6, -8.4], [2.2, 2.2, 2.2], T_HAND, [-5.0, 17.8, 0.0], [0, 28, 0]),
            ],
        },

        # Instrument 0: Iconic Kloo Horn (curved brass-and-chrome clarinet/sax anchored between Bith mouth & hands)
        {
            "name": "inst_kloo_horn", "parent": "torso", "pivot": [0.0, 22.5, -5.5],
            "cubes": [
                # Mouthpiece stem angling from face downward into hands
                box([-0.6, 24.4, -6.4], [1.2, 1.2, 3.2], T_DARK, [0, 25.0, -5.0], [22, 0, 0]),
                # Upper chrome key-tube body
                box([-0.9, 17.2, -7.8], [1.8, 8.0, 1.8], T_CHROME, [0, 21.0, -7.0], [-14, 0, 0]),
                # Brass valve keys along front of tube
                box([-1.25, 19.2, -8.1], [2.5, 4.2, 0.9], T_BRASS, [0, 21.0, -7.0], [-14, 0, 0]),
                # Lower angled brass elbow + flared trumpet bell
                box([-1.2, 14.5, -9.2], [2.4, 3.4, 2.4], T_BRASS),
                box([-1.6, 13.8, -11.4], [3.2, 3.2, 2.6], T_BRASS, [0, 15.4, -10.0], [18, 0, 0]),
                box([-2.0, 13.4, -12.6], [4.0, 4.0, 1.4], T_CHROME, [0, 15.4, -10.0], [18, 0, 0]),
                box([-1.3, 14.1, -12.8], [2.6, 2.6, 0.6], T_DARK, [0, 15.4, -10.0], [18, 0, 0]),
            ],
        },

        # Instrument 1: Fanfar / Fizzz Double-Bell Silver Flute
        {
            "name": "inst_fanfar", "parent": "torso", "pivot": [0.0, 22.5, -5.5],
            "cubes": [
                box([-0.55, 24.5, -6.6], [1.1, 1.1, 3.4], T_DARK, [0, 25.0, -5.0], [18, 0, 0]),
                # Twin parallel chrome pipes
                box([-1.4, 17.0, -7.9], [1.1, 8.2, 1.1], T_CHROME, [0, 21.0, -7.2], [-18, 0, 0]),
                box([0.3, 17.0, -7.9], [1.1, 8.2, 1.1], T_CHROME, [0, 21.0, -7.2], [-18, 0, 0]),
                # Brass bridge collar
                box([-1.7, 19.8, -8.1], [3.4, 1.8, 1.5], T_BRASS, [0, 21.0, -7.2], [-18, 0, 0]),
                # Twin flared brass bells
                box([-2.0, 15.0, -9.4], [2.2, 2.4, 2.2], T_BRASS),
                box([-0.2, 15.0, -9.4], [2.2, 2.4, 2.2], T_BRASS),
            ],
        },

        # Instrument 2: Bandfill / Deep Resonator Brass Bass Horn
        {
            "name": "inst_bandfill", "parent": "torso", "pivot": [0.0, 21.0, -6.0],
            "cubes": [
                box([-0.65, 24.2, -6.5], [1.3, 1.3, 3.2], T_DARK, [0, 24.8, -5.0], [20, 0, 0]),
                # Bulky copper-bronze acoustic chamber held across chest
                box([-2.4, 16.0, -9.6], [4.8, 7.6, 3.8], T_BRONZE),
                box([-2.8, 17.2, -9.0], [5.6, 1.4, 2.6], T_BRASS),
                box([-2.8, 20.6, -9.0], [5.6, 1.4, 2.6], T_BRASS),
                # Curved upward bass bell on right side
                box([1.8, 18.8, -9.4], [2.4, 5.2, 2.4], T_BRASS),
                box([1.3, 23.6, -9.9], [3.4, 2.2, 3.4], T_CHROME),
                box([1.9, 24.8, -9.3], [2.2, 1.2, 2.2], T_DARK),
            ],
        },
    ]

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.cantina_musician",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 2.5,
                    "visible_bounds_height": 2.8,
                    "visible_bounds_offset": [0, 1.2, 0],
                },
                "bones": bones,
            }
        ],
    }

    out = ASSETS / "geo/entity/cantina_musician.geo.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(geo, indent=2) + "\n")
    print(f"Wrote {out.name} ({len(bones)} bones).")


def build_bith_animations():
    """Upbeat Star Wars swing-jazz playing animations for Kloo Horn, Fanfar, and Bandfill."""
    def swing_clip(dur, sway_z, bob_x, arm_x, inst_x):
        h = round(dur / 2, 3)
        q1 = round(dur / 4, 3)
        q3 = round(dur * 3 / 4, 3)
        return {
            "loop": True,
            "animation_length": dur,
            "bones": {
                "torso": {
                    "rotation": {
                        "0.0": [bob_x, 0, -sway_z],
                        str(q1): [-bob_x * 0.4, 4, 0],
                        str(h): [bob_x, 0, sway_z],
                        str(q3): [-bob_x * 0.4, -4, 0],
                        str(dur): [bob_x, 0, -sway_z],
                    },
                    "position": {
                        "0.0": [0, 0.0, 0],
                        str(q1): [0, -0.55, 0],
                        str(h): [0, 0.0, 0],
                        str(q3): [0, -0.55, 0],
                        str(dur): [0, 0.0, 0],
                    },
                },
                "head": {
                    "rotation": {
                        "0.0": [5, -6, -sway_z * 0.7],
                        str(q1): [-4, 0, 0],
                        str(h): [6, 6, sway_z * 0.7],
                        str(q3): [-4, 0, 0],
                        str(dur): [5, -6, -sway_z * 0.7],
                    }
                },
                "left_arm": {
                    "rotation": {
                        "0.0": [-arm_x, 10, -14],
                        str(q1): [-arm_x - 7, 14, -10],
                        str(h): [-arm_x, 10, -14],
                        str(q3): [-arm_x + 5, 8, -16],
                        str(dur): [-arm_x, 10, -14],
                    }
                },
                "right_arm": {
                    "rotation": {
                        "0.0": [-arm_x, -10, 14],
                        str(q1): [-arm_x + 5, -8, 16],
                        str(h): [-arm_x, -10, 14],
                        str(q3): [-arm_x - 7, -14, 10],
                        str(dur): [-arm_x, -10, 14],
                    }
                },
                "left_leg": {
                    "rotation": {
                        "0.0": [4, 0, 0],
                        str(q1): [-6, 0, 0],
                        str(h): [4, 0, 0],
                        str(q3): [-6, 0, 0],
                        str(dur): [4, 0, 0],
                    }
                },
                "right_leg": {
                    "rotation": {
                        "0.0": [-4, 0, 0],
                        str(q1): [6, 0, 0],
                        str(h): [-4, 0, 0],
                        str(q3): [6, 0, 0],
                        str(dur): [-4, 0, 0],
                    }
                },
                "inst_kloo_horn": {
                    "rotation": {
                        "0.0": [inst_x, 0, -sway_z * 0.6],
                        str(q1): [-inst_x * 0.6, 0, 0],
                        str(h): [inst_x, 0, sway_z * 0.6],
                        str(q3): [-inst_x * 0.6, 0, 0],
                        str(dur): [inst_x, 0, -sway_z * 0.6],
                    }
                },
                "inst_fanfar": {
                    "rotation": {
                        "0.0": [inst_x, -5, -sway_z * 0.7],
                        str(q1): [-inst_x * 0.5, 0, 0],
                        str(h): [inst_x, 5, sway_z * 0.7],
                        str(q3): [-inst_x * 0.5, 0, 0],
                        str(dur): [inst_x, -5, -sway_z * 0.7],
                    }
                },
                "inst_bandfill": {
                    "rotation": {
                        "0.0": [inst_x * 0.7, 0, -sway_z * 0.45],
                        str(q1): [-inst_x * 0.4, 0, 0],
                        str(h): [inst_x * 0.7, 0, sway_z * 0.45],
                        str(q3): [-inst_x * 0.4, 0, 0],
                        str(dur): [inst_x * 0.7, 0, -sway_z * 0.45],
                    }
                },
            },
        }

    anims = {
        "format_version": "1.8.0",
        "animations": {
            "animation.cantina_musician.play_kloo": swing_clip(0.92, 9.0, 5.0, 18.0, 8.0),
            "animation.cantina_musician.play_fanfar": swing_clip(0.84, 11.0, 6.0, 22.0, 10.0),
            "animation.cantina_musician.play_bandfill": swing_clip(1.04, 7.0, 4.0, 14.0, 6.0),
            "animation.cantina_musician.idle": {
                "loop": True,
                "animation_length": 2.4,
                "bones": {
                    "torso": {"rotation": {"0.0": [0, 0, -2], "1.2": [0, 0, 2], "2.4": [0, 0, -2]}},
                    "head": {"rotation": {"0.0": [2, -4, 0], "1.2": [-1, 4, 0], "2.4": [2, -4, 0]}},
                },
            },
        },
    }
    out = ASSETS / "animations/entity/cantina_musician.animation.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(anims, indent=2) + "\n")
    print(f"Wrote {out.name}.")


if __name__ == "__main__":
    convert_cantina_audio()
    make_bith_textures()
    build_bith_geo()
    build_bith_animations()

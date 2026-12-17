"""Generate WESTAR-34 Mandalorian blaster audio, textures, and 3D voxel item models."""
from pathlib import Path
import json
import numpy as np
import soundfile as sf
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/pinnacleofpower"
UPLOADED_DUAL_BLASTER = Path(
    r"C:\Users\Blake\.gemini\antigravity\brain\5077fb41-e555-4c9c-90d3-644955cb91e7\.user_uploaded\uploaded_media_1797530306024.mp3"
)


def make_palette(name: str, palette: str) -> None:
    image = Image.new("RGB", (16, 16))
    for i, hex_value in enumerate(palette.split()):
        base = bytes.fromhex(hex_value)
        for x in range(4):
            for y in range(4):
                shade = (1.18, 1.0, 0.94, 0.79)[y] if i < 7 else 1.0
                image.putpixel(
                    (i % 4 * 4 + x, i // 4 * 4 + y),
                    tuple(min(255, int(v * shade)) for v in base),
                )
    out = ASSETS / f"textures/item/{name}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    image.save(out)


def add_block(parts, c, y, front, rear, w, h, offset=0.0, rot=None):
    u, v = c % 4 * 4, c // 4 * 4
    face = dict(uv=[u + 0.1, v + 0.1, u + 3.9, v + 3.9], texture="#metal")
    if c >= 7:
        face["forge_data"] = {"block_light": 15, "sky_light": 15}
    el = {
        "from": [round(8 + offset - w / 2, 3), round(y, 3), round(front, 3)],
        "to": [round(8 + offset + w / 2, 3), round(y + h, 3), round(rear, 3)],
        "faces": {d: face for d in ("up", "down", "north", "south", "east", "west")},
    }
    if rot is not None:
        el["rotation"] = rot
    parts.append(el)


def add_cylinder_z(parts, c, cy, front, rear, radius, cx=0.0, rot=None):
    d_full = radius * 2.0
    d_cham = radius * 1.44
    add_block(parts, c, cy - radius * 0.72, front, rear, d_full, d_cham, cx, rot)
    add_block(parts, c, cy - radius, front, rear, d_cham, d_full, cx, rot)


def build_westar_parts(offset_x: float = 0.0, offset_y: float = 0.0, rot_y: float = 0.0):
    parts = []
    # Color indices:
    # 0 = polished beskar silver, 1 = brushed titanium gray, 2 = cobalt blue trim,
    # 3 = carbon dark grip, 4 = gunmetal bore, 7 = bright cyan-blue emitter glow

    # Angled Mandalorian ergonomic grip (carbon black + silver spine)
    grip_rot = {"origin": [8 + offset_x, 7.2 + offset_y, 9.6], "axis": "x", "angle": -22.5}
    add_block(parts, 3, 1.0 + offset_y, 8.2, 10.9, 1.9, 6.2, offset_x, grip_rot)
    add_block(parts, 0, 0.5 + offset_y, 7.9, 11.1, 2.1, 0.7, offset_x, grip_rot)
    add_block(parts, 2, 2.2 + offset_y, 8.05, 11.0, 2.05, 0.55, offset_x, grip_rot)
    add_block(parts, 0, 5.2 + offset_y, 9.8, 11.2, 1.7, 1.9, offset_x, grip_rot)

    # Trigger & angular guard
    add_block(parts, 1, 5.0 + offset_y, 5.6, 8.2, 0.65, 0.5, offset_x)
    add_block(parts, 1, 5.5 + offset_y, 5.6, 6.1, 0.65, 2.1, offset_x)
    add_block(parts, 4, 6.1 + offset_y, 6.8, 7.35, 0.45, 1.2, offset_x)

    # Lower receiver & sleek chamfered silver housing
    add_block(parts, 0, 7.4 + offset_y, 2.4, 12.2, 2.35, 2.6, offset_x)
    add_block(parts, 1, 7.7 + offset_y, 1.0, 11.8, 2.0, 2.1, offset_x)
    # Tapered Mandalorian upper shroud
    add_block(parts, 0, 9.6 + offset_y, -1.6, 11.4, 1.95, 1.25, offset_x)
    add_block(parts, 1, 10.7 + offset_y, 0.5, 10.8, 1.45, 0.55, offset_x)
    # Rear bevel & iron sights
    add_block(parts, 3, 8.4 + offset_y, 12.2, 13.0, 1.65, 1.5, offset_x)
    add_block(parts, 2, 11.2 + offset_y, 9.9, 10.9, 0.85, 0.45, offset_x)
    add_block(parts, 2, 11.0 + offset_y, -1.4, -0.5, 0.55, 0.45, offset_x)

    # Iconic Cobalt Mandalorian side flutes along receiver
    add_block(parts, 2, 8.3 + offset_y, -0.4, 9.8, 2.52, 0.52, offset_x)
    add_block(parts, 2, 9.05 + offset_y, 2.0, 10.4, 2.52, 0.35, offset_x)

    # Extended slender blaster barrel + cooling fins + glowing cyan muzzle tip
    add_cylinder_z(parts, 0, 9.15 + offset_y, -7.2, 2.5, 0.92, offset_x)
    add_cylinder_z(parts, 4, 9.15 + offset_y, -9.2, -7.2, 0.72, offset_x)
    for zf in (-4.2, -5.4, -6.6):
        add_cylinder_z(parts, 2, 9.15 + offset_y, zf - 0.35, zf, 1.02, offset_x)
    add_cylinder_z(parts, 7, 9.15 + offset_y, -9.45, -9.05, 0.58, offset_x)

    if abs(rot_y) > 1e-3:
        for el in parts:
            if "rotation" not in el:
                el["rotation"] = {"origin": [8 + offset_x, 8 + offset_y, 4], "axis": "y", "angle": rot_y}
    return parts


def save_models():
    palette = "CFD8E2 6D7886 2A68C8 1C2026 3A414C 8FA0B4 B2C2D4 4CE6FF"
    make_palette("westar34_blaster", palette)
    make_palette("dual_westar34", palette)

    displays = {
        "gui": {"rotation": [18, 55, -18], "translation": [-0.3, 0.4, 0], "scale": [0.76, 0.76, 0.76]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.36, 0.36, 0.36]},
        "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.44, 0.44, 0.44]},
        "firstperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -0.78, 0.25], "scale": [0.56, 0.56, 0.56]},
        "firstperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, -0.78, 0.25], "scale": [0.56, 0.56, 0.56]},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -0.35, -0.68], "scale": [0.60, 0.60, 0.60]},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, -0.35, -0.68], "scale": [0.60, 0.60, 0.60]},
    }

    single_tex = "pinnacleofpower:item/westar34_blaster"
    single_model = dict(
        textures=dict(metal=single_tex, particle=single_tex),
        elements=build_westar_parts(),
        display=displays,
    )
    (ASSETS / "models/item/westar34_blaster.json").write_text(json.dumps(single_model, separators=(",", ":")) + "\n")

    # For dual_westar34, use crisp single pistol in hand (paired offhand renders via layer & RenderHandEvent)
    # and distinct twin-pistol icon perspective in inventory GUI.
    dual_displays = dict(displays)
    dual_displays["gui"] = {"rotation": [22, 52, -16], "translation": [-0.2, 0.5, 0], "scale": [0.78, 0.78, 0.78]}
    dual_model = {
        "parent": "pinnacleofpower:item/westar34_blaster",
        "display": dual_displays,
    }
    (ASSETS / "models/item/dual_westar34.json").write_text(json.dumps(dual_model, separators=(",", ":")) + "\n")


def synthesize_westar34_audio():
    sr = 44100
    out = ASSETS / "sounds/combat/westar34_shot.ogg"
    out.parent.mkdir(parents=True, exist_ok=True)

    if UPLOADED_DUAL_BLASTER.is_file():
        y, src_sr = sf.read(UPLOADED_DUAL_BLASTER, dtype="float64")
        mono = y.mean(axis=1) if y.ndim > 1 else y
        if src_sr != sr:
            t_old = np.linspace(0.0, len(mono) / src_sr, len(mono), endpoint=False)
            t_new = np.arange(int(len(mono) * sr / src_sr)) / sr
            mono = np.interp(t_new, t_old, mono)

        # Trim leading silence right up to the attack onset for zero trigger latency
        peak_all = max(1e-5, float(np.max(np.abs(mono))))
        above = np.flatnonzero(np.abs(mono) > peak_all * 0.015)
        start = max(0, int(above[0]) - int(sr * 0.002)) if len(above) else 0
        # Trim trailing silence cleanly after the metallic tail (~1.06s max)
        end_candidates = np.flatnonzero(np.abs(mono) > peak_all * 0.004)
        end = min(len(mono), int(end_candidates[-1]) + int(sr * 0.03)) if len(end_candidates) else len(mono)
        end = min(end, start + int(sr * 1.08))
        sig = mono[start:end].copy()

        fi = min(len(sig), int(sr * 0.0015))
        fo = min(len(sig), int(sr * 0.028))
        sig[:fi] *= np.linspace(0.0, 1.0, fi)
        sig[-fo:] *= np.linspace(1.0, 0.0, fo)
        sig *= 0.86 / max(1e-5, float(np.max(np.abs(sig))))
        sf.write(out, sig.astype(np.float32), sr, format="OGG", subtype="VORBIS")
        d, dsr = sf.read(out)
        if float(np.max(np.abs(d))) >= 0.99:
            sig *= 0.92 / float(np.max(np.abs(d)))
            sf.write(out, sig.astype(np.float32), sr, format="OGG", subtype="VORBIS")
            d, dsr = sf.read(out)
        assert d.ndim == 1 and dsr == sr and float(np.max(np.abs(d))) < 1.0, f"peak={np.max(np.abs(d))}"
        print(f"Converted uploaded dual blaster audio -> {out.name} ({len(d)/sr:.3f}s, peak={np.max(np.abs(d)):.3f})")
        return

    dur = 0.26
    t = np.linspace(0.0, dur, int(sr * dur), endpoint=False)

    # Fallback procedural WESTAR-34 metallic-crystalline harmonic sweep + tight plasma crack
    f1 = 700.0 + 2100.0 * np.exp(-t * 28.0)
    f2 = 1150.0 + 3050.0 * np.exp(-t * 32.0)
    f3 = 210.0 + 480.0 * np.exp(-t * 42.0)
    p1 = 2.0 * np.pi * np.cumsum(f1) / sr
    p2 = 2.0 * np.pi * np.cumsum(f2) / sr
    p3 = 2.0 * np.pi * np.cumsum(f3) / sr

    fm_mod = 0.65 * np.sin(2.0 * np.pi * 190.0 * t) * np.exp(-t * 24.0)
    chirp = (
        0.55 * np.sin(p1 + fm_mod) * np.exp(-t * 16.0)
        + 0.38 * np.sin(p2 + 0.5 * fm_mod) * np.exp(-t * 19.0)
        + 0.42 * np.sin(p3) * np.exp(-t * 22.0)
    )

    rng = np.random.default_rng(3434)
    crack = rng.normal(0.0, 1.0, t.size) * np.exp(-t * 70.0) * 0.45
    attack = np.minimum(1.0, t / 0.002)
    tail = np.exp(-np.maximum(0.0, t - 0.14) * 35.0)

    sig = (chirp + crack) * attack * tail
    sig = np.tanh(sig * 1.45)
    sig /= np.max(np.abs(sig)) * 1.08

    sf.write(out, sig.astype(np.float32), sr, format="OGG", subtype="VORBIS")


if __name__ == "__main__":
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("--audio-only", action="store_true", help="Only regenerate WESTAR-34 audio.")
    args = parser.parse_args()
    if not args.audio_only:
        save_models()
    synthesize_westar34_audio()
    print("Generated WESTAR-34 assets & audio successfully.")

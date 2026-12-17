"""Generate the DLT-19X Targeting Sniper Blaster 3D model, 256x256 + LabPBR textures, and sniper shot audio."""
from pathlib import Path
import json
import sys
import numpy as np
import soundfile as sf

TOOLS_DIR = Path(__file__).resolve().parent
if str(TOOLS_DIR) not in sys.path:
    sys.path.insert(0, str(TOOLS_DIR))

import gen_arsenal as ga

ASSETS = TOOLS_DIR.parent / "src/main/resources/assets/pinnacleofpower"


def build_dlt19x_model():
    """DLT-19X Targeting Blaster: heavy skeleton stock, vented shroud, fluted barrel, muzzle brake, bipod, long optic."""
    ga.write_atlas(
        "dlt19x_sniper",
        {
            0: ga.tile_parkerized_metal("181B21", "687280", seed=501),
            1: ga.tile_brushed_metal("2A303A", "8591A0", smooth=188, seam=True, seed=502),
            2: ga.tile_brushed_metal("6E7886", "CFD9E6", smooth=216, rivets=True, seed=503),
            3: ga.tile_knurled_grip("16191D", ribbed=True, seed=504),
            4: ga.tile_heat_blued_metal("272D38", seed=505),
            5: ga.tile_optic_lens("44B8FF", "161A20", seed=506),
            6: ga.tile_cooling_vent("07080B", seed=507),
            7: ga.tile_plasma_emitter("FF3218", seed=508),
            8: ga.tile_brushed_metal("3A3530", "8E8476", smooth=158, seam=True, seed=509),
        },
    )

    parts = []
    add_block = ga.add_block
    add_cyl = ga.add_cylinder_z

    # 1. Ergonomic angled pistol grip + flared tactical pommel + trigger assembly
    grip_rot = {"origin": [8, 7.0, 9.6], "axis": "x", "angle": -22.5}
    add_block(parts, 3, 1.0, 8.2, 10.9, 2.05, 6.0, 0, grip_rot)
    add_block(parts, 1, 1.3, 8.05, 11.05, 2.20, 4.9, 0, grip_rot)
    add_block(parts, 0, 0.55, 7.85, 11.25, 2.45, 0.85, 0, grip_rot)
    # Trigger guard & match trigger
    add_block(parts, 1, 4.5, 4.9, 8.3, 0.62, 0.45)
    add_block(parts, 1, 4.95, 4.9, 5.4, 0.62, 2.15)
    add_block(parts, 2, 5.55, 6.8, 7.35, 0.40, 1.45)

    # 2. Skeletonized precision sniper stock + adjustable cheek riser + recoil buttpad (z = 13.4..21.6)
    add_block(parts, 0, 7.75, 13.4, 20.6, 2.15, 2.0)       # upper buffer spine
    add_block(parts, 8, 9.65, 15.0, 19.6, 2.35, 1.15)      # elevated tactical cheek rest
    add_block(parts, 2, 9.25, 16.9, 17.7, 2.60, 0.65)      # cheek-riser lock wheel
    add_block(parts, 1, 5.35, 13.6, 20.6, 1.45, 0.95)      # lower skeleton strut
    add_block(parts, 1, 5.85, 13.5, 14.5, 1.75, 2.15)      # forward stock bridge
    add_block(parts, 1, 5.85, 19.6, 20.6, 1.95, 2.15)      # rear stock bridge
    add_block(parts, 3, 4.85, 20.5, 21.6, 2.45, 5.25)      # heavy rubber recoil buttpad
    add_block(parts, 2, 5.15, 20.25, 20.6, 2.55, 4.65)     # steel buttplate collar

    # 3. Heavy machined sniper receiver + side tibanna power cell + telemetry module (z = 1.6..13.8)
    add_block(parts, 0, 6.85, 1.8, 13.8, 2.95, 3.15)
    add_block(parts, 1, 7.45, 2.4, 13.3, 3.35, 2.05)
    add_block(parts, 1, 9.95, 1.6, 13.4, 2.10, 0.72)       # top optical mounting rail
    # Recessed breech port & brushed silver bolt handle on right (+X)
    add_block(parts, 6, 8.2, 5.2, 9.6, 3.45, 1.15)
    add_block(parts, 2, 8.4, 5.6, 9.2, 3.15, 0.78)
    add_block(parts, 2, 8.5, 7.6, 8.3, 1.25, 0.55, 2.0)    # bolt knob
    # Left-side high-capacity tibanna power cell with glowing crimson charge bar (-X)
    add_cyl(parts, 1, 8.4, 3.2, 7.4, 0.92, -2.05)
    add_cyl(parts, 2, 8.4, 2.9, 3.4, 1.02, -2.05)
    add_cyl(parts, 2, 8.4, 7.2, 7.7, 1.02, -2.05)
    add_block(parts, 7, 8.2, 4.0, 6.6, 0.32, 0.36, -2.95)
    # Right-side ballistic telemetry housing (+X)
    add_block(parts, 8, 7.6, 2.8, 5.4, 1.15, 1.45, 1.95)
    add_block(parts, 7, 8.15, 2.7, 2.9, 0.45, 0.45, 2.05)  # forward laser rangefinder diode

    # 4. Ultra-long MG-34/DLT-19X vented cooling shroud + extended fluted sniper barrel (z = -15.4..2.0)
    add_cyl(parts, 0, 8.65, -7.8, 2.2, 1.48)               # heavy barrel shroud
    add_block(parts, 8, 7.15, -5.8, 1.8, 2.65, 1.15)       # lower contoured handguard grip
    for zv in (-7.0, -5.6, -4.2, -2.8, -1.4, 0.0):
        add_block(parts, 6, 8.15, zv, zv + 0.78, 3.06, 1.05)  # recessed cooling ports
    for sign in (-1, 1):
        add_block(parts, 1, 8.50, -7.5, 1.6, 0.36, 0.46, sign * 1.54)  # side heat-sink rails
    # Shroud front collar
    add_cyl(parts, 2, 8.65, -8.3, -7.5, 1.66)

    # Slender extended heat-blued fluted precision barrel (z = -13.2..-8.0)
    add_cyl(parts, 4, 8.65, -13.2, -8.0, 0.82)
    add_cyl(parts, 2, 8.65, -10.8, -10.1, 1.02)            # harmonic barrel stabilizer collar
    # Iconic flared dual-baffle DLT-19X sniper muzzle brake & glowing crimson plasma bore
    add_cyl(parts, 4, 8.65, -14.2, -13.1, 1.18)
    add_cyl(parts, 1, 8.65, -15.4, -14.2, 1.38)
    for mbz in (-13.6, -14.8):
        add_block(parts, 6, 8.25, mbz - 0.28, mbz + 0.28, 2.86, 0.78)
    add_cyl(parts, 7, 8.65, -15.52, -15.25, 0.74)          # glowing sniper plasma bore

    # 5. Folded under-barrel tactical bipod (anchored directly to shroud collar so 0 disconnected parts)
    add_block(parts, 2, 6.45, -7.6, -6.5, 2.25, 1.15)      # bipod pivot block
    for sign in (-1, 1):
        add_cyl(parts, 1, 6.85, -7.1, -1.4, 0.42, sign * 1.22)
        add_cyl(parts, 3, 6.85, -1.6, -0.7, 0.56, sign * 1.22)  # rubberized bipod foot

    # 6. Long elevated macrobinocular targeting scope + twin mounts + turrets + coated lenses
    for rz in (3.2, 9.8):
        add_block(parts, 2, 10.55, rz - 0.6, rz + 0.6, 1.25, 1.45)  # mount stanchions
        add_cyl(parts, 1, 12.65, rz - 0.75, rz + 0.75, 1.22)        # scope clamp rings
    add_cyl(parts, 0, 12.65, 0.4, 10.8, 0.96)              # main optical tube
    add_cyl(parts, 1, 12.65, -2.4, 0.4, 1.34)              # flared front objective sunshade
    add_cyl(parts, 0, 12.65, 10.8, 13.2, 1.22)             # rear diopter eyepiece bell
    # Elevation & windage ballistic turrets
    add_block(parts, 2, 13.55, 5.9, 7.1, 1.05, 0.78)
    add_block(parts, 2, 12.20, 5.9, 7.1, 0.72, 0.92, 1.15)
    # Multi-coated front & rear optic lenses
    add_cyl(parts, 5, 12.65, -2.48, -2.34, 1.02)
    add_cyl(parts, 5, 12.65, 13.15, 13.29, 0.92)

    def t(rot, pos, sc):
        return dict(rotation=rot, translation=pos, scale=[sc] * 3)

    displays = dict(
        gui=t([18, 55, -18], [0.2, 0.1, 0], 0.44),
        ground=t([0, 0, 0], [0, 3, 0], 0.38),
        fixed=t([0, 90, 0], [0, 0, 0], 0.42),
    )
    for arm in ("righthand", "lefthand"):
        displays["firstperson_" + arm] = t([0, 0, 0], [0.0, -0.35, -0.3], 0.56)
        displays["thirdperson_" + arm] = t([0, 0, 0], [0.0, 0.35, -1.1], 0.66)

    ga.save_model("dlt19x_sniper", parts, displays)
    print(f"Built dlt19x_sniper model ({len(parts)} elements) + 256x256 PBR atlas.")


def synth_dlt19x_audio():
    """Synthesize a crisp, heavy Star Wars DLT-19X targeting sniper rifle blast."""
    sr = 44100
    dur = 1.25
    t = np.arange(int(sr * dur), dtype=np.float64) / sr
    rng = np.random.default_rng(1919)
    noise = rng.normal(size=t.size)
    hiss = np.diff(noise, prepend=0.0)
    roar = np.convolve(noise, np.ones(42) / 6.5, "same")

    # 1. Razor-sharp supersonic plasma whip-crack transient
    crack = (0.75 * hiss * np.exp(-t * 190.0) + 0.55 * roar * np.exp(-t * 48.0))

    # 2. High-energy descending sniper laser chirp with metallic FM bite
    f_main = 155.0 + 3650.0 * np.exp(-t * 34.0)
    p_main = 2.0 * np.pi * np.cumsum(f_main) / sr
    fm = 1.65 * np.sin(p_main * 1.48) * np.exp(-t * 22.0)
    laser = 0.85 * np.sin(p_main + fm) * np.exp(-t * 9.5)

    # 3. Harmonic crystalline overtone ring (iconic Star Wars long-barrel sniper twang)
    f_ring = 310.0 + 2150.0 * np.exp(-t * 24.0)
    p_ring = 2.0 * np.pi * np.cumsum(f_ring) / sr
    ring = 0.42 * np.sin(p_ring + 0.5 * fm) * np.exp(-t * 7.2)

    # 4. Deep electromagnetic rail-kick sub-bass boom
    f_sub = 38.0 + 135.0 * np.exp(-t * 26.0)
    p_sub = 2.0 * np.pi * np.cumsum(f_sub) / sr
    sub = 0.95 * np.sin(p_sub) * np.exp(-t * 6.5)

    raw = crack + laser + ring + sub
    sig = np.tanh(raw * 1.35)

    # Crisp battlefield canyon slapback reflections
    out_sig = sig.copy()
    for delay, gain in ((0.062, 0.22), (0.118, -0.15), (0.215, 0.11), (0.340, 0.065)):
        n = int(sr * delay)
        out_sig[n:] += sig[:-n] * gain

    fi = int(sr * 0.0015)
    fo = int(sr * 0.09)
    out_sig[:fi] *= np.linspace(0.0, 1.0, fi)
    out_sig[-fo:] *= np.linspace(1.0, 0.0, fo)
    out_sig *= 0.84 / max(1e-5, float(np.max(np.abs(out_sig))))

    out = ASSETS / "sounds/combat/dlt19x_shot.ogg"
    out.parent.mkdir(parents=True, exist_ok=True)
    sf.write(out, out_sig.astype(np.float32), sr, format="OGG", subtype="VORBIS")
    d, dsr = sf.read(out)
    if float(np.max(np.abs(d))) >= 0.99:
        out_sig *= 0.90 / float(np.max(np.abs(d)))
        sf.write(out, out_sig.astype(np.float32), sr, format="OGG", subtype="VORBIS")
        d, dsr = sf.read(out)
    assert d.ndim == 1 and dsr == sr and float(np.max(np.abs(d))) < 1.0, f"peak={np.max(np.abs(d))}"
    print(f"Synthesized {out.name} ({len(d)/sr:.3f}s, peak={np.max(np.abs(d)):.3f})")


if __name__ == "__main__":
    build_dlt19x_model()
    synth_dlt19x_audio()

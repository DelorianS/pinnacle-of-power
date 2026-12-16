"""Author the blasters as multipart voxel models and build their combat audio."""
from pathlib import Path
import json
import numpy as np
import soundfile as sf
from PIL import Image

assets = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
UPLOADED_BLASTER = Path(
    r"C:\Users\Blake\.gemini\antigravity\brain\5077fb41-e555-4c9c-90d3-644955cb91e7\.user_uploaded\uploaded_media_1797402877021.mp3"
)


def make_palette(name, palette):
    image = Image.new("RGB", (16, 16))
    for i, hex_value in enumerate(palette.split()):
        base = bytes.fromhex(hex_value)
        for x in range(4):
            for y in range(4):
                shade = (1.18, 1, .94, .79)[y] if i < 7 else 1
                image.putpixel((i % 4 * 4 + x, i // 4 * 4 + y),
                               tuple(min(255, int(v * shade)) for v in base))
    image.save(assets / f"textures/item/{name}.png")


def add_block(parts, c, y, front, rear, w, h, offset=0, rot=None):
    u, v = c % 4 * 4, c // 4 * 4
    face = dict(uv=[u + .1, v + .1, u + 3.9, v + 3.9], texture="#metal")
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


def add_cylinder_z(parts, c, cy, front, rear, radius, cx=0, rot=None):
    """Approximates a smooth cylindrical barrel/scope along Z using an overlapping octagonal prism."""
    d_full = radius * 2.0
    d_cham = radius * 1.44
    add_block(parts, c, cy - radius * .72, front, rear, d_full, d_cham, cx, rot)
    add_block(parts, c, cy - radius, front, rear, d_cham, d_full, cx, rot)


def save_model(name, parts, displays):
    tex = "pinnacleofpower:item/" + name
    data = dict(textures=dict(metal=tex, particle=tex), elements=parts, display=displays)
    (assets / f"models/item/{name}.json").write_text(json.dumps(data, separators=(",", ":")) + "\n")


def model(name, long, palette):
    make_palette(name, palette)
    parts = []
    block = lambda c, y, front, rear, w, h, offset=0: add_block(parts, c, y, front, rear, w, h, offset)

    block(0, 1, 8, 11, 2.4, 7)
    for i in range(4):
        block(1, 1.4 + i * 1.22, 7.8, 11.2, 2.65, .72)
    block(4, .7, 7.55, 11.5, 2.9, .84)
    block(2, 4.5, 4.5, 8, .64, .5)
    block(2, 5, 4.5, 5, .64, 2.2)
    block(4, 5.7, 6.7, 7.4, .6, 1.5)
    block(0, 7, 1, 13, 3.6, 3.6)
    block(3, 8, 2, 12, 4.15, 2.2)
    block(1, 10.5, 1, 12.5, 2.55, .76)
    block(4, 7.4, 11.4, 12.3, 4.24, 3.5)
    block(7, 8.4, 12.9, 13.1, 2.1, .56)
    for sign in (-1, 1):
        block(0, 8.22, 3.4, 10.6, .2, 1.5, sign * 2.1)
        block(7, 8.67, 8.6, 10.3, .26, .35, sign * 2.1)
        for z in [4.6, 5.9, 7.2]:
            block(5, 8.12, z, z + .44, .49, 1.74, sign * 2)
    if long:
        block(1, 6.9, 12.8, 19, 2.8, 2.4)
        block(3, 5.8, 17, 20, 3.2, 4.6)
        block(0, 5.6, 19.6, 20.7, 3.5, 4.9)
        block(0, 11, 4, 10, 1.45, 1.4)
        block(3, 12, 2, 12, 2, 1.95)
        for z in (1, 10.9):
            block(4, 11.65, z, z + 1.54, 2.7, 2.65)
        block(7, 12.22, 12, 12.56, 1.56, 1.56)
        block(0, 8, -11, 2, 1.72, 1.85)
        block(1, 8.23, -11.4, -.2, 2.1, 1.37)
        block(7, 8.34, -11.51, -11.38, 1.42, 1.1)
        for z in (-10.3, -9, -7.7, -6.4, -5.1):
            block(0, 7.74, z, z + .56, 2.68, 2.5)
        for y in (6.8, 10):
            block(3, y, -10, 1.4, 2.94, 1.1)
            block(5, y + .09, -11, -9.3, 3.28, .99)
        block(2, 5.9, -4.2, 1.9, 3.9, 2.35)
        for z in (-4, -2.55, -1.1, .35):
            block(4, 6.7, z, z + .61, 4.18, 4.6)
    else:
        block(2, 7.2, -.55, 2, 4.2, 3.65)
        block(1, 7.7, -5, 0, 2.6, 2.55)
        for z in (-5, -3.75, -2.5):
            block(4, 7.5, z, z + .57, 3, 2.95)
        block(7, 8.32, -7.59, -7.48, 1.54, 1.24)
        block(4, 11, -1, .1, .58, 1.14)
        block(0, 11, 9, 11, 2, 1)
        block(1, 11.68, 3.5, 11.3, 1.4, 1.5)
        for z in (3, 10):
            block(0, 11.45, z, z + 1.6, 1.92, 1.95)
        block(7, 12, 11.59, 11.68, .92, .8)
        block(2, 8, -6.8, -5, 1.92, 2)
        block(0, 7.71, -7.5, -6.7, 2.43, 2.52)
        block(7, 11.32, 10.9, 11.2, 1.04, .38)
        for sign in (-1, 1):
            block(4, 6.4, 1, 6, .57, 1.34, sign * 1.55)

    def transform(rot, pos, scale):
        return dict(rotation=rot, translation=pos, scale=[scale] * 3)

    displays = dict(
        gui=transform([20, 57, -19], [0, 0, 0], .52 if long else .76),
        ground=transform([0, 0, 0], [0, 3, 0], .45),
        fixed=transform([0, 90, 0], [0, 0, 0], .5),
    )
    for arm in ("righthand", "lefthand"):
        displays["firstperson_" + arm] = transform([0, 0, 0], [0, 0, 0], .64 if long else .75)
        displays["thirdperson_" + arm] = transform([0, 0, 0], [0, 0.5, -1], .73 if long else .81)
    save_model(name, parts, displays)


def build_e11():
    """Imperial E-11 Blaster Rifle: Sterling shroud, T-tracks, M38 scope, side torch, folded stock."""
    make_palette("e11_blaster", "141619 25292F 3B4048 111316 6F757E 8C6F52 060708 FF1C24")
    parts = []
    grip_rot = {"origin": [8, 7, 9.5], "axis": "x", "angle": -22.5}

    # Angled ribbed Sterling pistol grip + pommel
    add_block(parts, 3, 0.9, 8.2, 10.9, 2.15, 6.2, 0, grip_rot)
    add_block(parts, 1, 1.3, 8.05, 11.05, 2.32, 5.2, 0, grip_rot)
    add_block(parts, 0, 0.5, 7.9, 11.3, 2.55, 0.9, 0, grip_rot)
    # Trigger guard & trigger
    add_block(parts, 2, 4.3, 4.8, 8.2, 0.58, 0.48)
    add_block(parts, 2, 4.8, 4.8, 5.3, 0.58, 2.2)
    add_block(parts, 4, 5.5, 6.7, 7.35, 0.45, 1.4)

    # Lower receiver rail & octagonal cylindrical main barrel shroud
    add_block(parts, 1, 6.6, 2.0, 14.8, 2.7, 1.2)
    add_cylinder_z(parts, 0, 8.9, -7.8, 14.8, 1.85)
    # Rear receiver end-cap + circular butt knob
    add_cylinder_z(parts, 2, 8.9, 14.5, 15.6, 2.05)
    add_cylinder_z(parts, 1, 8.9, 15.6, 16.4, 1.15)
    # Open ejection port & internal silver bolt
    add_block(parts, 6, 8.4, 5.4, 9.2, 3.82, 1.35)
    add_block(parts, 4, 8.6, 5.8, 8.9, 3.3, 0.95)
    # Recessed black cooling vents along forward shroud
    for z in (-6.6, -5.0, -3.4, -1.8, -0.2, 1.4):
        add_block(parts, 6, 8.15, z, z + 0.85, 3.78, 1.55)
    # Longitudinal raised T-track cooling fins around shroud
    for sign in (-1, 1):
        add_block(parts, 1, 8.6, -7.4, 3.2, 0.42, 0.65, sign * 1.92)
        add_block(parts, 2, 7.45, -7.4, 3.2, 0.42, 0.52, sign * 1.45)
        add_block(parts, 2, 10.15, -7.4, 3.2, 0.42, 0.52, sign * 1.45)
    # Stepped front muzzle collar & emitter core + hooded front sight
    add_cylinder_z(parts, 2, 8.9, -9.2, -7.8, 1.58)
    add_cylinder_z(parts, 0, 8.9, -9.9, -9.2, 1.18)
    add_block(parts, 7, 8.5, -10.02, -9.85, 0.85, 0.8)
    add_block(parts, 1, 10.6, -8.8, -7.4, 0.72, 1.35)
    add_block(parts, 2, 11.7, -8.7, -7.5, 1.15, 0.36)

    # Top scope rail bar + posts + M38 cylindrical optical scope
    add_block(parts, 2, 10.65, 3.2, 4.2, 0.75, 0.95)
    add_block(parts, 2, 10.65, 11.4, 12.6, 0.75, 0.95)
    add_block(parts, 1, 11.4, 2.4, 13.0, 0.95, 0.48)
    add_cylinder_z(parts, 1, 12.85, 4.4, 10.6, 0.98)
    add_cylinder_z(parts, 2, 12.85, 2.2, 4.4, 1.28)
    add_cylinder_z(parts, 2, 12.85, 10.6, 13.2, 1.32)
    add_cylinder_z(parts, 5, 12.85, 2.12, 2.25, 0.95)
    add_cylinder_z(parts, 5, 12.85, 13.15, 13.28, 0.95)

    # Side cylindrical tactical torch / Hengstler tube on right side (+X)
    add_cylinder_z(parts, 1, 9.2, -3.2, 4.2, 0.82, 2.25)
    add_cylinder_z(parts, 2, 9.2, -5.8, -3.2, 1.06, 2.25)
    add_block(parts, 5, 8.6, -5.92, -5.78, 1.25, 1.2, 2.25)
    # Left-side magazine housing & power cell
    add_block(parts, 1, 8.2, 3.0, 5.8, 1.65, 1.55, -2.1)
    add_block(parts, 7, 8.6, 5.2, 5.9, 0.3, 0.35, -2.95)

    # Under-barrel folded skeletal stock & front angled cradle
    add_block(parts, 2, 5.85, -6.2, 6.8, 1.35, 0.85)
    add_block(parts, 1, 5.3, -8.5, -5.4, 1.85, 1.2, 0,
              {"origin": [8, 6.0, -7.0], "axis": "x", "angle": 22.5})

    def t(rot, pos, sc):
        return dict(rotation=rot, translation=pos, scale=[sc] * 3)

    displays = dict(
        gui=t([18, 55, -18], [0.5, 0.25, 0], 0.62),
        ground=t([0, 0, 0], [0, 3, 0], 0.45),
        fixed=t([0, 90, 0], [0, 0, 0], 0.52),
    )
    for arm in ("righthand", "lefthand"):
        displays["firstperson_" + arm] = t([0, 0, 0], [0, 0, 0], 0.66)
        displays["thirdperson_" + arm] = t([0, 0, 0], [0, 0.5, -1], 0.74)
    save_model("e11_blaster", parts, displays)


def build_dl44():
    """Han Solo DL-44 Heavy Blaster Pistol: walnut broomhandle grip, cooling fins, scope discs, flared cone muzzle."""
    make_palette("dl44_blaster", "23262C 363B44 525864 5D3A22 7E5232 C99A4E 0A0B0D FF2A18")
    parts = []
    grip_rot = {"origin": [8, 7.2, 9.5], "axis": "x", "angle": -22.5}

    # Walnut broomhandle grip tapering gently from slender neck to rounded pommel + ribs + brass screw medallions
    add_block(parts, 3, 2.4, 7.8, 10.9, 2.15, 5.2, 0, grip_rot)
    add_block(parts, 3, 0.8, 7.4, 11.3, 2.48, 2.2, 0, grip_rot)
    add_block(parts, 4, 0.2, 7.7, 11.0, 2.05, 0.75, 0, grip_rot)
    for gy in (2.0, 3.0, 4.0, 5.0):
        add_block(parts, 4, gy, 7.68, 11.02, 2.26, 0.36, 0, grip_rot)
    for sign in (-1, 1):
        add_block(parts, 5, 2.1, 8.9, 9.9, 0.3, 0.9, sign * 1.18, grip_rot)
    # Steel lanyard ring at broomhandle butt
    add_block(parts, 2, -0.35, 9.0, 9.8, 0.65, 0.65, 0, grip_rot)

    # Curved trigger guard & trigger
    add_block(parts, 0, 4.6, 5.5, 8.2, 0.62, 0.45)
    add_block(parts, 0, 5.1, 5.5, 6.0, 0.62, 2.2)
    add_block(parts, 2, 5.7, 6.9, 7.45, 0.42, 1.35)

    # Mauser C96 forward box magazine + 6 stacked cooling ribs on front edge
    add_block(parts, 0, 4.6, 2.0, 5.6, 2.45, 3.2)
    for i in range(6):
        add_block(parts, 1, 4.8 + i * 0.46, 1.45, 2.25, 2.75, 0.28)

    # Upper receiver frame + side bolt plates + rear hammer spur
    add_block(parts, 0, 7.4, 1.9, 12.1, 2.65, 2.7)
    add_block(parts, 1, 8.2, 2.6, 11.8, 2.88, 1.65)
    add_block(parts, 2, 8.5, 12.1, 13.5, 0.85, 1.45)
    add_block(parts, 1, 9.5, 12.4, 13.7, 1.05, 0.55)

    # Right-side (+X) scope bracket bar with 3 silver-pewter circular mounting discs + twin rings
    add_block(parts, 0, 7.95, 3.6, 11.7, 0.62, 1.15, 1.55)
    for dz in (4.3, 7.5, 10.9):
        add_block(parts, 2, 7.75, dz - 0.65, dz + 0.65, 0.78, 1.35, 1.68)
    for rz in (4.8, 9.6):
        add_block(parts, 1, 9.1, rz - 0.55, rz + 0.55, 0.9, 2.35, 1.4)
        add_block(parts, 1, 10.95, rz - 0.55, rz + 0.55, 2.2, 0.55, 0.65)

    # Long cylindrical tapered optical scope perched over receiver/side-mount
    add_cylinder_z(parts, 1, 11.65, 2.2, 10.8, 0.88, 0.55)
    add_cylinder_z(parts, 0, 11.65, 10.8, 14.5, 1.18, 0.55)
    add_cylinder_z(parts, 1, 11.65, -1.6, 2.2, 1.08, 0.55)
    # Scope top elevation turret & end lenses
    add_block(parts, 2, 12.55, 6.2, 7.3, 0.95, 0.68, 0.55)
    add_cylinder_z(parts, 6, 11.65, -1.68, -1.55, 0.78, 0.55)
    add_cylinder_z(parts, 6, 11.65, 14.45, 14.58, 0.88, 0.55)

    # Cylindrical barrel -> heavy knurled collar (with underside lug) -> flared perforated conical flash hider
    add_cylinder_z(parts, 1, 8.95, -2.8, 2.0, 0.84)
    add_cylinder_z(parts, 0, 8.95, -5.8, -2.6, 1.38)
    add_block(parts, 2, 7.05, -4.4, -3.5, 0.82, 0.68)
    # Stepped flared flash-hider cone with perforated black vent ports
    add_cylinder_z(parts, 1, 8.95, -7.2, -5.8, 1.44)
    add_cylinder_z(parts, 1, 8.95, -8.5, -7.2, 1.62)
    add_cylinder_z(parts, 2, 8.95, -9.6, -8.5, 1.78)
    for hz in (-6.6, -7.9, -9.0):
        add_block(parts, 6, 8.55, hz - 0.28, hz + 0.28, 3.65, 0.52)
        add_block(parts, 6, 9.25, hz - 0.28, hz + 0.28, 3.65, 0.42)
    # Glowing crimson core inside muzzle bore
    add_cylinder_z(parts, 7, 8.95, -9.66, -9.45, 0.95)

    def t(rot, pos, sc):
        return dict(rotation=rot, translation=pos, scale=[sc] * 3)

    displays = dict(
        gui=t([18, 55, -18], [-0.4, 0.4, 0], 0.72),
        ground=t([0, 0, 0], [0, 3, 0], 0.35),
        fixed=t([0, 90, 0], [0, 0, 0], 0.41),
    )
    for arm in ("righthand", "lefthand"):
        # Offsets keep the grip in the hand at this scale. SaberSockets.muzzle follows the barrel.
        displays["firstperson_" + arm] = t([0, 0, 0], [0, -0.81, 0.27], 0.56)
        displays["thirdperson_" + arm] = t([0, 0, 0], [0, -0.4, -0.7], 0.60)
    save_model("dl44_blaster", parts, displays)


def resample_pitch(sig, factor):
    if abs(factor - 1.0) < 1e-4:
        return sig.copy()
    n_out = max(64, int(len(sig) / factor))
    x_old = np.linspace(0.0, 1.0, len(sig))
    x_new = np.linspace(0.0, 1.0, n_out)
    return np.interp(x_new, x_old, sig)


def build_blaster_shots_from_upload(out, rate):
    y, sr = sf.read(UPLOADED_BLASTER, dtype="float64")
    mono = y.mean(axis=1) if y.ndim > 1 else y
    if sr != rate:
        t_old = np.linspace(0.0, len(mono) / sr, len(mono), endpoint=False)
        t_new = np.arange(int(len(mono) * rate / sr)) / rate
        mono = np.interp(t_new, t_old, mono)

    def finalize(path, sig, max_sec, peak):
        n = min(len(sig), int(rate * max_sec))
        sig = sig[:n].copy()
        fi = min(n, int(rate * 0.0015))
        fo = min(n, int(rate * 0.03))
        sig[:fi] *= np.linspace(0.0, 1.0, fi)
        sig[-fo:] *= np.linspace(1.0, 0.0, fo)
        sig *= peak / max(1e-5, np.max(np.abs(sig)))
        sf.write(path, sig, rate, subtype="VORBIS")
        d, dsr = sf.read(path)
        if np.max(np.abs(d)) >= 0.99:
            sig *= 0.94 / float(np.max(np.abs(d)))
            sf.write(path, sig, rate, subtype="VORBIS")
            d, dsr = sf.read(path)
        assert d.ndim == 1 and dsr == rate and np.max(np.abs(d)) < 1.0, f"{path.name}: peak={np.max(np.abs(d))}"

    # 1. pulse.ogg: direct mono Star Wars blaster shot for Kestrel & NPCs
    finalize(out, mono, 0.78, 0.80)

    # 2. e11_shot.ogg: tighter Imperial carbine crack + crisp metallic transient snap
    e11 = resample_pitch(mono, 1.08)
    t = np.arange(len(e11)) / rate
    snap_rng = np.random.default_rng(421)
    transient = np.diff(snap_rng.normal(size=len(e11)), prepend=0) * np.exp(-t * 145.0)
    transient /= max(1e-4, np.std(transient))
    finalize(out.parent / "e11_shot.ogg", np.tanh(e11 + 0.14 * transient), 0.72, 0.78)

    # 3. dl44_shot.ogg: heavier booming pistol report with tight sub punch
    dl44 = resample_pitch(mono, 0.82)
    t = np.arange(len(dl44)) / rate
    punch = np.sin(2 * np.pi * np.cumsum(48.0 + 115.0 * np.exp(-t * 42.0)) / rate) * np.exp(-t * 14.0)
    finalize(out.parent / "dl44_shot.ogg", np.tanh(dl44 * 1.15 + 0.34 * punch), 0.88, 0.84)

    # 4. lance.ogg: charged plasma rifle blast derived cleanly from the uploaded blaster report
    lance = resample_pitch(mono, 0.73)
    t = np.arange(len(lance)) / rate
    sub = np.sin(2 * np.pi * np.cumsum(44.0 + 165.0 * np.exp(-t * 28.0)) / rate) * np.exp(-t * 9.0)
    finalize(out.parent / "lance.ogg", np.tanh(lance * 1.18 + 0.42 * sub), 1.08, 0.82)


def synth():
    rate = 44100
    t = np.arange(rate * 2) / rate
    rng = np.random.default_rng(183)
    noise = rng.normal(size=len(t))
    roar = np.convolve(noise, np.ones(50) / 7, "same")
    hiss = np.diff(noise, prepend=0)
    out = assets / "sounds/combat"
    out.mkdir(parents=True, exist_ok=True)

    def sweep(a, b, glide, decay, fm=0):
        phase = (b * t + (a - b) * glide * (1 - np.exp(-t / glide))) * 2 * np.pi
        return np.sin(phase + fm * np.sin(phase * 1.63) * np.exp(-t * 18)) * np.exp(-t / decay)

    def save(name, signal, length):
        dry = np.tanh(signal)
        for delay, gain in ((.048, .21), (.081, -.14), (.146, .085), (.214, .049)):
            n = int(rate * delay)
            dry[n:] += signal[:-n] * gain
        dry = dry[:int(rate * length)]
        dry *= np.minimum(1, t[:len(dry)] * 1800) * np.minimum(1, (length - t[:len(dry)]) * 12)
        sf.write(out / (name + ".ogg"), dry / max(.9, np.max(np.abs(dry))) * .82, rate)

    attack = .42 * hiss * np.exp(-t * 130) + .5 * roar * np.exp(-t * 32)
    if UPLOADED_BLASTER.is_file():
        build_blaster_shots_from_upload(out / "pulse.ogg", rate)
    else:
        save("pulse", attack + sweep(2610, 135, .039, .096, 1.22) + .57 * sweep(950, 102, .064, .118)
             + sweep(216, 58, .021, .074), .62)
        save("lance", attack * 1.4 + sweep(1930, 73, .072, .164, 2.05) + .6 * sweep(2440, 285, .047, .169)
             + 1.24 * sweep(302, 47, .038, .185) + .25 * roar * np.exp(-t * 10), 1.16)
        save("e11_shot", attack + sweep(2760, 148, .035, .092, 1.3), .60)
        save("dl44_shot", attack * 1.3 + sweep(1820, 78, .062, .155, 1.85) + 1.1 * sweep(250, 48, .032, .16), .85)

    save("charge", (.04 + .33 * t) * sweep(110, 1640, .93, 2, .29) + .08 * roar * t, 1.12)
    save("vent", .18 * hiss * np.exp(-t * 4) + .38 * roar * np.exp(-t * 5) + .24 * sweep(1190, 210, .1, .16), .93)
    save("plasma_hit", attack * 1.53 + .6 * sweep(595, 86, .02, .098, 2) + .26 * sweep(3930, 920, .034, .093), .55)
    save("wall_kick", .88 * sweep(187, 49, .024, .074) + .88 * roar * np.exp(-t * 18)
         + .17 * hiss * np.exp(-t * 11) + .23 * sweep(264, 680, .1, .105), .58)
    save("resonance", sum(.31 * sweep(f * .962, f, .021, .32) for f in [523.25, 784, 1046.5, 1318.5]), 1.41)
    swell = np.exp(-((t - .245) / .103) ** 2)
    save("rift_cut", .31 * sweep(184, 950, .24, .235, 1.7) + swell * (1.13 * roar + .26 * hiss)
         + np.roll(sweep(731, 47, .079, .24, 1.6) + sweep(127, 38, .09, .3), int(rate * .21)), 1.58)


def main():
    import argparse
    parser = argparse.ArgumentParser()
    parser.add_argument("--all", action="store_true", help="Also regenerate kestrel, aurora, and non-shot combat sounds.")
    args = parser.parse_args()
    (assets / "textures/item").mkdir(parents=True, exist_ok=True)
    if args.all:
        model("kestrel", False, "090B0D 18191B 34373A 212426 101112 686B70 000000 FF0B18")
        model("aurora", True, "070809 141517 292B2E 1B1D1F 383A3D 575A5C 000000 15FF47")
        synth()
    elif UPLOADED_BLASTER.is_file():
        out = assets / "sounds/combat"
        out.mkdir(parents=True, exist_ok=True)
        build_blaster_shots_from_upload(out / "pulse.ogg", 44100)
    build_e11()
    build_dl44()


if __name__ == "__main__":
    main()

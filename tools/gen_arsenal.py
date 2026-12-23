"""Author the blasters as multipart voxel models with 256x256 procedural material atlases + LabPBR maps and combat audio."""
from pathlib import Path
import json
import numpy as np
from PIL import Image

assets = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
UPLOADED_BLASTER = Path(
    r"C:\Users\Blake\.gemini\antigravity\brain\5077fb41-e555-4c9c-90d3-644955cb91e7\.user_uploaded\uploaded_media_1797402877021.mp3"
)
TILE = 64
ATLAS = TILE * 4


def hex_rgb(value: str) -> np.ndarray:
    b = bytes.fromhex(value)
    return np.array([b[0], b[1], b[2]], dtype=np.float32)


def tile_grid():
    u = (np.arange(TILE, dtype=np.float32) + 0.5) / TILE
    v = (np.arange(TILE, dtype=np.float32) + 0.5) / TILE
    uu, vv = np.meshgrid(u, v)
    return uu, vv


def fbm_noise(rng, freq=8):
    base = rng.random((freq + 1, freq + 1)).astype(np.float32)
    img = Image.fromarray((base * 255).astype(np.uint8)).resize((TILE, TILE), Image.BICUBIC)
    return np.asarray(img, dtype=np.float32) / 255.0


def apply_bevel(albedo, normal, ao, uu, vv, wear_rgb, strength=0.16, wear_mask=None):
    edge = np.minimum(np.minimum(uu, 1.0 - uu), np.minimum(vv, 1.0 - vv))
    border = np.clip((0.09 - edge) / 0.09, 0.0, 1.0)
    top_left = np.clip((0.075 - np.minimum(uu, vv)) / 0.075, 0.0, 1.0)
    bot_right = np.clip((0.075 - np.minimum(1.0 - uu, 1.0 - vv)) / 0.075, 0.0, 1.0)

    albedo = albedo * (1.0 - bot_right[..., None] * strength * 1.45)
    albedo = albedo + top_left[..., None] * strength * 55.0
    if wear_mask is not None:
        albedo = albedo * (1.0 - wear_mask[..., None]) + wear_rgb * wear_mask[..., None]

    # Chamfered LabPBR normal tilt along tile edges
    nx = np.zeros_like(uu)
    ny = np.zeros_like(vv)
    nx += np.clip((0.07 - uu) / 0.07, 0.0, 1.0) * -0.45
    nx += np.clip((uu - 0.93) / 0.07, 0.0, 1.0) * 0.45
    ny += np.clip((0.07 - vv) / 0.07, 0.0, 1.0) * -0.45
    ny += np.clip((vv - 0.93) / 0.07, 0.0, 1.0) * 0.45
    normal[..., 0] = np.clip(normal[..., 0] + nx, -0.85, 0.85)
    normal[..., 1] = np.clip(normal[..., 1] + ny, -0.85, 0.85)
    ao = ao * (1.0 - border * 0.14)
    return albedo, normal, ao


def make_tile_struct(base_rgb, smooth=175, f0=245, emit=255):
    albedo = np.broadcast_to(base_rgb, (TILE, TILE, 3)).copy()
    normal = np.zeros((TILE, TILE, 2), dtype=np.float32)
    ao = np.ones((TILE, TILE), dtype=np.float32)
    smooth_map = np.full((TILE, TILE), smooth, dtype=np.float32)
    f0_map = np.full((TILE, TILE), f0, dtype=np.float32)
    emit_map = np.full((TILE, TILE), emit, dtype=np.float32)
    return albedo, normal, ao, smooth_map, f0_map, emit_map


def tile_brushed_metal(base_hex, wear_hex="A8B4C2", smooth=188, bevel=0.17, rivets=False, seam=False, seed=11):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    wear = hex_rgb(wear_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=smooth, f0=255)

    # Anisotropic directional brushed steel grain + subtle multi-scale mottled variation
    streaks = rng.normal(0.0, 1.0, (TILE, 1)).astype(np.float32) * 0.55 + rng.normal(0.0, 1.0, (TILE, TILE)).astype(np.float32) * 0.25
    mottle = (fbm_noise(rng, 6) - 0.5) * 14.0
    grain = streaks * 10.0 + mottle
    albedo += grain[..., None]
    s_map += streaks * 12.0 + mottle * 0.8
    normal[..., 1] += streaks * 0.05

    # Fine micro-scratches & edge wear near chamfered corners
    edge_dist = np.minimum(np.minimum(uu, 1.0 - uu), np.minimum(vv, 1.0 - vv))
    scratch_noise = fbm_noise(rng, 16)
    wear_mask = np.clip((0.085 - edge_dist) / 0.085, 0.0, 1.0) * np.clip((scratch_noise - 0.48) * 2.1, 0.0, 0.65)
    albedo, normal, ao = apply_bevel(albedo, normal, ao, uu, vv, wear, strength=bevel, wear_mask=wear_mask)
    s_map = s_map + wear_mask * 38.0

    if seam:
        seam_mask = np.exp(-((vv - 0.52) / 0.025) ** 2)
        albedo *= 1.0 - seam_mask[..., None] * 0.42
        ao *= 1.0 - seam_mask * 0.45
        normal[..., 1] += (vv - 0.52) * seam_mask * 4.5

    if rivets:
        for ry in (0.16, 0.84):
            for rx in (0.16, 0.84):
                dx, dy = uu - rx, vv - ry
                r = np.hypot(dx, dy)
                head = r < 0.055
                halo = (r >= 0.050) & (r < 0.080)
                albedo[halo] *= 0.62
                ao[halo] *= 0.55
                albedo[head] = np.clip(wear * 0.85 + 20.0, 0, 255)
                s_map[head] = 220.0
                normal[head, 0] = np.clip((dx[head] / 0.055) * 0.5, -0.8, 0.8)
                normal[head, 1] = np.clip((dy[head] / 0.055) * 0.5, -0.8, 0.8)

    return albedo, normal, ao, s_map, f0_map, e_map


def tile_parkerized_metal(base_hex, wear_hex="5E6570", seed=23):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    wear = hex_rgb(wear_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=118, f0=235)

    crinkle = (fbm_noise(rng, 22) - 0.5) * 14.0 + rng.normal(0.0, 3.8, (TILE, TILE)).astype(np.float32)
    albedo += crinkle[..., None]
    normal[..., 0] += (fbm_noise(rng, 24) - 0.5) * 0.22
    normal[..., 1] += (fbm_noise(rng, 24) - 0.5) * 0.22
    s_map += crinkle * 1.4

    edge_dist = np.minimum(np.minimum(uu, 1.0 - uu), np.minimum(vv, 1.0 - vv))
    wear_mask = np.clip((0.08 - edge_dist) / 0.08, 0.0, 1.0) * np.clip((fbm_noise(rng, 14) - 0.45) * 1.8, 0.0, 0.65)
    albedo, normal, ao = apply_bevel(albedo, normal, ao, uu, vv, wear, strength=0.14, wear_mask=wear_mask)
    s_map += wear_mask * 64.0
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_knurled_grip(base_hex, ribbed=False, seed=37):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=76, f0=36)

    if ribbed:
        wave = np.sin(vv * np.pi * 14.0)
        normal[..., 1] += np.cos(vv * np.pi * 14.0) * 0.42
    else:
        d1 = np.sin((uu + vv) * np.pi * 16.0)
        d2 = np.sin((uu - vv) * np.pi * 16.0)
        wave = 0.5 * (d1 + d2)
        normal[..., 0] += np.cos((uu + vv) * np.pi * 16.0) * 0.28 + np.cos((uu - vv) * np.pi * 16.0) * 0.28
        normal[..., 1] += np.cos((uu + vv) * np.pi * 16.0) * 0.28 - np.cos((uu - vv) * np.pi * 16.0) * 0.28

    speckle = rng.normal(0.0, 2.5, (TILE, TILE)).astype(np.float32)
    albedo = albedo * (0.82 + 0.28 * (wave[..., None] * 0.5 + 0.5)) + speckle[..., None]
    ao = np.clip(0.68 + 0.32 * (wave * 0.5 + 0.5), 0.35, 1.0)
    s_map = 55.0 + 38.0 * (wave * 0.5 + 0.5)
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_walnut_wood(base_hex="6B4124", groove_hex="3F2211", ribbed=False, seed=41):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    groove = hex_rgb(groove_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=134, f0=44)

    warp = fbm_noise(rng, 5) * 1.9 + fbm_noise(rng, 12) * 0.45
    rings = np.sin((uu * 9.5 + vv * 1.6 + warp) * np.pi * 2.0) * 0.5 + 0.5
    fibers = rng.normal(0.0, 1.0, (1, TILE)).astype(np.float32) * 0.35 + (fbm_noise(rng, 18) - 0.5) * 0.5
    mix = np.clip(rings * 0.72 + fibers * 0.28, 0.0, 1.0)
    albedo = groove + (base - groove) * (0.35 + 0.85 * mix[..., None])
    s_map = 110.0 + 48.0 * mix

    if ribbed:
        cut = np.sin(vv * np.pi * 12.0)
        albedo *= 0.76 + 0.30 * (cut[..., None] * 0.5 + 0.5)
        ao *= 0.62 + 0.38 * (cut * 0.5 + 0.5)
        normal[..., 1] += np.cos(vv * np.pi * 12.0) * 0.45

    albedo, normal, ao = apply_bevel(albedo, normal, ao, uu, vv, base * 1.2, strength=0.10)
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_brass_medallion(base_hex="CFA052", seed=53):
    uu, vv = tile_grid()
    cx, cy = uu - 0.5, vv - 0.5
    r = np.hypot(cx, cy)
    theta = np.arctan2(cy, cx)
    base = hex_rgb(base_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=210, f0=255)

    aniso = 0.88 + 0.20 * np.cos(2.0 * theta - 0.7) + 0.06 * np.sin(r * 55.0)
    albedo = albedo * aniso[..., None]
    rim = (r > 0.36) & (r < 0.46)
    slot = (np.abs(cy * 0.86 - cx * 0.5) < 0.045) & (r < 0.33)
    albedo[rim] *= 0.55
    ao[rim] *= 0.55
    albedo[slot] *= 0.22
    ao[slot] *= 0.28
    s_map[slot] = 60.0
    normal[slot, 1] += 0.4
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_optic_lens(tint_hex="38A4FF", rim_hex="1B1E24", seed=67):
    uu, vv = tile_grid()
    cx, cy = uu - 0.5, vv - 0.5
    r = np.hypot(cx, cy)
    tint = hex_rgb(tint_hex)
    rim = hex_rgb(rim_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(rim, smooth=235, f0=80)

    glass = r < 0.36
    albedo[glass] = tint * (0.28 + 0.42 * (1.0 - r[glass] / 0.36))[..., None]
    # Bright multi-coated diagonal glass glint
    glint = glass & (np.exp(-(((cx + 0.13) + (cy + 0.13)) / 0.11) ** 2) > 0.35)
    albedo[glint] = np.clip(albedo[glint] * 0.4 + 175.0, 0, 255)
    s_map[glass] = 248.0
    f0_map[glass] = 95.0
    normal[glass, 0] = np.clip(cx[glass] * 1.4, -0.7, 0.7)
    normal[glass, 1] = np.clip(cy[glass] * 1.4, -0.7, 0.7)
    ao[(r >= 0.34) & (r < 0.42)] *= 0.55
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_cooling_vent(base_hex="090A0D", seed=73):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=45, f0=28)

    mesh = (np.sin(uu * np.pi * 12.0) * 0.5 + 0.5) * (np.sin(vv * np.pi * 12.0) * 0.5 + 0.5)
    soot = fbm_noise(rng, 10) * 14.0
    albedo = albedo + mesh[..., None] * 26.0 + soot[..., None] * 0.4
    ao = np.clip(0.35 + mesh * 0.5, 0.25, 0.9)
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_heat_blued_metal(base_hex="2C323C", seed=89):
    rng = np.random.default_rng(seed)
    uu, vv = tile_grid()
    base = hex_rgb(base_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(base, smooth=195, f0=255)

    streaks = rng.normal(0.0, 5.5, (TILE, 1)).astype(np.float32)
    # Heat-tempering bronze -> indigo -> gunmetal gradient near muzzle end
    temper_b = np.exp(-((vv - 0.34) / 0.22) ** 2)
    temper_w = np.exp(-((vv - 0.72) / 0.20) ** 2)
    albedo[..., 0] += temper_w * 34.0 - temper_b * 6.0 + streaks[:, 0:1]
    albedo[..., 1] += temper_w * 16.0 + temper_b * 4.0 + streaks[:, 0:1]
    albedo[..., 2] += temper_b * 38.0 - temper_w * 8.0 + streaks[:, 0:1]
    albedo, normal, ao = apply_bevel(albedo, normal, ao, uu, vv, hex_rgb("7A8699"), strength=0.15)
    return albedo, normal, ao, s_map, f0_map, e_map


def tile_plasma_emitter(core_hex="FF2418", seed=97):
    uu, vv = tile_grid()
    r = np.hypot(uu - 0.5, vv - 0.5)
    core = hex_rgb(core_hex)
    albedo, normal, ao, s_map, f0_map, e_map = make_tile_struct(core, smooth=230, f0=60, emit=210)

    hot = np.exp(-(r / 0.36) ** 2)
    grille = np.clip(np.sin(uu * np.pi * 10.0) * 0.5 + 0.65, 0.35, 1.0)
    albedo = np.clip(core * (0.65 + 0.45 * grille[..., None]) + hot[..., None] * 140.0, 0, 255)
    return albedo, normal, ao, s_map, f0_map, e_map


def write_atlas(name: str, tiles: dict):
    """Assemble 16 64x64 procedural material tiles into 256x256 diffuse, _s, and _n maps."""
    diff = np.zeros((ATLAS, ATLAS, 3), dtype=np.float32)
    spec = np.zeros((ATLAS, ATLAS, 4), dtype=np.uint8)
    norm = np.zeros((ATLAS, ATLAS, 4), dtype=np.uint8)
    spec[..., 2] = 0
    spec[..., 3] = 255
    norm[..., 0] = 128
    norm[..., 1] = 128
    norm[..., 2] = 255
    norm[..., 3] = 255

    for idx, tile in tiles.items():
        alb, n_xy, ao, sm, f0, em = tile
        x0 = (idx % 4) * TILE
        y0 = (idx // 4) * TILE
        diff[y0:y0 + TILE, x0:x0 + TILE] = np.clip(alb, 0, 255)
        spec[y0:y0 + TILE, x0:x0 + TILE, 0] = np.clip(sm, 0, 255).astype(np.uint8)
        spec[y0:y0 + TILE, x0:x0 + TILE, 1] = np.clip(f0, 0, 255).astype(np.uint8)
        spec[y0:y0 + TILE, x0:x0 + TILE, 2] = 0
        spec[y0:y0 + TILE, x0:x0 + TILE, 3] = np.clip(em, 0, 255).astype(np.uint8)

        nx = n_xy[..., 0]
        ny = n_xy[..., 1]
        nz = np.sqrt(np.clip(1.0 - nx * nx - ny * ny, 0.05, 1.0))
        norm[y0:y0 + TILE, x0:x0 + TILE, 0] = np.clip((nx * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
        norm[y0:y0 + TILE, x0:x0 + TILE, 1] = np.clip((ny * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
        norm[y0:y0 + TILE, x0:x0 + TILE, 2] = np.clip(ao * 255.0, 0, 255).astype(np.uint8)
        norm[y0:y0 + TILE, x0:x0 + TILE, 3] = 255

    out_dir = assets / "textures/item"
    out_dir.mkdir(parents=True, exist_ok=True)
    Image.fromarray(diff.astype(np.uint8), "RGB").save(out_dir / f"{name}.png")
    Image.fromarray(spec, "RGBA").save(out_dir / f"{name}_s.png")
    Image.fromarray(norm, "RGBA").save(out_dir / f"{name}_n.png")


def add_block(parts, c, y, front, rear, w, h, offset=0, rot=None):
    u, v = c % 4 * 4, c // 4 * 4
    face = dict(uv=[u + .1, v + .1, u + 3.9, v + 3.9], texture="#metal")
    if c == 7:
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


def model(name, long):
    if long:
        write_atlas(
            "aurora",
            {
                0: tile_brushed_metal("14171C", "4D5663", smooth=178, rivets=True, seed=101),
                1: tile_brushed_metal("262B33", "6D7785", smooth=196, seam=True, seed=102),
                2: tile_parkerized_metal("1C2026", "5B636E", seed=103),
                3: tile_brushed_metal("2E343D", "808B99", smooth=186, seam=True, seed=104),
                4: tile_parkerized_metal("121418", "484E57", seed=105),
                5: tile_brushed_metal("75808E", "C8D2DE", smooth=218, seed=106),
                6: tile_cooling_vent("0A0C0F", seed=107),
                7: tile_plasma_emitter("18FF54", seed=108),
                8: tile_knurled_grip("1A1D22", ribbed=True, seed=109),
                9: tile_optic_lens("22F268", "121518", seed=110),
                10: tile_heat_blued_metal("2C323B", seed=111),
            },
        )
        glow, scope_lens, grip, muzzle = 7, 9, 8, 10
    else:
        write_atlas(
            "kestrel",
            {
                0: tile_brushed_metal("16191E", "586270", smooth=182, rivets=True, seed=201),
                1: tile_brushed_metal("2B3038", "788290", smooth=198, seam=True, seed=202),
                2: tile_parkerized_metal("242830", "68707B", seed=203),
                3: tile_brushed_metal("363C45", "8B95A3", smooth=190, seam=True, seed=204),
                4: tile_parkerized_metal("14171B", "525963", seed=205),
                5: tile_brushed_metal("848E9B", "D2DCE8", smooth=220, seed=206),
                6: tile_cooling_vent("0A0B0E", seed=207),
                7: tile_plasma_emitter("FF1424", seed=208),
                8: tile_knurled_grip("1B1E23", ribbed=False, seed=209),
                9: tile_optic_lens("FF2B3A", "14161B", seed=210),
                10: tile_heat_blued_metal("313640", seed=211),
            },
        )
        glow, scope_lens, grip, muzzle = 7, 9, 8, 10

    parts = []
    block = lambda c, y, front, rear, w, h, offset=0: add_block(parts, c, y, front, rear, w, h, offset)

    block(grip, 1, 8, 11, 2.4, 7)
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
    block(glow, 8.4, 12.9, 13.1, 2.1, .56)
    for sign in (-1, 1):
        block(0, 8.22, 3.4, 10.6, .2, 1.5, sign * 2.1)
        block(glow, 8.67, 8.6, 10.3, .26, .35, sign * 2.1)
        for z in [4.6, 5.9, 7.2]:
            block(5, 8.12, z, z + .44, .49, 1.74, sign * 2)
    if long:
        block(1, 6.9, 12.8, 19, 2.8, 2.4)
        block(grip, 5.8, 17, 20, 3.2, 4.6)
        block(0, 5.6, 19.6, 20.7, 3.5, 4.9)
        block(0, 11, 4, 10, 1.45, 1.4)
        block(3, 12, 2, 12, 2, 1.95)
        for z in (1, 10.9):
            block(4, 11.65, z, z + 1.54, 2.7, 2.65)
        block(scope_lens, 12.22, 12, 12.56, 1.56, 1.56)
        block(0, 8, -11, 2, 1.72, 1.85)
        block(muzzle, 8.23, -11.4, -.2, 2.1, 1.37)
        block(glow, 8.34, -11.51, -11.38, 1.42, 1.1)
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
        block(glow, 8.32, -7.59, -7.48, 1.54, 1.24)
        block(4, 11, -1, .1, .58, 1.14)
        block(0, 11, 9, 11, 2, 1)
        block(1, 11.68, 3.5, 11.3, 1.4, 1.5)
        for z in (3, 10):
            block(0, 11.45, z, z + 1.6, 1.92, 1.95)
        block(scope_lens, 12, 11.59, 11.68, .92, .8)
        block(2, 8, -6.8, -5, 1.92, 2)
        block(muzzle, 7.71, -7.5, -6.7, 2.43, 2.52)
        block(glow, 11.32, 10.9, 11.2, 1.04, .38)
        for sign in (-1, 1):
            block(6, 6.4, 1, 6, .57, 1.34, sign * 1.55)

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
    write_atlas(
        "e11_blaster",
        {
            0: tile_parkerized_metal("1B1E23", "6D7582", seed=301),
            1: tile_brushed_metal("292E36", "7E8896", smooth=172, seam=True, seed=302),
            2: tile_brushed_metal("3C424B", "9AA5B4", smooth=194, rivets=True, seed=303),
            3: tile_knurled_grip("171A1E", ribbed=True, seed=304),
            4: tile_brushed_metal("8A94A0", "DCE5F0", smooth=222, seed=305),
            5: tile_optic_lens("FFA63A", "1A1D22", seed=306),
            6: tile_cooling_vent("08090C", seed=307),
            7: tile_plasma_emitter("FF1E28", seed=308),
            8: tile_heat_blued_metal("2B303A", seed=309),
        },
    )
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
    add_cylinder_z(parts, 8, 8.9, -9.2, -7.8, 1.58)
    add_cylinder_z(parts, 8, 8.9, -9.9, -9.2, 1.18)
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
    write_atlas(
        "dl44_blaster",
        {
            0: tile_brushed_metal("262A32", "7B8694", smooth=190, rivets=True, seed=401),
            1: tile_brushed_metal("3A404B", "929DAC", smooth=198, seam=True, seed=402),
            2: tile_brushed_metal("68707D", "C4CED9", smooth=216, rivets=True, seed=403),
            3: tile_walnut_wood("6D4325", "402411", ribbed=False, seed=404),
            4: tile_walnut_wood("58331B", "30190B", ribbed=True, seed=405),
            5: tile_brass_medallion("D4A450", seed=406),
            6: tile_cooling_vent("0A0B0E", seed=407),
            7: tile_plasma_emitter("FF2A18", seed=408),
            8: tile_optic_lens("4EA8FF", "22262E", seed=409),
            9: tile_heat_blued_metal("2E333E", seed=410),
        },
    )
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
    add_cylinder_z(parts, 8, 11.65, -1.68, -1.55, 0.78, 0.55)
    add_cylinder_z(parts, 8, 11.65, 14.45, 14.58, 0.88, 0.55)

    # Cylindrical barrel -> heavy knurled collar (with underside lug) -> flared perforated conical flash hider
    add_cylinder_z(parts, 1, 8.95, -2.8, 2.0, 0.84)
    add_cylinder_z(parts, 0, 8.95, -5.8, -2.6, 1.38)
    add_block(parts, 2, 7.05, -4.4, -3.5, 0.82, 0.68)
    # Stepped flared flash-hider cone with perforated black vent ports
    add_cylinder_z(parts, 9, 8.95, -7.2, -5.8, 1.44)
    add_cylinder_z(parts, 9, 8.95, -8.5, -7.2, 1.62)
    add_cylinder_z(parts, 9, 8.95, -9.6, -8.5, 1.78)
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
    import soundfile as sf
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

    finalize(out, mono, 0.78, 0.80)

    e11 = resample_pitch(mono, 1.08)
    t = np.arange(len(e11)) / rate
    snap_rng = np.random.default_rng(421)
    transient = np.diff(snap_rng.normal(size=len(e11)), prepend=0) * np.exp(-t * 145.0)
    transient /= max(1e-4, np.std(transient))
    finalize(out.parent / "e11_shot.ogg", np.tanh(e11 + 0.14 * transient), 0.72, 0.78)

    dl44 = resample_pitch(mono, 0.82)
    t = np.arange(len(dl44)) / rate
    punch = np.sin(2 * np.pi * np.cumsum(48.0 + 115.0 * np.exp(-t * 42.0)) / rate) * np.exp(-t * 14.0)
    finalize(out.parent / "dl44_shot.ogg", np.tanh(dl44 * 1.15 + 0.34 * punch), 0.88, 0.84)

    lance = resample_pitch(mono, 0.73)
    t = np.arange(len(lance)) / rate
    sub = np.sin(2 * np.pi * np.cumsum(44.0 + 165.0 * np.exp(-t * 28.0)) / rate) * np.exp(-t * 9.0)
    finalize(out.parent / "lance.ogg", np.tanh(lance * 1.18 + 0.42 * sub), 1.08, 0.82)


def synth():
    import soundfile as sf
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
    parser.add_argument("--all", action="store_true", help="Also regenerate non-shot combat audio.")
    parser.add_argument("--models", action="store_true", help="Regenerate all 4 blaster 256x256 textures, PBR maps, and models without touching audio.")
    args = parser.parse_args()
    (assets / "textures/item").mkdir(parents=True, exist_ok=True)

    model("kestrel", False)
    model("aurora", True)
    build_e11()
    build_dl44()

    if not args.models:
        if args.all:
            synth()
        elif UPLOADED_BLASTER.is_file():
            out = assets / "sounds/combat"
            out.mkdir(parents=True, exist_ok=True)
            build_blaster_shots_from_upload(out / "pulse.ogg", 44100)


if __name__ == "__main__":
    main()

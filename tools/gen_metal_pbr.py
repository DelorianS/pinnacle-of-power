"""Shader companion maps for every block texture (labPBR 1.3). Requires Pillow and NumPy.

Reads every texture under textures/block and writes NAME_s.png and NAME_n.png beside it.
Base textures are never touched. Rerun after adding or changing a block texture:

    python tools/gen_metal_pbr.py                    write the maps, then check them
    python tools/gen_metal_pbr.py --check            only check what is on disk
    python tools/gen_metal_pbr.py --preview OUT.png  also draw every texture beside its maps

Every block texture must appear in METAL or MATERIAL, or be made by a generator listed in OWNED, so a new one
cannot be forgotten. Metal pixels take a Finish: their relief comes from seams and rivets sunk below the painted grain.
Every other pixel takes a Surface: its relief comes from the painted shading, light raised and dark sunk.
Blocks that give off light in game list their glowing pixels in GLOW.

Specular: R smoothness; G reflectance (255 metal tinted by the base color, up to 229 a plain F0);
          B porosity (up to 64, darkens when wet) or subsurface scattering (65 and up); A emission (255 none).
Normal:   RG tilt with green pointing down the image, B ambient occlusion, A 255 (no parallax depth).
"""
from pathlib import Path
from typing import NamedTuple
import json
import shutil
import sys
import numpy as np
from PIL import Image

assets = Path(__file__).resolve().parents[1] / 'src/main/resources/assets'
root = assets / 'pinnacleofpower/textures/block'
ALBEDO = 255  # Shaders use the base color as the reflection color.
FLAT = (128, 128, 255, 255)


class Finish(NamedTuple):
    smooth: int        # Open surface.
    rough: int         # Seams, rivets and grime.
    grain: float       # How far the painted grain moves the smoothness.
    f0: int = ALBEDO   # Near-black metals need a fixed reflectance: their color alone would reflect nothing.
    bevel: float = 0   # Cast and fluted metal: painted shading also becomes relief, as on stone.


BRUSHED = Finish(186, 96, 2.6)
BRONZE = Finish(200, 104, 2.2)
POLISHED = Finish(214, 110, 1.6, 74)
FRAME = Finish(182, 120, 0, 56)
SILL = Finish(196, 120, 0, 104)
DECK = Finish(190, 120, 0, 56)
HOUSING = Finish(150, 110, 0, 48)
DULL = Finish(146, 70, 2.4)
WORN = Finish(128, 48, 3, 60)
SATIN_DARK = Finish(176, 96, 2, 70)
IRON = Finish(138, 64, 2.6, 62, .45)
CAST_BRONZE = Finish(200, 104, 2.2, ALBEDO, .5)


class Surface(NamedTuple):
    relief: float  # How strongly painted shading becomes relief.
    smooth: int
    f0: int
    pore: int      # Porosity (0-64) or subsurface scattering (65-255).


SAND = Surface(1.0, 38, 10, 48)
DUST = Surface(.9, 42, 10, 44)
CLAY = Surface(1.2, 54, 10, 28)
SALT = Surface(.9, 120, 12, 10)
ROCK = Surface(1.5, 72, 10, 12)
SNOW = Surface(.7, 128, 10, 190)
ICE = Surface(.8, 212, 5, 230)
LITTER = Surface(1.4, 28, 8, 56)
MASONRY = Surface(1.3, 96, 10, 18)
SLATE = Surface(1.1, 140, 11, 8)
MARBLE = Surface(.9, 182, 11, 4)
GLAZE = Surface(.8, 200, 12, 0)
PLASTER = Surface(.8, 48, 10, 40)
ENAMEL = Surface(.6, 178, 12, 0)
CONCRETE = Surface(.9, 70, 10, 30)
RUBBER = Surface(.5, 64, 8, 0)
FABRIC = Surface(.6, 18, 8, 50)
CERAMIC = Surface(.5, 196, 12, 0)
GLASS = Surface(.25, 236, 10, 0)
LEADED = Surface(.9, 214, 10, 0)  # Glass held in metal came.
CRYSTAL = Surface(.9, 226, 8, 210)
RIME = Surface(1.1, 150, 10, 150)
LEAF = Surface(1.0, 70, 8, 170)
DRY_LEAF = Surface(1.2, 36, 8, 120)
FUNGUS = Surface(1.1, 60, 8, 120)
WOOD = Surface(1.4, 40, 8, 40)
SCREEN = Surface(.2, 230, 10, 0)


def everything(rgb):
    return np.ones(rgb.shape[:2], bool)


def colors(*hexes):
    wanted = [[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in hexes]
    return lambda rgb: np.any([(rgb == c).all(-1) for c in wanted], axis=0)


def darker(level):
    return lambda rgb: rgb.mean(-1) < level


def frost(rgb):
    """Snow and salt painted onto rock and clay."""
    return (rgb.mean(-1) > 200) & (rgb.max(-1) - rgb.min(-1) < 40)


def warm_light(rgb):
    return (rgb[..., 0] > 225) & (rgb[..., 1] > 70)


def outside(x0, y0, x1, y1):
    """All but an inclusive rectangle, for bezels around a screen."""
    def select(rgb):
        mask = everything(rgb)
        mask[y0:y1 + 1, x0:x1 + 1] = False
        return mask
    return select


def clasps(rgb):
    mask = ~everything(rgb)
    for x in (3, 11):
        mask[5:10, x:x + 3] = True
    return mask


def bezel(rgb):
    """The monitor casing without its screen and switch strip."""
    return outside(4, 3, 27, 20)(rgb) & outside(4, 24, 27, 28)(rgb)


WINDOW = [(colors('1b202c'), FRAME), (colors('555c65'), SILL)]
SIGNS = [key + '_sign' + suffix for key in ('cyan','pink','orange') for suffix in ('','_a','_b')]
SIGN = [(outside(6, 0, 57, 63), HOUSING)]
BRASS = colors('f5cd7b', 'c38a4d', 'ad774a', 'dfa95e', '946045', 'ffe9a0')
COURT_BRONZE = colors('8b6340', '7c5331', '7d4120')
METAL = {
    "sentinel_bronze": [(everything, BRONZE)],
    "sith_frieze": [(colors("a45731", "e69844", "ffcc71"), BRONZE)],
    "sith_inlay": [(colors("a45731", "e69844", "ffcc71"), BRONZE)],
    'titanium_panel': [(everything, BRUSHED)],
    'gold_panel': [(everything, BRONZE)],
    'dark_panel': [(everything, POLISHED)],
    'amber_windows': WINDOW, 'ice_windows': WINDOW, 'night_windows': WINDOW,
    **dict.fromkeys(SIGNS, SIGN),
    'transit_pad': [(colors('112736'), DECK)],
    'apartment_steel': [(everything, SATIN_DARK)],
    'apartment_trim': [(everything, BRUSHED)],
    'apartment_duct': [(everything, DULL)],
    'apartment_corrugated_panel': [(everything, DULL)],
    'apartment_worn_panel': [(everything, WORN)],
    'apartment_case': [(clasps, BRUSHED)],
    'apartment_monitor': [(bezel, BRUSHED)],
    'apartment_terminal': [(outside(1, 1, 30, 30), BRUSHED)],
    # Sanctuary and desert court fittings.
    'bronze_inlay': [(BRASS, BRONZE)],
    'sun_brass': [(everything, CAST_BRONZE)],
    'fluted_bronze': [(everything, CAST_BRONZE)],
    'court_iron': [(everything, IRON)],
    'bronze_medallion': [(everything, IRON), (colors('bf904d', '7e512e', '8b6340', '7c5331', '4c3327'), CAST_BRONZE)],
    'pit_grille': [(colors('504137', '6f5a48', '413833'), IRON)],
    'court_lamp': [(darker(60), IRON), (COURT_BRONZE, BRONZE)],
    'watch_light': [(darker(60), IRON), (COURT_BRONZE, BRONZE)],
    'star_seal': [(colors('f5cd7b', 'c38a4d'), BRONZE)],
    'votive_lamp': [(colors('f5cd7b', 'ad774a'), BRONZE)],
    'ilum_sun_tile': [(colors('a57039', 'd8984e', 'f8c36b'), BRONZE)],
    'shift_lock': [(colors('594d43', '68625e', 'afada1'), IRON)],
}

# Non-metal pixels: one Surface, or layers of (select, Surface) where later layers win.
MATERIAL = {
    # Planet ground.
    'dune_sand': SAND, 'dune_sand_top': SAND, 'hardpan': CLAY, 'hardpan_top': CLAY,
    'salt_crust': [(everything, CLAY), (frost, SALT)], 'salt_crust_top': SALT,
    'rust_rock': ROCK, 'rust_rock_top': ROCK, 'banded_sandstone': ROCK, 'banded_sandstone_top': ROCK,
    'wind_packed_snow': SNOW, 'wind_packed_snow_top': SNOW, 'glacier_ice': ICE, 'glacier_ice_top': ICE,
    'frostbitten_rock': [(everything, ROCK), (frost, SNOW)], 'frostbitten_rock_top': [(everything, ROCK), (frost, SNOW)],
    'forest_floor': LITTER, 'forest_floor_top': LITTER, 'forest_loam': LITTER,
    'desert_pebbles': ROCK, 'leaf_litter': DRY_LEAF, 'root_tangle': WOOD, 'bracket_fungus': FUNGUS,
    'sunspine': LEAF, 'lantern_fern': LEAF, 'rime_bloom': CRYSTAL, 'ice_shards': CRYSTAL,
    # Moraband.
    'moraband_dust': DUST, 'moraband_shale': ROCK, 'shale_bed': ROCK, 'cinderstone': ROCK,
    'sunbaked_ashlar': MASONRY, 'tomb_basalt': MASONRY, 'sith_frieze': MASONRY, 'sith_inlay': MASONRY,
    'sith_runelight': MASONRY, 'captive_sunlight': GLAZE,
    # Ilum.
    'ilum_blue_schist': SLATE, 'ilum_froststone': MASONRY, 'ilum_fluted_froststone': MASONRY, 'ilum_rime': RIME,
    'ilum_star_ice': CRYSTAL, 'ilum_icicle': CRYSTAL, 'ilum_lumen': CRYSTAL, 'ilum_lumen_cap': CRYSTAL,
    **{f'ilum_{c}_prism{cap}': CRYSTAL for c in ('cyan', 'gold', 'violet') for cap in ('', '_cap')},
    'ilum_sun_tile': SLATE,
    # Sanctuary and desert court.
    'alabaster': MARBLE, 'veined_alabaster': MARBLE, 'inkstone': SLATE, 'oxblood_tile': GLAZE,
    'star_seal': SLATE, 'votive_lamp': [(everything, SLATE), (colors('3b7e8d', '73d8d8', 'cafded', 'f4ffdc'), GLASS)],
    'bronze_inlay': SLATE, 'pit_grille': ROCK, 'court_lamp': LEADED, 'watch_light': LEADED,
    'saltworn_plaster': PLASTER, 'smoked_plaster': PLASTER, 'sunbaked_plaster': PLASTER,
    # Kessel.
    'spice_vein': [(everything, ROCK), (warm_light, CRYSTAL)], 'shift_lock': RUBBER,
    # Coruscant.
    'amber_windows': GLASS, 'ice_windows': GLASS, 'night_windows': GLASS,
    **dict.fromkeys(SIGNS, ENAMEL), 'transit_pad': GLASS,
    'apartment_black': RUBBER, 'apartment_ivory': ENAMEL, 'apartment_pale_panel': ENAMEL,
    'apartment_cushion': FABRIC, 'apartment_cup': CERAMIC, 'apartment_worn': PLASTER, 'apartment_pale_floor': CONCRETE,
    'apartment_glow': GLASS, 'apartment_tube': GLASS, 'apartment_glow_panel': [(everything, GLASS), (colors('b0b4b0'), ENAMEL)],
    'apartment_haze_window': GLASS, 'apartment_viewport': GLASS,
    'apartment_case': ENAMEL, 'apartment_monitor': SCREEN, 'apartment_terminal': SCREEN,
    **{f'apartment_{kind}_{k}': ENAMEL for kind in ('counter', 'worn_counter') for k in range(3)},
}

# Light sources: (block light level, glowing pixels). Brighter pixels glow harder.
GLOW = {
    'captive_sunlight': (15, everything), 'sith_runelight': (10, warm_light),
    'ilum_lumen': (15, everything), 'ilum_lumen_cap': (15, everything),
    'ilum_star_ice': (12, colors('79cce1', 'a1e9eb', 'd6fcf5', 'ffffff')),
    'ilum_icicle': (4, everything), 'ilum_sun_tile': (5, colors('fff1b6')),
    **{f'ilum_{c}_prism{cap}': (10, everything) for c in ('cyan', 'gold', 'violet') for cap in ('', '_cap')},
    'votive_lamp': (14, colors('73d8d8', 'cafded', 'f4ffdc')), 'star_seal': (8, colors('f4ffdc', '73d8d8')),
    'court_lamp': (12, warm_light), 'watch_light': (10, colors('35a7e8', 'aef0ff')),
    'spice_vein': (6, warm_light), 'shift_lock': (9, colors('ff3531', 'ff9482', 'ffbd92', 'f59232')),
    'rime_bloom': (6, lambda rgb: rgb.mean(-1) > 180), 'lantern_fern': (8, colors('9fe07a', 'e9ffb0', 'c5f27f')),
    'amber_windows': (9, colors('f1ae4a', 'ffcf6b', 'e5a23e', 'db9834')),
    'ice_windows': (8, colors('77c8ed', '98e9ff', '6bbce1', '61b2d7')),
    **dict.fromkeys(SIGNS, (14, lambda rgb: rgb.max(-1) > 150)),
    'transit_pad': (13, colors('20bace', '6deeff', 'c4feff')),
    'apartment_glow': (15, everything), 'apartment_tube': (15, everything), 'apartment_haze_window': (11, everything),
    'apartment_glow_panel': (14, lambda rgb: rgb.mean(-1) > 220),
}

# Textures whose maps another generator draws by hand.
OWNED = {'night_fittings': 'gen_night_fittings.py', **dict.fromkeys(('archive_light', 'midnight_marble', 'sunstone_marble', 'temple_bronze',
                          'temple_flute', 'temple_light', 'temple_travertine'), 'gen_temple.py'),
         'bespin_fittings': 'gen_bespin_fittings.py', **{f'kamino/kamino_{n}': 'gen_kamino.py' for n in (
    'beacon', 'console', 'grate', 'plating', 'rib', 'runway', 'shell', 'stripe')}}


def names():
    return sorted(str(p.relative_to(root).with_suffix('').as_posix()) for p in root.rglob('*.png')
                  if p.stem[-2:] not in ('_s', '_n'))


def covered(name):
    return name in METAL or name in MATERIAL


def frames(name, height, width):
    """Frame height of an animation strip, so relief never wraps between frames."""
    meta = root / (name + '.png.mcmeta')
    animation = json.loads(meta.read_text(encoding='utf-8')).get('animation') if meta.exists() else None
    if animation is None:
        return height
    return animation.get('height', min(width, height))


def layers(spec):
    return [(everything, spec)] if isinstance(spec, Surface) else spec


def surface_height(rgba, wrap=True):
    """Painted shading as height: light raised, dark sunk, in standard deviations of the opaque pixels."""
    light = rgba[..., :3] @ [.299, .587, .114]
    if wrap:
        blur = (4 * light + sum(np.roll(light, s, a) for s in (-1, 1) for a in (0, 1))) / 8
    else:
        padded = np.pad(light, 1, mode='edge')
        blur = (4 * light + padded[:-2, 1:-1] + padded[2:, 1:-1] + padded[1:-1, :-2] + padded[1:-1, 2:]) / 8
    opaque = rgba[..., 3] > 0
    if not opaque.any():
        return np.zeros(light.shape)
    return (blur - blur[opaque].mean()) / (blur[opaque].std() + 10)


def slopes(h, wrap):
    if wrap:
        return (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * .3, (np.roll(h, -1, 0) - np.roll(h, 1, 0)) * .3
    padded = np.pad(h, 1, mode='edge')
    return (padded[1:-1, 2:] - padded[1:-1, :-2]) * .3, (padded[2:, 1:-1] - padded[:-2, 1:-1]) * .3


def dielectric(rgba, spec, wrap=True, lift=None):
    """labPBR specular and normal maps for non-metal pixels. Also used by gen_natural_blend.py for its tiles."""
    rgba = np.asarray(rgba).astype(float)
    rgb = rgba[..., :3].astype(int)
    shape = rgba.shape[:2]
    relief, smooth, f0, pore = (np.zeros(shape) for _ in range(4))
    for select, surface in layers(spec):
        mask = select(rgb)
        relief[mask], smooth[mask], f0[mask], pore[mask] = surface.relief, surface.smooth, surface.f0, surface.pore
    h = surface_height(rgba, wrap) * relief
    if lift is not None:
        h = h + lift
    dx, dy = slopes(h, wrap)
    tilt = np.hypot(dx, dy)
    scale = np.where(tilt > .55, .55 / np.maximum(tilt, 1e-6), 1)
    dx, dy = dx * scale, dy * scale
    length = np.sqrt(dx * dx + dy * dy + 1)
    normal = np.zeros(shape + (4,), 'uint8')
    normal[..., 0] = (128 - 127 * dx / length).round()
    normal[..., 1] = (128 - 127 * dy / length).round()
    normal[..., 2] = (255 - 60 * np.clip(-h / 2.2, 0, 1)).round()
    normal[..., 3] = 255
    specular = np.zeros(shape + (4,), 'uint8')
    specular[..., 0] = np.clip(smooth + 8 * np.clip(h, -1.5, 1.5), 0, 250).round()
    specular[..., 1] = f0
    specular[..., 2] = pore
    specular[..., 3] = 255
    clear = rgba[..., 3] == 0
    normal[clear] = FLAT
    specular[clear] = 0, 0, 0, 255
    return specular, normal


def glow(rgba, level, select):
    """labPBR emission (0-254) for the glowing pixels, 255 elsewhere."""
    rgb = rgba[..., :3].astype(int)
    mask = select(rgb) & (rgba[..., 3] > 0)
    emission = np.full(rgb.shape[:2], 255)
    if mask.any():
        light = rgb.mean(-1)
        low, high = light[mask].min(), light[mask].max()
        strength = .55 + .45 * (light - low) / max(high - low, 1)
        emission[mask] = np.clip(254 * level / 15 * strength, 1, 254).round()[mask]
    return emission


def maps(name):
    rgba = np.asarray(Image.open(root / (name + '.png')).convert('RGBA')).astype(int)
    height, width = rgba.shape[:2]
    specular = np.zeros((height, width, 4), 'uint8')
    normal = np.zeros((height, width, 4), 'uint8')
    specular[..., 3] = 255
    normal[:] = FLAT
    step = frames(name, height, width)
    for top in range(0, height, step):
        part = slice(top, top + step)
        rgb = rgba[part, :, :3]
        metal = np.zeros(rgb.shape[:2], bool)
        if name in MATERIAL:
            specular[part], normal[part] = dielectric(rgba[part], MATERIAL[name])
        light = rgb.mean(-1)
        depth = np.zeros(light.shape)
        for select, finish in METAL.get(name, []):
            mask = select(rgb) & (rgba[part, :, 3] > 0)
            if not mask.any():
                raise SystemExit(f'{name}: a metal mask no longer matches the base texture')
            metal |= mask
            # Painted shading is the only relief there is: grain stays near the median, seams and rivets sit well below it.
            tone = light - np.median(light[mask])
            sunk = np.clip((-tone - 9) / 14, 0, 1)
            smooth = finish.smooth + finish.grain * np.clip(tone, -8, 12)
            smooth += (finish.rough - smooth) * sunk ** .5
            specular[part][..., 0][mask] = np.clip(smooth, 0, 250).round()[mask]
            specular[part][..., 1][mask] = finish.f0
            specular[part][..., 2][mask] = 0
            depth[mask] = -sunk[mask]
            if finish.bevel:
                cast = np.clip(tone / (light[mask].std() + 10), -1.5, 1.5)
                depth[mask] += finish.bevel * cast[mask]
        if metal.any():
            dx = (np.roll(depth, -1, 1) - np.roll(depth, 1, 1)) * .22
            dy = (np.roll(depth, -1, 0) - np.roll(depth, 1, 0)) * .22
            tilt = np.hypot(dx, dy)
            scale = np.where(tilt > .55, .55 / np.maximum(tilt, 1e-6), 1)
            dx, dy = dx * scale, dy * scale
            length = np.sqrt(dx * dx + dy * dy + 1)
            for channel, slope in ((0, dx), (1, dy)):
                normal[part][..., channel][metal] = (128 - 127 * slope / length).round()[metal]
            normal[part][..., 2][metal] = np.clip(255 + 70 * np.minimum(depth, 0), 128, 255).round()[metal]
        if name in GLOW:
            specular[part][..., 3] = glow(rgba[part], *GLOW[name])
    return specular, normal


def write():
    for name in names():
        meta = root / (name + '.png.mcmeta')
        if covered(name):
            for suffix, pixels in zip('sn', maps(name)):
                path = root / f'{name}_{suffix}.png'
                Image.fromarray(pixels).save(path, optimize=True)
                if meta.exists():
                    shutil.copyfile(meta, path.with_name(path.name + '.mcmeta'))
    # Oculus mipmaps metal codes without blending them only when the format is declared.
    path = assets / 'minecraft/optifine/texture.properties'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b'format=lab-pbr/1.3\n')
    # Without a shader loader the game would stitch the maps into the block atlas as unused sprites.
    # Other sources in the file belong to other features and are kept.
    path = assets / 'minecraft/atlases/blocks.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    rule = {'type': 'minecraft:filter', 'pattern': {'namespace': '^pinnacleofpower$', 'path': '^block/.+_[ns]$'}}
    atlas = json.loads(path.read_text(encoding='utf-8')) if path.exists() else {'sources': []}
    if rule not in atlas['sources']:
        atlas['sources'].append(rule)
        path.write_bytes((json.dumps(atlas, indent=2) + '\n').encode('utf-8'))


def check():
    errors = []
    present = names()
    for name in present:
        if name in OWNED:
            if covered(name):
                errors.append(f'{name}: drawn by {OWNED[name]}, so leave it out of METAL and MATERIAL')
        elif not covered(name):
            errors.append(f'{name}: list it in METAL or MATERIAL')
    for table, label in ((METAL, 'METAL'), (MATERIAL, 'MATERIAL'), (GLOW, 'GLOW')):
        for name in sorted(set(table) - set(present)):
            errors.append(f'{name}: in {label} but there is no such texture')
    for path in sorted(root.rglob('*_[sn].png*')):
        name = str(path.relative_to(root).as_posix()).split('.')[0][:-2]
        if name not in present or not (covered(name) or name in OWNED):
            errors.append(f'{path.name}: no base texture it belongs to')
    for name in present:
        if name in OWNED:
            print(f'  {name:28} drawn by {OWNED[name]}')
            continue
        if not covered(name):
            continue
        base = root / (name + '.png')
        meta = root / (name + '.png.mcmeta')
        loaded = []
        for suffix in 'sn':
            path = root / f'{name}_{suffix}.png'
            if not path.exists():
                errors.append(f'{path.name}: missing')
                continue
            image = Image.open(path)
            if image.mode != 'RGBA' or image.size != Image.open(base).size:
                errors.append(f'{path.name}: {image.mode} {image.size} does not match the base')
                continue
            copy = path.with_name(path.name + '.mcmeta')
            if meta.exists() != copy.exists() or meta.exists() and meta.read_bytes() != copy.read_bytes():
                errors.append(f'{copy.name}: animation differs from the base')
            loaded.append(np.asarray(image).astype(int))
        if len(loaded) < 2:
            continue
        s, n = loaded
        g = s[..., 1]
        if not ((g == ALBEDO) | (g <= 229)).all():
            errors.append(f'{name}_s: reserved reflectance value')
        if name not in GLOW and (s[..., 3] != 255).any():
            errors.append(f'{name}_s: glows, but the block gives off no light')
        if name in GLOW and (s[..., 3] == 255).all():
            errors.append(f'{name}_s: GLOW matches no pixels')
        tilt = np.hypot(n[..., 0] - 128, n[..., 1] - 128) / 127
        if (tilt > .5).any() or (n[..., 2] < 128).any() or (n[..., 3] != 255).any():
            errors.append(f'{name}_n: normal out of range')
        if any((a != b).any() for a, b in zip(loaded, maps(name))):
            errors.append(f'{name}: maps are stale, rerun without --check')
        metal = g == ALBEDO
        r = s[..., 0]
        lit = (s[..., 3] < 255).mean()
        print(f'  {name:28} {metal.mean():4.0%} tinted metal, smoothness {r.min()}-{r.max()}, '
              f'tilt {tilt.max():.2f}' + (f', {lit:.0%} glowing' if lit else ''))
    for error in errors:
        print('ERROR ' + error)
    return not errors


def preview(out):
    """Each texture beside its normal map and its smoothness, reflectance and emission, four times size."""
    from PIL import ImageDraw
    shown = [n for n in names() if covered(n)]
    scale, gap = 4, 8
    cell = 16 * scale
    width = 4 * cell + 3 * 2 + 190
    sheet = Image.new('RGB', (2 * width, ((len(shown) + 1) // 2) * (cell + gap)), '#262626')
    pen = ImageDraw.Draw(sheet)
    for i, name in enumerate(shown):
        base = Image.open(root / f'{name}.png').convert('RGBA')
        s = np.asarray(Image.open(root / f'{name}_s.png')).astype(int)
        n = Image.open(root / f'{name}_n.png').convert('RGB')
        emission = np.where(s[..., 3] == 255, 0, s[..., 3])
        panels = [base, n, Image.fromarray(np.stack([s[..., 0], np.minimum(s[..., 1], 229), emission], -1).astype('uint8'))]
        x, y = (i % 2) * width, (i // 2) * (cell + gap)
        pen.text((x + 2, y + 2), name, fill='white')
        for k, panel in enumerate(panels):
            backed = Image.new('RGBA', panel.size, (58, 58, 58, 255))
            backed.alpha_composite(panel.convert('RGBA'))
            side = min(panel.size)
            backed = backed.crop((0, 0, side, side)).resize((cell, cell), Image.NEAREST)
            sheet.paste(backed.convert('RGB'), (x + 190 + k * (cell + 2), y))
    sheet.save(out)


if __name__ == '__main__':
    args = sys.argv[1:]
    if '--check' not in args:
        write()
    ok = check()
    if '--preview' in args:
        preview(args[args.index('--preview') + 1])
    sys.exit(0 if ok else 1)

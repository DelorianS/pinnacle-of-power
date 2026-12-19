"""Shader companion maps for the metal block textures (labPBR 1.3). Requires Pillow and NumPy.

Reads every texture under textures/block and writes NAME_s.png and NAME_n.png beside the metal ones.
Base textures are never touched. Rerun after adding or changing a block texture:

    python tools/gen_metal_pbr.py            write the maps, then check them
    python tools/gen_metal_pbr.py --check    only check what is on disk

Every block texture must appear in METAL or PLAIN, so a new one cannot be forgotten.

Specular: R smoothness, G reflectance (255 metal tinted by the base color, up to 229 a plain F0), B 0, A 255 (no glow).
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


class Finish(NamedTuple):
    smooth: int        # Open surface.
    rough: int         # Seams, rivets and grime.
    grain: float       # How far the painted grain moves the smoothness.
    f0: int = ALBEDO   # Near-black metals need a fixed reflectance: their color alone would reflect nothing.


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


def everything(rgb):
    return np.ones(rgb.shape[:2], bool)


def colors(*hexes):
    wanted = [[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in hexes]
    return lambda rgb: np.any([(rgb == c).all(-1) for c in wanted], axis=0)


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
SIGN = [(colors('121425'), HOUSING)]
METAL = {
    "sentinel_bronze": [(everything, BRONZE)],
    "sith_frieze": [(colors("a45731", "e69844", "ffcc71"), BRONZE)],
    "sith_inlay": [(colors("a45731", "e69844", "ffcc71"), BRONZE)],
    'titanium_panel': [(everything, BRUSHED)],
    'gold_panel': [(everything, BRONZE)],
    'dark_panel': [(everything, POLISHED)],
    'amber_windows': WINDOW, 'ice_windows': WINDOW, 'night_windows': WINDOW,
    'cyan_sign': SIGN, 'pink_sign': SIGN, 'orange_sign': SIGN,
    'transit_pad': [(colors('112736'), DECK)],
    # Coruscant apartments. Skipped until gen_apartments.py has written the textures.
    'apartment_steel': [(everything, SATIN_DARK)],
    'apartment_trim': [(everything, BRUSHED)],
    'apartment_duct': [(everything, DULL)],
    'apartment_corrugated_panel': [(everything, DULL)],
    'apartment_worn_panel': [(everything, WORN)],
    'apartment_case': [(clasps, BRUSHED)],
    'apartment_monitor': [(bezel, BRUSHED)],
    'apartment_terminal': [(outside(1, 1, 30, 30), BRUSHED)],
}
PLAIN = {
    "moraband_dust": "dust", "moraband_shale": "stone", "shale_bed": "stone",
    "cinderstone": "stone", "sunbaked_ashlar": "stone", "tomb_basalt": "stone",
    "sith_runelight": "light", "captive_sunlight": "light",
    'sunspine': 'plant', 'rime_bloom': 'plant', 'lantern_fern': 'plant',
    'apartment_black': 'rubber and plastic', 'apartment_ivory': 'enamel', 'apartment_pale_panel': 'enamel',
    'apartment_cushion': 'fabric', 'apartment_cup': 'ceramic', 'apartment_worn': 'old enamel', 'apartment_pale_floor': 'concrete',
    'apartment_glow': 'light', 'apartment_tube': 'light', 'apartment_glow_panel': 'light',
    'apartment_haze_window': 'glass', 'apartment_viewport': 'glass',
    **{f'apartment_{kind}_{k}': 'enamel' for kind in ('counter', 'worn_counter') for k in range(3)},
}


def names():
    return sorted(p.stem for p in root.glob('*.png') if p.stem[-2:] not in ('_s', '_n'))


def frames(name, height, width):
    """Frame height of an animation strip, so relief never wraps between frames."""
    meta = root / (name + '.png.mcmeta')
    animation = json.loads(meta.read_text(encoding='utf-8')).get('animation') if meta.exists() else None
    if animation is None:
        return height
    return animation.get('height', min(width, height))


def maps(name):
    rgba = np.asarray(Image.open(root / (name + '.png')).convert('RGBA')).astype(int)
    height, width = rgba.shape[:2]
    specular = np.zeros((height, width, 4), 'uint8')
    normal = np.zeros((height, width, 4), 'uint8')
    specular[..., 3] = 255
    normal[:] = 128, 128, 255, 255
    step = frames(name, height, width)
    for top in range(0, height, step):
        part = slice(top, top + step)
        rgb = rgba[part, :, :3]
        light = rgb.mean(-1)
        depth = np.zeros(light.shape)
        metal = np.zeros(light.shape, bool)
        for select, finish in METAL[name]:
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
            depth[mask] = -sunk[mask]
        dx = (np.roll(depth, -1, 1) - np.roll(depth, 1, 1)) * .22
        dy = (np.roll(depth, -1, 0) - np.roll(depth, 1, 0)) * .22
        length = np.sqrt(dx * dx + dy * dy + 1)
        for channel, slope in ((0, dx), (1, dy)):
            normal[part][..., channel][metal] = (128 - 127 * slope / length).round()[metal]
        normal[part][..., 2][metal] = (255 + 70 * depth).round()[metal]
    return specular, normal


def write():
    for name in names():
        meta = root / (name + '.png.mcmeta')
        if name in METAL:
            for suffix, pixels in zip('sn', maps(name)):
                path = root / f'{name}_{suffix}.png'
                Image.fromarray(pixels).save(path, optimize=True)
                if meta.exists():
                    shutil.copyfile(meta, path.with_name(path.name + '.mcmeta'))
    # Oculus mipmaps metal codes without blending them only when the format is declared.
    path = assets / 'minecraft/optifine/texture.properties'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text('format=lab-pbr/1.3\n', encoding='utf-8', newline='\n')
    # Without a shader loader the game would stitch the maps into the block atlas as unused sprites.
    path = assets / 'minecraft/atlases/blocks.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    rule = {'type': 'minecraft:filter', 'pattern': {'namespace': '^pinnacleofpower$', 'path': '^block/.+_[ns]$'}}
    path.write_text(json.dumps({'sources': [rule]}, indent=2) + '\n', encoding='utf-8', newline='\n')


def check():
    errors = []
    present = names()
    for name in present:
        if (name in METAL) == (name in PLAIN):
            errors.append(f'{name}: list it in METAL or in PLAIN')
    for path in sorted(root.glob('*_[sn].png*')):
        name = path.name.split('.')[0][:-2]
        if name not in present or name not in METAL:
            errors.append(f'{path.name}: no metal base texture')
    for name in present:
        if name not in METAL:
            print(f'  {name:28} skipped: {PLAIN.get(name, "unlisted")}')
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
        metal = s[..., 1] > 0
        g = s[..., 1][metal]
        if not metal.any() or not ((g == ALBEDO) | (g <= 229)).all():
            errors.append(f'{name}_s: reserved reflectance value')
        if s[..., 0][~metal].any() or s[..., 2].any() or (s[..., 3] != 255).any():
            errors.append(f'{name}_s: stray values outside the metal, or glow')
        tilt = np.hypot(n[..., 0] - 128, n[..., 1] - 128) / 127
        if (tilt > .5).any() or (n[..., 2] < 128).any() or (n[..., 3] != 255).any() or (n[~metal] != [128, 128, 255, 255]).any():
            errors.append(f'{name}_n: normal out of range')
        if any((a != b).any() for a, b in zip(loaded, maps(name))):
            errors.append(f'{name}: maps are stale, rerun without --check')
        r = s[..., 0][metal]
        print(f'  {name:28} {metal.mean():4.0%} metal, smoothness {r.min()}-{r.max()}, reflectance {sorted(set(g.tolist()))}, tilt {tilt.max():.2f}')
    waiting = sorted(set(METAL) - set(present))
    if waiting:
        print('  not in this checkout: ' + ', '.join(waiting))
    for error in errors:
        print('ERROR ' + error)
    return not errors


if __name__ == '__main__':
    if '--check' not in sys.argv[1:]:
        write()
    sys.exit(0 if check() else 1)

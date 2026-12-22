"""Natural Blend: an optional client pack of connected textures for the planet terrain. Requires Pillow and NumPy.

    python tools/gen_natural_blend.py                    write the pack, then check it
    python tools/gen_natural_blend.py --check            only check what is on disk
    python tools/gen_natural_blend.py --preview OUT.png  also draw terrain scenes, before and after

The pack lives in src/main/resources/natural_blend and is offered in the Resource Packs screen when Continuity is
installed. It reads the mod's own block textures and never changes them. Three things blend the terrain:

  repeat   Each flat surface becomes one seamless 48x48 picture cut into 3x3 tiles, so the 16-pixel grid disappears.
           Banded rock sides repeat only sideways (3x1), so every stratum keeps its height.
  overlay  Loose ground spills onto its neighbour with a ragged fringe: sand over clay, salt and rock; packed snow over
           ice and rock; needles over loam; ash dust over shale.
  top      Salt crust and frostbitten rock draw their white cap only on the highest block of a stack.

Normal maps: Continuity renames tiles kept under optifine/, and Oculus would then look for maps that do not exist.
Every tile here lives under textures/, so its sprite keeps a plain name and NAME_n.png and NAME_s.png beside it load.
Tile maps come from gen_metal_pbr.py with the same MATERIAL as the block's own texture, whose maps the mod ships,
so blended and plain faces are lit alike.
"""
from pathlib import Path
from typing import NamedTuple
import json
import shutil
import sys
import numpy as np
from PIL import Image
from gen_metal_pbr import MATERIAL, dielectric

resources = Path(__file__).resolve().parents[1] / 'src/main/resources'
source = resources / 'assets/pinnacleofpower/textures/block'
pack = resources / 'natural_blend'
assets = pack / 'assets/pinnacleofpower'
tiles_root = assets / 'textures/block/natural_blend'
ctm_root = assets / 'optifine/ctm/natural_blend'
NS = 'pinnacleofpower'


# name: repeat width and height, or None for a texture that only gets a top tile. Materials come from gen_metal_pbr.
TEXTURES = {
    'dune_sand_top': (3, 3), 'dune_sand': (3, 3),
    'hardpan_top': (3, 3), 'hardpan': (3, 1),
    'salt_crust_top': (3, 3), 'salt_crust': None,
    'rust_rock_top': (3, 3), 'rust_rock': (3, 1),
    'banded_sandstone_top': (3, 3), 'banded_sandstone': (3, 1),
    'wind_packed_snow_top': (3, 3), 'wind_packed_snow': (3, 3),
    'glacier_ice_top': (3, 3), 'glacier_ice': (3, 1),
    'frostbitten_rock_top': (3, 3), 'frostbitten_rock': None,
    'forest_floor_top': (3, 3), 'forest_floor': None, 'forest_loam': (3, 3),
    'moraband_dust': (3, 3), 'moraband_shale': (3, 1), 'shale_bed': (3, 3),
    'cinderstone': (3, 3),
}

# Side textures with a white cap: (cap rows, first row of plain body copied over them) for the capless tile.
CAPS = {'salt_crust': (4, 8), 'frostbitten_rock': (3, 8)}
CAP_BLOCKS = {'salt_crust': 'salt_crust', 'frostbitten_rock': 'frostbitten_rock'}


class Spill(NamedTuple):
    block: str        # The loose block that spreads.
    top: str          # Its texture for the fringe on top faces.
    side: object      # Its texture for the fringe on side faces, or None to stay off walls.
    onto: tuple       # Blocks that receive the fringe.


SPILLS = [
    Spill('dune_sand', 'dune_sand_top', 'dune_sand',
          ('hardpan', 'salt_crust', 'rust_rock', 'banded_sandstone',
           'minecraft:sand', 'minecraft:sandstone', 'minecraft:smooth_sandstone')),
    Spill('salt_crust', 'salt_crust_top', None, ('hardpan',)),
    Spill('wind_packed_snow', 'wind_packed_snow_top', 'wind_packed_snow',
          ('glacier_ice', 'frostbitten_rock', 'minecraft:ice', 'minecraft:packed_ice', 'minecraft:stone')),
    Spill('forest_floor', 'forest_floor_top', None,
          ('forest_loam', 'minecraft:dirt', 'minecraft:coarse_dirt', 'minecraft:grass_block', 'minecraft:rooted_dirt')),
    Spill('moraband_dust', 'moraband_dust', 'moraband_dust', ('moraband_shale', 'cinderstone')),
]

# Blockstates that spin their model at random. Spun tiles would break the repeat seams, so the pack keeps them still.
STILL = ['hardpan', 'forest_floor', 'frostbitten_rock', 'salt_crust', 'rust_rock']

# Continuity's overlay tiles, by the texture edges that carry a fringe; one letter pair alone is a corner blob.
OVERLAY = ['C:DR', 'D', 'C:LD', 'DR', 'LD', 'LDR', 'LDU', 'R', 'LDRU', 'L', 'RU', 'LU', 'DRU', 'LRU', 'C:RU', 'U', 'C:LU']


def load(name):
    return np.asarray(Image.open(source / f'{name}.png').convert('RGBA')).astype(float)


def rng(text):
    return np.random.default_rng(sum((i + 1) * ord(c) for i, c in enumerate(text)))


def wave(random, size, period, terms=3):
    """Smooth noise that repeats every period pixels, in -1..1."""
    t = np.arange(size) * 2 * np.pi / period
    out = sum(random.uniform(.4, 1) / k * np.sin(k * t + random.uniform(0, 2 * np.pi)) for k in range(1, terms + 1))
    return out / np.abs(out).max()


# ---------------------------------------------------------------------------------------------------- repeat tiles

def quilt(name, width, height):
    """A seamless picture of width x height blocks made from shifted copies of the texture, joined along cheap seams."""
    base = load(name)
    random = rng(name)
    size_x, size_y = 16 * width, 16 * height
    ys, xs = np.mgrid[0:size_y, 0:size_x]
    shift_y = height > 1

    def copy(offset):
        return base[(ys + offset[1]) % 16, (xs + offset[0]) % 16]

    cells = [(cx, cy) for cy in range(height) for cx in range(width)]
    offsets = {}
    band = 4
    for cell in cells:
        cx, cy = cell
        neighbours = [((cx - 1) % width, cy), ((cx + 1) % width, cy)]
        if shift_y:
            neighbours += [(cx, (cy - 1) % height), (cx, (cy + 1) % height)]
        placed = [n for n in neighbours if n in offsets and n != cell]
        scored = []
        for oy in (range(16) if shift_y else [0]):
            for ox in range(16):
                too_close = False
                for n in offsets.values():
                    dx, dy = (ox - n[0]) % 16, (oy - n[1]) % 16
                    if min(dx, 16 - dx) <= 2 and min(dy, 16 - dy) <= 2:
                        too_close = True
                if too_close:
                    continue
                candidate = copy((ox, oy))
                cost = 0.
                for n in placed:
                    other = copy(offsets[n])
                    mask = boundary_band(cell, n, width, height, band, xs, ys)
                    cost += np.abs(candidate - other)[mask].sum()
                scored.append((cost, ox, oy))
        scored.sort()
        pick = scored[random.integers(0, min(4, len(scored)))]
        offsets[cell] = pick[1], pick[2]

    copies = np.stack([copy(offsets[c]) for c in cells])
    home = (ys // 16) * width + xs // 16
    labels = home.copy()
    # Pixels near a cell edge may take a neighbouring copy; a few sweeps settle each seam where the copies agree.
    allowed = [{int(home[y, x])} for y in range(size_y) for x in range(size_x)]
    for y in range(size_y):
        for x in range(size_x):
            for dx, dy in ((-band, 0), (band, 0), (0, -band), (0, band)):
                if dy and not shift_y:
                    continue
                allowed[y * size_x + x].add(int(home[(y + dy) % size_y, (x + dx) % size_x]))
    for _ in range(8):
        for y in range(size_y):
            for x in range(size_x):
                options = allowed[y * size_x + x]
                if len(options) == 1:
                    continue
                best, best_cost = labels[y, x], None
                for label in options:
                    cost = 0.
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        qx, qy = (x + dx) % size_x, (y + dy) % size_y
                        other = labels[qy, qx]
                        if other != label:
                            cost += 4 + np.abs(copies[label, y, x] - copies[other, y, x]).sum() \
                                + np.abs(copies[label, qy, qx] - copies[other, qy, qx]).sum()
                    if label != home[y, x]:
                        cost += 2
                    if best_cost is None or cost < best_cost:
                        best, best_cost = label, cost
                labels[y, x] = best
    out = np.take_along_axis(copies, labels[None, ..., None], 0)[0]
    # A faint change of tone over the whole picture hides the grid better than any shuffle.
    tone = wave(random, size_x, size_x, 2)[None, :] * .6
    tone = tone + (wave(random, size_y, size_y, 2)[:, None] * .4 if shift_y else 0)
    out[..., :3] *= 1 + .03 * tone[..., None]
    return np.clip(out.round(), 0, 255)


def boundary_band(cell, other, width, height, band, xs, ys):
    """Pixels within band of the shared edge between two neighbouring cells, on the torus."""
    (cx, cy), (ox, oy) = cell, other
    size_x, size_y = 16 * width, 16 * height
    if cy == oy and cx != ox:
        edge = 16 * max(cx, ox) if abs(cx - ox) == 1 else 0
        dist = np.minimum((xs - edge) % size_x, (edge - xs) % size_x)
        return (dist < band) & (ys // 16 == cy)
    edge = 16 * max(cy, oy) if abs(cy - oy) == 1 else 0
    dist = np.minimum((ys - edge) % size_y, (edge - ys) % size_y)
    return (dist < band) & (xs // 16 == cx)


# ---------------------------------------------------------------------------------------------------- maps

# ---------------------------------------------------------------------------------------------------- overlay tiles

def profiles(name, face):
    """How far the fringe reaches in from each texture edge, one value per pixel along it. Repeats every block."""
    random = rng(name + face)
    reach = {'L': 3., 'R': 3., 'U': 3., 'D': 3.}
    swing = 1.6
    if face == 'side':
        # On walls loose ground hangs down from above and barely climbs up from below.
        reach.update(U=4.2, D=1.6, L=2.4, R=2.4)
    return {e: np.clip(reach[e] + swing * wave(random, 16, 16), 1, 6.5) for e in 'LRUD'}


def fringe(name, face, spec):
    """Alpha mask for one overlay tile."""
    reach = profiles(name, face)
    ys, xs = np.mgrid[0:16, 0:16] + .5
    depth = {'L': xs, 'R': 16 - xs, 'U': ys, 'D': 16 - ys}
    along = {'L': reach['L'][ys.astype(int)], 'R': reach['R'][ys.astype(int)],
             'U': reach['U'][xs.astype(int)], 'D': reach['D'][xs.astype(int)]}
    grain = rng(name + face + 'grain').random((16, 16))
    mask = np.zeros((16, 16), bool)
    if spec.startswith('C:'):
        a, b = spec[2:]
        cx = 0 if 'L' in (a, b) else 16
        cy = 0 if 'U' in (a, b) else 16
        r = np.hypot(xs - cx, ys - cy)
        angle = np.arctan2(ys - cy, xs - cx)
        # Each edge's reach where it meets this corner, so a fringe running past the corner rounds it off.
        ends = [reach[e][15 if (cy if e in 'LR' else cx) else 0] for e in (a, b)]
        radius = sum(ends) / 2 + .8 + .5 * np.sin(3 * angle + len(name))
        mask |= r < radius
        mask |= (r < radius + 1.8) & (grain < .35 * np.exp(-(r - radius)))
        return mask
    for e in spec:
        mask |= depth[e] < along[e]
        beyond = depth[e] - along[e]
        mask |= (beyond > 0) & (beyond < 2.5) & (grain < .4 * np.exp(-beyond / 1.1))
    for a, b in (('L', 'U'), ('L', 'D'), ('R', 'U'), ('R', 'D')):
        if a in spec and b in spec:
            # Fill the inner corner so two fringes meet in a curve.
            mask |= (depth[a] - along[a]) + (depth[b] - along[b]) < 1.6
    return mask


def overlay_tiles(texture, face):
    base = load(texture)
    tiles = []
    for spec in OVERLAY:
        mask = fringe(texture, face, spec)
        rgba = base.copy()
        # The fringe's own rim sits a shade darker, as a lip of loose ground would.
        inside = np.pad(mask, 1, mode='edge')
        rim = mask & ~(inside[:-2, 1:-1] & inside[2:, 1:-1] & inside[1:-1, :-2] & inside[1:-1, 2:])
        rgba[..., :3] *= np.where(rim, .9, 1)[..., None]
        rgba[..., 3] = np.where(mask, 255, 0)
        rgba = np.clip(rgba.round(), 0, 255)
        # Ground heaped at the edge leans outward in the normal map, so shaders light a real lip.
        lift = thickness(mask) * .6
        tiles.append((rgba, dielectric(rgba, MATERIAL[texture], wrap=False, lift=lift)))
    return tiles


def thickness(mask):
    steps = np.zeros(mask.shape)
    layer = mask.copy()
    for _ in range(3):
        steps += layer
        padded = np.pad(layer, 1, mode='edge')
        layer = layer & padded[:-2, 1:-1] & padded[2:, 1:-1] & padded[1:-1, :-2] & padded[1:-1, 2:]
    return steps


# ---------------------------------------------------------------------------------------------------- writing

def save(rgba, path, spec=None, pbr=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(rgba.astype('uint8')).save(path, optimize=True)
    specular, normal = pbr if pbr is not None else dielectric(rgba, spec)
    Image.fromarray(specular).save(path.with_name(path.stem + '_s.png'), optimize=True)
    Image.fromarray(normal).save(path.with_name(path.stem + '_n.png'), optimize=True)


def block_id(name):
    return name if ':' in name else f'{NS}:{name}'


def properties(path, lines):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(('\n'.join(f'{k}={v}' for k, v in lines) + '\n').encode('utf-8'))


def tile_ids(folder, count):
    return ' '.join(f'{NS}:block/natural_blend/{folder}/{i}' for i in range(count))


def write():
    if pack.exists():
        shutil.rmtree(pack)
    (pack / 'pack.mcmeta').parent.mkdir(parents=True, exist_ok=True)
    meta = {'pack': {'pack_format': 15, 'description': 'Seamless planet ground with soft edges between soils. Needs Continuity.'}}
    (pack / 'pack.mcmeta').write_bytes((json.dumps(meta, indent=2) + '\n').encode('utf-8'))

    for name, repeat in TEXTURES.items():
        if repeat is None:
            continue
        width, height = repeat
        big = quilt(name, width, height)
        specular, normal = dielectric(big, MATERIAL[name])
        for i in range(width * height):
            x, y = 16 * (i % width), 16 * (i // width)
            part = (slice(y, y + 16), slice(x, x + 16))
            save(big[part], tiles_root / name / f'{i}.png', pbr=(specular[part], normal[part]))
        properties(ctm_root / 'repeat' / f'{name}.properties', [
            ('method', 'repeat'), ('matchTiles', f'{NS}:block/{name}'),
            ('tiles', tile_ids(name, width * height)), ('width', width), ('height', height)])

    for name, (rows, body) in CAPS.items():
        rgba = load(name)
        plain = rgba.copy()
        plain[:rows] = rgba[body:body + rows]
        save(plain, tiles_root / f'{name}_capless' / '0.png', MATERIAL[name])
        properties(ctm_root / 'top' / f'{name}.properties', [
            ('method', 'top'), ('matchTiles', f'{NS}:block/{name}'), ('faces', 'sides'),
            ('connect', 'block'), ('tiles', tile_ids(f'{name}_capless', 1))])

    for spill in SPILLS:
        for face, texture in (('top', spill.top), ('side', spill.side)):
            if texture is None:
                continue
            folder = f'{spill.block}_over_{face}'
            for i, (rgba, pbr) in enumerate(overlay_tiles(texture, face)):
                save(rgba, tiles_root / folder / f'{i}.png', pbr=pbr)
            properties(ctm_root / 'overlay' / f'{folder}.properties', [
                ('method', 'overlay'), ('matchBlocks', ' '.join(block_id(b) for b in spill.onto)),
                ('connectBlocks', block_id(spill.block)), ('faces', 'top' if face == 'top' else 'sides'),
                ('tiles', tile_ids(folder, len(OVERLAY))), ('tintIndex', -1), ('layer', 'cutout_mipped')])

    for name in STILL:
        state = json.loads((resources / f'assets/{NS}/blockstates/{name}.json').read_text(encoding='utf-8'))
        variant = state['variants']['']
        model = variant[0]['model'] if isinstance(variant, list) else variant['model']
        path = assets / f'blockstates/{name}.json'
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes((json.dumps({'variants': {'': {'model': model}}}, indent=2) + '\n').encode('utf-8'))

    icon = Image.new('RGBA', (64, 64))
    for i, name in enumerate(['dune_sand_top', 'hardpan_top', 'wind_packed_snow_top', 'forest_floor_top']):
        tile = Image.open(tiles_root / name / '0.png').resize((32, 32), Image.NEAREST)
        icon.paste(tile, (32 * (i % 2), 32 * (i // 2)))
    icon.save(pack / 'pack.png', optimize=True)


# ---------------------------------------------------------------------------------------------------- checking

def check():
    errors = []
    for name in TEXTURES:
        if not (source / f'{name}.png').exists():
            errors.append(f'{name}: no such block texture in the mod')
        elif load(name).shape[:2] != (16, 16):
            errors.append(f'{name}: only 16x16 textures can be quilted')
    for path in sorted(pack.rglob('*.png')):
        if path.name == 'pack.png' or path.stem.endswith(('_n', '_s')):
            continue
        for suffix in 'sn':
            twin = path.with_name(f'{path.stem}_{suffix}.png')
            if not twin.exists():
                errors.append(f'{twin.relative_to(pack)}: missing')
                continue
            image = Image.open(twin)
            if image.mode != 'RGBA' or image.size != Image.open(path).size:
                errors.append(f'{twin.relative_to(pack)}: {image.mode} {image.size} does not match its texture')
                continue
            data = np.asarray(image).astype(int)
            if suffix == 'n':
                tilt = np.hypot(data[..., 0] - 128, data[..., 1] - 128) / 127
                if (tilt > .6).any() or (data[..., 2] < 128).any() or (data[..., 3] != 255).any():
                    errors.append(f'{twin.relative_to(pack)}: normal out of range')
            elif (data[..., 1] > 229).any() or (data[..., 3] != 255).any():
                errors.append(f'{twin.relative_to(pack)}: reserved reflectance, or glow')
    for path in sorted(ctm_root.rglob('*.properties')):
        lines = dict(line.split('=', 1) for line in path.read_text(encoding='utf-8').splitlines())
        for tile in lines['tiles'].split():
            namespace, sprite = tile.split(':')
            if not (pack / f'assets/{namespace}/textures/{sprite}.png').exists():
                errors.append(f'{path.name}: tile {tile} missing')
        for tile in lines.get('matchTiles', '').split():
            if not (source / f'{tile.split(":")[1][len("block/"):]}.png').exists():
                errors.append(f'{path.name}: matchTiles {tile} is not a mod texture')
    # A repeat picture must join itself on every side, or the grid comes back at its edges.
    for name, repeat in TEXTURES.items():
        if repeat is None:
            continue
        width, height = repeat
        big = np.zeros((16 * height, 16 * width, 4))
        for i in range(width * height):
            x, y = 16 * (i % width), 16 * (i // width)
            big[y:y + 16, x:x + 16] = np.asarray(Image.open(tiles_root / name / f'{i}.png').convert('RGBA'))
        # The wrap is a seam like those between cells inside the picture, and no worse than the worst of them.
        # Along an axis of one cell, judge it against the source's own wrap: banded sides never matched top to bottom.
        base = load(name)
        for axis in (0, 1):
            def step(image, k):
                return np.abs(np.take(image, k, axis) - np.take(image, k - 1, axis)).mean()
            seam = step(big, 0)
            cells = big.shape[axis] // 16
            inner = [step(big, 16 * k) for k in range(1, cells)] or [step(base, 0)]
            allowed = max(inner + [np.abs(np.diff(base, axis=axis)).mean()])
            if seam > 1.5 * allowed:
                errors.append(f'{name}: the repeat picture does not wrap cleanly ({seam:.0f} against {allowed:.0f})')
    rule = json.loads((resources / 'assets/minecraft/atlases/blocks.json').read_text(encoding='utf-8'))
    if not any(s.get('type') == 'minecraft:filter' and s['pattern'].get('path') == '^block/.+_[ns]$' for s in rule['sources']):
        errors.append('assets/minecraft/atlases/blocks.json no longer filters maps out of the block atlas')
    count = sum(1 for _ in pack.rglob('*.png'))
    print(f'  natural_blend: {count} images, {sum(1 for _ in ctm_root.rglob("*.properties"))} Continuity rules')
    for error in errors:
        print('ERROR ' + error)
    return not errors


# ---------------------------------------------------------------------------------------------------- preview

def preview(out):
    """Ground plans and a cliff, drawn the way Continuity picks tiles, beside the plain textures."""
    random = np.random.default_rng(7)
    n = 14
    ys, xs = np.mgrid[0:n, 0:n]
    field = np.sin(xs * .55 + 1) + np.cos(ys * .45) + .6 * random.standard_normal((n, n))
    scenes = [
        ('Tatooine flats', np.select([field > 1.1, field > .1, field > -.9], ['salt_crust', 'hardpan', 'dune_sand'], 'rust_rock')),
        ('Hoth plain', np.select([field > .3, field > -.9], ['wind_packed_snow', 'glacier_ice'], 'frostbitten_rock')),
        ('Endor floor', np.where(field > -.2, 'forest_floor', 'forest_loam')),
        ('Moraband', np.select([field > .2, field > -.8], ['moraband_dust', 'moraband_shale'], 'cinderstone')),
    ]
    top = {'salt_crust': 'salt_crust_top', 'hardpan': 'hardpan_top', 'dune_sand': 'dune_sand_top',
           'rust_rock': 'rust_rock_top', 'wind_packed_snow': 'wind_packed_snow_top', 'glacier_ice': 'glacier_ice_top',
           'frostbitten_rock': 'frostbitten_rock_top', 'forest_floor': 'forest_floor_top',
           'forest_loam': 'forest_loam', 'moraband_dust': 'moraband_dust', 'moraband_shale': 'shale_bed',
           'cinderstone': 'cinderstone'}
    panels = []
    for title, grid in scenes:
        panels.append((title + ', plain', draw(grid, top, 'top', blend=False)))
        panels.append((title + ', Natural Blend', draw(grid, top, 'top', blend=True)))
    wall = np.array([['dune_sand'] * 3 + ['banded_sandstone'] * 5 + ['dune_sand'] * 2 + ['rust_rock'] * 4] * 2
                    + [['rust_rock'] * 14] + [['banded_sandstone'] * 6 + ['dune_sand'] * 2 + ['banded_sandstone'] * 6] * 2
                    + [['frostbitten_rock'] * 14] * 3 + [['glacier_ice'] * 14] * 2)
    wall[5, 0:4] = 'wind_packed_snow'
    side = {b: b for b in ('dune_sand', 'banded_sandstone', 'rust_rock', 'frostbitten_rock', 'glacier_ice', 'wind_packed_snow')}
    panels.append(('Cliff, plain', draw(wall, side, 'side', blend=False)))
    panels.append(('Cliff, Natural Blend', draw(wall, side, 'side', blend=True)))
    from PIL import ImageDraw
    scale = 3
    w = max(p.width for _, p in panels) * scale
    h = max(p.height for _, p in panels) * scale
    sheet = Image.new('RGB', (2 * (w + 12), (len(panels) // 2) * (h + 26)), '#1d1d1d')
    pen = ImageDraw.Draw(sheet)
    for i, (title, image) in enumerate(panels):
        x, y = (i % 2) * (w + 12), (i // 2) * (h + 26)
        sheet.paste(image.resize((image.width * scale, image.height * scale), Image.NEAREST), (x, y + 20))
        pen.text((x + 2, y + 4), title, fill='white')
    sheet.save(out)


def draw(grid, textures, face, blend):
    rows, cols = grid.shape
    canvas = np.zeros((16 * rows, 16 * cols, 4))
    cache = {}

    def tile(path):
        if path not in cache:
            cache[path] = np.asarray(Image.open(path).convert('RGBA')).astype(float)
        return cache[path]

    def at(r, c):
        return grid[r, c] if 0 <= r < rows and 0 <= c < cols else None

    for r in range(rows):
        for c in range(cols):
            name = textures[grid[r, c]]
            image = load(name)
            if blend:
                repeat = TEXTURES[name]
                if face == 'side' and grid[r, c] in CAPS and at(r - 1, c) == grid[r, c]:
                    image = tile(tiles_root / f'{grid[r, c]}_capless' / '0.png')
                elif repeat:
                    i = (c % repeat[0]) + (r % repeat[1]) * repeat[0]
                    image = tile(tiles_root / name / f'{i}.png')
            canvas[16 * r:16 * r + 16, 16 * c:16 * c + 16] = image
            if not blend:
                continue
            for spill in SPILLS:
                if spill.block in (grid[r, c],) or block_id(grid[r, c]) not in map(block_id, spill.onto):
                    continue
                if (spill.top if face == 'top' else spill.side) is None:
                    continue
                for index in overlay_pick(lambda dr, dc: at(r + dr, c + dc), spill, grid[r, c]):
                    over = tile(tiles_root / f'{spill.block}_over_{face}' / f'{index}.png')
                    keep = over[..., 3:] > 0
                    part = canvas[16 * r:16 * r + 16, 16 * c:16 * c + 16]
                    part[:] = np.where(keep, over, part)
    return Image.fromarray(canvas.astype('uint8'))


def overlay_pick(at, spill, own):
    """Continuity's StandardOverlayQuadProcessor, for a flat face. Texture left, down, right, up."""
    dirs = [(0, -1), (1, 0), (0, 1), (-1, 0)]
    spreads = [at(*d) == spill.block for d in dirs]
    same = [at(*d) is not None and block_id(at(*d)) in map(block_id, spill.onto) for d in dirs]
    bits = sum(1 << i for i in range(4) if spreads[i])

    def corner(a, b):
        return at(dirs[a][0] + dirs[b][0], dirs[a][1] + dirs[b][1]) == spill.block

    full = {0b1111: [8], 0b0111: [5], 0b1011: [6], 0b1101: [13], 0b1110: [12], 0b0101: [9, 7], 0b1010: [1, 15]}
    if bits in full:
        return full[bits]
    pairs = {0b0011: (2, 3, 4, 14), 0b0110: (3, 0, 3, 16), 0b1100: (0, 1, 10, 2), 0b1001: (1, 2, 11, 0)}
    if bits in pairs:
        a, b, sprite, c = pairs[bits]
        return [sprite] + ([c] if (same[a] or same[b]) and corner(a, b) else [])
    ones = {0b0001: (1, 2, 3, 9, 0, 14), 0b0010: (2, 3, 0, 1, 14, 16),
            0b0100: (3, 0, 1, 7, 16, 2), 0b1000: (0, 1, 2, 15, 2, 0)}
    if bits in ones:
        a, b, c, sprite, ab, bc = ones[bits]
        c01, c12 = (True, True) if same[b] else (same[a], same[c])
        return [sprite] + ([ab] if c01 and corner(a, b) else []) + ([bc] if c12 and corner(b, c) else [])
    picks = []
    for (a, b), sprite in (((0, 1), 2), ((1, 2), 0), ((2, 3), 14), ((3, 0), 16)):
        if (same[a] or same[b]) and corner(a, b):
            picks.append(sprite)
    return picks


if __name__ == '__main__':
    args = sys.argv[1:]
    if '--check' not in args:
        write()
    ok = check()
    if '--preview' in args:
        preview(args[args.index('--preview') + 1])
    sys.exit(0 if ok else 1)

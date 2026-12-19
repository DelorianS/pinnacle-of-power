"""Plants, ambience and world data for Tatooine, Hoth and Endor. Requires Pillow, NumPy and soundfile.

Only touches files it owns, plus its own keys in en_us.json and sounds.json.
"""
import json
from math import cos, pi, sin
from pathlib import Path
from random import Random

import numpy as np
import soundfile as sf
from PIL import Image

root = Path(__file__).resolve().parents[1] / 'src/main/resources'
assets, data = root / 'assets/pinnacleofpower', root / 'data/pinnacleofpower'
ID = 'pinnacleofpower:'


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n', encoding='utf8', newline='\n')


def append(path, entries):
    """Keeps the order and formatting of a shared file and replaces only these keys."""
    value = json.loads(path.read_text(encoding='utf8'))
    value.update(entries)
    write(path, value)


# ---- plants, 16 x 16

def art(name, strokes):
    img = Image.new('RGBA', (16, 16))
    for x, y, c in strokes:
        if 0 <= x < 16 and 0 <= y < 16:
            img.putpixel((x, y), tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    path = assets / f'textures/block/{name}.png'
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def sunspine():
    """Fat ribbed spears with ember tips: each one leans away from its neighbours."""
    for base, lean, tall in ((5, -.28, 8), (10, .3, 7), (4, -.75, 5), (12, .7, 4), (7, 0, 11)):
        for i in range(tall):
            x, y = round(base + lean * i), 15 - i
            yield x, y, '5d7046' if i % 3 else '4b5c3b'
            yield x + 1, y, '8a9a5b' if i % 3 else '74844d'
        yield round(base + lean * tall), 15 - tall, 'e2703a'
        yield round(base + lean * tall) + 1, 15 - tall, 'ffb04d'
        yield round(base + lean * (tall + 1)), 14 - tall, 'ffd98a'


def rime_bloom():
    """Six frost blades round a pale heart."""
    for angle, length in ((90, 9), (62, 8), (118, 8), (35, 6), (145, 6), (78, 5)):
        for i in range(length):
            x, y = 7.5 + cos(angle * pi / 180) * i, 14 - sin(angle * pi / 180) * i
            c = ('5aa9d6', '8fd0ec', 'c4ecfa', 'f3fdff')[min(3, i * 4 // length)]
            yield round(x), round(y), c
            if i < length - 3:
                yield round(x) + 1, round(y), '79bfe2'
    for x, y in ((7, 12), (8, 12), (7, 13), (8, 13)):
        yield x, y, 'e7fbff'
    for x in range(5, 11):
        yield x, 15, '4b93c0'


def lantern_fern():
    """Arching fronds, each ending in a hanging seed lamp."""
    for side, reach, high in ((-1, 6, 11), (1, 6, 10), (-1, 3, 13), (1, 4, 13)):
        for i in range(25):
            t = i / 24
            x, y = 7.5 + side * reach * t ** 1.3, 15 - high * sin(t * pi * .62) / sin(pi * .5)
            yield round(x), round(y), '2f5a35' if t < .5 else '42783f'
            if i % 4 == 1 and t > .2:
                yield round(x), round(y) + 1, '5a9a4d'
        x, y = round(7.5 + side * reach), round(15 - high * sin(pi * .62))
        yield x, y + 1, '9fe07a'
        yield x, y + 2, 'e9ffb0'
        yield x, y + 3, 'c5f27f'


for name, strokes in (('sunspine', sunspine()), ('rime_bloom', rime_bloom()), ('lantern_fern', lantern_fern())):
    art(name, strokes)
    write(assets / f'blockstates/{name}.json', {'variants': {'': {'model': f'{ID}block/{name}'}}})
    write(assets / f'models/block/{name}.json', {
        'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': f'{ID}block/{name}'}})
    write(assets / f'models/item/{name}.json', {
        'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{ID}block/{name}'}})
    write(data / f'loot_tables/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
        'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': ID + name}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

# ---- world data

PLANETS = {
    'tatooine': ['swplanets:tatooine_desert', 'swplanets:tatooine_rocky_desert'],
    'hoth': ['swplanets:hoth_frozen_desert', 'swplanets:hot_desert'],
    'endor': ['swplanets:endor_taiga'],
}
# One in N chunks tries each landmark. Uneven or occupied ground rejects some of them.
LANDMARKS = {
    'tatooine': {'stone_arch': 60, 'wind_fins': 20, 'colossus_bones': 90, 'wind_tower': 110, 'ore_barge': 160},
    'hoth': {'ice_arch': 60, 'pressure_ridge': 20, 'crevasse': 42, 'ice_grotto': 85, 'relay_post': 140},
    'endor': {'fallen_giant': 14, 'hollow_stump': 45, 'stone_circle': 110, 'fungus_grove': 24, 'moss_boulders': 8},
}


def simple(state, tries, spread=6):
    return {'type': 'minecraft:random_patch', 'config': {'tries': tries, 'xz_spread': spread, 'y_spread': 2, 'feature': {
        'feature': {'type': 'minecraft:simple_block', 'config': {
            'to_place': {'type': 'minecraft:simple_state_provider', 'state': {'Name': state}}}},
        'placement': [{'type': 'minecraft:block_predicate_filter', 'predicate': {
            'type': 'minecraft:matching_blocks', 'blocks': 'minecraft:air'}}]}}}


PLANTS = {
    'tatooine': {'sunspine': (simple(ID + 'sunspine', 14), 7), 'dry_scrub': (simple('minecraft:dead_bush', 10), 5)},
    'hoth': {'rime_bloom': (simple(ID + 'rime_bloom', 16, 5), 8)},
    'endor': {'lantern_fern': (simple(ID + 'lantern_fern', 18), 5), 'moss_floor': (simple('minecraft:moss_carpet', 46), 2),
              'tall_fern': (simple('minecraft:fern', 40, 7), 2)},
}


def placed(planet, name, feature, chance):
    write(data / f'worldgen/placed_feature/{planet}/{name}.json', {'feature': feature, 'placement': [
        {'type': 'minecraft:rarity_filter', 'chance': chance}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:heightmap', 'heightmap': 'MOTION_BLOCKING_NO_LEAVES'}, {'type': 'minecraft:biome'}]})
    return f'{ID}{planet}/{name}'


for planet, biomes in PLANETS.items():
    write(data / f'tags/worldgen/biome/{planet}.json',
          {'replace': False, 'values': [{'id': b, 'required': False} for b in biomes]})
    for step, made in (
            ('surface_structures', [placed(planet, k, {'type': ID + 'planet_landmark', 'config': {'kind': k.upper()}}, n)
                                    for k, n in LANDMARKS[planet].items()]),
            ('vegetal_decoration', [placed(planet, k, f, n) for k, (f, n) in PLANTS[planet].items()])):
        kind = 'landmarks' if step == 'surface_structures' else 'plants'
        write(data / f'forge/biome_modifier/{planet}_{kind}.json',
              {'type': 'forge:add_features', 'biomes': f'#{ID}{planet}', 'features': made, 'step': step})

write(data / 'tags/blocks/planet_terrain.json', {'replace': False, 'values': [
    'minecraft:sandstone', 'minecraft:smooth_sandstone', 'minecraft:snow_block', 'minecraft:moss_block',
    'minecraft:mossy_cobblestone']
    + [{'id': b, 'required': False} for b in (
        'swplanets:tatooine_stone', 'ad_astra:permafrost', 'ad_astra:glacio_stone')]})


def loot(planet, rolls, *items):
    write(data / f'loot_tables/chests/{planet}.json', {'type': 'minecraft:chest', 'pools': [{
        'rolls': {'type': 'minecraft:uniform', 'min': rolls[0], 'max': rolls[1]},
        'entries': [{'type': 'minecraft:item', 'name': n, 'weight': w, 'functions': [
            {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': a, 'max': b}}]}
            for n, w, a, b in items]}]})


loot('tatooine', (4, 7), ('minecraft:raw_copper', 12, 2, 7), ('minecraft:iron_ingot', 9, 1, 4), ('minecraft:leather', 8, 1, 4),
     ('minecraft:dried_kelp', 8, 2, 6), ('minecraft:glass_bottle', 7, 1, 3), (ID + 'credit_chip', 5, 1, 2),
     (ID + 'sunspine', 5, 1, 3), ('minecraft:spyglass', 1, 1, 1))
loot('hoth', (4, 7), ('minecraft:coal', 12, 3, 9), ('minecraft:cooked_cod', 9, 1, 4), ('minecraft:redstone', 8, 2, 7),
     ('minecraft:iron_ingot', 8, 1, 4), ('minecraft:leather', 7, 1, 4), (ID + 'credit_chip', 5, 1, 2),
     (ID + 'mana_shard', 3, 1, 2), ('minecraft:compass', 2, 1, 1))
loot('endor', (4, 7), ('minecraft:sweet_berries', 12, 2, 8), ('minecraft:string', 9, 1, 5), ('minecraft:arrow', 8, 2, 8),
     ('minecraft:honeycomb', 6, 1, 3), (ID + 'lantern_fern', 6, 1, 3), (ID + 'mana_shard', 4, 1, 3),
     (ID + 'credit_chip', 3, 1, 1), ('minecraft:bow', 1, 1, 1))

# ---- ambience: seamless beds plus one rare call for each world

RATE = 32000


def bed(seconds, seed, bands, gusts, floor=.45):
    """Noise shaped in the frequency domain, so the end of the loop already meets its start."""
    n = RATE * seconds
    hz, t = np.fft.rfftfreq(n, 1 / RATE), np.arange(n) / RATE
    rng, total = np.random.default_rng(seed), np.zeros(n)
    for i, (centre, octaves, gain) in enumerate(bands):
        layer = np.fft.irfft(np.fft.rfft(rng.normal(size=n)) * np.exp(
            -(np.log2(np.maximum(hz, 1) / centre) / octaves) ** 2), n)
        swell = sum(np.sin(2 * pi * k * t / seconds + rng.uniform(0, 2 * pi)) / k ** .6 for k in gusts)
        swell = floor + (1 - floor) * (.5 + .5 * np.tanh(swell * (.9 + .25 * i)))
        total += gain * swell * layer / layer.std()
    return total


def save(name, wave, peak):
    path = assets / f'sounds/planet/{name}.ogg'
    path.parent.mkdir(parents=True, exist_ok=True)
    sf.write(path, (wave / np.abs(wave).max() * peak).astype('float32'), RATE)


def tone(hz, t):
    return np.sin(2 * pi * np.cumsum(np.broadcast_to(hz, t.shape)) / RATE)


save('dune_wind', bed(14, 41, ((170, .9, .9), (620, .55, .55), (3600, .7, .17)), (1, 2, 3, 5)), .6)
save('ice_wind', bed(14, 42, ((260, .6, .7), (980, .16, .62), (1630, .10, .34), (5200, .8, .12)), (1, 2, 4, 7), .2), .6)

# Forest bed: leaf hush, with soft insect pulses that land on whole cycles of the loop.
forest = bed(14, 43, ((420, 1, .55), (2600, .9, .42)), (1, 2, 3), .55)
t = np.arange(len(forest)) / RATE
for hz, rate, gain, phase in ((3870, 22, .10, 0), (4410, 18, .07, 2)):
    forest += gain * np.sin(2 * pi * hz * t) * np.maximum(0, np.sin(2 * pi * rate * t)) ** 3 \
              * np.maximum(0, np.sin(2 * pi * 3 * t / 14 + phase)) ** 2
save('forest_air', forest, .5)

# Booming sand: a dune face slipping somewhere out of sight.
t = np.arange(RATE * 5) / RATE
env = np.sin(pi * t / 5) ** 1.5
dune = sum(g * tone(f * (1 + .02 * np.sin(2 * pi * .4 * t)), t) for f, g in ((82, 1), (164, .5), (247, .28), (331, .12)))
rumble = np.convolve(np.random.default_rng(5).normal(size=len(t)), np.ones(90) / 90, 'same')
save('dune_song', env * (dune * (1 + .25 * np.sin(2 * pi * 7 * t)) + 4 * rumble), .6)

# Ice under load: dispersive cracks, high frequencies arriving first.
t = np.arange(int(RATE * 3.2)) / RATE
crack = np.zeros(len(t))
for start, high, gain in ((.05, 5200, 1), (.42, 3900, .55), (.6, 6100, .3), (1.25, 3000, .7)):
    s = np.maximum(t - start, 0)
    crack += gain * (t > start) * tone(180 + high * np.exp(-s * 16), t) * np.exp(-s * 5.5) * (1 - np.exp(-s * 900))
crack += .12 * np.roll(crack, int(.23 * RATE)) + .07 * np.roll(crack, int(.51 * RATE))
save('ice_crack', crack * np.minimum(1, (3.2 - t) * 4), .62)

# A hollow trunk knocking and creaking as the canopy moves.
t = np.arange(int(RATE * 3.4)) / RATE
rng, wood = Random(9), np.zeros(len(t))
for start, f in ((.1, 212), (.38, 188), (1.5, 231), (1.72, 204), (1.9, 176)):
    s = np.maximum(t - start, 0)
    for k, g in ((1, 1), (2.7, .35), (4.9, .13)):
        wood += g * (t > start) * np.sin(2 * pi * f * k * s) * np.exp(-s * 16 * k ** .5) * (1 - np.exp(-s * 700))
creak = np.sign(tone(34 + 22 * np.sin(2 * pi * .5 * t), t)) * np.exp(-((t - 1) / .3) ** 2)
wood += .12 * np.convolve(creak, np.hanning(40) / 20, 'same')
save('trunk_knock', wood * np.minimum(1, (3.4 - t) * 4), .5)

SOUNDS = {'dune_wind': 'Desert wind blows', 'dune_song': 'A dune booms', 'ice_wind': 'Glacial wind howls',
          'ice_crack': 'Ice cracks', 'forest_air': 'Forest stirs', 'trunk_knock': 'A trunk creaks'}
append(assets / 'sounds.json', {k: {'subtitle': f'subtitles.pinnacleofpower.{k}', 'sounds': [
    {'name': f'{ID}planet/{k}', 'stream': True} if k in ('dune_wind', 'ice_wind', 'forest_air') else f'{ID}planet/{k}']}
    for k in SOUNDS})
append(assets / 'lang/en_us.json', {
    'block.pinnacleofpower.sunspine': 'Sunspine', 'block.pinnacleofpower.rime_bloom': 'Rime Bloom',
    'block.pinnacleofpower.lantern_fern': 'Lantern Fern',
    **{f'subtitles.pinnacleofpower.{k}': v for k, v in SOUNDS.items()}})

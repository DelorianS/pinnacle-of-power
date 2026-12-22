"""Textures, models, drops and stonecutting for the Ashen Gate. Run with Python 3 and Pillow."""
import json
from pathlib import Path
from random import Random

from PIL import Image, ImageDraw

from gen_metal_pbr import covered, maps

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ART = ROOT / "assets/pinnacleofpower"
DATA = ROOT / "data/pinnacleofpower"
MOD = "pinnacleofpower:"
BLOCK = MOD + "block/"
rng = Random(7103)
masonry = []


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")


def texture(name, image):
    folder = ART / "textures/block"
    image.save(folder / (name + ".png"))
    if covered(name):
        for suffix, pixels in zip("sn", maps(name)):
            Image.fromarray(pixels).save(folder / f"{name}_{suffix}.png", optimize=True)


def block(name, image=None, cap=None, model=None, cut_from=None):
    if image:
        texture(name, image)
        model = {"parent": "minecraft:block/cube_all", "textures": {"all": BLOCK + name}}
        if cap:
            model = {"parent": "minecraft:block/cube_column", "textures": {"side": BLOCK + name, "end": BLOCK + cap}}
    if name != "moraband_dust":
        masonry.append(MOD + name)
    write(ART / f"blockstates/{name}.json", {"variants": {"": {"model": BLOCK + name}}})
    write(ART / f"models/block/{name}.json", model)
    write(ART / f"models/item/{name}.json", {"parent": BLOCK + name})
    write(DATA / f"loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": MOD + name}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    if cut_from:
        write(DATA / f"recipes/{name}_from_stonecutting.json", {"type": "minecraft:stonecutting",
              "ingredient": {"item": MOD + cut_from}, "result": MOD + name, "count": 1})


def shade(base, amount):
    return tuple(min(255, max(0, c + amount)) for c in base)


def stone(base, grain=5, bevel=0):
    # Elongated chips and low-contrast patches, wrapping at the tile edge.
    img = Image.new("RGB", (16, 16), base)
    for _ in range(60):
        left, top = rng.randrange(16), rng.randrange(16)
        color = shade(base, rng.randint(-grain, grain))
        for y in range(top, top + rng.randint(1, 3)):
            for x in range(left, left + rng.randint(1, 6)):
                img.putpixel((x % 16, y % 16), color)
    for y in range(16):
        for x in range(16):
            v = -bevel if max(x, y) == 15 else bevel // 2 if min(x, y) == 0 else 0
            img.putpixel((x, y), shade(img.getpixel((x, y)), v + rng.randint(-2, 2)))
    return img


dust = stone((196, 116, 77), 7)
shale = stone((151, 65, 47), 10)
for x, y in enumerate((3, 3, 3, 2, 2, 1, 1, 1, 1, 2, 2, 2, 3, 3, 3, 3)):
    for k, v in ((0, -9), (1, 8), (8, -6), (9, 5)):
        if (x + k) % 7:
            dust.putpixel((x, y+k), shade(dust.getpixel((x, y+k)), v))
    for k, col in ((0, -23), (1, 19), (2, 10), (7, -12), (8, 9), (11, -9)):
        p = (x, (y+k) % 16)
        shale.putpixel(p, shade(shale.getpixel(p), col))
block("moraband_dust", dust)
texture("shale_bed", stone((162, 72, 51), 12))
block("moraband_shale", shale, "shale_bed")
block("cinderstone", stone((94, 47, 49), 10))
block("sunbaked_ashlar", stone((190, 93, 57), 6, 19), cut_from="moraband_shale")
block("tomb_basalt", stone((57, 37, 45), 5, 13), cut_from="cinderstone")

# A repeating double chevron with a hammered gold edge. The end grain is a compass rose.
bronze, gold, glint = "#a45731", "#e69844", "#ffcc71"
frieze = stone((69, 39, 43), 4)
pen = ImageDraw.Draw(frieze)
for y, color in [(0, glint), (1, bronze), (2, "#361d25"), (13, gold), (14, bronze), (15, "#291a25")]:
    pen.line((0, y, 15, y), fill=color)
for x in range(16):
    k = min(x, 15-x)
    for i in (3, 7):
        y = i + k // 2
        pen.line((x, y, x, y+1), fill=bronze)
        pen.point((x, y), fill=glint if k % 2 else gold)
cap = stone((62, 37, 41), bevel=12)
pen = ImageDraw.Draw(cap)
pen.rectangle((2, 2, 13, 13), outline=bronze)
pen.line((1, 7, 7, 1, 8, 1, 14, 7, 14, 8, 8, 14, 7, 14, 1, 8, 1, 7), fill=gold)
pen.rectangle((6, 6, 9, 9), outline=glint)
texture("sith_inlay", cap)
block("sith_frieze", frieze, "sith_inlay", cut_from="tomb_basalt")

# The same cleft and converging arms as the temple facade.
rune = stone((48, 26, 37), bevel=16)
pen = ImageDraw.Draw(rune)
for x in range(8):
    for y, row in enumerate(("       +", "     + #", "   +#  #", "  ##   #", "  #  + #", "  # #  #",
                             "  # #  #", "  #  # #", "  +#   #", "    #  #", "     # #", "       #", "       +"), 1):
        if row[x] != " ":
            for i in (x, 15-x):
                pen.point((i, y), fill="#ff5427" if row[x] == "+" else "#ffad4a" if x != 7 else "#ffdf8c")
block("sith_runelight", rune)
sun = stone((255, 197, 83), 9)
for y in range(16):
    for x in range(16):
        # Quiet edges let the crystal read as a single light across a large inlay.
        d = min(x, y, 15-x, 15-y)
        sun.putpixel((x, y), shade((255, 191 + d*6, 76 + d*11), rng.randint(-6, 6)))
block("captive_sunlight", sun)

# A tapered crystal cupped by four bronze claws, with a stepped stone foot.
metal = stone((107, 56, 34), 7, 32)
pen = ImageDraw.Draw(metal)
for y, col in ((1, gold), (2, bronze), (10, "#693126"), (12, glint), (13, gold)):
    pen.line((1, y, 14, y), fill=col)
texture("sentinel_bronze", metal)
parts = []


def part(lo, hi, mat):
    faces = {side: {"uv": [0, 0, 16, 16], "texture": "#" + mat} for side in ("north", "south", "east", "west", "up", "down")}
    parts.append({"from": lo, "to": hi, "faces": faces, "shade": mat != "crystal"})


part([1, 0, 1], [15, 2, 15], "foot")
part([2, 2, 2], [14, 3, 14], "bronze")
part([4, 3, 4], [12, 5, 12], "foot")
part([3, 5, 3], [13, 6, 13], "bronze")
part([5, 6, 5], [11, 12, 11], "crystal")
part([6, 12, 6], [10, 15, 10], "crystal")
part([7, 15, 7], [9, 16, 9], "crystal")
for x in (3, 11):
    for z in (3, 11):
        part([x, 6, z], [x+2, 12, z+2], "bronze")
        part([x+.5, 12, z+.5], [x+1.5, 14, z+1.5], "bronze")
block("sentinel_lamp", model={"parent": "minecraft:block/block", "textures": {
    "particle": "#foot", "foot": BLOCK + "tomb_basalt", "bronze": BLOCK + "sentinel_bronze",
    "crystal": BLOCK + "captive_sunlight"}, "elements": parts})
write(DATA / "tags/blocks/moraband_masonry.json", {"replace": False, "values": masonry})

# Recreate the lights at home without stripping the tomb.
def light_recipe(name, pattern, items, count=1):
    write(DATA / f"recipes/{name}.json", {"type": "minecraft:crafting_shaped", "category": "building",
          "pattern": pattern, "key": {k: {"item": v} for k, v in items.items()},
          "result": {"item": MOD + name, "count": count}})


light_recipe("captive_sunlight", [" G ", "GSG", " G "],
             {"S": "minecraft:glowstone", "G": "minecraft:gold_nugget"})
light_recipe("sith_runelight", [" B ", "BSB", " B "],
             {"S": MOD + "captive_sunlight", "B": MOD + "tomb_basalt"}, 4)
light_recipe("sentinel_lamp", ["CSC", " B "],
             {"C": "minecraft:copper_ingot", "S": MOD + "captive_sunlight", "B": MOD + "tomb_basalt"})

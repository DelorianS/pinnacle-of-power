"""Cloud City furniture, shared material atlas and LabPBR maps. Run with NumPy and Pillow."""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/pinnacleofpower"
ATLAS = "pinnacleofpower:block/bespin_fittings"
# Base RGB, smoothness, F0 or LabPBR metal code, emission.
MATERIALS = {
    "ivory": ((244, 240, 230), 184, 12, 0),
    "gold": ((199, 144, 81), 210, 231, 0),
    "brass": ((108, 65, 44), 162, 234, 0),
    "teal": ((45, 115, 121), 64, 8, 0),
    "linen": ((230, 215, 199), 53, 8, 0),
    "opal": ((255, 236, 191), 185, 10, 221),
    "tea": ((84, 42, 29), 232, 6, 0),
    "rose": ((216, 146, 118), 121, 10, 0),
}


def atlas():
    rng = np.random.default_rng(182)
    rgb = np.zeros((256, 256, 3), dtype=np.uint8)
    normal = np.full((256, 256, 4), [128, 128, 255, 255], dtype=np.uint8)
    spec = np.zeros_like(normal)
    y, x = np.indices((64, 64))
    edge = np.minimum.reduce((x, y, 63-x, 63-y))
    for i, (name, (base, gloss, metal, glow)) in enumerate(MATERIALS.items()):
        row, col = i//4*64, i%4*64
        region = np.s_[row:row+64, col:col+64]
        shade = rng.normal(0, 1, x.shape) + np.clip(edge-7, -7, 0)*2
        height = np.clip(edge/5, 0, 1)
        if name in ("linen", "teal"):
            shade += 4*((x+y)%2) - 14*(edge==5) + 5*(edge==6)
            height -= .2*(edge==5)
        if metal >= 230:
            shade += 19*np.sin(x*.16) + 7*np.cos(x*.35) + rng.normal(0, 3, (64, 1))
        if glow:
            shade += 12*np.sin(x*np.pi/63) + 8*np.cos(x*np.pi/8)
        rgb[region] = np.clip(np.array(base)+shade[..., None], 0, 255)
        dy, dx = np.gradient(height)
        normal[region] = np.stack((128-dx*200, 128+dy*200, 215+height*40, 231+height*24), axis=-1)
        spec[region] = (gloss, metal, 0, glow)
    for suffix, pixels in [("", rgb), ("_n", normal), ("_s", spec)]:
        Image.fromarray(pixels).save(ASSETS / f"textures/block/bespin_fittings{suffix}.png")


def write(file, obj):
    file.write_text(json.dumps(obj, separators=(",", ":"))+"\n", encoding="utf8")


def box(material, start, end):
    i = list(MATERIALS).index(material)
    u, v = i%4*4, i//4*4
    face = {"texture": "#atlas", "uv": [u+.125, v+.125, u+3.875, v+3.875]}
    if material == "opal":
        face["forge_data"] = {"block_light": 15}
    return {"from": start, "to": end,
            "faces": dict.fromkeys(("north", "south", "east", "west", "up", "down"), face)}


def disc(material, y, top, radius):
    # Three adjoining bands approximate a turned circular profile without overlapping faces.
    half = radius*.625
    return [box(material, [8-half, y, 8-radius], [8+half, top, 8-half]),
            box(material, [8-radius, y, 8-half], [8+radius, top, 8+half]),
            box(material, [8-half, y, 8+half], [8+half, top, 8+radius])]


def save(name, parts):
    ref = "pinnacleofpower:block/"+name
    block = {"parent": "minecraft:block/block", "textures": {"particle": "#atlas", "atlas": ATLAS},
             "elements": parts}
    write(ASSETS/f"models/block/{name}.json", block)
    write(ASSETS/f"models/item/{name}.json", {"parent": ref})
    variants = {"facing="+way: {"model": ref, "y": i*90}
                for i, way in enumerate(("north", "east", "south", "west"))}
    write(ASSETS/f"blockstates/{name}.json", {"variants": variants})
    write(ROOT/f"data/pinnacleofpower/loot_tables/blocks/{name}.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1,
        "entries": [{"type": "minecraft:item", "name": "pinnacleofpower:"+name}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def chair():
    parts = disc("brass", 0, .6, 5) + disc("ivory", .6, 1.5, 4)
    parts += [box("gold", [6.5, 1.5, 6.5], [9.5, 5, 9.5]),
              box("ivory", [2, 5, 2], [14, 6.5, 14]),
              box("teal", [2, 6.5, 1.5], [14, 8.5, 11.5]),
              box("ivory", [2, 6.5, 13], [14, 16, 15]),
              box("gold", [2, 15, 15], [14, 15.6, 15.25]),
              box("linen", [3, 8.5, 11], [13, 15.5, 13]),
              box("rose", [4, 8.5, 9.5], [12, 11.5, 11])]
    for x in (0, 14):
        parts += [box("ivory", [x, 5.5, 3], [x+2, 10, 13]),
                  box("gold", [x, 10, 3], [x+2, 10.5, 13]),
                  box("ivory", [x, 10.5, 8], [x+2, 13, 14])]
    return parts


def tea_table():
    parts = disc("ivory", 0, 1, 5) + disc("gold", 1, 1.5, 4)
    parts += [box("ivory", [6, 1.5, 6], [10, 8.5, 10])]
    parts += disc("brass", 8.5, 9, 6) + disc("gold", 9, 9.6, 8) + disc("ivory", 9.6, 11, 8)
    for x, z in [(4, 6), (12, 9)]:
        parts += [box("teal", [x-2, 11, z-2], [x+2, 11.4, z+2]),
                  box("ivory", [x-1, 11.4, z-1], [x+1, 13, z+1]),
                  box("tea", [x-.75, 13, z-.75], [x+.75, 13.1, z+.75])]
    parts += [box("teal", [6, 11, 9], [9, 14, 12]), box("gold", [6.5, 14, 9.5], [8.5, 14.5, 11.5]),
              box("gold", [5, 12.5, 10], [6, 13.5, 11])]
    return parts


def lamp():
    parts = disc("brass", 15, 16, 4) + disc("gold", 13, 15, 3)
    parts += disc("brass", 12, 13, 6) + disc("gold", 11, 12, 5)
    parts += disc("opal", 2, 11, 4.5) + disc("gold", 1, 2, 5) + disc("brass", 0, 1, 4)
    for x in (4.5, 11.5):
        for z in (4.5, 11.5):
            parts.append(box("brass", [x-.5, 2, z-.5], [x+.5, 11, z+.5]))
    return parts


if __name__ == "__main__":
    atlas()
    save("bespin_shell_chair", chair())
    save("bespin_tea_table", tea_table())
    save("bespin_opal_lamp", lamp())

"""Draw Kamino's 16px marine ceramics, light bars and tide instruments. Requires Pillow."""
from pathlib import Path
from PIL import Image
import json

resources = Path(__file__).resolve().parents[1] / "src/main/resources"
assets = resources / "assets/pinnacleofpower"
textures = assets / "textures/block/kamino"
textures.mkdir(parents=True, exist_ok=True)


def draw(name, art, palette, emissive="", ceramic=False):
    # Indices 0..3 are joints and recesses, 4..7 are shades of the painted surface.
    rows = art.strip().split()
    assert len(rows) == 16 and all(len(row) == 16 for row in rows), name
    colors = [tuple(bytes.fromhex(col)) for col in palette.split()]
    color, normal, spec = (Image.new(mode, (16, 16)) for mode in ("RGB", "RGBA", "RGBA"))

    def depth(x, y):
        return [0, 3, 6, 9, 11, 12, 12, 13][min(7, int(rows[y % 16][x % 16], 16))]

    for y, row in enumerate(rows):
        for x, pixel in enumerate(row):
            color.putpixel((x, y), colors[int(pixel, 16)])
            h = depth(x, y)
            nx = 128 + 2 * (depth(x - 1, y) - depth(x + 1, y))
            ny = 128 + 2 * (depth(x, y - 1) - depth(x, y + 1))
            normal.putpixel((x, y), (nx, ny, 190 + h * 5, 255))
            spec.putpixel((x, y), (97 + h * (6 if ceramic else 5), 28 if ceramic else 60,
                                   0, 205 if pixel in emissive else 255))
    for suffix, image in (("", color), ("_n", normal), ("_s", spec)):
        image.save(textures / f"kamino_{name}{suffix}.png")


# Keep broad planes low-contrast. Use larger broken facets instead of random pixel noise.
panel = """
3444444444444444
4766665556666675
4666655555555665
4655555555555555
4555655555555555
4566665555554455
4666555555544555
4655555555555555
4555555556555565
4555555566655655
4555555565555555
4554455555555555
4544555565555555
4555555665555555
4655555555544455
4555555555555554
"""
draw("shell", panel, "58677b 75869a 919fb0 a3b3c2 c2cfd5 d1dade dce3e2 eaf0e9", ceramic=True)
draw("plating", """
2333333333333333
3767666766666764
3655566555555554
3755555555555654
3655555555555554
3555566555555444
3655666555554454
3656555555555554
3555555555655554
3655555555665554
3655555555555554
3555445555555554
3755455555554554
3655555555544454
3755555555445544
3444444444444443
""", "253040 364455 414e61 526077 606d81 69778b 748398 8a98a7")
draw("stripe", """
2333333333333333
3776766677667764
3665556666555564
3655555555555554
3655555555655544
3655665555555444
3456655555555554
3555555555555554
3655555556655554
3655555565555554
3554555555555554
3440555555555564
3445555555555454
3655555555554434
3655555444555444
3444444144443433
""", "687181 7f7970 774d3f a46644 cb7f45 e39950 f2b865 ffdd99", ceramic=True)
steel = "171f2d 233043 303d50 404f63 536276 66768a 8291a0 acbfcc"
draw("grate", """
1222222222222222
2675555555555573
2732222222222263
2510000000000143
2566555566555533
2510000100000143
2555566555556543
2410000000000143
2566555555565543
2510000000010143
2555556655555543
2511000000000143
2565665555566543
2744444444444463
2665434444443463
2333333333333332
""", steel)
draw("rib", """
1222222222222222
2655555556655553
2444444444444433
2333333333333333
1100000010000001
2544444444455543
2344333333334433
2333333333333333
2333333333333333
2333333344333333
2111111111111111
2655555665555553
2444444444444433
2333333333333333
2222222222222222
1111111111111111
""", steel)
lamp = """
1222222222222222
2565556555565553
2531111111111143
2512888888888133
25189aaaaaaa8133
2418abbbabbb9133
2518abbbabbb9133
2518abbbabbb9133
2518abbbabbb9133
2518abbbabbb9133
2518abbbabbb9133
2418aaaaaaaa9133
2512899999998133
2543333333333443
2444334444443343
1333333333333332
"""
draw("runway", lamp, steel + " 6a91ad 96d1df c7f6fb f3fffc", "9ab")
draw("beacon", lamp, steel + " b95137 eb7e3b ffbb57 fff7b5", "9ab")
draw("console", """
1222222222222222
2655555566555563
2510000000000143
2508888aaa888033
25088aa989aa8033
2508a9988889a033
2508a9888bd8a033
2508a98bdd99a033
25088aa989aa8033
2508888aaa888033
2511111111111133
2544433444433443
250cc0bb00eee033
2545545544555443
2444444444444443
1333333333333332
""", steel + " 0d334d 195977 3cb6d0 8ffff5 eb8b59 ffe88c 59c8a3", "abde")


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


for suffix in ("shell", "plating", "stripe", "grate", "rib", "runway", "beacon", "console"):
    name = "kamino_" + suffix
    model = "pinnacleofpower:block/" + name
    texture = "pinnacleofpower:block/kamino/" + name
    save(assets / f"blockstates/{name}.json", {"variants": {"": {"model": model}}})
    save(assets / f"models/item/{name}.json", {"parent": model})
    if suffix == "console":
        faces = {"side": texture, "end": "pinnacleofpower:block/kamino/kamino_rib"}
        block = {"parent": "minecraft:block/cube_column", "textures": faces}
    else:
        block = {"parent": "minecraft:block/cube_all", "textures": {"all": texture}}
    save(assets / f"models/block/{name}.json", block)
    save(resources / f"data/pinnacleofpower/loot_tables/blocks/{name}.json",
         {"type": "minecraft:block", "pools": [{"rolls": 1,
          "conditions": [{"condition": "minecraft:survives_explosion"}],
          "entries": [{"type": "minecraft:item", "name": "pinnacleofpower:" + name}]}]})

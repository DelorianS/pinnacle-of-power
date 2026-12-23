"""Preview lift materials, aft hatch and the eastern pass. Run from the repository root."""
import pathlib
import sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2]))
from buildkit import Build, eye, show

b = Build("turbolift_study")
for x, edge, glass, ring in [
    (0, "polished_deepslate", "cyan_stained_glass", "cut_copper"),
    (5, "smooth_quartz", "white_stained_glass", "waxed_oxidized_copper"),
    (10, "smooth_quartz", "light_blue_stained_glass", "gold_block"),
    (15, "polished_blackstone", "red_stained_glass", "red_terracotta"),
]:
    b.fill(x-2, 0, -2, x+2, 0, 2, edge)
    b.set(x, 0, 0, "pinnacleofpower:transit_pad")
    for h in range(1, 16):
        for u in [-1, 0, 1]:
            for v in [-1, 0, 1]:
                if u == v == 0 or h < 4 and not u*v:
                    continue
                if x != 15 and h < 4 and u*v:
                    b.set(x+u, h, v, edge)
                    continue
                band = h % (5 if x == 15 else 6) == 4
                lamp = "sea_lantern" if x == 15 else "ochre_froglight"
                b.set(x+u, h, v, (ring if u*v else lamp) if band else (edge if u*v else glass))
    if x == 15:
        for h in [0, 16]:
            for u in [-1, 0, 1]:
                for v in [-1, 0, 1]:
                    b.set(x+u, h, v, ("red_terracotta" if u*v else "sea_lantern")
                          if u or v else "pinnacleofpower:transit_pad")
show(b, quality="draft", extra={"landing": eye(7, 3, 17, at=(7, 4, 0))})

b = Build("east_walk")
for x in range(24):
    b.fill(x, 0, -2, x, 0, 2, "packed_ice")
    b.fill(x, 1, -1, x, 1, 1, "snow_block")
    for z in [-2, 2]:
        b.set(x, 1, z, "blue_ice")
        if x % 8 == 0:
            b.set(x, 2, z, "polished_deepslate")
            b.set(x, 3, z, "sea_lantern")
            b.set(x, 4, z, "deepslate_tile_slab")
show(b, quality="draft", extra={"road": eye(-2, 4, 0, at=(13, 2, 0))})

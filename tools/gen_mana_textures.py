"""Generates 16x16 item textures for Mana Shard, Mana Elixir, and Arcane Mana Crystal."""
import os
import sys
from PIL import Image

root = sys.argv[1]
out_dir = os.path.join(root, "textures", "item")
os.makedirs(out_dir, exist_ok=True)


def save_grid(grid, palette, path):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch in palette:
                px[x, y] = palette[ch]
    img.save(path)


# 1. Mana Shard (sharp glowing cyan/teal crystal shard)
SHARD_PAL = {
    "o": (16, 48, 74, 255),
    "d": (24, 118, 168, 255),
    "m": (48, 198, 232, 255),
    "b": (132, 245, 255, 255),
    "w": (232, 255, 255, 255),
}
SHARD_GRID = [
    "................",
    "..........oo....",
    ".........owbo...",
    "........owbmo...",
    ".......owbmmo...",
    "......owbmmmo...",
    ".....owbmmdo....",
    "....owbmmdo.....",
    "....obmmddo.....",
    "...obmmdo.......",
    "...obmmdo.......",
    "..obmddo........",
    "..omddo.........",
    "..oddo..........",
    "...oo...........",
    "................",
]
save_grid(SHARD_GRID, SHARD_PAL, os.path.join(out_dir, "mana_shard.png"))

# 2. Mana Elixir (corked glass vial filled with luminous azure liquid)
ELIXIR_PAL = {
    "c": (150, 102, 58, 255),
    "C": (196, 142, 86, 255),
    "g": (170, 212, 224, 210),
    "G": (225, 246, 252, 235),
    "o": (22, 62, 104, 255),
    "d": (34, 128, 206, 255),
    "m": (58, 204, 244, 255),
    "b": (150, 248, 255, 255),
    "w": (240, 255, 255, 255),
}
ELIXIR_GRID = [
    "................",
    "......cCCc......",
    "......cccc......",
    ".....gGGGGg.....",
    "......gGGg......",
    ".....ogGGgo.....",
    "....ogGmmGgo....",
    "...ogdmbbmdgo...",
    "..ogdmwbbmmdgo..",
    "..ogdmwbbmmdgo..",
    "..ogdmmmmmdggo..",
    "..ogddmmmdddgo..",
    "...ogddddddgo...",
    "....oooooooo....",
    "................",
    "................",
]
save_grid(ELIXIR_GRID, ELIXIR_PAL, os.path.join(out_dir, "mana_elixir.png"))

# 3. Arcane Mana Crystal (faceted prism gem with golden rim accents)
CRYSTAL_PAL = {
    "o": (20, 44, 96, 255),
    "y": (246, 204, 84, 255),
    "d": (44, 118, 224, 255),
    "m": (66, 228, 238, 255),
    "b": (160, 252, 255, 255),
    "w": (245, 255, 255, 255),
}
CRYSTAL_GRID = [
    ".......oo.......",
    "......owbo......",
    ".....owbmbo.....",
    "....owbmmbdo....",
    "...yobmmmmboy...",
    "..yobwmmmmbdoy..",
    "..obwwmmmmbddo..",
    ".oobwwmmmmbddoo.",
    "..obwbmmmmbddo..",
    "..yobmmmmbdoy...",
    "...yobmmbdoy....",
    "....obmmbdo.....",
    ".....obddo......",
    "......oddo......",
    ".......oo.......",
    "................",
]
save_grid(CRYSTAL_GRID, CRYSTAL_PAL, os.path.join(out_dir, "mana_crystal.png"))
print("Generated mana item textures in", out_dir)

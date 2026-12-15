"""Generates the 16x16 holographic Chain Code Player ID item icon."""
from pathlib import Path
from PIL import Image

ROOT = Path("src/main/resources/assets/pinnacleofpower/textures")

COLORS = {
    "s": "2c3b4f",  # dark blue-steel casing
    "m": "415773",  # steel bevel
    "h": "6c8aa8",  # metallic highlight
    "k": "061524",  # deep recessed cavity
    "b": "0d3559",  # hologram backing
    "c": "197bbd",  # holo medium blue
    "g": "42e8ff",  # bright cyan hologram trim / etched traces
    "w": "d8fbff",  # ice-cyan diagonal slash / dial core
}

ROWS = [
    "................",
    "....mmmmmmmmmm..",
    "...mssssssssssm.",
    "..msggkkkkwgbbm.",
    ".mmskckkkwgbcgm.",
    ".sksskckwgbbbbm.",
    ".mkkskkwgbggggm.",
    ".skksswgbbggbgm.",
    ".mkksswgbbbgbgm.",
    ".sksswgbbggggbm.",
    ".mmswgbbggbbbcm.",
    "..mwgbbbbggggcm.",
    "...mssssssssssm.",
    "....mhhhhhhhhm..",
    "................",
    "................",
]


def main():
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(ROWS):
        for x, key in enumerate(row):
            if key == ".":
                continue
            rgb = tuple(int(COLORS[key][i:i + 2], 16) for i in (0, 2, 4))
            alpha = 215 if key in ("b", "c") else 255
            img.putpixel((x, y), rgb + (alpha,))
    out = ROOT / "item/player_id.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)


if __name__ == "__main__":
    main()

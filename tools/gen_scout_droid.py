"""Hand-layout of the Kestrel scout's UV islands and pixel accents. Run with Pillow."""
from pathlib import Path
from PIL import Image

canvas = Image.new("RGBA", (128, 128))
occupied = set()
pearl = ("#738293", "#9faeba", "#c1ccd4", "#d6dfe1", "#f1f1e8")
graphite = ("#111721", "#243041", "#39495a", "#506175", "#8292a1")
brass = ("#6b4536", "#986241", "#c88446", "#e7af69", "#ffde8e")
visor = ("#07111e", "#0c1726", "#142439", "#233852", "#386078")
paint = ("#858b9b", "#aab4c2", "#d4d8de", "#eef0f1", "#ffffff")
glow = ("#9ea9c2", "#c2cdde", "#dde2e7", "#f4f7fa", "#ffffff")


def box(x, y, w, h, d, colors):
    """Unfold each ModelPart cube. Narrow facets share a stronger lip to read at distance."""
    def face(x0, y0, width, height, shift=0):
        for v in range(height):
            for u in range(width):
                pos = (x0+u, y0+v)
                assert pos not in occupied, pos
                occupied.add(pos)
                shade = 3
                if v == 0:
                    shade = 4
                elif v == height-1:
                    shade = 1
                elif u == 0 or u == width-1:
                    shade = 2
                elif width >= 5 and height >= 3 and u + v > width + height - 5:
                    shade = 2
                canvas.putpixel(pos, rgba(colors[max(0, min(4, shade+shift))]))

    face(x+d, y, w, d)
    face(x+d+w, y, w, d, -1)
    face(x, y+d, d, h, -1)
    face(x+d, y+d, w, h)
    face(x+d+w, y+d, d, h, -1)
    face(x+2*d+w, y+d, w, h)


def rgba(color):
    return tuple(bytes.fromhex(color[1:])) + (255,)


def motif(x, y, rows, colors):
    for v, row in enumerate(rows):
        for u, char in enumerate(row):
            if char == ".":
                continue
            assert (x+u, y+v) in occupied
            canvas.putpixel((x+u, y+v), rgba(colors[int(char)]))


# Hull, recessed radiator slots, crest and tail module.
box(0, 0, 12, 7, 10, pearl)
for start in (0, 22):
    motif(start+1, 11, ("...1111.", "2.300003", "1.322223", "...1111."), graphite)
    motif(start+1, 15, ("....232.",), brass)
box(46, 0, 10, 3, 10, pearl)
motif(57, 1, ("2......2", "........", "1......1", "44....44"), graphite)
box(88, 0, 8, 2, 7, graphite)
box(0, 20, 10, 5, 2, pearl)
motif(14, 23, ("1........1", "3........3", "2........2"), brass)
box(28, 20, 6, 3, 1, graphite)
box(44, 20, 1, 4, 1, graphite)
box(50, 20, 18, 2, 2, graphite)
box(94, 20, 2, 2, 2, brass)
box(0, 30, 4, 2, 11, paint)
motif(11, 31, ("0000", "3333", "2112", "2112", "4444"), paint)
box(32, 30, 4, 1, 1, paint)
box(44, 30, 4, 1, 1, glow)
box(56, 30, 2, 1, 2, glow)

# Moving mask, the twin lights, plus symbol and lower camera.
box(0, 46, 11, 6, 4, pearl)
motif(4, 50, ("..1111111..", "2.........2", "3.........3"), graphite)
box(32, 46, 9, 4, 1, visor)
motif(33, 47, ("124332211", "232111111", "111111111", "000111000"), visor)
box(54, 46, 5, 1, 3, graphite)
box(72, 46, 2, 2, 1, glow)
box(80, 46, 3, 1, 1, glow)
box(90, 46, 1, 3, 1, glow)

# Ducts, brass bearings and alternating light tips on the contra-rotating blades.
box(0, 60, 3, 3, 3, brass)
box(14, 60, 8, 1, 1, graphite)
box(36, 60, 6, 3, 1, pearl)
box(52, 60, 1, 3, 6, pearl)
box(68, 60, 2, 3, 1, paint)
box(78, 60, 2, 3, 2, graphite)
box(0, 72, 8, 1, 1, graphite)
box(20, 72, 1, 1, 8, graphite)
box(40, 72, 2, 2, 2, brass)
motif(1, 72, ("3......3",), pearl)
motif(28, 72, ("3", ".", ".", ".", ".", ".", ".", "3"), pearl)
target = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/textures/entity/scout_droid.png"
target.parent.mkdir(parents=True, exist_ok=True)
canvas.save(target)

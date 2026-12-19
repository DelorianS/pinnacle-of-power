"""Draws the 32x32 Jedi Holocron item icon: a lit glass cube in a gilt frame."""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path("src/main/resources/assets/pinnacleofpower/textures/item/jedi_holocron.png")

# Corners of the cube: top, right shoulder, centre, left shoulder, then the same three down one edge.
T, R, C, L = (15.5, 2), (28, 8), (15.5, 14), (3, 8)
RB, CB, LB = (28, 22), (15.5, 29), (3, 22)


def at(a, b, d, u, v):
    """Point on a face with corner a and edges to b and d."""
    return tuple(a[i] + (b[i] - a[i]) * u + (d[i] - a[i]) * v for i in (0, 1))


def face(draw, a, b, d, glass, glow, core, gold, shine, square=False):
    quad = lambda lo, hi: [at(a, b, d, lo, lo), at(a, b, d, hi, lo), at(a, b, d, hi, hi), at(a, b, d, lo, hi)]
    draw.polygon(quad(0, 1), fill=gold)
    draw.polygon(quad(.15, .85), fill=glass)
    # A lit gem set into the glass. The top face is already diamond-shaped on screen, so its gem is square.
    if square:
        draw.polygon(quad(.3, .7), fill=glow)
        draw.polygon(quad(.42, .58), fill=core)
        draw.line([a, b], fill=shine)
        return
    draw.polygon([at(a, b, d, *p) for p in ((.5, .2), (.8, .5), (.5, .8), (.2, .5))], fill=glow)
    draw.polygon([at(a, b, d, *p) for p in ((.5, .36), (.64, .5), (.5, .64), (.36, .5))], fill=core)
    draw.line([a, b], fill=shine)


def main():
    img = Image.new("RGBA", (32, 32))
    draw = ImageDraw.Draw(img)
    face(draw, L, T, C, "#2f86c9", "#7fe3ff", "#ffffff", "#e0b661", "#fff0b8", square=True)
    face(draw, L, C, LB, "#1b5e9f", "#4dc4f5", "#e6fbff", "#b98538", "#f4d78c")
    face(draw, C, R, CB, "#12427a", "#2f9fdc", "#bdf1ff", "#8c5f27", "#f4d78c")
    # Edges facing the viewer catch the light, the outline falls into shadow
    draw.line([C, CB], fill="#f4d78c")
    draw.line([L, LB, CB, RB, R], fill="#5e3d18")
    for x, y in (C, L, R, T):
        draw.point((round(x), round(y)), fill="#fffbe0")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT)


if __name__ == "__main__":
    main()

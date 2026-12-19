"""Paint the officer UV atlases used by ConstableRenderer and CloneCrewRenderer."""
from pathlib import Path
from random import Random
from PIL import Image

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/textures/entity"
rng = Random(711)


def color(rgb, delta):
    return tuple(max(0, min(255, c + delta)) for c in rgb)


def royal():
    tex = Image.new("RGB", (256, 96))
    for i, rgb in enumerate([
        (83, 34, 53), (33, 22, 32), (50, 29, 44), (201, 153, 86),
        (60, 36, 35), (174, 178, 188), (111, 65, 45), (187, 162, 255),
        (66, 37, 31), (80, 36, 56), (70, 31, 48), (45, 46, 56)
    ]):
        u, v = i % 4 * 64, i // 4 * 32
        for y in range(32):
            for x in range(64):
                tone = rng.randint(-4, 4)
                if i == 9:
                    tone += (11, -9, 1)[x % 3] - abs(16 - y) - abs(18 - x) // 2
                elif i in (1, 2, 10):
                    tone += (1, 5, 0, -6, 9, 0, -1, -2)[y % 8] + (7 if x % 10 == 1 else 0)
                elif i in (3, 5, 7, 11):
                    tone += (-13, 9, 24, -7, -15, 3, 7)[(x - y // 3) % 7]
                elif i == 0:
                    tone += (7, -5, -3, 3, -4)[x % 5]
                else:
                    tone += 8 if y % 6 == 1 else -4
                tex.putpixel((u+x, v+y), color(rgb, tone))
    # Front of the face below the peak. A warmer cheek, shadowed brow and chin strap.
    skin = {"h": (61, 37, 35), "s": (144, 83, 65), "d": (174, 108, 85),
            "m": (199, 136, 105), "l": (226, 163, 125), "b": (78, 43, 37),
            "e": (232, 209, 181), "i": (57, 79, 79), "p": (29, 23, 30),
            "r": (124, 61, 54), "c": (141, 91, 74)}
    for y, row in enumerate((
        "hhhhhhhhhhhh", "hhsssssssshh", "hsddddddddsh", "hdmmmmllmmdh",
        "hdmmmmmllmdh", "sbbbbmmbbbbs", "sdepimdipeds", "sdmmmlmdmmds",
        "sdllmlldllms", "cdmmssssmmdc", "ccdmrrrrmdcc", "cccdmmmmddcc", "cccccccccccc"
    )):
        for x, key in enumerate(row):
            tex.putpixel((12+x, 76+y), color(skin[key], rng.randint(-4, 4)))
    tex.save(OUT / "naboo_security.png")


def guard():
    tex = Image.new("RGB", (256, 176), (45, 48, 54))
    chalk, red, dark = (222, 226, 224), (171, 33, 45), (111, 24, 36)
    steel, under = (153, 163, 174), (40, 44, 54)
    for i, rgb in enumerate([
        chalk, steel, under, (67, 73, 85), (18, 37, 48), red,
        (100, 224, 252), (94, 102, 115), (20, 21, 27), dark, (242, 243, 233), (233, 149, 55)
    ]):
        u, v = i % 4 * 64, i // 4 * 24
        for y in range(24):
            for x in range(64):
                tone = rng.randint(-4, 4)
                if i == 4:
                    tone += 27 if (x+y) % 9 in (0, 1) else -6
                elif i in (2, 3, 7, 8):
                    tone += (6, 1, -8, 0)[y % 4]
                else:
                    tone += 7 if y % 8 == 1 else -3
                tex.putpixel((u+x, v+y), color(rgb, tone))

    def plate(u, v, w, h, d, style):
        # Continuous side strip and lid. The red unit stripes wrap the side of each plate.
        for y in range(-d, h):
            for x in range(2*(w+d)):
                edge = (x-d) % (w+d)
                front = edge < w
                xx = edge if front else edge-w
                span = w if front else d
                dist = min(xx, span-1-xx)
                rgb = chalk
                if style in ("crown", "bucket"):
                    if front and dist >= span//2-2 and y < 4:
                        rgb = red
                    elif not front and y in (3, 4, 5):
                        rgb = dark if y == 5 else red
                    elif y in (10, 11) and not front and xx % 2:
                        rgb = steel
                elif style == "vent":
                    rgb = under if y in (1, 2) and xx % 2 else steel
                elif style == "chest":
                    if front and 0 <= y < 6 and dist in (y, y+1):
                        rgb = red
                    elif y == 7 and 0 < dist < 6:
                        rgb = steel
                    elif y == 2 and front and dist >= 6:
                        rgb = under
                elif style == "shoulder":
                    rgb = chalk if y == 4 or y in (1, 2) and dist == 2 else red
                elif style in ("wrist", "shin") and (y == 1 or front and dist == 3 and y < 6):
                    rgb = red
                elif style == "belt":
                    rgb = steel if xx % 4 else under
                elif style == "abdomen" and y in (3, 6) and dist > 0:
                    rgb = steel
                elif style == "pack" and y in (6, 7):
                    rgb = red
                elif style == "thigh" and y == 6 and dist > 0:
                    rgb = steel
                tone = rng.randint(-5, 5)
                if y == h-1 or dist == 0:
                    tone -= 27
                elif y == 0 or dist == 1:
                    tone += 9
                if rng.randrange(135) == 0:
                    tone += 43 if rgb == red else -37
                tex.putpixel((u+x, v+d+y), color(rgb, tone))

    plate(0, 80, 16, 14, 15, "bucket")
    plate(64, 80, 14, 2, 13, "crown")
    plate(64, 96, 10, 4, 3, "vent")
    plate(128, 80, 16, 10, 9, "chest")
    plate(192, 80, 14, 11, 5, "pack")
    plate(0, 112, 16, 4, 9, "belt")
    plate(64, 112, 8, 6, 9, "shoulder")
    plate(128, 112, 7, 9, 7, "shin")
    plate(160, 112, 7, 8, 7, "thigh")
    plate(192, 112, 7, 8, 7, "wrist")
    plate(0, 144, 15, 8, 9, "abdomen")
    plate(64, 144, 7, 3, 10, "boot")
    tex.save(OUT / "clone_guard.png")


if __name__ == "__main__":
    royal()
    guard()

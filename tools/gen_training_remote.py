# Build the training remote's 128 px box-UV atlas with hand-painted face layouts.
from pathlib import Path
from PIL import Image

atlas = Image.new("RGBA", (128, 128))
ink = {
    # graded violet iron, cool porcelain and warm brass
    "0": "171b2c", "1": "262e40", "2": "364559", "3": "52647b", "4": "8195a4",
    "A": "8997ab", "B": "aebcc7", "C": "cdd5d3", "D": "e4e7dc", "E": "fff9e9",
    "a": "693738", "b": "984c2c", "c": "c87934", "d": "eda84b", "e": "ffdb86",
    "t": "144e67", "u": "148498", "v": "32c6d3", "w": "76f1ef", "x": "d1fffc",
    "l": "923127", "m": "df5621", "n": "ff9826", "o": "ffd650", "p": "fff9c6",
    "*": "ffffff",
}


def point(x, y, k):
    assert atlas.getpixel((x, y))[-1] == 0, (x, y)
    atlas.putpixel((x, y), (*bytes.fromhex(ink[k]), 255))


def box(u, v, w, h, d, ramp, front=(), top=(), side=(), rear=()):
    # Keep UVs snapped to the pixel grid used by Minecraft's ModelPart.Cube.
    def face(x, y, width, height, motif, bias):
        if motif:
            assert len(motif) == height and all(len(row) == width for row in motif), motif
        for j in range(height):
            for i in range(width):
                tone = 2 + bias
                if j == 0 or i == 0:
                    tone += 1
                if j == height - 1 or i == width - 1:
                    tone -= 1
                # Occasional two-pixel worn metal chips.
                if (i // 2 + 7 * j + x) % 15 == 3:
                    tone -= 1
                key = motif[j][i] if motif else ramp[max(0, min(4, tone))]
                point(x + i, y + j, key)

    face(u + d, v, w, d, top, 1)
    face(u + d + w, v, w, d, (), -1)
    face(u, v + d, d, h, side, 0)
    face(u + d, v + d, w, h, front, 0)
    face(u + d + w, v + d, d, h, [r[::-1] for r in side], 0)
    face(u + d + w + d, v + d, w, h, rear, -1)


iron, white, gold = "01234", "ABCDE", "abcde"
aqua, amber = "tuvwx", "lmnop"
box(0, 0, 14, 14, 15, iron)
box(64, 0, 12, 16, 12, gold)
box(0, 32, 12, 12, 18, iron)
box(64, 32, 12, 12, 3, gold, front=(
    "34dee33eedd3",
    "4edccbbccde4",
    "dd21000012dd",
    "dc10000001cd",
    "dc00000000cd",
    "320000000023",
    "320000000023",
    "dc00000000cd",
    "dc10000001cc",
    "bc21000012cb",
    "3cbbaaaabbc3",
    "23bcc22ccbb2",
))
box(96, 32, 10, 10, 3, iron, front=(
    "2344444432",
    "3301111033",
    "4010000104",
    "3100000013",
    "3100000013",
    "3100000013",
    "3100000013",
    "3010000103",
    "2301111032",
    "1122332211",
))
# Brighter highlights in the upper-left quadrant keep the aperture dimensional.
for index, ramp in enumerate([aqua, amber]):
    motif = ("00tuvt00", "0uvwwvu0", "tv**xxvt", "uw*xxwwu",
             "vwx**xwv", "tvwxxwvt", "0uvwxxu0", "00tuvt00")
    box(64 + index*20, 48, 8, 8, 1, ramp, front=[r.translate(str.maketrans(aqua, ramp)) for r in motif])
    box(106, 48 + 4*index, 4, 1, 1, ramp, front=(ramp[2:4] + ramp[4:2:-1],))
    box(24 + index*24, 96, 4, 4, 4, ramp, front=[r.translate(str.maketrans(aqua, ramp)) for r in
                                              ("vwwv", "w**w", "w**w", "vwwv")])
    box(72 + index*26, 96, 2, 2, 9, ramp)
box(0, 64, 11, 3, 14, white,
    front=("2CDdeeeeDC2", "BCcdddddCCB", "ABabccccBBA"),
    side=("DDEEDEebDDDDCB", "BC4BBdcadCC4CB", "ABBBAcaabBBBBA"))
box(52, 64, 9, 2, 12, white,
    front=("DDcdeedDD", "CBbcddcBC"),
    top=("EDCdeedDE", "EDDceedDD", "DCBcddcCC", "DCABccBBC",
         "EDCDEEDDE", "DECDEEDCD", "EDCDDDEDE", "DCCDDDCDB",
         "DCDDDCCCD", "EBB333BCB", "DCB121BBD", "CBCBBBBBC"))
box(100, 64, 6, 2, 7, gold)
box(0, 84, 8, 4, 4, white, front=("DEdeeedD", "DB4334BD", "A300003A", "B223322B"))
box(28, 84, 5, 1, 8, gold, top=("deeed", "edede", "cdedc", "bcddb", "bdedb", "cdecc", "bcddb", "accba"))
box(58, 84, 5, 4, 5, iron)
box(82, 84, 8, 2, 2, iron, rear=("30303030", "20202020"))
box(108, 84, 3, 1, 3, gold)
box(0, 96, 8, 8, 2, iron, rear=(
    "33cddc33", "3c4444c3", "c40vv04c", "d4vxxv4d",
    "d4vxxv4d", "c40vv04c", "3c4444c3", "33cddc33",
))
target = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/textures/entity"
target.mkdir(parents=True, exist_ok=True)
atlas.save(target / "training_remote.png")

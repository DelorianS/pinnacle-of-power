"""Build the two 64x64 humanoid UV atlases from authored pixel tiles."""
from pathlib import Path
from PIL import Image

out = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/textures/entity"
out.mkdir(exist_ok=True, parents=True)


def skin(name, palette, mask, plate, shoulder, greave):
    image = Image.new("RGBA", (64, 64))
    colors = dict(zip("0123456789", ("#" + c for c in palette.split())))

    def tile(x, y, rows):
        for j, row in enumerate(rows.split()):
            for i, key in enumerate(row):
                if key != ".":
                    image.putpixel((x+i, y+j), tuple(bytes.fromhex(colors[key][1:])) + (255,))

    def box(x, y, w, h, d, front, side, back):
        tile(x+d, y, " ".join(["2"*w] * d))
        tile(x+d+w, y, " ".join(["0"*w] * d))
        tile(x, y+d, side)
        tile(x+d, y+d, front)
        tile(x+d+w, y+d, " ".join(s[::-1] for s in side.split()))
        tile(x+d*2+w, y+d, back)

    box(0, 0, 8, 8, 8, mask,
        "12232213 21233212 32122110 13105100 21148006 11035001 01102110 00110001",
        "12333321 21233212 21122112 11011011 11066011 11100111 01111110 00111100")
    box(16, 16, 8, 12, 4, plate,
        "1331 2221 0110 4114 2222 1111 3113 2112 5555 1001 2112 1001",
        "55555555 41111114 14100141 01411410 00144100 10011001 21100112 01211210 55544555 11000011 21111112 11000011")
    for x, y in [(40, 16), (32, 48)]:
        box(x, y, 4, 12, 4, shoulder, shoulder, shoulder)
    for x, y in [(0, 16), (16, 48)]:
        box(x, y, 4, 12, 4, greave, greave, greave)
    image.save(out / (name + ".png"))


skin("ash_knight", "100E18 201D2B 343043 50485A 99513B D68852 B02017 FF5121 FFA740 FFF5C8",
     "23344332 32155123 11144111 00000000 79800897 10744701 21066012 10400401",
     "43100134 54266245 15177151 21499412 32177123 03266230 23011032 11200211 55544555 00488400 21044012 12011021",
     "4554 4334 3223 4664 2112 1001 0110 5445 2772 2112 1001 0110",
     "4114 2112 1001 0110 3553 2112 1001 2112 2662 1001 3223 1111")
skin("tide_duelist", "081328 102642 244772 346B95 96B7C9 E5EFF2 1263D2 22BEFF 83FFF7 F8FFFF",
     "12355321 23544532 34455443 11044011 08977980 30755703 23144132 12300321",
     "52177125 45288254 14599541 12455421 31244213 23155132 32341323 13411031 55577555 22188122 13211231 21300312",
     "4554 5445 3553 2112 1661 1221 2332 4554 4884 3443 1111 0220",
     "2222 2332 1661 1221 4554 3443 2112 1001 2772 1221 2442 1111")
skin("rift_scout", "130F23 27233C 453850 736376 BF7350 FFC56D D13722 FF572E FFB936 FFF5C2",
     "23333332 35434442 23333432 10000001 67899876 10100101 21033012 14411441",
     "40222114 05133341 21555423 16254111 23254212 14452131 21534132 15122111 44455544 02211220 11011011 12100121",
     "5445 4774 3423 2112 1221 1001 2112 4334 5225 2002 0110 0110",
     "3113 2222 2112 1001 4224 3113 2112 1001 3443 1221 2112 1001")

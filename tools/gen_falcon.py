'''Deterministic Fillennium Falcon material atlas and inventory sprite. Run at the repo root.'''
import math
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

root = Path('src/main/resources/assets/pinnacleofpower/textures')
rng = Random(5327)
size = 96
sheet = Image.new('RGBA', (4*size, 4*size))


def color(base, factor):
    return tuple(max(0, min(255, round(c*factor))) for c in base)


def plate(index, base):
    img = Image.new('RGB', (size, size), base)
    draw = ImageDraw.Draw(img)
    # Each tile is a lane between radial ribs, with its dark edge towards the rim.
    heights = [0, 18, 57, 77, 96] if index % 2 else [0, 32, 51, 96]
    for y, end in zip(heights, heights[1:]):
        x = 0
        while x < size:
            right = x+rng.randint(23, 60)
            if right > size-14:
                right = size
            tint = rng.uniform(.89, 1.06)
            draw.rectangle((x, y, right-1, end-1), fill=color(base, tint), outline=color(base, .64))
            draw.line((x+1, y+1, right-2, y+1), fill=color(base, 1.1))
            draw.point((x+3, y+4), color(base, .44))
            draw.point((x+6, y+4), color(base, .44))
            if rng.random() < .27:
                draw.rectangle((x+4, end-8, right-5, end-4), fill='#4e504d')
                for i in range(x+5, right-5, 3):
                    draw.line((i, end-7, i, end-5), fill='#9d9c95')
            x = right
    if index == 1:
        draw.rectangle((0, 19, 78, 55), fill='#b25546')
        draw.line((45, 19, 45, 55), fill='#853a31')
        draw.rectangle((82, 19, 94, 55), fill='#b76252')
        for _ in range(210):
            draw.point((rng.randrange(size), rng.randrange(19, 55)), '#bbaea0')
    for _ in range(14):
        x, y = rng.randrange(size), rng.choice(heights)
        for j in range(15):
            k = y+j
            if k < size:
                img.putpixel((x, k), color(img.getpixel((x, k)), .71+.017*j))
    for x in range(size):
        for y in range(size):
            tint = rng.uniform(.964, 1.036)*(.91+.09*min(1, x/9, (size-1-x)/9))
            img.putpixel((x,y), color(img.getpixel((x,y)), tint))
    return img


for tile, base in enumerate([(229,222,201), (215,207,187), (204,202,186), (178,179,175), (119,120,115)]):
    sheet.paste(plate(tile, base), (tile%4*size, tile//4*size))

for tile in range(5, 16):
    im = Image.new('RGBA', (size, size), '#202328')
    d = ImageDraw.Draw(im)
    if tile == 5:  # Exposed conduits, cable trays and fittings.
        for y in range(6,96,12):
            d.line((0,y,95,y), '#656964', 5)
            d.line((0,y-1,95,y-1), '#acaea2', 1)
        for _ in range(56):
            x,y=rng.randrange(size),rng.randrange(size)
            w,h=rng.randrange(6,22),rng.randrange(4,20)
            d.rectangle((x,y,x+w,y+h), rng.choice(['#25282a','#777970','#575852','#999b91']), '#141617')
            d.line((x+1,y+1,x+w-1,y+1), '#b9b6a6')
    elif tile == 6:
        im=plate(tile, (181,81,65))
    elif tile == 7:
        for y in range(96):
            d.line((0,y,95,y),color((22,38,50), .64+1.3*math.exp(-((y-28)/11)**2)))
        d.polygon([(19,0),(27,0),(12,43),(2,43)], '#425967')
        d.line((30,0,15,42), '#435866', 2)
    elif tile == 8:
        for y in range(96):
            f=math.sin(y*math.pi/95)**.46
            d.line((0,y,95,y),(int(27+202*f*f),int(80+174*f),255))
        for x in range(0,96,24):
            d.line((x,0,x,95),'#6ed8ff',2)
    elif tile == 9:
        for y in range(96):
            alpha=round(245*math.sin(y*math.pi/95)**4)
            d.line((0,y,95,y),(65,187,255,alpha))
    elif tile == 10:
        for y in range(0,96,6):
            d.line((0,y,95,y),'#737272',3)
            d.line((0,y,95,y),'#b0ada2')
        for x in range(9,96,24):
            d.line((x,0,x,96),'#363735',4)
    elif tile == 11:
        im=plate(tile, (56,58,63))
    elif tile == 12:
        d.rectangle((0,0,95,95), (0,0,0,0))
        for r,c in [(47,'#969588'),(44,'#555752'),(41,'#bab7a9'),(37,'#252931'),(35,'#686b66'),(30,'#313635')]:
            d.ellipse((48-r,48-r,48+r,48+r),c)
        for a in range(0,360,15):
            t=math.radians(a)
            d.line((48,48,48+32*math.sin(t),48+32*math.cos(t)),'#7b7b72',2)
        d.ellipse((38,38,58,58),'#aea99c','#49493e',2)
    else:
        im=Image.new('RGB', (size,size), ['#ff724a','#c2f4ff','#282b2b'][tile-13])
    sheet.paste(im, (tile%4*size, tile//4*size))

sheet.save(root/'entity/fillennium_falcon.png')

# The offset flight pod, dorsal dish and twin mandibles remain legible in a hotbar slot.
palette = {'k':'27282f','g':'606268','s':'a3a3a0','b':'c5bfae','i':'ebe3cf','r':'b45643',
           'w':'fff0d4','v':'326486','l':'90f1ff'}
sprite = Image.new('RGBA', (32,32))
rows = [
    '................................',
    '...........kk......kk...........',
    '..........kibk....ksik..........',
    '..........kiik....kbik..........',
    '.........kiisk....kisgk.........',
    '.........kibsk....kbibk.........',
    '........kirrbk....ksrrgk........',
    '........kbbssk....kigibk.kkk....',
    '.......kiiggskiigikbggigkvlgk...',
    '.......kbiggbkiisgkigbgikvvsk...',
    '......kisbrrbkibgikbisbggigik...',
    '.....kibiibibgisgigbsikibbbbbk..',
    '....ksbibiggbggkgggbiisrrgggsk..',
    '...kiibsrrbgssgggssgibbibibsigk.',
    '..kiirrgbgibgkkvkkgibsrbbigbgk..',
    '..kbigsggkbsgkvvgkgiggbgggsigk..',
    '.kgssgkggigiskggkkgsisibbssgsgk.',
    '.kbbbgsbbgisiigggbssgigiiggssgk.',
    '.ksssgsbgkbgbsgggsgisgbgsbbsbgk.',
    '..krigksgrrgssigggsisgrrgkssgk..',
    '..kbigbiibbbgigggbgibbissgibgk..',
    '...kisbgkggsgiisigggsggggbsgk...',
    '...kgibgkkkgsgbbbsigsgkkgirgk...',
    '....kisgsbgibgkkgkkibsbgsibk....',
    '.....kibsbgkbsggbggsbkgbibk.....',
    '......kggssibbbssbbibbsggk......',
    '.......krggbbbbggbsbbggrk.......',
    '........kllggggggggggllk........',
    '.........kkllllllllllkk.........',
    '...........kkkkkkkkkk...........',
    '................................',
    '................................',
]
for y,row in enumerate(rows):
    assert len(row)==32
    for x,c in enumerate(row):
        if c!='.':
            sprite.putpixel((x,y),tuple(bytes.fromhex(palette[c]))+(255,))
sprite.save(root/'item/fillennium_falcon.png')

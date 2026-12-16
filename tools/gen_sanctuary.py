"""Original pixel tiles, the inlaid font and miniature painted chapter landscapes. Run with Pillow."""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources'
A = ROOT / 'assets/pinnacleofpower'
D = ROOT / 'data/pinnacleofpower'
ID = 'pinnacleofpower:'
rng = random.Random(1815)


def write(f, obj):
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf8')


def palette(spec):
    return ['#' + n for n in spec.split()]


stone = palette('998174 b69f8b cab8a2 dccfbc e4d9c7 ece3d1 f4eddb fbf6e5')
gold = palette('503339 714137 946045 ad774a c38a4d dfa95e f5cd7b ffe9a0')
ink = palette('171724 222131 292936 30323e 343845 39414a 454959 555563')
silk = palette('401f29 5b232e 712937 862e3c 903442 993e46 ac4950 bd6555')
glow = palette('29384e 29516b 3b7e8d 51acb5 73d8d8 9bf2e5 cafded f4ffdc')
blocks = []


def base(p, seed, bevel=True):
    # Little runs of pixels break up the plane, leaving quiet space for adjacent tiles.
    r = random.Random(seed)
    pic = Image.new('RGB', (16, 16), p[4])
    pen = ImageDraw.Draw(pic)
    for _ in range(29):
        x, y = r.randrange(16), r.randrange(16)
        w = r.choice([1, 1, 2, 3, 4])
        color = r.choice([3, 3, 4, 5, 5])
        pen.line((x, y, x+w, y), fill=p[color])
        if w > 2:
            pen.line((x+1, y-1, x+w-1, y-1), fill=p[color])
    if bevel:
        pen.line([(0, 14), (0, 0), (14, 0)], p[6])
        pen.line([(15, 0), (15, 15), (0, 15)], p[2])
        pen.point((0, 0), p[7])
        pen.point((15, 15), p[1])
    return pic


def material(name, pic):
    item = ID+name
    blocks.append(item)
    model = ID+'block/'+name
    pic.save(A/f'textures/block/{name}.png')
    write(A/f'blockstates/{name}.json', {'variants': {'': {'model': model}}})
    write(A/f'models/block/{name}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': model}})
    write(A/f'models/item/{name}.json', {'parent': model})
    pool = {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': item}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}
    write(D/f'loot_tables/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [pool]})


material('alabaster', base(stone, 17))
marble = base(stone, 20)
p = ImageDraw.Draw(marble)
for x,y,w in [(1,11,2),(3,10,3),(5,9,3),(7,8,2),(8,7,1),(9,6,4),(12,5,2),(14,4,1),
              (2,12,2),(3,13,3),(6,14,2),(2,4,2),(3,3,3),(6,2,1)]:
    p.line((x,y,x+w-1,y),stone[3])
    p.point((x,y-1),stone[6])
material('veined_alabaster', marble)
material('inkstone', base(ink, 6))
material('oxblood_tile', base(silk, 12))
material('sun_brass', base(gold, 14))
inlay = base(ink, 8)
p = ImageDraw.Draw(inlay)
for x in (2, 12):
    p.line((x,0,x,15),gold[5])
    p.line((x+1,0,x+1,15),gold[2])
    p.line((x,3,x,5),gold[7])
    p.line((x,12,x,14),gold[4])
p.rectangle((6,0,9,15),fill=ink[2])
p.line((7,0,7,15),ink[4])
material('bronze_inlay', inlay)
seal = base(ink, 15)
p = ImageDraw.Draw(seal)
for x in range(16):
    for y in range(16):
        i,j = sorted([abs(7.5-x),abs(7.5-y)])
        if i+j == 6: p.point((x,y),gold[4])
        if i+j <= 3 or i == .5: p.point((x,y),gold[6 if x+y<16 else 4])
        if j <= 1.5: p.point((x,y),glow[7 if i==.5 else 4])
        if 3.5 <= i <= 4.5 and j <= 4.5: p.point((x,y),gold[6])
material('star_seal',seal)
lamp = base(gold, 16)
p = ImageDraw.Draw(lamp)
for i,col in enumerate([ink[2],gold[3],gold[6],glow[2],glow[4],glow[6],glow[7]]):
    p.rectangle((i,i,15-i,15-i), outline=col)
p.rectangle((6,6,9,9),fill=glow[7])
for x in (3,12):
    for y in (3,12): p.rectangle((x-1,y-1,x+1,y+1),fill=gold[6])
material('votive_lamp',lamp)
write(D/'tags/blocks/sanctuary.json', {'values': blocks})


def box(x,y,z,x2,y2,z2,side,top=None):
    faces = {face: {'texture': '#'+(top if face=='up' and top else side)}
             for face in ['north','south','up','down','east','west']}
    return {'from':[x,y,z], 'to':[x2,y2,z2], 'faces':faces}


parts = [box(1,0,1,15,2,15,'ink','brass'),box(2,2,2,14,3,14,'brass'),
         box(3,3,3,13,9,13,'inlay'),box(2,9,2,14,10,14,'brass'),
         box(1,10,1,15,12,15,'ink','seal'),box(5,13,5,11,19,11,'lamp','seal')]
for x in (1,12):
    for z in (1,12):
        parts += [box(x,3,z,x+3,10,z+3,'white'),box(x,12,z,x+3,13,z+3,'brass')]
textures = {k: ID+'block/'+v for k,v in zip(('ink','brass','inlay','seal','lamp','white','particle'),
            ('inkstone','sun_brass','bronze_inlay','star_seal','votive_lamp','alabaster','inkstone'))}
write(A/'models/block/attunement_font.json', {'textures':textures,'elements':parts})
write(A/'blockstates/attunement_font.json', {'variants':{'':{'model':ID+'block/attunement_font'}}})

# A tiny octahedral reliquary. Warm bronze fittings frame a shard of cold light.
icon = Image.new('RGBA',(16,16))
p = ImageDraw.Draw(icon)
for y,row in enumerate([
    '................','.......bb.......','......bHGb......','.....bHPXGb.....',
    '....bHPstXGb....','...bHHsttqXGb...','..bHPstWWttXGb..','.bHHGttWWtqGGGb.',
    '.bGGGqqttqqGbbd.','..bGqsqqqqqGbd..','...bGqsqqqGbd...','....bGqqqGbd....',
    '.....bGqGbd.....','......bGbd......','.......dd.......','................']):
    for x,c in enumerate(row):
        if c!='.':
            p.point((x,y),dict(b=gold[1],d=ink[0],G=gold[5],H=gold[7],P=glow[6],s=glow[5],
                               t=glow[4],q=glow[2],X=glow[1],W=glow[7])[c])
icon.save(A/'textures/item/trial_holocron.png')
write(A/'models/item/trial_holocron.json',{'parent':'minecraft:item/generated','textures':{'layer0':ID+'item/trial_holocron'}})

atlas=Image.new('RGB',(296,168))
for k in range(3):
    sky=Image.new('RGB',(296,56))
    p=ImageDraw.Draw(sky)
    ramp=palette(['101932 17284b 1c3f63 265779 3a809d 67caca e9fff4',
                  '332345 633950 9e4f53 e47756 fba763 ffdf90 fff7cb',
                  '11162c 202943 334465 435c79 6f92a8 9ebacd d6fffb'][k])
    for y in range(56):
        p.line((0,y,295,y),ramp[min(5,(y+5)//9)])
    for _ in range(65):
        x,y=rng.randrange(296),rng.randrange(27)
        p.point((x,y),rng.choice(ramp[3:]))
    for _ in range(22):
        x,y=rng.randrange(296),rng.randrange(11,34)
        p.line((x,y,x+rng.randrange(4,35),y),ramp[(y+8)//9])
    sun=[193,113,187][k]
    p.ellipse((sun-12,11,sun+12,35),fill=ramp[-1])
    for layer in range(2):
        for x in range(-20,315,13):
            y=rng.randint(11,36)+layer*7
            if k: y+=10
            p.polygon([(x-22,55),(x,y),(x+32,55)],ramp[2-layer])
            p.polygon([(x,y),(x+11,y+8),(x+32,55),(x+4,55)],ramp[1-layer])
            if not k:
                p.polygon([(x-5,y+8),(x,y),(x+7,y+6),(x+1,y+4),(x-1,y+7),(x-2,y+6)],ramp[5-layer])
    if not k:
        for x in [21,27,46,52,61,78,235,247,259,268,278,289]:
            y=rng.randint(2,28)
            p.polygon([(x-8,56),(x,y+5),(x+6,y),(x+11,56)],ramp[0])
            p.polygon([(x-6,54),(x,y+5),(x+5,y),(x+2,40)],ramp[2])
            p.line((x,y+5,x+6,y),ramp[5])
        for x,y in [(145,21),(153,27),(137,30)]:
            p.polygon([(x-4,40),(x-3,y+4),(x+2,y),(x+4,38)],glow[4])
            p.line((x-3,y+4,x+2,y),glow[7])
            p.line((x-3,y+4,x-2,38),glow[6])
    elif k==1:
        for x,y in [(147,28),(207,32),(189,25),(169,12),(154,29),(197,33)]:
            p.rectangle((x-5,y+5,x+5,52),ramp[0])
            p.rectangle((x-6,y+5,x+6,y+7),ramp[1])
            p.polygon([(x-4,y+5),(x,y),(x+4,y+5)],ramp[0])
            p.line((x,y-6,x,y+2),ramp[0])
            for dx in [-3,0,3]:p.line((x+dx,y+10,x+dx,y+14),ramp[5])
        for x in (7,38,246,277):
            p.rectangle((x,0,x+11,55),ramp[0])
            p.line((x+10,0,x+10,46),ramp[3])
            p.rectangle((x-3,0,x+14,6),ramp[0])
    else:
        for x,y,r in [(82,29,21),(122,34,13),(230,20,33),(187,36,13)]:
            p.rectangle((x-4,y,x+4,55),ramp[0])
            p.ellipse((x-r,y-r//3,x+r,y+8),ramp[1])
            p.line((x-r,y,x+r,y),ramp[5])
            p.line((x-r,y+3,x+r,y+3),ramp[0],2)
            p.line((x,y-r//2-5,x,y-r//3),ramp[1])
            for dx in range(-r+4,r-3,5):p.line((x+dx,y+3,x+dx+1,y+3),gold[6])
        p.line((0,38,295,38),ramp[0],3)
        for _ in range(85):
            x,y=rng.randrange(296),rng.randrange(53)
            p.line((x,y,x-2,y+4),ramp[3])
    atlas.paste(sky,(0,k*56))
(A/'textures/gui').mkdir(exist_ok=True)
atlas.save(A/'textures/gui/jedi_atlas.png')

"""Original woven mantle textures, icons and matching workbench recipes."""
from pathlib import Path
import json
import math
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources'
assets = root / 'assets/pinnacleofpower'
for index, (suffix, wool, cloth, trim, gem) in enumerate([
    ('', 'brown', 0x925533, 0xffce73, 0x43ebeb),
    ('_ash', 'black', 0x393448, 0xcd6849, 0xff3734),
    ('_dawn', 'white', 0xe8d6b5, 0xb58138, 0x53bcee),
    ('', None, 0x522441, 0xf9bd73, 0xff7377),
    ('', None, 0x144549, 0x79e3d6, 0xdcffec),
    ('', None, 0x273e69, 0xbdcdef, 0x7afeff),
    ('', None, 0x672123, 0xe99e51, 0xffb53a),
    ('', None, 0x262529, 0xaaa7b2, 0xd8acff),
    ('', None, 0x576144, 0xe3d49e, 0xb2ff68)
]):
    name = 'jedi_cloak' + suffix

    def shade(rgb, f):
        return tuple(min(255, int((rgb >> shift & 255)*f)) for shift in (16,8,0))

    tex = Image.new('RGB',(48,80))
    for y in range(80):
        for x in range(48):
            d = min(x,47-x)
            f = .84+.14*math.cos(d*.76-y*.014)+.055*((x+y)%2)-.12*(y/80)
            color = cloth
            if d in (1,3) or y in (74,77) or y==71-d%6 and d%6<3 and d>4:
                color = trim
            if d==0 or y>=78 or y==76:
                f *= .55
            tex.putpixel((x,y), shade(color,f))
    # Border-only and sunburst brocades use the same seam UVs as the original crest.
    def robe(image,motif):
        image.save(assets/f'textures/entity/robe_{index}_{motif}.png')
    robe(tex,1)
    star = tex.copy()
    ink = ImageDraw.Draw(star)
    for i in range(12):
        angle=i*math.pi/6
        r=17 if i%3==0 else 11
        ink.line([(24+6*math.cos(angle),29+6*math.sin(angle)),(24+r*math.cos(angle),29+r*math.sin(angle))],fill=shade(trim,.96))
    ink.ellipse((19,24,29,34),outline=shade(trim,1))
    ink.polygon([(24,26),(26,29),(24,32),(22,29)],fill=shade(gem,1))
    robe(star,2)
    draw = ImageDraw.Draw(tex)
    for sign in (-1,1):
        for i in range(3):
            draw.line([(24+sign*(11-i*3),22+i*4),(24+sign*(9-i*3),33+i),(24,41-i*2)],fill=shade(trim,.97),width=1)
    draw.polygon([(24,16),(26,29),(24,36),(22,29)],fill=shade(trim,1))
    draw.polygon([(24,23),(25,29),(24,32),(23,29)],fill=shade(gem,1))
    robe(tex,0)
    if not wool: continue
    tex.save(assets/f'textures/entity/{name}.png')
    icon = Image.new('RGBA',(16,16))
    draw = ImageDraw.Draw(icon)
    draw.polygon([(5,1),(10,1),(14,5),(12,7),(14,14),(1,14),(3,7),(1,5)],fill=shade(cloth,.5))
    draw.polygon([(5,2),(10,2),(12,5),(10,6),(12,13),(3,13),(5,6),(3,5)],fill=shade(cloth,1))
    draw.rectangle((6,2,9,4),fill=shade(cloth,.32))
    draw.line([(4,4),(7,6),(6,13)],fill=shade(trim,1))
    draw.line([(11,4),(8,6),(9,13)],fill=shade(trim,.8))
    draw.rectangle((7,6,8,7),fill=shade(gem,1))
    icon.save(assets/f'textures/item/{name}.png')
    model = dict(parent='minecraft:item/generated',textures=dict(layer0='pinnacleofpower:item/'+name))
    recipe = dict(type='minecraft:crafting_shaped',pattern=['WGW','W W','W W'],
                  key={'W':dict(item='minecraft:'+wool+'_wool'),'G':dict(item='minecraft:gold_ingot')},
                  result=dict(item='pinnacleofpower:'+name))
    for file,data in [(assets/f'models/item/{name}.json',model),(root/f'data/pinnacleofpower/recipes/{name}.json',recipe)]:
        file.write_text(json.dumps(data,indent=2)+chr(10))

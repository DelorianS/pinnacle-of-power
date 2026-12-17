"""Generate the 16px material tiles, relief profiles and block item resources for the desert court."""
from pathlib import Path
from random import Random
from PIL import Image,ImageDraw
import json

root=Path(__file__).resolve().parents[1]/'src/main/resources'
assets=root/'assets/pinnacleofpower'
def write(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,indent=2)+'\n')

def shade(rgb,d):
    return tuple(max(0,min(255,c+d)) for c in rgb)
def box(a,b,texture):
    return {"from":a,"to":b,"faces":{side:{"texture":"#"+texture} for side in
            ["up","down","west","east","south","north"]}}

def tile(name,col,profile=None):
    global im,pen,random
    random=Random(name)
    key='pinnacleofpower:block/'+name
    textures={"top":key,"side":key,"particle":key}
    if profile:
        textures["top"]="pinnacleofpower:block/court_iron"
        model={"textures":textures,"elements":profile}
    else:
        model={"parent":"minecraft:block/cube_all","textures":{"all":key}}
    write(assets/'models/block'/(name+'.json'),model)
    write(assets/'blockstates'/(name+'.json'),{"variants":{"":{"model":key}}})
    write(assets/'models/item'/(name+'.json'),{"parent":key})
    write(root/'data/pinnacleofpower/loot_tables/blocks'/(name+'.json'),{
          "type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item",
          "name":"pinnacleofpower:"+name}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
    im=Image.new('RGB',(16,16))
    pen=ImageDraw.Draw(im)
    for y in range(16):
        for x in range(16):
            im.putpixel((x,y),shade(col,random.randint(-5,5)))
    return assets/'textures/block'/(name+'.png')

def rect(x,y,w,h,c):
    pen.rectangle((x,y,x+w-1,y+h-1),fill=c)

for name,color in [('sunbaked_plaster',(189,110,67)),('saltworn_plaster',(210,143,90)),
                   ('smoked_plaster',(109,78,61)),('court_iron',(53,47,46))]:
    path=tile(name,color)
    for i in range(22):
        x=random.randrange(16)
        y=random.randrange(16)
        for j in range(random.randint(3,10)):
            im.putpixel((x%16,y%16),shade(color,random.randint(-7,5)-i//4))
            x+=random.choice([-1,1,1])
            y+=random.choice([-1,0,0,1])
    if name=='court_iron':
        for x in (0,15):
            rect(x,0,1,16,(34,30,30))
            rect(0,x,16,1,(34,30,30))
        for x in (2,13):
            for y in (2,13):
                rect(x,y,1,2,(28,24,23))
                rect(x,y,1,1,(110,93,75))
    im.save(path)

base=(75,55,44)
ribs=[box([1,0,1],[15,16,15],"top")]
for i in (2,7,12):
    ribs.extend([box([i,0,0],[i+2,16,16],"side"),box([0,0,i],[16,16,i+2],"side")])
path=tile('fluted_bronze',base,ribs)
for i in (2,7,12):
    rect(i,0,1,16,(128,86,55))
    rect(i+1,0,1,16,(87,62,46))
for y in (0,15): rect(0,y,16,1,(67,49,39))
im.save(path)
# Separate bars leave real openings over the maintenance tunnel.
grid=[box([x,12,0],[x+1,16,16],"side") for x in (0,5,10,15)]
grid.extend(box([0,10,z],[16,12,z+2],"side") for z in (1,5,9,13))
grid.extend(box([0,0,z],[16,10,z+1],"top") for z in (0,15))
path=tile('pit_grille',(26,23,26),grid)
for y in (1,5,9,13):
    rect(0,y,16,2,(65,56,51))
    rect(0,y,16,1,(111,90,72))
    for x in (0,5,10,15): rect(x,y-1,1,4,(80,65,55))
im.save(path)

for name in ('court_lamp','watch_light','bronze_medallion'):
    # Recessed plate behind a bevelled rim.
    shape=[box([1,0,1],[15,16,15],"side")]
    for y in (0,14): shape.append(box([0,y,0],[16,y+2,16],"top"))
    for x in (0,14):
        for z in (0,14): shape.append(box([x,2,z],[x+2,14,z+2],"top"))
    path=tile(name,(42,33,31),shape)
    for x in (2,13):
        rect(x,2,1,12,(124,83,49))
        rect(2,x,12,1,(139,99,64))
    if name=='court_lamp':
        for y in range(3,13):
            for x in range(3,13):
                if (x+y)%6==0 or (x-y)%6==0:
                    im.putpixel((x,y),(125,65,32))
                else: im.putpixel((x,y),(255,187+random.randrange(44),90))
    elif name=='watch_light':
        for y in (5,9):
            rect(3,y,10,3,(28,56,78))
            rect(4,y,8,2,(53,167,232))
            rect(5,y,6,1,(174,240,255))
    else:
        for i,color in enumerate([(126,81,46),(191,144,77),(76,51,39),(42,33,25)]):
            pen.ellipse((3+i,3+i,12-i,12-i),fill=color)
        rect(7,6,2,4,(181,120,59))
        rect(6,7,4,2,(226,170,81))
    im.save(path)

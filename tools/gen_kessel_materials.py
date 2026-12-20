"""Pixel art for the working face, lock controls, ore samples, Phrik and the chart."""
import json
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw
from buildkit import cloud

assets = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower"
rng = random.Random(219)


def write(path, data):
    (assets/path).write_text(json.dumps(data,indent=2)+"\n")


def save(name, im, block=False):
    loc = "block/" if block else "item/"
    im.save(assets/("textures/"+loc+name+".png"))
    model = "pinnacleofpower:"+loc+name
    if block:
        write(f"blockstates/{name}.json", {"variants":{"":{"model":model}}})
        write(f"models/block/{name}.json", {"parent":"minecraft:block/cube_all","textures":{"all":model}})
        write(f"models/item/{name}.json", {"parent":model})
    else:
        write(f"models/item/{name}.json", {"parent":"minecraft:item/generated","textures":{"layer0":model}})


def mineral():
    # Split shale with a hot, brittle seam.
    im = Image.new("RGB",(16,16))
    d = ImageDraw.Draw(im)
    for y in range(16):
        for x in range(16):
            n = int(32+28*cloud(x,y*2,0,3)+rng.randrange(-8,9))
            im.putpixel((x,y),(n+6,n-2,n))
    for x,y,w in [(1,3,1),(3,4,2),(5,6,2),(9,7,1),(11,9,2),(14,11,1),(6,11,1),(10,2,1),(2,13,1)]:
        d.polygon([(x-w,y),(x+1,y-w),(x+w,y+1),(x,y+w+1)],"#4c211e")
        d.line((x-w,y,x,y+w,x+w,y),"#c05620",2)
        d.line((x-w,y,x,y-w+1,x+w,y),"#ffac29")
        d.point((x,y-w+1),"#fff4a3")
    save("spice_vein",im,True)
    panel = Image.new("RGB",(16,16),"#231f22")
    d = ImageDraw.Draw(panel)
    for i,c in enumerate(["#594d43","#282630","#68625e","#130f1a"]):
        d.rectangle((i,i,15-i,15-i),outline=c)
    for x in (1,14):
        for y in (1,14): d.point((x,y),"#afada1")
    d.rectangle((4,4,11,11),fill="#501322")
    d.rectangle((6,5,9,8),outline="#ff9482")
    d.rectangle((5,7,10,10),fill="#ff3531")
    d.line((5,7,10,7),"#ffbd92")
    d.line((7,8,7,9),"#731420")
    for x in (4,7,10): d.line((x,13,x+1,13),"#f59232")
    save("shift_lock",panel,True)
    im = Image.new("RGBA",(16,16))
    d = ImageDraw.Draw(im)
    for x,y,w,h in [(2,3,6,10),(8,1,5,12),(6,8,8,7)]:
        d.polygon([(x,y+h-2),(x+1,y+2),(x+w-2,y),(x+w,y+3),(x+w-1,y+h-1),(x+2,y+h)],"#602531")
        d.polygon([(x+1,y+h-2),(x+2,y+2),(x+w-2,y+1),(x+w-1,y+3),(x+w-2,y+h-2),(x+2,y+h-1)],"#dd5619")
        d.line((x+1,y+h-2,x+2,y+2,x+w-2,y+1),"#ffc13c")
        d.line((x+2,y+3,x+w-1,y+3),"#fff5b1")
    save("raw_spice",im)
    im = Image.new("RGBA",(16,16))
    d = ImageDraw.Draw(im)
    d.polygon([(0,8),(8,2),(13,3),(15,6),(15,9),(6,14),(0,12)],"#281d36")
    d.polygon([(1,8),(8,3),(13,4),(14,8),(6,13),(1,11)],"#625772")
    d.polygon([(1,8),(8,3),(12,4),(6,9)],"#bdaacf")
    d.line((1,8,6,9,12,4),"#f2e4ff")
    d.line((1,10,6,11,14,6),"#e1a557")
    d.line((6,10,6,12),"#d6b8dc")
    d.line((5,5,9,6),"#827496")
    d.line((4,6,8,7),"#ffe3ad")
    save("phrik",im)


def globe():
    im = Image.new("RGBA",(192,192))
    for i in range(192):
        for j in range(192):
            x,y = (i-95.5)/95,(j-95.5)/95
            if x*x+y*y >= 1: continue
            z = math.sqrt(1-x*x-y*y)
            wind = cloud(x*30,y*45,z*30,8)
            ridge = cloud(x*72,y*68+14*wind,z*60,7)
            grit = cloud(27*x,140*y+21*wind,40*z,4)
            t = min(1, max(0, .7*wind+.6*grit+.5*ridge-.48))
            day = min(1, max(.07,-.60*x-.47*y+.58*z+.16))
            c = [(base+t*delta)*day+rim*(1-z)**5 for base,delta,rim in
                 ((82,171,141),(47,166,103),(40,100,50))]
            im.putpixel((i,j),tuple(min(255,round(v/4)*4) for v in c)+(255,))
    im.save(assets/"textures/environment/kessel.png")


if __name__ == "__main__":
    mineral()
    globe()

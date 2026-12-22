"""Coruscant temple materials. Run with Python, NumPy and Pillow."""
from pathlib import Path
import json
import numpy as np
from PIL import Image

root = Path(__file__).resolve().parents[1]/"src/main/resources"
art = root/"assets/pinnacleofpower"
data = root/"data/pinnacleofpower"
rng = np.random.default_rng(19285)
n = 64
y, x = np.mgrid[:n, :n]
edge = np.minimum.reduce((x,y,n-1-x,n-1-y))
names = []


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2)+"\n")


def save(name, rgb, height, smooth, f0, glow=0):
    names.append("pinnacleofpower:"+name)
    def png(suffix, *channels):
        Image.fromarray(np.stack(np.broadcast_arrays(*channels),axis=-1).clip(0,255).astype('uint8')).save(
            art/"textures/block"/(name+suffix+".png"))
    png("", *np.moveaxis(rgb, -1, 0))
    # LabPBR 1.3: dielectric reflectance or conductor ID, no emission = 255.
    png("_s", smooth, f0, 0, np.where(np.asarray(glow)>0,glow,255))
    dx = (np.roll(height,1,1)-np.roll(height,-1,1))*.5
    dy = (np.roll(height,-1,0)-np.roll(height,1,0))*.5
    scale = 127/np.sqrt(1+dx*dx+dy*dy)
    png("_n",128+dx*scale,128+dy*scale,250+np.minimum(0,height)*35,250+height*24)
    model = "pinnacleofpower:block/"+name
    write(art/f"blockstates/{name}.json", {"variants":{"":{"model":model}}})
    write(art/f"models/block/{name}.json",{"parent":"minecraft:block/cube_all","textures":{"all":model}})
    write(art/f"models/item/{name}.json",{"parent":model})
    write(data/f"loot_tables/blocks/{name}.json",{"type":"minecraft:block","pools":[
        {"rolls":1,"entries":[{"type":"minecraft:item","name":names[-1]}],
         "conditions":[{"condition":"minecraft:survives_explosion"}]}]})


def cloud():
    return sum(np.asarray(Image.fromarray(rng.normal(size=(k,k)).astype("f")).resize(
        (n,n),Image.Resampling.BICUBIC))*6/k for k in [4,8,16,32,64])


for key,base,vein,shine in [
        ("sunstone_marble",(206,169,122),(30,23,14),232),
        ("midnight_marble",(34,38,49),(-19,-16,-13),243),
        ("temple_travertine",(216,200,170),(14,10,6),164)]:
    w = cloud()
    line = np.exp(-np.abs(1.6*np.sin((x+y*.58)/9)+w*.55)*6)
    level = w*2+cloud()*1.5+np.where(edge==0,-21,np.where(edge==1,7,0))
    save(key,base+level[:,:,None]-line[:,:,None]*vein,
         .012*w-.06*line-.48*(edge==0),np.where(edge==0,90,shine-2*w),12)

# Brush direction follows the column. The side light and fine incised fillets
# remain visible on clients without shader support.
for key in ("temple_bronze","temple_flute","temple_light"):
    u = x%16
    grain = rng.normal(0,1.7,(n,n))+rng.normal(0,2,(n,1))
    glow = np.zeros_like(x)
    h = grain*.006
    v = 19*np.sin((x+6)*np.pi/32)+grain
    if key=="temple_flute":
        h += .36*np.sin(u*np.pi/16)-.46*(u==0)
        v += 19*np.sin(u*np.pi/8)-42*(u==0)+26*(u==1)
    else:
        v += -32*(edge==0)+19*(edge==1)
        h -= .45*(edge==0)
    rgb = (169,117,65)+v[:,:,None]
    if key=="temple_light":
        r = abs(x-31.5)
        rgb[r<24] = (48,37,34)
        rgb[r<20] = (244,173,77)
        rgb[r<17] = (255,220,141)
        rgb[r<12] = (255,248,215)
        glow[r<20] = 200
        h -= .5*(r<24)
    save(key,rgb,h,np.where(glow>0,166,211+grain),np.where(glow>0,10,234),glow)

# Vitreous memory wafers, individual indexing marks and a gold keeper rail.
rgb = np.zeros((n,n,3))
h = np.zeros((n,n))
glow = np.zeros((n,n))
for j in range(0,n,16):
    for i in range(0,n,8):
        t = rng.uniform(.45,1.2)
        rgb[j:j+16,i:i+8] = np.array((17,126,125))*t
        rgb[j:j+16,i] = (9,34,48)
        rgb[j:j+16,i+1] = np.array((80,206,187))*t
        h[j:j+16,i] = -.32
        glow[j:j+16,i+2:i+7] = int(57*t)
        k = j+rng.integers(4,10)
        rgb[k:k+2,i+3:i+6] = (157,255,232)
        glow[k:k+2,i+3:i+6] = 220
        rgb[j+3,i+2:i+7] = (72,189,171)
    rgb[j:j+3] = (16,24,39)
    rgb[j+1] = (104,97,79)
    h[j:j+3] = .45
save("archive_light",rgb,h,227,14,glow)

write(data/"tags/blocks/temple_stone.json",{"replace":False,"values":names})
tag = root/"data/minecraft/tags/blocks/mineable/pickaxe.json"
obj = json.loads(tag.read_text())
if "#pinnacleofpower:temple_stone" not in obj["values"]:
    obj["values"].append("#pinnacleofpower:temple_stone")
    write(tag,obj)

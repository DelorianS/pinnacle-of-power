"""Durasteel field armor, material icons and an optional modelkit humanoid preview."""
import json
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageOps

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower/textures'
armor = root / 'models/armor'
armor.mkdir(exist_ok=True, parents=True)
rng = random.Random(129)
colors = dict(zip("0123456789abcde", [
    "#0b111d", "#152035", "#27344a", "#3e516a", "#617990", "#91aab5", "#cadce0",
    "#874225", "#de732b", "#ffc363", "#0b4848", "#34e9da", "#bbffef", "#0b1221", "#f7fbf7"]))
icons = {}


def stamp(im, x, y, rows, mirror=False):
    for j, row in enumerate(rows):
        for i, k in enumerate(row + (row[::-1] if mirror else "")):
            if k in colors:
                im.putpixel((x+i, y+j), tuple(bytes.fromhex(colors[k][1:])) + (255,))


def layer(n):
    tex = Image.new("RGBA", (128, 64))
    pen = ImageDraw.Draw(tex)

    def panel(x, y, w, h, shade=4):
        pen.rectangle((x, y, x+w-1, y+h-1), colors["1"])
        pen.rectangle((x+1, y+1, x+w-2, y+h-2), colors[str(shade)])
        pen.line((x+1, y, x+w-2, y), colors[str(shade+1)])
        pen.line((x+1, y+h-2, x+w-2, y+h-2), colors[str(shade-1)])

    if n == 1:
        for x in range(0, 64, 16):
            panel(x, 16, 16, 16)
        panel(16, 0, 16, 16)
        panel(32, 0, 16, 16, 2)
        stamp(tex, 16, 16, [
            "24556666", "34555555", "34544444", "23455566", "11222222", "00000000",
            "0cbbbbba", "10aaa000", "22100000", "35221344", "34501433", "34410322",
            "28320101", "17330101", "12221000", "01111122"], True)
        for x in [0, 32]:
            panel(x+4, 20, 8, 9, 3)
            pen.rectangle((x+6, 22, x+9, 26), colors["1"])
            pen.line((x+6, 22, x+9, 22), colors["8"])
            pen.line((x, 19, x+15, 19), colors["8"])
        panel(51, 22, 10, 7, 2)
        for y in [24, 26]:
            pen.line((53, y, 58, y), colors["0"])
        # Torso, collar, ribs, belt and recessed power pack.
        panel(40, 32, 16, 8, 2)
        panel(56, 32, 16, 8, 2)
        for x, w in [(32, 8), (40, 16), (56, 8), (64, 16)]:
            panel(x, 40, w, 20, 2)
            panel(x, 60, w, 4, 2)
            for y in [50, 54]:
                panel(x, y, w, 4, 3)
        stamp(tex, 40, 40, [
            "35532000","45543210","55443555","44444444","34555554","34444443",
            "34434433","23333332","12223332","01112221","13431111","12334555",
            "11233444","11112222","13443333","12334444","11123333","00111111",
            "22112222","21111111","44554166","33443144","23332133","11111011"], True)
        stamp(tex, 41, 45, ["77777","98888","7777"])
        stamp(tex, 51, 44, ["1111","bc1b"])
        panel(67, 42, 10, 14, 3)
        panel(69, 43, 6, 8, 2)
        for y in (45,47,49):
            pen.line((70, y, 73, y), colors["0"])
        pen.line((70, 53, 73, 53), colors["8"])
        # Both arms use the same mirrored UV island.
        panel(88, 32, 8, 8)
        panel(96, 32, 8, 8, 2)
        for x in range(80,112,8):
            panel(x,40,8,9)
            pen.rectangle((x,44,x+7,45), colors["8"])
            panel(x,49,8,6,2)
            panel(x,55,8,8,3)
            pen.line((x+2,57,x+2,60),colors["5"])
        stamp(tex,80,41,["  1111", "  1981","  1881","  1771","   11"])
        for x in range(0,32,8):
            panel(x,54,8,6,3)
            panel(x,60,8,4,2)
        panel(16,32,8,8,2)
        stamp(tex,8,54,["1554","1443","1233","1122","3444","3333","2444","2333","1222","0111"],True)
    else:
        for x in range(0,32,8):
            panel(x,40,8,9,2)
            panel(x,49,8,7,3)
            panel(x,56,8,8,2)
        panel(8,32,8,8,2)
        panel(16,32,8,8,2)
        panel(0,42,8,7,3)
        pen.line((2,44,5,44), colors["8"])
        stamp(tex,8,49,["1555","3444","3444","2333","1222","0111"],True)
        for x in range(32,80,8):
            panel(x,58,8,6,2)
    # Subtle grain, micro-bevels and LabPBR metal response.
    spec = Image.new("RGBA", tex.size)
    normal = Image.new("RGBA", tex.size)
    for y in range(tex.height):
        for x in range(tex.width):
            r,g,b,a=tex.getpixel((x,y))
            if not a:
                continue
            grain=rng.randint(-5,5)
            tex.putpixel((x,y),(r+grain,g+grain,b+grain,a))
            metal = b>65 and b>r and g<b
            spec.putpixel((x,y),(182,230,0,255) if metal else (74,10,0,255))
            def sample(dx,dy):
                return tex.getpixel(((x+dx)%128,(y+dy)%64))[1]
            normal.putpixel((x,y),(128+(sample(-1,0)-sample(1,0))//5,
                                   128+(sample(0,1)-sample(0,-1))//5,255,255))
    for image, suffix in [(tex,''),(spec,'_s'),(normal,'_n')]:
        image.save(armor/f'durasteel_layer_{n}{suffix}.png')
    return tex


outer, inner = layer(1), layer(2)


def icon(name, parts):
    im = Image.new('RGBA',(32,32))
    for tex,x,y,w,h,u,v,mirror in parts:
        face=tex.crop((x,y,x+w,y+h))
        im.alpha_composite(ImageOps.mirror(face) if mirror else face,(u,v))
    outline=Image.new('RGBA',im.size)
    for dx,dy in ((0,1),(1,0),(-1,0),(0,-1)):
        outline.paste(colors['0'],(dx,dy,dx+32,dy+32),im.getchannel('A'))
    outline.alpha_composite(im)
    icons['durasteel_'+name]=outline


icon('helmet',[(outer,16,16,16,16,8,8,False)])
icon('chestplate',[(outer,40,40,16,24,8,4,False)]+
     [(outer,88,40,7,12,x,5,x==1) for x in (1,24)])
icon('leggings',[(outer,40,60,16,4,8,4,False),(inner,2,42,4,4,14,8,False)]+
     [(inner,8,40,8,20,x,8,x==7) for x in (7,17)])
icon('boots',[(outer,8,54,8,10,x,8,x==6) for x in (6,18)]+
     [(outer,8,58,8,6,x,17,x==3) for x in (3,21)]+
     [(outer,8,58,8,6,x,17,x==6) for x in (6,18)])
for x in [6,18]:
    stamp(icons['durasteel_leggings'], x, 10, [' 18',' 17',' 11'])
    stamp(icons['durasteel_boots'], x, 11, ['  8888','  7777'])
for name,palette in [('durasteel','123456'),('beskar','23456e'),('plastoid','3456ee')]:
    im=Image.new('RGBA',(32,32))
    pen=ImageDraw.Draw(im)
    def poly(points,k):
        pen.polygon(points,colors[palette[k]],outline=colors['0'])
    poly([(2,17),(20,8),(29,11),(29,17),(11,26),(2,23)],1)
    poly([(11,20),(29,11),(29,17),(11,26)],2)
    poly([(2,17),(20,8),(29,11),(11,20)],4)
    pen.line((11,19,27,11),colors[palette[5]])
    if name=='beskar':
        for i in range(4):
            pen.line([(5+i*4,16-i*2),(8+i*4,15-i*2),(10+i*4,16-i*2),(12+i*4,16-i*2),(14+i*4,15-i*2)],colors['3'])
        stamp(im,11,14,['  7',' 989','  7'])
    elif name=='durasteel':
        for i in [0,10]:
            pen.line((7+i,15-i//2,14+i,17-i//2),colors['1'],2)
            pen.line((15+i,18-i//2,15+i,22-i//2),colors['8'])
    else:
        pen.line((5,19,10,21,28,12),colors['5'])
        pen.line((5,21,10,23,28,14),colors['6'])
        pen.line((8,16,20,10),colors['b'])
    icons[name]=im
im=Image.new('RGBA',(32,32))
pen=ImageDraw.Draw(im)
for x in range(21,8,-1):
    y=(22-x)//2
    pen.ellipse((x-6,y+6,x+6,y+19),colors['2'],colors['4' if x%3 else '1'])
    if x in (14,15,16):
        pen.arc((x-6,y+6,x+6,y+19),270,375,colors['8'],2)
pen.ellipse((3,12,15,25),colors['3'],colors['0'])
pen.ellipse((5,14,13,23),colors['2'],colors['5'])
pen.ellipse((7,16,11,21),colors['0'],colors['4'])
icons['carbon_cotton']=im
for name,im in icons.items():
    im.save(root/'item'/f'{name}.png')

if len(sys.argv)>1:
    preview=Path(sys.argv[1])
    preview.mkdir(exist_ok=True,parents=True)
    sheet=Image.new('RGB',(128,64),'#82786f')
    for i,im in enumerate(icons.values()):
        sheet.paste(im,(32*(i%4),32*(i//4)),im)
    sheet.resize((640,320),Image.Resampling.NEAREST).save(preview/'inventory.png')
    # Combine the visible regions of both armor layers on a vanilla humanoid proxy.
    full=outer.copy()
    full.paste(inner.crop((0,32,32,54)),(0,32))
    full.save(preview/'suit.png')
    def box(origin,size,uv):
        return dict(origin=origin,size=size,uv=uv,inflate=.21)
    cubes=[box([-4,24,-4],[8,8,8],[0,0]),box([-4,12,-2],[8,12,4],[16,16])]
    cubes.extend(box([x,12,-2],[4,12,4],[40,16]) for x in [-8,4])
    cubes.extend(box([x,0,-2],[4,12,4],[0,16]) for x in [-4,0])
    geo=dict(description=dict(texture_width=64,texture_height=32),bones=[dict(name='suit',cubes=cubes)])
    (preview/'suit.geo.json').write_text(json.dumps({'minecraft:geometry':[geo]}))

"""Original 64px player skins for the Temple residents, plus a Modelkit UV preview rig."""
import json
from pathlib import Path
import subprocess
import sys
import numpy as np
from PIL import Image

root = Path(__file__).resolve().parents[1]
out = root/"src/main/resources/assets/pinnacleofpower/textures/entity/temple"
out.mkdir(parents=True,exist_ok=True)
preview = root/"build/temple/jedi"
preview.mkdir(parents=True,exist_ok=True)

# Individual faces, robe, tabards, hair, skin, enamel. Lower-case = shadow.
people = {
    "tala": ("74402a e5ba7e 382423 ce895e 71dafa",
             "HHHHHHHH HHHHHhHH HhSSSSSH HhhSShhH SWeSSeWS SSSssSSS sSSssSSs hsSSSSsh"),
    "oris": ("dad0b4 845538 f6f1d6 599080 ffc45a",
             "sSSssSSs SSaSSaSS HSSaaSSH SHHSSHHS seWSSWes HSssssSH HhHssHhH hHHHHHHh"),
    "yara": ("255057 d5c29d 182535 90acbf 76ffdf",
             "HHHHHHHH HhHHHHhH HhhaahhH HSSSSSSH HeWSSWeH HsssSssH HSSssSSH HHsSSsHH"),
    "kel": ("b48d57 f5dda0 512518 975336 7aeebb",
             "HHHHHHHH HHHHhhHH HHsSSSSH sShSSShS SeWSSWeS SSSssSSS sSSSsSSs ssSSSSss"),
    "senn": ("eee2cc 427a63 e8ab66 a8bc73 abffe1",
             "HHHHHHHH HAhAAhAH HSSaaSSH SaaSSaaS SeWSSWeS SaSssSaS sSSssSSs hssSSssh"),
    "iska": ("6e2634 d3b182 35222b 985f48 ffbe57",
             "HHHHHHHH HHHAAHHH HHSaaSHH HhhSShhH HeWSSWeH HSSssSSH sSSaaSSs sssSSsss"),
    "nova": ("374157 aebed1 c6d5e4 437996 66caff",
             "HHHHHHHH HHhHHHHH HhHSSShH seSSSSes SeeSSeeS SSSssSSS sSSssSSs ssSSSSss"),
    "doru": ("eee6cf ae7333 e3d9be d8c599 ffe28c",
             "HHHHHHHH hHHaaHHh HhHAAHhH HAAhhAAH AeeeeeeA HAeAAeAH HhAwwAhH hHHAAHHh"),
}


def generate(name, palette, face):
    image = np.zeros((64,64,4),dtype=np.uint8)
    spec = np.zeros_like(image)
    normal = np.zeros_like(image)
    colors = dict(zip("RAHSE",palette.split()))
    colors.update(W="fff2d2",B="382529",M="c19a52",L="20191f",I="88a1ad")
    def stamp(x,y,pattern):
        for j,row in enumerate(pattern.split()):
            for i,c in enumerate(row):
                if c==".": continue
                k=c.upper()
                rgb=np.array(list(bytes.fromhex(colors[k])),dtype=float)
                shade=(.73 if c.islower() else 1) * (.97+.02*((x+i+7*j)%4))
                image[y+j,x+i]=[*np.clip(rgb*shade,0,255),255]
                spec[y+j,x+i]=[210,234,0,255] if k=="M" else [38,10,0,255]
                normal[y+j,x+i]=[128,128,246,255]
    def box(x,y,w,h,d,top,front,side,back):
        assert len(front.split())==h and all(len(r)==w for r in front.split()), name
        stamp(x+d,y," ".join([top*w]*d))
        stamp(x+d+w,y," ".join([top.lower()*w]*d))
        stamp(x,y+d,side)
        stamp(x+d,y+d,front)
        stamp(x+d+w,y+d," ".join(r[::-1] for r in side.split()))
        stamp(x+d*2+w,y+d,back)

    side="HHHHHHHH HHhHHHHH HHHhHHHh HHHHHhhs HHHhhSSS HHhHhSsS HHhhhSSs hhHHhsss"
    back="HHhHHHHH hHHHHhHH HHhHHHHh HHHhHHHH HhHHHHhH HHhHHHHH hHHHhhHH hhHhhhHh"
    if name=="oris":
        side="SSSSSSSS SsSSsSSS SSSSssSS SSSHhsSS SSSSSssS hHHHhhSS HHHHhHHh hHHhHHHH"
        back="sSSSSSSs SSSssSSS SsSSSSsS SSSSsSSS sSSssSSs hHHHHHHh HHhHHhHH hHHhhHHh"
    box(0,0,8,8,8,"S" if name=="oris" else "H",face,side,back)
    if name in ("doru","tala","yara"):
        # Raised hood with an open face, on the vanilla hat layer.
        hood="RRRRRRRR RrrRRrrR rRRrrRRr RRrRRrRR RrRRrRrr rRRrRRRr rrrRRrrr rrRrrRrr"
        box(32,0,8,8,8,"R","RRRRRRRR Rr....rR R......R r......r r......r r......r r......r rr....rr",hood,hood)
    if name=="kel":
        stamp(39,10,"A A a A a M")
    box(16,16,8,12,4,"R",
        "RAaSSaAR RAAaaAAr rAARaAAR RRAaAARr rRaAARrR RrAARrRR RAARrrRR rAArRRRr BBBBBBBB bbbMMbbb RaARRAaR rAARRAAr",
        "rRRr RrRR RRrR RrrR RrRR RRrR RrRR RRrr BBBB bbIb RrRR RRrR",
        "RAAAAAAR rRAaaARr RRArrARR RrARRArR RRArrARr RrARRaRR RRArrARr rRaRRaRr BBBBBBBB bbBBBBbb rRARRARr RrARRArR")
    stamp(20,36,".A....A. .A....A. .a....A. ......a. .....a.. ....a... ...a.... ..a..... ........ ...ME... ........ ........")
    for x,y in [(40,16),(32,48)]:
        arm="aAAa RRRR rRRr RrRR RrRr rRRR RrrR AAAA aaaa BBBB bbbB sSSs"
        box(x,y,4,12,4,"R",arm,arm,arm)
    for x,y in [(0,16),(16,48)]:
        leg="RAAr RAAr rAaR RaAr Raar rrrr BBBB bBBb BbBb bBBb bbbb LLLL"
        box(x,y,4,12,4,"R",leg,leg,leg)
    # Belt-mounted lightsaber and metal clip.
    stamp(0,36,".MI. .iI. .bb. .iI. .bb. .iI. .ME.")
    for suffix,pixels in [("",image),("_s",spec),("_n",normal)]:
        Image.fromarray(pixels).save(out/(name+suffix+".png"))


# Equivalent cube UVs for the standard, wide-arm PlayerModel used in-game.
parts = [([-4,24,-4],[8,8,8],[0,0]),([-4,12,-2],[8,12,4],[16,16]),
         ([-8,12,-2],[4,12,4],[40,16]),([4,12,-2],[4,12,4],[32,48]),
         ([-4,0,-2],[4,12,4],[0,16]),([0,0,-2],[4,12,4],[16,48])]
cubes=[dict(origin=o,size=s,uv=uv) for o,s,uv in parts]
for index,uv in [(0,[32,0]),(1,[16,32]),(4,[0,32])]:
    cubes.append(dict(cubes[index],uv=uv,inflate=.5 if index==0 else .25))
model=preview/"resident.geo.json"
model.write_text(json.dumps({"minecraft:geometry":[{"description":{"texture_width":64,"texture_height":64},
                                                    "bones":[{"name":"player","cubes":cubes}]}]}))
for name,(colors,face) in people.items():
    generate(name,colors,face)
    subprocess.run([sys.executable,root/"tools/modelkit/render_model.py",model,"--texture",out/(name+".png"),
                    "--tile","220","-o",preview/(name+".png")],check=True)

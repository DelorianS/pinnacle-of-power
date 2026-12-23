"""Jointed Kessel miners. Build the rigs, animation clips and fur/metal LabPBR atlases."""
from pathlib import Path
import json
import math
import random

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower"
N = 256
bones = []
tiles = {}
u = v = row = 0


def tile(mat,w,h):
    global u,v,row
    w,h = max(1,round(2*w)), max(1,round(2*h))
    key = mat,w,h
    if key not in tiles:
        if u+w>N: u,v,row = 0,v+row,0
        assert v+h<=N
        tiles[key] = {"uv":[u,v],"uv_size":[w,h]}
        u += w
        row = max(row,h)
    return tiles[key]


def bone(name,parent,pivot):
    b = dict(name=name,pivot=pivot,cubes=[])
    if parent: b["parent"] = parent
    bones.append(b)
    return b["cubes"]


def box(b,material,x,y,z,w,h,d,rz=0):
    uv = {face:tile(material,*size) for face,size in (
        ("north",(w,h)),("south",(w,h)),("east",(d,h)),("west",(d,h)),("up",(w,d)),("down",(w,d)))}
    c = dict(origin=[round(a-s/2,3) for a,s in zip([x,y,z],[w,h,d])],size=[w,h,d],uv=uv)
    if rz: c.update(rotation=[0,0,rz],pivot=[x,y,z])
    b.append(c)


def atlas(name,coat,accent):
    rng = random.Random(602)
    base = dict(zip(["fur","ruff","pelt","tips"],coat))
    base.update(steel="68676b",edge="abb7b5",boot="352324",eye="ffd97a",nose="21191a",
                tooth="e6cd9c",light="ee4c28",tag=accent,grip="503230")
    if name == "pit_warden": base["eye"] = "d1ff8e"
    mask = Image.new("RGBA",(N,N))
    img = Image.new("RGB",(N,N))
    spec = Image.new("RGBA",img.size,(35,10,0,255))
    bump = Image.new("L",img.size,128)
    for (m,w,h),rect in tiles.items():
        x0,y0 = rect["uv"]
        rgb = bytes.fromhex(base[m])
        strands = [rng.uniform(-15,14) for _ in range(w)]
        metal = m in ("steel","edge","tag")
        for j in range(h):
            for i in range(w):
                p = x0+i,y0+j
                t = j/h
                value = rng.uniform(-6,6)
                if m in ("fur","ruff","pelt","tips"):
                    k = (i+round(math.sin(t*4+i*.12)))%w
                    value += strands[k]+9*math.sin(j*.42+strands[k]) + 9-21*t
                    if j>h-3 and k%3==0: value-=18
                elif metal:
                    value += 12*math.sin(j*1.1)-8*t
                    if i==0 or j==0: value+=31
                    elif i==w-1 or j==h-1: value-=27
                    if rng.random()<.045: value+=33
                img.putpixel(p,tuple(max(0,min(255,round(c+value))) for c in rgb))
                if m in ("eye","light"): mask.putpixel(p,(*rgb,255))
                bump.putpixel(p,round(128+value*.67))
                if metal: spec.putpixel(p,(171,231,0,255))
                if m in ("eye","light"): spec.putpixel(p,(181,10,0,146))
    folder = ROOT/"textures/entity"
    img.save(folder/(name+".png"))
    if name == "pit_warden": mask.save(folder/(name+"_glowmask.png"))
    spec.save(folder/(name+"_s.png"))
    y,x = np.gradient(np.array(bump,dtype=float))
    n = np.stack([-x,y,np.full_like(x,72)],axis=2)
    n /= np.linalg.norm(n,axis=2,keepdims=True)
    normal = np.dstack([127.5+127*n[:,:,:2],np.full_like(x,250),np.zeros_like(x)])
    Image.fromarray(normal.astype("uint8")).save(folder/(name+"_n.png"))


def rig():
    bone("root",None,[0,0,0])
    hips=bone("pelvis","root",[0,14,0])
    box(hips,"pelt",0,15.5,0,9,5,6)
    body=bone("torso","pelvis",[0,17,0])
    box(body,"fur",0,22,0,10,12,6.5)
    box(body,"ruff",0,26,0,12,6,7)
    box(body,"tips",0,22,-3.45,5,9,1.3)
    for i in range(5):
        box(body,"pelt" if i%2 else "fur",i*2-4,20+i%2,3.1,2,10-i%3,1.9)
    box(body,"boot",0,16.5,0,10.45,2.1,7)
    box(body,"steel",0,16.6,-3.75,3,2,.7)
    box(body,"tag",0,16.7,-4.15,1.7,.65,.25)
    box(body,"grip",-4.6,16,2,3.4,4,3.8)
    box(body,"edge",-4.7,16.6,.1,1.4,.8,.45)
    collar=bone("collar","torso",[0,28,0])
    box(collar,"steel",0,28.6,-.65,10.7,2.4,8)
    box(collar,"boot",0,28.6,-4.7,3.3,2.1,1.1)
    box(collar,"light",0,28.6,-5.3,1.9,.7,.2)
    head=bone("head","torso",[0,29,-1])
    box(head,"fur",0,33,-1,9,10,8)
    box(head,"ruff",0,37.8,-.7,7.4,1.5,6.6)
    box(head,"pelt",0,33.7,-5,7,3,1.1)
    box(head,"ruff",0,31.8,-5.5,5.5,2.2,2.5)
    box(head,"nose",0,32.6,-6.6,3,1.4,1.35)
    box(head,"nose",0,30.35,-5.6,4.2,1.1,1.9)
    box(head,"tips",0,29.6,-5,4.6,1.5,2)
    for s,side in [(-1,"l"),(1,"r")]:
        box(head,"eye",s*2.15,33.9,-5.66,1.45,.88,.5)
        box(head,"nose",s*2.04,33.91,-5.94,.6,.8,.2)
        box(head,"ruff",s*2.2,35,-5.24,3.9,1.2,1.65,s*11)
        box(head,"tooth",s*1.51,30.42,-6.51,.68,1.2,.48)
        box(head,"tips",s*3.3,31.2,-4.85,1.68,4.2,2,s*12)
        box(head,"pelt",s*4.35,32,-.2,1.8,8.2,6,s*7)
        box(head,"fur",s*4.55,30.6,-3,1.83,6.7,2.5,s*9)
        box(body,"ruff",s*3.25,23.2,-3.5,2.3,7.6,1.45,s*10)
        arm=bone("arm_"+side,"torso",[s*6.5,27,0])
        box(arm,"fur",s*7.4,23.2,0,4.8,9,5.4)
        box(arm,"ruff",s*7.5,26.1,0,5.1,4.5,6.1)
        box(arm,"pelt",s*9.4,24.3,0,1.7,6,4.1,s*9)
        box(arm,"tag",s*7.4,21.7,0,5,1.46,5.58)
        fore=bone("fore_"+side,"arm_"+side,[s*7.4,19.5,0])
        box(fore,"fur",s*7.45,16.2,-.2,4.4,7.6,5)
        box(fore,"pelt",s*9,15.7,1,2,7.3,3.2)
        box(fore,"steel",s*7.4,13.8,-.2,4.7,2,5.3)
        box(fore,"boot",s*7.45,11.4,-.65,4.2,3.6,4.2)
        box(fore,"pelt",s*6,11.8,-2.6,2,2,2)
        leg=bone("leg_"+side,"pelvis",[s*2.6,14,0])
        box(leg,"fur",s*2.65,11.6,0,4.7,7.1,5.5)
        shin=bone("shin_"+side,"leg_"+side,[s*2.65,8.5,0])
        box(shin,"pelt",s*2.65,5.4,0,4.5,7.5,5.3)
        box(shin,"fur",s*2.65,6.4,-2.3,4,5,1.6)
        foot=bone("foot_"+side,"shin_"+side,[s*2.65,2,0])
        box(foot,"boot",s*2.65,1.25,-1,4.95,2.5,7.6)
        for k in range(3): box(foot,"tips",s*2.65-1.5+k*1.5,.8,-4.6,1.2,1.4,1.7)
    pick=bone("pick","fore_r",[7.4,11.5,0])
    box(pick,"grip",7.4,11.5,-4.8,1.6,1.6,18)
    box(pick,"tag",7.4,11.5,-9.4,1.8,1.8,3.8)
    box(pick,"steel",7.4,11.5,-12.8,2.6,9.7,3)
    box(pick,"edge",7.4,16.9,-12,2,2.9,2.3)
    box(pick,"edge",7.4,6,-12,2,3,2.3)
    box(pick,"edge",7.4,4,-11,1.5,2,1.4)


def channel(times,values):
    return {str(t):[x,0,0] for t,x in zip(times,values)}


def animations():
    def clip(times,**angles):
        return {"loop":True,"animation_length":times[-1],"bones":{
            k:{"rotation":channel(times,v)} for k,v in angles.items()}}
    return {
        "mine":clip([0,.34,.56,.72,.79,1.2],torso=[-13,0,4,-17,-18,-13],head=[-7,-5,0,-6,-4,-7],
                    arm_r=[-9,-54,-78,-13,-10,-9],fore_r=[-14,-32,-39,-9,-8,-14],
                    pick=[-5,-12,-22,4,4,-5],arm_l=[-7,-12,-31,-6,-4,-7],fore_l=[-24,-20,-12,-23,-25,-24]),
        "walk":clip([0,.17,.34,.51,.68],leg_l=[-35,0,35,0,-35],leg_r=[35,0,-35,0,35],
                    shin_l=[13,8,12,41,13],shin_r=[12,41,13,8,12],arm_l=[27,0,-34,0,27],
                    arm_r=[-34,0,27,0,-34],fore_r=[-33,-28,-21,-26,-33],fore_l=[-21,-26,-33,-28,-21],
                    torso=[-11,-8,-11,-8,-11]),
        "idle":clip([0,1,2],torso=[-4,-1,-4],head=[3,-2,3],fore_l=[-9,-14,-9],fore_r=[-15,-9,-15])}


def save(name,clips,height):
    description=dict(identifier="geometry."+name, texture_width=N, texture_height=N,
                     visible_bounds_width=4, visible_bounds_height=height,visible_bounds_offset=[0,1.3,0])
    geo={"format_version":"1.12.0","minecraft:geometry":[dict(description=description,bones=bones)]}
    (ROOT/f"geo/entity/{name}.geo.json").write_text(json.dumps(geo,separators=(",",":"))+"\n")
    anim={"format_version":"1.8.0","animations":clips}
    (ROOT/f"animations/entity/{name}.animation.json").write_text(json.dumps(anim,indent=2)+"\n")


def warden():
    global u,v,row
    u=v=row=0
    bones.clear()
    tiles.clear()
    bone("root",None,[0,0,0])
    b=bone("chest","root",[0,12,0])
    box(b,"pelt",0,17.5,0,10,13,6)
    box(b,"boot",0,19,-.5,10.6,9,6.3)
    box(b,"steel",0,19,-4,5,4,1)
    box(b,"nose",0,19,-4.5,4,3,.5)
    for i in range(3): box(b,("light","tag","edge")[i],i*1.3-1.3,19.7,-4.8,.7,.6,.3)
    box(b,"steel",0,13,0,10.6,2.2,6.7)
    box(b,"nose",0,13,-3.4,4,2.4,.8)
    box(b,"fur",0,20,3.8,8,10,3.5)
    head=bone("mask","chest",[0,24,0])
    box(head,"fur",0,27.6,0,9.7,9.7,9)
    box(head,"pelt",0,32,0,8.4,2,8.4)
    box(head,"steel",0,27.8,-4.5,8.6,7.3,1.5)
    box(head,"tips",0,28,-5.1,7.7,6.7,1.3)
    box(head,"nose",0,25.6,-5.8,4,3,2.1)
    box(head,"steel",0,25.6,-6.8,3,2.3,.6)
    for s in (-1,1):
        box(head,"nose",s*2.15,29,-5.9,3,1.8,.6)
        box(head,"eye",s*2.15,29,-6.3,2.25,.66,.4)
        box(head,"steel",s*4.9,27,0,1.4,4.3,4.9)
        # Paired filter hoses curve down from the mask and back to the shoulder tanks.
        for i in range(7):
            box(b,"nose" if i%2==0 else "pelt",s*(2.65+i*.64),25.4-i*.86,-5.7+.22*i,1.7,1.6,1.8)
        box(b,"steel",s*6.3,20.1,-3.9,2.8,2.7,2.7)
        box(b,"pelt",s*6,21,0,3.6,5,5)
        box(b,"fur",s*6,19.6,-5,3.3,3.8,7.3)
        box(b,"boot",s*4.2,19.6,-9,4.3,3.6,3.8)
        box(b,"tag",s*6,22,.2,3.9,1,5.4)
        box(b,"steel",s*2.5,20,5,3.4,8.2,3.4)
        box(b,"tag",s*2.5,21,5,3.6,1,3.6)
        leg=bone("boot"+str(s),"root",[2.8*s,12,0])
        box(leg,"pelt",2.8*s,8,s,4.4,9,5)
        box(leg,"boot",2.8*s,3,s-.6,4.6,6,6)
        box(leg,"steel",2.8*s,6,s-2.6,4,2,1.5)
    box(b,"nose",0,19.5,-10,5,4,5)
    box(b,"steel",0,20,-14,2.9,2.9,5)
    box(b,"nose",0,20,-16,3.4,3.4,2.2)
    box(b,"light",0,20,-17.1,1.64,1.64,.4)
    clip = dict(loop=True,animation_length=2,bones=dict(chest={"rotation":channel([0,1,2],[-2,0,-2])}))
    save("pit_warden",{"aim":clip},4)
    atlas("pit_warden",["302c34","2c2526","484044","ab8142"],"c46830")


if __name__ == "__main__":
    rig()
    save("wookiee_miner",animations(),4)
    atlas("wookiee_miner",["885336","ac7043","553325","ce9459"],"ffa531")
    atlas("wookiee_miner_1",["503834","7e5341","382722","b8a78d"],"2ea7a3")
    atlas("wookiee_miner_2",["ad7149","d39255","814833","f2c88a"],"c3542b")
    warden()

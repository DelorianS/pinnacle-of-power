"""Render the live Java blueprint with Buildkit. Requires Java 17, NumPy and Pillow.

python tools/preview_temple.py [--final] [nave stacks ...]
The offline LabPBR views approximate reflections. For actual gameplay captures see TemplePreview.java.
"""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
import sys
import numpy as np
from buildkit import Build, eye, nbt, view, critic
from buildkit.build import parse

root = Path(__file__).resolve().parents[1]
out = root/"build/temple"
out.mkdir(parents=True, exist_ok=True)
dump = """
package com.pinnacle.pop.city;
public class Survey {
    public static void main(String[] args) {
        var output = new StringBuilder();
        for (int x=-66;x<=66;x++) for (int z=-66;z<=66;z++) {
            output.append(x).append(' ').append(z).append(' ');
            TemplePlan.build((a,b,id)->{
                if (a<=b) output.append(a).append(' ').append(b).append(' ').append(id).append(' ');
            },x,z);
            output.append('\\n');
        }
        System.out.print(output);
    }
}
"""
with TemporaryDirectory() as tmp:
    src = Path(tmp)/"Survey.java"
    src.write_text(dump)
    subprocess.run(["javac","-d",tmp,root/"src/main/java/com/pinnacle/pop/city/TemplePlan.java",src],check=True)
    rows = subprocess.check_output(["java","-cp",tmp,"com.pinnacle.pop.city.Survey"],text=True).splitlines()

grid = np.zeros((133,227,133),dtype=np.uint16)
ids = {"air":0}
for row in rows:
    x,z,*spans = row.split()
    for lo,hi,mat in zip(*[iter(spans)]*3):
        grid[int(x)+66,int(lo)-83:int(hi)-82,int(z)+66] = ids.setdefault(mat,len(ids))
materials = list(ids)

# Slice out the detailed bays. Full towers exceed Buildkit's test-world headroom.
for name,x0,z0,width,depth in [
        ("nave",-40,-14,24,29), ("archive",14,-33,23,20),
        ("council",14,14,21,21), ("garden",-35,-35,22,22), ("practice",-35,14,22,21)]:
    sample = Build("temple_"+name)
    section = grid[x0+66:x0+66+width,:42,z0+66:z0+66+depth]
    for x,y,z in np.argwhere(section):
        sample.set(int(x),int(y),int(z),materials[section[x,y,z]])
    critic.critique(sample)
    sample.save(out/("verify/temple_"+name+".nbt"))

# The ray tracer only needs exposed faces. Include both sides of glazing.
air = grid==0
for i,name in enumerate(materials):
    if "glass" in name or "slab" in name:
        air |= grid==i
visible = np.zeros_like(air)
for axis in range(3):
    for offset in [-1,1]:
        visible |= np.roll(air,offset,axis)
visible[:,1,:] = True
palette = []
for mat in materials:
    name,props = parse(mat)
    palette.append({"Name":name if ":" in name else "minecraft:"+name,"Properties":props})
path = out/"surface.nbt"
nbt.write(path,{"size":list(grid.shape),"palette":palette,"blocks":[
    {"pos":p.tolist(),"state":int(grid[tuple(p)])} for p in np.argwhere(visible & (grid!=0))]})
shots = {
    "skyline":eye(-209,210,78,at=(0,177,0),fov=105,fog=1200,day=.58),
    "terrace":eye(-108,128,61,at=(0,141,0),fov=79,fog=600),
    "nave":eye(-37,85,1,at=(0,90,0),fov=87,light="labpbr",exposure=.78),
    "rotunda":eye(-12,85,6,at=(0,96,0),fov=93),
    "stacks":eye(14,85,-23,at=(33,87,-23),fov=82,light="labpbr",exposure=.72),
    "council":eye(15,85,23,at=(25,88,23),fov=95,light="labpbr"),
    "garden":eye(-13,85,-18,at=(-24,89,-24),fov=87),
    "training":eye(-17,85,20,at=(-25,87,25),fov=90),
}
final = "--final" in sys.argv
names = [name for name in sys.argv[1:] if name!="--final"]
if names:
    shots = {k:shots[k] for k in names}
view.render(path,shots,out,offset=(-66,83,-66),size=(1440,810) if final else (960,540),
            sun=(60,32),quality="final" if final else "draft")

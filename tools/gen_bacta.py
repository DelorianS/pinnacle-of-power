"""Generate the two walk-through chamber halves and the complete inventory model."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
materials = dict(metal='pinnacleofpower:block/titanium_panel', frame='pinnacleofpower:block/dark_panel',
                 glass='minecraft:block/light_blue_stained_glass', light='minecraft:block/sea_lantern',
                 trim='minecraft:block/cyan_concrete', particle='#metal')
parts = []


def box(a, b, material):
    parts.append((a, b, material))


def save(name, content):
    path = root / (name + '.json')
    path.parent.mkdir(parents=True, exist_ok=True)
    if 'elements' in content:
        elements=content.pop('elements')
        text=json.dumps(content,indent=2)[:-2]+',\n  "elements": [\n    '
        text+=',\n    '.join(json.dumps(e,separators=(',',':')) for e in elements)+'\n  ]\n}'
    else:
        text=json.dumps(content,indent=2)
    path.write_text(text+'\n')


for y in (0, 28):
    box([.5,y,.5],[15.5,y+4,15.5],'frame')
    box([.25,y+.5,.25],[15.75,y+3.5,15.75],'metal')
    box([0,y+1,0],[16,y+2,16],'trim')
for y in (4,27):
    box([1,y,1],[15,y+1,15],'light')
box([1,5,1],[15,27,15],'glass')
for z in (.05,15.15):
    box([5,25,z],[11,30,z+.8],'trim')
    front = 0 if z<1 else 15.95
    box([7.5,25.5,front],[8.5,29.5,front+.05],'light')
    for x in (6,8.5):
        box([x,27,front],[x+1.5,28,front+.05],'light')
for x in (0,14):
    for z in (0,14):
        for a,b in ((4,6),(10,22),(26,28)):
            box([x,a,z],[x+2,b,z+2],'frame')
        for y in (6,22):
            box([x+.3,y,z],[x+1.7,y+4,z+2],'light')


def model(bottom, top):
    elements = []
    for (x,y,z), (u,v,w), mat in parts:
        if v<=bottom or y>=top:
            continue
        faces = {side:dict(texture='#'+mat, uv=[1,1,5,5] if mat=='light' else [0,0,16,16]) for side in
                 ('down','up','west','east','north','south')
                 if not (side=='up' and v>top or side=='down' and y<bottom)}
        elements.append({'from':[x,max(bottom,y)-bottom,z], 'to':[u,min(v,top)-bottom,w], 'faces':faces})
    return dict(render_type='minecraft:translucent', textures=materials, elements=elements)


save('blockstates/bacta_tank',dict(variants={'half='+half:dict(model='pinnacleofpower:block/bacta_'+half)
                                           for half in ('lower','upper')}))
save('models/block/bacta_lower',model(0,16))
save('models/block/bacta_upper',model(16,32))
item=model(0,32)
item['parent']='minecraft:block/block'
item['display']={key:dict(rotation=rot, translation=[0,-8*scale,0], scale=[scale]*3)
                 for key,scale,rot in [('gui',.43,[22,35,0]),('ground',.22,[0,0,0]),
                                       ('thirdperson_righthand',.26,[0,45,0]),('firstperson_righthand',.3,[0,30,0])]}
save('models/item/bacta_tank',item)

"""Inspect both Geo rigs on the throne in a temporary Buildkit scene. Optional argument is a local expansion JAR."""
from pathlib import Path
import tempfile, sys, json, shutil, zipfile

from desert_court import b, put, eye, view, blocks
assets=blocks.MOD/'pinnacleofpower'
out=view.OUT/'desert_court'
def display(label,model,png):
    pieces=[]
    for part in model['minecraft:geometry'][0]['bones']:
        for cube in part.get('cubes',[]):
            x,y,z=cube['origin']
            w,h,d=cube['size']
            u,v=cube['uv']
            def face(px,py,a,b):
                return {'texture':'preview:block/rig','uv':[px/16,py/16,(px+a)/16,(py+b)/16]}
            faces={'south':face(u+d,v+d,w,h),'north':face(u+2*d+w,v+d,w,h),
                   'west':face(u,v+d,d,h),'east':face(u+w+d,v+d,d,h),
                   'up':face(u+d,v,w,d),'down':face(u+d+w,v,w,d)}
            def point(x,y,z):
                return [8+.85*x,.85*y,8-.85*z]
            k=cube.get('inflate',0)
            p={'from':point(x-k,y-k,z+d+k),'to':point(x+w+k,y+h+k,z-k),'faces':faces}
            if any(cube.get('rotation',[])):
                rot=cube['rotation']
                axis=next(i for i,r in enumerate(rot) if r)
                p['rotation']={'axis':'xyz'[axis],'angle':rot[axis],
                               'origin':point(*cube['pivot'])}
            pieces.append(p)
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp)
        for folder in ('models/block','blockstates','textures/block'):
            shutil.copytree(assets/folder,root/'pinnacleofpower'/folder)
            (root/'preview'/folder).mkdir(parents=True)
        (root/'preview/models/block/rig.json').write_text(json.dumps({'elements':pieces}))
        (root/'preview/blockstates/rig.json').write_text(json.dumps({'variants':{'':{'model':'preview:block/rig'}}}))
        (root/'preview/textures/block/rig.png').write_bytes(png)
        blocks.MOD=root
        put(0,2,-6,'preview:rig')
        path,offset=b.save(root/'preview.nbt')
        cameras={label:eye(3,1,4,at=(-1,3,-6),fov=80),label+'_front':eye(0,1,3,at=(0,3,-6),fov=68),
                 label+'_court':eye(-4,1,6,at=(-3,3,-5),fov=85)}
        view.render(path,cameras,out,offset,quality='good',size=(1200,675),sheet=False)
display('standalone',json.loads((assets/'geo/entity/jabba.geo.json').read_text()),(assets/'textures/entity/jabba.png').read_bytes())
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        display('expansion',json.loads(z.read('assets/star_wars_expansion/geo/hutt.geo.json')),
                z.read('assets/star_wars_expansion/textures/entities/hutt.png'))

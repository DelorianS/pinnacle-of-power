"""Five coupled repulsor cars using the shared Tern brushed alloy and instruments."""
import json
from pathlib import Path

parts=[]
white,silver,blue,aqua,gun,vent,glass,ink,seat,deck,switch,panel,ice,gold,jet,screen=range(16)

def box(tile,x,y,z,w,h,d,angle=0,door=0):
    def pt(a,b,c): return [round((v+6)*4/3,5) for v in (a,b,c)]
    u,v=tile%4*4,tile//4*4
    face=dict(texture='#alloy',uv=[u+.06,v+.06,u+3.94,v+3.94])
    if tile in (ice,jet,gold,switch): face['tintindex']=1
    if door: face['tintindex']=door
    part={'from':pt(x-w/2,y-h/2,z-d/2),'to':pt(x+w/2,y+h/2,z+d/2),
          'faces':dict.fromkeys('up down north south east west'.split(),face)}
    if angle: part['rotation']=dict(origin=pt(x,y,z),axis='z',angle=angle)
    parts.append(part)

box(ink,0,.23,0,17.5,.24,1.1)
for center in (-7.2,-3.6,0,3.6,7.2):
    box(deck,center,.36,0,3.38,.17,1.92)
    box(gun,center,.23,0,3.18,.22,1.7)
    box(white,center,2.42,0,3.35,.18,1.96)
    box(vent,center,2.58,0,2.36,.14,1.48)
    box(ice,center,2.32,0,2,.06,.36)
    for side in (-1,1):
        z=side*.91
        box(blue,center,2.26,z,3.32,.21,.16)
        box(gold,center,2.17,z,3.24,.045,.19)
        box(white,center,.49,z,3.36,.25,.16)
        box(jet,center,.32,z,3.15,.09,.14)
        for dx in (-1.47,1.47):
            box(silver,center+dx,1.35,z,.15,1.98,.14)
            box(gun,center+dx,.24,side*.72,.41,.39,.45)
        if center:
            # Open window bays with grab rails, a kick strip and two sliding door leaves.
            for direction in (-1,1):
                x=center+direction
                box(blue,x,.75,z,1.2,.4,.15)
                box(silver,x,1.03,z,1.2,.06,.13)
                box(white,center+direction*.5,1.52,z,.08,1.25,.15)
                if abs(center)==3.6:
                    group=2 if direction<0 else 3
                    dz=side*1.014
                    box(silver,center+direction*.24,.81,dz,.48,.68,.066,door=group)
                    box(gun,center+direction*.03,1.58,dz,.065,1.15,.066,door=group)
                    box(blue,center+direction*.24,2.03,dz,.48,.22,.066,door=group)
            if abs(center)>4:
                box(blue,center,.75,z,1.0,.4,.15)
                box(silver,center,1.03,z,1.0,.06,.13)
            box(ice,center,2.1,side*.8,2.8,.05,.06)
        else:
            for dx in (-1.16,1.16):
                box(blue,dx,.78,z,.67,.4,.16)
                box(ice,dx,.87,z,.52,.055,.19)
    if abs(center)>4:
        s=center/7.2
        box(ink,center-1.55*s,1.38,0,.14,1.93,1.74)
        box(switch,center-1.63*s,1.46,0,.04,.58,.82)
        box(white,8.95*s,.76,0,.62,.75,1.84)
        box(blue,9.22*s,.77,0,.29,.26,1.88)
        box(glass,8.88*s,1.71,0,.32,1.57,1.86,22.5*s)
        for z in (-.66,.66): box(ice,9.37*s,.78,z,.05,.14,.35)
    elif center:
        # Windowed bulkhead lets center-car players see the adjacent riders.
        sign=center/3.6
        box(ink,2.02*sign,.74,0,.13,.66,1.74)
        box(panel,1.94*sign,.79,0,.04,.42,.82)
        box(ink,2.02*sign,2.23,0,.13,.29,1.74)
        for z in (-.79,.79):
            box(silver,2.02*sign,1.54,z,.13,1.24,.13)
            box(gold,1.93*sign,1.56,z,.055,1.28,.055)
    else:
        for x in (-1,0,1): box(seat,x,.58,0,.86,.28,.75)

path=Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower/models/entity/night_train.json'
path.write_text('{"textures":{"alloy":"pinnacleofpower:item/tern","particle":"#alloy"},"elements":[\n'
                +',\n'.join(json.dumps(p,separators=(',',':')) for p in parts)+'\n]}\n')

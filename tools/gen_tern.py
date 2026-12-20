"""Generate the Tern's shared inventory/flight mesh, cabin and 4x4 material atlas."""
import json
import random
from pathlib import Path

from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
texture = root / 'textures/item/tern.png'
rng = random.Random(721)
WHITE, SILVER, BLUE, AQUA, GUN, VENT, GLASS, INK, SEAT, DECK, SWITCH, MAP, ICE, GOLD, JET, SCREEN = range(16)
palette = ['#e4e7e8','#a6b2c1','#12608f','#16c9e1','#525e70','#303b4d','#13233a','#1b2535',
           '#28435c','#455566','#202c3d','#092439','#aaffff','#ffb83e','#29c0ff','#081d2a']
atlas = Image.new('RGB',(256,256))
spec = Image.new('RGBA',atlas.size)
normal = Image.new('RGBA',atlas.size)
for i, base in enumerate(palette):
    tile = Image.new('RGB',(64,64),base)
    d = ImageDraw.Draw(tile)
    if i <= GUN or i in (SEAT,DECK,INK):
        for y in range(0,64,32 if i in (WHITE,SILVER,DECK,SEAT) else 64):
            h = 32 if i in (WHITE,SILVER,DECK,SEAT) else 64
            for x in range(0,64,32 if i in (WHITE,SILVER,DECK) else 64):
                w = 32 if i in (WHITE,SILVER,DECK) else 64
                dark, light = ('#87939f','#fafafa') if i <= SILVER else ('#192b40','#668297')
                d.rectangle((x,y,x+w-1,y+h-1),outline=dark)
                d.line((x+1,y+h-2,x+1,y+1,x+w-2,y+1),fill=light)
                for a in (x+4,x+w-5):
                    for b in (y+4,y+h-5):
                        d.point((a,b),dark)
                        d.point((a,b+1),light)
                if i==DECK:
                    for j in range(7,27,4):
                        d.line((x+5,y+j,x+26,y+j),fill='#2a3646')
                if i==SEAT:
                    for j in range(8,57,8):
                        d.line((j,y+3,j,y+h-4),fill='#365973')
        if i==WHITE:
            d.line((3,20,11,20,15,16,29,16),fill='#c4cbd3')
            d.line((38,55,47,55),fill='#a7b9ca',width=2)
    if i==VENT:
        for y in range(4,62,6):
            d.rectangle((4,y,59,y+3),fill='#0e1926')
            d.line((4,y,59,y),fill='#617187')
    if i==GLASS:
        for y in range(64):
            d.line((0,y,63,y),fill=(11+y//5,21+y//3,38+y//2))
        for x in (3,9,36):
            d.line((x,0,x+24,63),fill='#304565',width=3 if x==3 else 1)
    if i==SWITCH:
        for y in range(6,59,9):
            for x in range(5,58,10):
                d.rectangle((x,y,x+6,y+5),fill='#101a2c')
                d.rectangle((x+1,y,x+5,y+2),fill=rng.choice(['#39dada','#486882','#476880','#ffa445','#677b90']))
    if i==MAP:
        for x in range(4,64,8):
            d.line((x,2,x,61),fill='#133950')
            d.line((2,x,61,x),fill='#133950')
        for r in (9,17,24):
            d.ellipse((31-r,31-r,31+r,31+r),outline='#207c96')
        d.line((6,51,31,32,43,20,56,14),fill='#61fcff',width=2)
        for x,y in ((31,32),(43,20),(6,51)):
            d.rectangle((x-2,y-2,x+2,y+2),fill='#ffbe4a')
        for j in range(5):
            d.line((4,3+j*2, rng.randint(9,23),3+j*2),fill='#68ddff')
    if i==JET:
        for j in range(1,28):
            d.rectangle((j,j,63-j,63-j),outline=(min(255,25+j*11),min(255,146+j*7),255))
    offset = (64*(i%4),64*(i//4))
    for y in range(64):
        grain = rng.gauss(0,2.2)
        for x in range(64):
            noise = (grain+rng.gauss(0,3)) if i < ICE else 0
            rgb = tuple(max(0,min(255,round(c+noise))) for c in tile.getpixel((x,y)))
            u,v = x+offset[0],y+offset[1]
            atlas.putpixel((u,v),rgb)
            metal = i <= VENT or i in (INK,DECK)
            spec.putpixel((u,v),(235 if i==GLASS else 140 if metal else 65,230 if metal else 10,0,215 if i in (MAP,ICE,GOLD,JET) else 255))
            def bevel(a):
                return 98 if a==0 else 155 if a==63 else 128
            normal.putpixel((u,v),(bevel(x),bevel(y),216 if x in (0,63) or y in (0,63) else 255,255))
atlas.save(texture)
spec.save(texture.with_name('tern_s.png'))
normal.save(texture.with_name('tern_n.png'))

# One model unit is 3/4 of a metre. Use vanilla element rotations so modelkit
# and the game's baked quads are generated from exactly the same geometry.
def point(x,y,z):
    return [round((v+offset)*4/3,5) for v,offset in zip((x,y,z),(6,4.4,6))]

def box(tile,x,y,z,w,h,l,angle=0,axis='x',group=None):
    u,v = tile%4*4,tile//4*4
    face = dict(texture='#hull',uv=[u+.06,v+.06,u+3.94,v+3.94])
    # The renderer skips dark exterior glazing from inside and pulses the engines.
    tint = {GLASS:1,ICE:2,GOLD:2,JET:3,MAP:2,SWITCH:2}.get(tile,group)
    if tint is not None:
        face['tintindex']=tint
    part={'from':point(x-w/2,y-h/2,z-l/2),'to':point(x+w/2,y+h/2,z+l/2),
          'faces':dict.fromkeys('up down north south east west'.split(),face)}
    if angle:
        part['rotation']=dict(origin=point(x,y,z),axis=axis,angle=angle)
    parts.append(part)

def save(name,inventory=False):
    model=dict(textures=dict(hull='pinnacleofpower:item/tern',particle='#hull'),elements=parts)
    if inventory:
        model['display'] = {
            'gui':dict(rotation=[24,-42,0],scale=[1.19]*3),
            'ground':dict(translation=[0,3,0],scale=[.6]*3),
            'fixed':dict(rotation=[0,180,0]),
            **{f'{view}person_{hand}hand':dict(rotation=[10,180,0],translation=[0,3,0],scale=[.52]*3)
               for view in ('first','third') for hand in ('left','right')}}
    with (root/'models'/name).open('w') as f:
        header = json.dumps({k:v for k,v in model.items() if k!='elements'},indent=2)
        f.write(header[:-1].rstrip()+',\n  "elements": [\n    ')
        f.write(',\n    '.join(json.dumps(part,separators=(',',':')) for part in parts))
        f.write('\n  ]\n}\n')

parts=[]
# Keel, blunt airfoil nose, aft hatch and stepped dorsal armour.
box(GUN,0,.44,-.12,4.1,.42,8.76)
box(SILVER,0,.88,-.1,4.65,.55,8.92)
box(WHITE,0,1.22,-.05,4.76,.38,9.05)
box(WHITE,0,1.16,4.53,3.25,.58,1.18)
box(GUN,0,.89,4.63,2.75,.26,1.14)
box(BLUE,0,1.13,5.145,2.35,.19,.075)
box(SILVER,0,1.97,-4.25,4.55,1.95,.53)
box(GUN,0,1.62,-4.57,2.65,2.47,.24)
box(SILVER,0,1.63,-4.71,2.28,2.16,.08)
box(BLUE,0,1.95,-4.76,2.3,.22,.06)
box(WHITE,0,3.13,-.48,4.04,.33,7.91)
box(SILVER,0,3.3,-1.28,3.48,.14,6.04)
box(WHITE,0,3.43,-1.2,3.12,.15,5.14)
box(AQUA,0,3.524,-.75,.78,.055,3.66)
box(BLUE,0,3.56,-1.07,.33,.035,3.12)
box(WHITE,0,3.03,3.54,3.48,.23,.88,22.5)
box(GOLD,0,3.01,3.98,.49,.085,.09,22.5)
# A 45 degree wraparound windscreen, completely open from the flight deck.
box(GLASS,0,2.12,4.47,3.52,2.27,.085,-45)
box(WHITE,0,1.46,5.05,3.56,.2,.35,-45)
for s in (-1,1):
    box(WHITE,s*1.76,2.14,4.45,.185,2.34,.21,-45)
    box(SILVER,s*2.04,1.26,4.32,.69,.62,1.06,45*s,'y')
    box(WHITE,s*2.28,1.59,-.19,.31,.46,8.64)
    box(WHITE,s*2.26,2.74,-.24,.3,.37,8.43)
    box(WHITE,s*2.05,2.97,-.39,.63,.32,8.14,-45*s,'z')
    box(GLASS,s*2.295,2.19,-.17,.09,.91,8.47)
    for z in (3.98,1.46,-.26,-1.94,-3.62,-4.29):
        box(SILVER,s*2.28,2.18,z,.28,1.06,.23)
    box(WHITE,s*2.21,2.13,4.17,.39,1.71,.48,-22.5)
    box(GLASS,s*1.98,2.11,4.4,.55,2.01,.14,-45)
    box(GUN,s*2.38,1.67,-.29,.25,.16,8.34)
    box(AQUA,s*2.43,1.43,-.29,.14,.16,8.42)
    box(BLUE,s*2.38,1.17,-.37,.27,.35,8.32)
    # Armoured nacelles with inlaid lateral vents and layered ion exhausts.
    x=s*2.52
    box(GUN,x,1.05,-.93,.91,.99,7.24)
    box(WHITE,x,1.48,-.97,.98,.35,7.36)
    box(SILVER,x,.66,-.94,.89,.36,7.33)
    box(BLUE,s*2.96,1.09,-.9,.13,.56,7.02)
    box(VENT,s*3.04,1.09,-1.0,.055,.32,5.44)
    box(WHITE,x,1.08,2.65,.97,1.04,.72,-22.5)
    box(INK,x,1.12,3.05,.7,.31,.13,-22.5)
    box(ICE,x,1.13,3.13,.52,.11,.07,-22.5)
    box(GUN,x,1.22,-4.52,1.12,1.29,.47)
    box(INK,x,1.22,-4.78,.98,1.11,.18)
    box(JET,x,1.22,-4.9,.78,.89,.1)
    box(ICE,x,1.22,-4.965,.48,.57,.04)
    box(VENT,s*1.544,2.285,-4.533,.46,.86,.086)
    box(ICE,s*1.544,2.818,-4.533,.47,.054,.088)
    box(GOLD,s*1.544,1.245,-4.533,.16,.28,.086)
    box(VENT,s*1.12,3.529,-2.95,.62,.055,1.19)
    box(BLUE,s*1.86,3.32,-1.56,.16,.1,5.75)
    box(ICE,s*1.35,1.25,5.148,.35,.1,.075)
    # Raked twin tail fins and matching outer stabilisers.
    box(BLUE,s*2.14,3.23,-3.59,.24,.53,1.8)
    box(GUN,s*2.14,3.94,-3.93,.21,2.31,.79,-22.5)
    for y,t in ((4.44,AQUA),(4.77,BLUE),(4.99,WHITE)):
        box(t,s*2.14,y,-3.93-(y-3.94)*.414,.238,.19,.81,-22.5)
    box(SILVER,s*3.39,1.89,-3.89,2.24,.18,.83,22.5*s,'y')
    box(BLUE,s*4.16,1.9,-4.21,.39,.204,.85,22.5*s,'y')
    box(AQUA,s*3.8,1.9,-4.06,.18,.207,.85,22.5*s,'y')
    box(GUN,s*1.46,.18,-.05,.31,.36,6.97)
    box(INK,s*1.46,.06,-.05,.53,.12,7.02)
save('item/tern_shuttle.json',True)

# Continuous passenger cabin. Recessed floor, amber aisle, overhead service rails,
# overhead luggage bays, aft pressure door, window surrounds and five bucket seats.
parts=[]
box(DECK,0,1.427,-.24,4.38,.06,8.34)
box(INK,0,2.955,-.29,4.17,.07,7.68)
box(INK,0,2.2,-3.97,4.33,1.66,.15)
box(GUN,0,2.17,-3.86,1.76,1.58,.14)
box(ICE,0,2.872,-3.748,.92,.045,.1)
box(VENT,0,2.9,2.3,.62,.1,1.46)
for s in (-1,1):
    box(WHITE,s*.368,2.106,-3.76,.71,1.28,.14)
    box(BLUE,s*.368,2.385,-3.68,.71,.126,.04)
    box(GOLD,s*.116,2.07,-3.66,.042,.21,.08)
    box(SWITCH,s*.999,2.24,-3.84,.25,.42,.17)
    box(GUN,s*1.59,1.78,-3.49,.92,.65,.82)
    box(BLUE,s*1.59,2.08,-3.49,.95,.11,.86)
    box(GOLD,s*1.59,1.87,-3.05,.22,.08,.08)
    box(INK,s*2.09,1.636,-.19,.17,.37,7.66)
    box(GUN,s*1.88,2.79,-.35,.59,.37,7.28)
    box(ICE,s*1.624,2.59,-.35,.07,.04,7.04)
    for z in (-3.05,-1.35,.35,2.05):
        box(SILVER,s*1.56,2.78,z,.1,.31,1.58)
        box(INK,s*1.5,2.76,z,.045,.065,.34)
        box(ICE,s*.68,2.894,z,.12,.07,1.41)
        box(GUN,s*2.095,2.194,z-.58,.21,.92,.085)
    box(GOLD,s*.55,1.474,-1.26,.048,.032,5.23)
    box(INK,s*.63,2.86,3.225,.86,.23,.35,22.5)
    box(SWITCH,s*.63,2.797,3.053,.75,.165,.03,22.5)
    box(GUN,s*1.18,1.672,2.74,.86,.42,1.92)
    box(SWITCH,s*1.18,1.894,2.94,.68,.05,1.36)
    box(INK,s*.425,1.763,3.09,.055,.245,.076,22.5)
    box(GOLD,s*.425,1.887,3.04,.06,.034,.08,22.5)
    box(GUN,s*1.18,1.916,3.845,.619,.43,.38,-22.5)
    box(MAP,s*1.18,1.997,3.652,.531,.337,.04,-22.5)
for x,z in [(0,2.52)]+[(s*1.12,z) for z in (.12,-1.55) for s in (-1,1)]:
    first = len(parts)
    box(INK,x,1.57,z,.79,.23,.68)
    box(SEAT,x,1.718,z,.74,.119,.662)
    box(INK,x,1.971,z-.357,.785,.875,.181)
    box(SEAT,x,2.001,z-.252,.656,.71,.11)
    box(GUN,x,2.39,z-.372,.524,.261,.19)
    for s in (-1,1):
        box(GUN,x+s*.392,1.77,z,.085,.28,.58)
        box(AQUA,x+s*.313,1.954,z-.178,.046,.56,.05)
    if x==0:
        for part in parts[first:]:
            for face in part['faces'].values():
                face['tintindex']=4
# Bridge console. Flight telemetry is drawn on the recessed centre screen in game.
box(GUN,0,1.63,4.112,3.56,.49,.91)
box(INK,0,1.694,3.61,1.644,.435,.24)
box(SCREEN,0,1.739,3.475,1.37,.271,.05)
box(ICE,0,1.891,3.47,1.37,.026,.045)
box(INK,0,1.707,3.117,.872,.064,.082)
save('entity/tern_cabin.json')

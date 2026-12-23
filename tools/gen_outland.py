"""Generate the Outland Arsenal pack. Coordinates are in sixteenths relative to the palm."""
from pathlib import Path
import json
import math
import gen_arsenal as metal

PACK = Path(__file__).resolve().parents[1] / 'src/main/resources/outland'
ART = PACK / 'assets/star_wars_expansion'
DATA = PACK / 'data/star_wars_expansion/capabilities/weapons'
STEEL, EDGE, BLACK, GRIP, GOLD, BRASS, WOOD, RUST, BLUE, RED, ARC, WHITE, VENT, PANEL, HEAT, HIDE = range(16)


def atlas():
    brush = metal.tile_brushed_metal
    plasma = metal.tile_plasma_emitter
    tiles = [brush('63768B'), brush('D9E8EC', smooth=224), metal.tile_parkerized_metal('242837'),
             metal.tile_knurled_grip('29252B', ribbed=True), brush('EBA94C'), brush('A26037'),
             metal.tile_walnut_wood(ribbed=True), brush('924427', seam=True), plasma('00BFFF'),
             plasma('FC3010'), plasma('AE55FF'), plasma('BAFFFF'), metal.tile_cooling_vent(),
             brush('435569', seam=True, rivets=True), metal.tile_heat_blued_metal(),
             metal.tile_knurled_grip('663D31')]
    metal.write_atlas('outland_alloy', dict(enumerate(tiles)))


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(',', ':'))+'\n', encoding='utf8')


def transform(rotation, offset, scale):
    return dict(rotation=rotation, translation=offset, scale=[scale]*3)


class Weapon:
    def __init__(self):
        self.parts = []

    def box(self, tile, lo, hi, width, depth=None, x=0, z=0, tilt=0):
        depth = depth or width
        u, v = tile % 4 * 4, tile // 4 * 4
        face = dict(uv=[u, v, u+4, v+4], texture='#all')
        if tile in (BLUE, RED, ARC, WHITE):
            face['forge_data'] = dict(block_light=15, sky_light=15)
        part = {'from': [8+x-width/2, 8+lo, 8+z-depth/2],
                'to': [8+x+width/2, 8+hi, 8+z+depth/2],
                'faces': {side: face for side in 'up down north south east west'.split()}}
        if tilt:
            part['rotation'] = dict(origin=[8+x, 8+(lo+hi)/2, 8+z], axis='z', angle=tilt)
        assert all(-16 <= c <= 32 for key in ('from', 'to') for c in part[key])
        self.parts.append(part)

    def ring(self, tile, at, diameter, size=.45):
        self.box(tile, at-size/2, at+size/2, diameter)

    def write(self, name, scale=1):
        low = min(p['from'][1] for p in self.parts)-8
        high = max(p['to'][1] for p in self.parts)-8
        size = min(1.8, 18/(high-low))
        shift = -(low+high)*size*.5
        angle = 0 if name == 'thermal_detonator' else -40
        a = math.radians(angle)
        gui = transform([12, -24, angle], [round(-shift*math.sin(a),2),round(shift*math.cos(a),2),0], round(size,3))
        display = dict(gui=gui, fixed=gui, ground=transform([0,0,90],[round(shift*.5,2),2,0],size*.5))
        # Keep the pike tip in frame and lift the detonator's indicator band above the hotbar.
        first_scale = .73 if name == 'force_pike' else min(.87,scale)
        first_offset = [-.5,4.8,1] if name == 'thermal_detonator' else [1,1,1]
        for hand, sign in [('righthand',1), ('lefthand',-1)]:
            display['thirdperson_'+hand] = transform([0,-90*sign,0], [0,0,1], scale)
            display['firstperson_'+hand] = transform([0,-75*sign,18*sign], first_offset, first_scale)
        tex = 'pinnacleofpower:item/outland_alloy'
        save(ART/'models/item'/f'{name}.json', dict(textures=dict(all=tex,particle=tex),
             display=display,elements=self.parts))

    def combat(self, name, style, stats, color, start, end, life, scale=1):
        self.write(name, scale)
        attrs = {hand: dict(armor_negation=armor, impact=impact, max_strikes=strikes)
                 for hand,(armor,impact,strikes) in stats.items()}
        save(DATA/f'{name}.json', dict(type='epicfight:'+style, attributes=attrs))
        trail = dict(color=list(bytes.fromhex(color)),begin_pos=[0,0,-start],end_pos=[0,0,-end],
                     lifetime=life,interpolations=5,texture_path='epicfight:textures/particle/swing_trail.png',
                     particle_type='epicfight:swing_trail')
        save(ART/'item_skins'/f'{name}.json', dict(trail=trail))


def blade():
    w = Weapon()
    w.box(GRIP,-3,2.6,1.5)
    w.ring(STEEL,-3,2,.8)
    w.ring(GOLD,-2.4,1.7)
    w.box(BLACK,2,3.6,3.3,2)
    w.box(STEEL,2.6,3.2,5,1.7)
    w.box(GOLD,2.2,3.5,.8,2.2)
    w.box(HEAT,3.5,12.6,2.45,.78)
    w.box(EDGE,3.5,12.6,.47,.63,-1.35)
    w.box(STEEL,3.5,12.5,.83,1,1)
    w.box(BLUE,3.6,12,.24,.84,-.56)
    for y in (4,4.65,5.3):
        w.box(BLACK,y,y+.29,.95,1.07,1)
    w.box(EDGE,12,14.7,.55,.56,-.86,tilt=-22.5)
    w.box(STEEL,12,14.7,.55,.56,.86,tilt=22.5)
    w.box(HEAT,12.4,14.25,1.25,.6)
    w.box(EDGE,14,14.95,.78,.45,tilt=45)
    w.combat('vibroblade','dagger',dict(one_hand=(14,.72,0),two_hand=(12,.72,1)),'81E3FF',.19,.79,3,.84)


def baton():
    w = Weapon()
    w.box(GRIP,-3,4,1.75)
    w.ring(BLACK,-3,2.2,.8)
    w.ring(RED,-2.35,1.95,.23)
    w.box(PANEL,2,5.5,2.55)
    w.box(RED,3,4,.7,2.7)
    w.box(GRIP,1.25,2.8,3,1.4,-2.3)
    w.box(BLACK,1.1,3,1,1.85,-4)
    w.ring(EDGE,5.4,2.95,.6)
    w.box(BLUE,5.5,13.7,1.46)
    for i in range(6):
        w.ring(HEAT,6.1+i*1.13,2.15,.53)
    for x in (-1.18,1.18):
        w.box(STEEL,5.4,14.7,.56,1.55,x)
        w.box(WHITE,13.9,15.2,.65,1.61,x)
    w.ring(BLACK,13.25,2.2,.85)
    w.combat('stun_baton','sword',dict(common=(0,1.45,1)),'54CCFF',.31,.95,3)


def axe():
    w = Weapon()
    w.box(BLACK,-4.5,14,1.65)
    w.box(GRIP,-3.9,4,1.9)
    for at in (-4,4,10,14):
        w.ring(BRASS,at,2.35,.85)
    w.box(PANEL,10,15,3,2.7)
    w.box(RED,11.8,13.2,1.45,2.82,tilt=45)
    w.box(HEAT,11,14.5,5.5,1.5,-3.5)
    w.box(STEEL,11.6,13.9,2.7,1.8,2.7)
    w.box(GOLD,11.3,14.2,.6,2.1,4.1)
    w.box(VENT,11.6,13.9,2.5,1.65,-3.1)
    w.box(STEEL,9.2,16.6,2,1.7,-5.6)
    w.box(EDGE,9,16.8,.76,1.45,-6.95)
    for y,angle in ((9.45,-45),(16.3,45)):
        w.box(STEEL,y-.87,y+.87,4.35,1.6,-4.6,tilt=angle)
        w.box(EDGE,y-1.3,y+1.3,.82,1.45,-6.17,tilt=angle)
    w.combat('vibro_axe','axe',dict(common=(23,1.9,1)),'FFC27E',.49,1.1,5)


def pike():
    w = Weapon()
    w.box(HEAT,-8,18,1.37)
    w.box(GRIP,-4.6,5.6,1.59)
    for at in (-8,-4.6,5.6,9,13):
        w.ring(STEEL,at,1.96,.78)
    w.box(PANEL,13,16,2.4)
    w.box(RED,13.4,15.7,.56,2.48)
    for i in range(4):
        w.ring(GOLD,16.2+i*.7,2.7-i*.29,.33)
    w.box(RED,18,22.9,.7)
    for x in (-1,1):
        w.box(EDGE,18,22,.49,.85,x*.55)
        w.box(EDGE,21.8,23.2,.51,.8,x*.36,tilt=x*22.5)
    w.box(WHITE,22.8,23.85,.38)
    w.combat('force_pike','spear',dict(one_hand=(17,2.1,1),two_hand=(11,1.7,2)),'FF765C',1.16,1.86,4,1.25)


def staff():
    w = Weapon()
    w.box(STEEL,-16,16,1.45)
    w.box(GRIP,-6,6,1.72)
    for s in (-1,1):
        for at in (6,10,14):
            w.ring(BLACK,s*at,2,.85)
        w.ring(BRASS,s*11,1.8)
        w.ring(PANEL,s*15,2.65,2)
        w.ring(ARC,s*19.5,1.9,7)
        for j in range(5):
            w.ring(HEAT,s*(16.2+j*1.34),2.7,.51)
        for x in (-1.36,1.36):
            w.box(STEEL,min(15*s,23*s),max(15*s,23*s),.54,1.35,x)
            w.box(ARC,min(21*s,23.8*s),max(21*s,23.8*s),.62,1.5,x)
        w.ring(WHITE,s*23,1.5,.58)
    w.combat('magnaguard_staff','longsword',dict(common=(8,1.65,2)),'CF8FFF',1,1.51,5)


def gaffi():
    w = Weapon()
    w.box(WOOD,-10,17,1.92)
    w.box(HIDE,-4,5,2.14)
    for at in (-9,-4,5,11,16):
        w.ring(BRASS,at,2.54,.85)
    w.ring(RUST,-10.6,2.85,3.35)
    for x in (-1.72,1.72):
        w.box(STEEL,-13,-8,.84,1.05,x)
        w.box(STEEL,-13,-8,1.05,.84,0,x)
    w.ring(HEAT,-13,1.67,1.8)
    w.ring(EDGE,-14.4,.83,1.1)
    w.box(RUST,12.5,17,3.6,3.3)
    w.box(WOOD,13.5,16,4,2.4,-3.5)
    for x,diameter,tile in [(-4,4,BRASS),(-5,5,WOOD),(-6,5.6,WOOD),(-7,4.2,RUST),(-8,2.7,STEEL),(-9,1.6,STEEL),(-10,.8,EDGE)]:
        w.box(tile,14.75-diameter/2,14.75+diameter/2,1.01,diameter,x)
    w.combat('gaderffii_stick','greatsword',dict(common=(5,3.1,3)),'DD9958',.68,1.21,5,1.06)


def detonator():
    w = Weapon()
    w.box(PANEL,-3,3,6,6)
    for s in (-1,1):
        w.ring(STEEL,s*3.27,5,.78)
        w.ring(EDGE,s*3.85,3.5,.48)
        w.box(STEEL,-2.5,2.5,1,5,s*3.35)
        w.box(STEEL,-2.5,2.5,5,1,0,s*3.35)
    w.ring(BLACK,0,7.95,1.55)
    for x in (-2,0,2):
        w.box(RED,-.46,.46,.91,8.14,x)
    w.box(BLACK,4,4.8,1.75,2.8)
    w.box(GOLD,4.75,5.2,2.4,2.7)
    w.write('thermal_detonator',.81)


if __name__ == '__main__':
    atlas()
    for build in (blade, baton, axe, pike, staff, gaffi, detonator):
        build()

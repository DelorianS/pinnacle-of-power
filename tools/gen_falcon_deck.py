"""Build the Falcon from the central ladder out. Run gen_falcon_fittings.py first.
python tools/gen_falcon_deck.py renders the rooms. Pass export to ship the same template.
"""
import sys
from pathlib import Path
from buildkit import Build, eye, orbit, show

MOD = 'pinnacleofpower:'
WALL, FLOOR, FRAME, METAL, LIGHT, GRILLE = [MOD+n for n in
    ('falcon_bulkhead','falcon_tile','dark_panel','titanium_panel','glow_panel','corrugated_panel')]
PANEL = MOD+'pale_panel'
HATCHES = [(-5,-2),(6,4),(-2,8)]


def fitting(name, facing='north', style=None):
    return MOD+name+'[facing='+facing+('' if style is None else ',style='+str(style))+']'


def shell(b):
    # Fill the former single room too, so none of its fixtures survive in a new passage.
    rooms = set()
    def room(x1,z1,x2,z2,cut=0):
        for x in range(x1,x2+1):
            for z in range(z1,z2+1):
                if min(x-x1,x2-x)+min(z-z1,z2-z)>=cut:
                    rooms.add((x,z))
    room(-10,-1,13,1)
    room(-1,-12,1,11)
    room(-11,-10,-3,-3,2)    # lounge and galley
    room(-10,3,-3,10,2)      # crew quarters
    room(3,3,11,10,2)        # hold
    room(-4,8,4,13,2)        # engineering
    room(-3,-13,3,-9,1)      # chart room
    room(3,-6,9,-4)
    room(7,-12,9,-3)
    room(6,-15,10,-11,1)
    room(11,-4,13,4,1)       # starboard workshop
    skin={(x+i,z+j) for x,z in rooms for i in (-1,0,1) for j in (-1,0,1)}
    skin.update((x,z) for x in range(-12,13) for z in range(-12,13) if x*x+z*z<=144)
    for x,z in skin:
        b.set(x,0,z,FLOOR)
        b.set(x,5,z,PANEL)
        if (x,z) not in rooms:
            b.fill(x,1,z,x,4,z,WALL)
            b.set(x,1,z,PANEL)
            b.set(x,4,z,FRAME)
        else:
            b.air(x,1,z,x,4,z)
            if abs(z)<=1 or abs(x)<=1 or (x>=3 and z<=-4 and z>=-10):
                b.set(x,4,z,LIGHT if (x==0 or z==0 or x==8 or z==-5) else PANEL)
    # Continuous light rails and ceiling service troughs.
    for x in range(-10,14):
        for side in (-1,1):
            b.set(x,4,side,FRAME if x%3==0 else PANEL)
    for z in range(-10,11):
        if abs(z)>2:
            for side in (-1,1):
                b.set(side,4,z,FRAME if z%3==0 else PANEL)


def port(b,x,z,axis='z',mark=LIGHT):
    # The four mouldings form a circular opening with a clear centre three blocks high.
    f=b.frame(x,0,z,'south' if axis=='z' else 'east')
    f.air(-1,1,0,1,3,0)
    f.fill(-1,4,0,1,4,0,FRAME)
    f.set(0,4,0,mark)
    f.fill(-1,0,0,1,0,0,FRAME)
    for side,face in [(-1,'east'),(1,'west')]:
        f.set(side,1,0,fitting('falcon_sill',face))
        f.set(side,3,0,fitting('falcon_cove',face))
        f.fill(side*2,1,0,side*2,3,0,WALL)
        f.set(side*2,2,0,METAL)


def lounge(b):
    # Three-sided ochre banquette, with a recessed ceiling above the games board.
    for x in range(-9,-4):
        b.set(x,1,-9,fitting('falcon_banquette','south'))
        b.set(x,4,-10,FRAME)
        b.set(x,3,-10,LIGHT if x%2 else GRILLE)
        b.set(x,2,-10,WALL)
    for x,facing in [(-9,'east'),(-5,'west')]:
        for z in (-8,-7,-6):
            b.set(x,1,z,fitting('falcon_banquette',facing))
    b.set(-7,1,-7,MOD+'falcon_game_table')
    b.fill(-9,5,-9,-5,5,-5,FRAME)
    b.fill(-8,5,-8,-6,5,-6,LIGHT)
    b.set(-7,5,-7,MOD+'exhaust_rotor')
    for x in (-10,-4):
        b.fill(x,5,-8,x,5,-4,LIGHT)
    for z in range(-7,-3):
        b.set(-11,1,z,fitting('counter','east',z%4))
        b.set(-11,2,z,fitting('countertop','east',z%5))
        b.set(-11,3,z,fitting('strip_light','east'))
        b.set(-11,4,z,FRAME)
    b.set(-11,1,-6,'cauldron')
    b.set(-11,2,-6,'air')
    b.set(-3,2,-8,fitting('wall_monitor','west'))
    b.set(-3,1,-8,fitting('counter','west',1))
    # The overhead canopy follows the booth, with a thin light along the rim.
    b.fill(-9,4,-9,-5,4,-9,FRAME)
    for x in range(-9,-4):
        b.set(x,3,-9,fitting('strip_light'))
    for x in (-9,-5):
        b.fill(x,4,-8,x,4,-6,FRAME)
        b.set(x,3,-7,fitting('strip_light','west'))
    b.fill(-10,1,-8,-10,3,-8,GRILLE)
    b.set(-10,2,-8,MOD+'dispatch_scope')
    b.set(-11,3,-5,'ochre_froglight')
    b.fill(-8,3,-3,-7,3,-3,fitting('strip_light'))
    b.fill(-8,4,-3,-7,4,-3,FRAME)


def quarters(b):
    # Fixed bunks, not beds: this dimension has no safe respawn.
    for x in (-9,-6):
        for y in (1,3):
            b.fill(x,y,5,x,y,7,'smooth_quartz_slab[type=top]')
            for z in (5,6,7):
                b.set(x,y+1,z,'white_carpet' if z==7 else 'blue_carpet')
        b.fill(x,1,8,x,4,8,GRILLE)
        b.set(x,2,8,LIGHT)
        b.set(x,1,4,MOD+'equipment_case[facing=north]')
    b.fill(-10,5,5,-10,5,7,LIGHT)
    b.fill(-7,5,4,-7,5,9,LIGHT)
    b.fill(-4,5,4,-4,5,9,LIGHT)
    # Treatment station and diagnostic screen.
    b.fill(-4,1,4,-4,1,6,METAL)
    b.set(-4,2,4,'white_carpet')
    b.fill(-4,2,5,-4,2,6,'cyan_carpet')
    b.set(-3,2,5,fitting('wall_monitor','west'))
    b.fill(-3,3,4,-3,3,6,FRAME)
    b.set(-3,3,5,'red_stained_glass')
    b.set(-3,4,5,LIGHT)
    b.fill(-3,1,4,-3,1,6,PANEL)
    b.set(-3,2,4,fitting('countertop','west',3))
    b.set(-3,2,6,fitting('countertop','west',4))
    b.set(-3,1,9,fitting('counter','north',2))
    b.set(-3,2,9,fitting('countertop','north',2))
    for x in (-8,-7,-6,-5):
        b.set(x,1,10,fitting('counter','north',x%4))
        b.set(x,2,10,MOD+'equipment_case[facing=north]')


def engineering(b):
    # Full-height drive column, ribbed coolant risers and a low inspection console.
    for x in range(-3,4):
        z=12 if abs(x)<3 else 11
        b.fill(x,1,z,x,4,z,FRAME)
        b.set(x,2,z,MOD+'exhaust_rotor')
        b.set(x,4,z,GRILLE)
        b.set(x,5,10,LIGHT)
        if abs(x) in (1,3):
            b.fill(x,1,z-1,x,4,z-1,MOD+'coolant_bundle[axis=y]')
    b.fill(0,1,11,0,4,11,MOD+'flux_spool[axis=y]')
    b.set(0,1,10,MOD+'dispatch_scope')
    for s in (-1,1):
        b.fill(3*s,4,8,3*s,4,10,MOD+'air_duct[axis=z]')
        b.set(2*s,1,10,fitting('counter','north',1))
        b.set(2*s,2,10,fitting('wall_monitor'))
    b.fill(-3,1,13,3,4,13,FRAME)


def freight(b):
    # Low stacks leave the diagonal from the freight hatch to the drive open.
    for i,(x,z,h) in enumerate([(4,4,2),(4,5,1),(8,4,3),(9,4,2),(9,5,1),
                                (9,8,3),(8,8,1),(8,9,2),(7,9,1),(5,9,2)]):
        for y in range(1,h+1):
            b.set(x,y,z,('waxed_cut_copper',GRILLE,METAL)[(i+y)%3])
        if h<3:
            b.set(x,h+1,z,fitting('equipment_case'))
    for x in (5,7,10):
        b.fill(x,5,4,x,5,9,LIGHT)
    for z in (5,7):
        b.fill(3,4,z,10,4,z,MOD+'air_duct[axis=x]')
    for x in (5,9):
        b.fill(x,2,11,x,4,11,GRILLE)
        b.set(x,3,11,'ochre_froglight')
    b.set(11,3,8,fitting('strip_light','west'))
    b.set(11,4,8,FRAME)
    b.set(11,3,5,'sea_lantern')
    for x in range(4,11):
        b.set(x,0,7,'yellow_concrete' if x%2 else FRAME)
    for z in range(-2,3):
        b.set(13,1,z,fitting('worn_counter','west',z%4))
        b.set(13,2,z,fitting('equipment_case','west') if abs(z)==1 else MOD+'exhaust_rotor')
        b.set(13,4,z,LIGHT)
    b.set(13,2,0,fitting('wall_monitor','west'))
    b.fill(14,2,-1,14,3,1,'gray_stained_glass')
    b.fill(13,3,-2,13,3,2,MOD+'air_duct[axis=z]')
    b.set(13,3,0,fitting('strip_light','west'))
    b.fill(12,5,-3,12,5,3,LIGHT)
    b.set(11,1,-2,fitting('steel_chair','east'))
    b.fill(11,1,3,12,2,3,MOD+'exhaust_rotor')


def forward(b):
    for x in range(-2,3):
        b.set(x,1,-13,fitting('counter','south',x%4))
        b.set(x,2,-13,MOD+'dispatch_scope' if x==0 else fitting('wall_monitor','south') if abs(x)==1 else fitting('equipment_case','south'))
        b.set(x,4,-13,LIGHT)
        b.set(x,5,-10,LIGHT)
    b.set(0,1,-11,MOD+'dispatch_scope')
    b.fill(-2,3,-13,2,3,-13,FRAME)
    for x in (-2,2):
        b.set(x,3,-13,MOD+'exhaust_rotor')
        b.set(x,2,-9,fitting('wall_monitor'))
    for x in (-1,1):
        b.set(x,3,-13,'ochre_froglight')
    for s in (-1,1):
        b.set(s*2,1,-11,fitting('steel_chair','east' if s<0 else 'west'))
        b.fill(s*3,1,-12,s*3,3,-12,MOD+'coolant_bundle[axis=y]')
    for x in (3,5,7):
        b.set(x,2,-6,fitting('wall_monitor','south'))
        b.set(x,1,-6,fitting('counter','south',2))
    # Wraparound windscreen, two pilot chairs and a secondary instrument bank.
    for x in range(6,11):
        z=-16 if 6<x<10 else -15
        b.fill(x,2,z,x,4,z,'gray_stained_glass')
        b.set(x,4,z,FRAME)
        b.set(x,5,-13,LIGHT if x in (7,9) else FRAME)
        b.set(x,1,-14,FRAME)
    for x in (7,9):
        b.set(x,1,-12,fitting('steel_chair'))
        b.set(x,2,-14,fitting('wall_monitor','south'))
        b.set(x,1,-10,fitting('counter','south',3))
        b.set(x,2,-10,fitting('equipment_case','south'))
    for x in (6,10):
        b.fill(x,1,-13,x,1,-11,GRILLE)
        b.set(x,2,-12,MOD+'dispatch_scope')
        b.fill(x,4,-14,x,4,-11,LIGHT)
        b.fill(x,1,-8,x,3,-8,GRILLE)
        b.set(x,2,-8,LIGHT)
    b.fill(7,1,-15,9,1,-15,FRAME)
    b.set(8,1,-14,'sea_lantern')
    b.set(8,0,-13,'cyan_concrete')


def lookout(b):
    for x in range(-3,4):
        for z in range(-3,4):
            r=max(abs(x),abs(z))
            if abs(x)+abs(z)>5:
                continue
            rim=r==3 or abs(x)+abs(z)==5
            b.set(x,5,z,FRAME if rim else FLOOR)
            b.set(x,9,z,FRAME if rim else LIGHT if x==0 or z==0 else 'gray_stained_glass')
            if rim:
                b.set(x,6,z,METAL)
                b.fill(x,7,z,x,8,z,FRAME if x*z==0 else 'gray_stained_glass')
    b.set(0,6,1,fitting('steel_chair'))
    b.set(0,6,0,MOD+'dispatch_scope')
    for s in (-1,1):
        b.set(3*s,7,0,'sea_lantern')
        b.set(0,7,3*s,MOD+'route_lamp')
    # Top rung flush with the upper floor so the player can step off in any direction.
    b.fill(2,1,-2,2,4,-2,METAL)
    b.set(2,5,-2,'waxed_cut_copper')
    b.fill(1,1,-2,1,5,-2,'ladder[facing=west]')


def design():
    b=Build('falcon_cabin')
    shell(b)
    lounge(b)
    quarters(b)
    engineering(b)
    freight(b)
    forward(b)
    for x in (-9,-3,3,10):
        port(b,x,0,'x')
    for z in (-8,-3,3,7):
        port(b,0,z)
    for x,z in [(-5,-2),(-6,2),(6,2),(8,-2),(8,-9)]:
        port(b,x,z)
    for x,z in [(-2,-5),(2,-5),(-2,6),(2,6)]:
        port(b,x,z,'x')
    for x in (4,6,8):
        b.set(x,0,0,'cyan_concrete')
    for z in (-3,-5,-7):
        b.set(8,0,z,'cyan_concrete')
    for x,z in [(3,0),(8,-2),(8,-9)]:
        b.set(x,4,z,'sea_lantern')
    for z in (3,7):
        b.set(0,4,z,'ochre_froglight')
        b.set(0,0,z,'waxed_cut_copper')
    b.fill(-11,1,-1,-11,3,1,FRAME)
    b.set(-11,1,0,'orange_concrete')
    b.set(-11,2,0,'ochre_froglight')
    b.set(-10,0,0,'orange_concrete')
    for s in (-1,1):
        b.set(-11,2,s,'orange_concrete')
        b.set(-11,3,s,METAL)
        b.set(-10,3,s,fitting('strip_light','east'))
        b.set(0,0,s,'waxed_cut_copper')
        b.set(s,0,0,'waxed_cut_copper')
    b.set(0,0,0,'lodestone')
    for x,z in HATCHES:
        b.set(x,-1,z,'polished_blackstone')
        b.set(x,0,z,'iron_trapdoor[half=top,facing=north,open=false]')
        b.air(x,1,z,x,2,z)
    lookout(b)
    return b


def views():
    return {
        'layout':dict(**orbit((-11,0,-16,14,3,13),180,89,wide=2.05),clip=[-16,0,-17,15,2,14]),
        'airlock':eye(-10,1,0,at=(4,2,0)),
        'lounge':eye(-5,1,-3,at=(-7,1.5,-7),fov=91),
        'galley':eye(-5,1,-4,at=(-11,2,-6)),
        'bunks':eye(-7,1,3,at=(-8,2,7),fov=106),
        'medical':eye(-5,1,8,at=(-4,2,4)),
        'drive':eye(0,1,7,at=(0,2,11),fov=100),
        'freight':eye(6,1,3,at=(7,2,8)),
        'cockpit':eye(8,1,-10,at=(8,2,-14),fov=100),
        'charts':eye(0,1,-9,at=(0,2,-13)),
        'lookout':eye(-1,6,2,at=(0,7,-1)),
        'workshop':eye(10,1,0,at=(13,2,0),fov=105),
    }


if __name__=='__main__':
    plan=design()
    if 'export' in sys.argv:
        path=Path(__file__).resolve().parents[1]/'src/main/resources/data/pinnacleofpower/structures/falcon_cabin.nbt'
        print(plan.save(path))
    else:
        show(plan,shots=views(),size=(768,432),light='vanilla')

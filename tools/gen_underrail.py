"""Night Line storefronts. Run python tools/gen_underrail.py all to render and export."""
from pathlib import Path
import sys
from buildkit import Build, show, eye

ID = 'pinnacleofpower:'
steel, dark, gold = [ID+s for s in ('titanium_panel','dark_panel','gold_panel')]
cream, tile, lamp = 'smooth_quartz','polished_deepslate','ochre_froglight'
shops = [
    ('relay','waxed_cut_copper','orange_sign','amber_windows'),
    ('canopy','dark_prismarine','cyan_sign','ice_windows'),
    ('central','blue_concrete','cyan_sign','ice_windows'),
    ('diner','red_concrete','pink_sign','amber_windows'),
    ('orbit','purple_concrete','pink_sign','night_windows')
]

def shop(name,trim,sign,window):
    b=Build('night_'+name)
    neon=ID+sign
    frame = cream if name=='diner' else steel
    b.fill(-9,0,4,9,7,19,'air')
    b.fill(-9,0,4,9,0,19,tile)
    b.ring(-9,1,4,9,6,17,dark)
    b.fill(-9,7,4,9,7,19,dark)
    b.fill(-8,6,5,8,6,16,ID+'corrugated_panel')
    b.fill(-8,1,17,8,1,17,trim)
    b.fill(-8,2,17,8,4,17,'light_blue_stained_glass')
    b.air(-1,1,17,1,4,17)
    for x in (-9,-6,-2,2,6,9):
        b.fill(x,1,17,x,5,18,frame)
    b.fill(-9,5,17,9,6,18,trim)
    b.fill(-8,5,19,8,5,19,neon)
    b.fill(-9,6,19,9,6,19,'smooth_quartz_slab')
    for x in (-6,0,6):
        b.fill(x,6,5,x,6,16,steel)
        for z in (7,11,15): b.set(x,6,z,lamp)
    # Service hatch, lamps and a tiled runway down the centre.
    for x in range(-8,9):
        for z in range(5,17):
            if name=='diner': b.set(x,0,z,cream if (x+z)%2 else 'gray_concrete')
            elif abs(x)==2 or z==8: b.set(x,0,z,trim)
        b.set(x,1,4,trim)
        b.fill(x,2,4,x,4,4,ID+window if x%4 else frame)
        b.set(x,5,4,steel)
        b.set(x,1,5,ID+f'counter[facing=south,style={x%4}]')
        if x%3==0: b.set(x,2,5,ID+'wall_monitor[facing=south]')
    for x in (-9,9):
        for z in range(6,17):
            b.set(x,1,z,trim)
            b.set(x,3,z,ID+window if z%4 else neon)
    for x in range(-5,6):
        b.set(x,1,8,ID+f'counter[facing=south,style={abs(x)%4}]')
        b.set(x,5,8,trim)
        if x%2==0:
            if x%4==0: b.set(x,4,8,'lantern[hanging=true]')
            if name=='diner': b.set(x,1,9,ID+'bar_stool[facing=north]')
        else: b.set(x,2,8,ID+f'countertop[style={x%5},facing=south]')
        b.set(x,6,8,ID+'air_duct[axis=x]')
    for side in (-1,1):
        for z in (11,15):
            x=side*6
            if name=='diner':
                for dx in (-1,0,1):
                    b.set(x+dx,1,z-1,'red_nether_brick_stairs[facing=north]')
                    b.set(x+dx,1,z+1,'red_nether_brick_stairs[facing=south]')
                b.set(x,1,z,ID+'pedestal_table[facing=south]')
                b.set(x,2,z,ID+'countertop[style=3,facing=south]')
                b.set(x,5,z,'chain')
                b.set(x,4,z,'lantern[hanging=true]')
            elif name=='canopy':
                b.fill(x-1,1,z,x+1,1,z,'moss_block')
                b.fill(x,2,z,x,3,z,'stripped_mangrove_log')
                b.fill(x-1,4,z-1,x+1,4,z+1,'azalea_leaves[persistent=true]')
                b.set(x,5,z,'flowering_azalea_leaves[persistent=true]')
                b.set(x+side,2,z,'flowering_azalea')
                b.set(x-side,2,z,'azalea')
            elif name=='relay':
                b.fill(x-1,1,z,x+1,1,z,'waxed_cut_copper')
                b.set(x,2,z,'anvil[facing=east]' if z==11 else 'grindstone[face=floor]')
                for dx in (-1,1): b.set(x+dx,2,z,ID+'equipment_case[facing=east]')
                b.fill(x+side,3,z,x+side,5,z,ID+'air_duct[axis=y]')
            elif name=='orbit':
                b.fill(x-1,1,z,x+1,1,z,'chiseled_quartz_block')
                b.set(x,2,z,'amethyst_block')
                b.set(x,3,z,'amethyst_cluster[facing=up]')
                for dx in (-1,1): b.set(x+dx,2,z,'end_rod')
            else:
                b.fill(x-1,1,z,x+1,1,z,'polished_deepslate_stairs[facing='+('west' if side<0 else 'east')+']')
                b.set(x,4,z,ID+'strip_light[facing=north]')
    # Double fascia and a raised ticket hood over the entrance.
    for x in range(-9,10):
        b.set(x,7,19,'air')
        b.set(x,6,18,frame)
        if abs(x)<=3:
            b.set(x,5,19,trim)
            b.set(x,6,19,neon)
            b.set(x,7,19,'smooth_quartz_slab')
        elif abs(x) in (8,9):
            b.fill(x,1,18,x,6,18,trim)
            b.fill(x,2,19,x,5,19,neon if abs(x)==8 else dark)
        else:
            b.set(x,1,18,'smooth_quartz_slab')
            b.set(x,4,18,'smooth_quartz_stairs[half=top,facing=north]')
    for x in (-2,2):
        b.fill(x,1,18,x,4,18,lamp)
        b.set(x,4,19,frame)
    for x in (-7,7):
        b.set(x,3,5,ID+'air_duct[axis=y]')
        b.fill(x,4,5,x,5,5,ID+'air_duct[axis=y]')
    if name=='central':
        b.fill(-5,1,8,5,5,8,'air')
        b.fill(-5,1,5,5,3,5,ID+'ice_windows')
        for x in (-4,-2,0,2,4):
            b.set(x,2,6,ID+'wall_monitor[facing=south]')
            b.set(x,1,7,ID+'equipment_case[facing=south]')
    return b

for i,args in enumerate(shops):
    if 'all' not in sys.argv and args[0]!='diner': continue
    b=shop(*args)
    show(b,quality='draft',shots={'street':eye(6,3,32,at=(0,3,15)), 'counter':eye(-3,2.65,16,at=(2,2,9))})
    if 'all' in sys.argv:
        b.save(Path(__file__).resolve().parents[1]/'src/main/resources/data/pinnacleofpower/structures/night_line'/f'{args[0]}.nbt')

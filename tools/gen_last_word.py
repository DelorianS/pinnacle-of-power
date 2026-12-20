"""Last Word. Ornate split-shroud pistol from the court of Mandalore."""
from gen_arsenal import (add_block, add_cylinder_z, save_model, write_atlas, tile_brushed_metal,
                         tile_heat_blued_metal, tile_walnut_wood, tile_cooling_vent,
                         tile_plasma_emitter, tile_brass_medallion, tile_knurled_grip)


def build():
    write_atlas('last_word', {
        0: tile_heat_blued_metal('252F43'),
        1: tile_brushed_metal('C68332', 'FFE89A', smooth=215, rivets=True),
        2: tile_brushed_metal('854032', 'FAC18F', seam=True),
        3: tile_brushed_metal('BDC5CF', 'F9FAFE', seam=True),
        4: tile_walnut_wood('682A1C', '29151E', True),
        5: tile_cooling_vent(), 6: tile_brass_medallion(), 7: tile_plasma_emitter('FFB02E'),
        8: tile_knurled_grip('1E1921'), 9: tile_brushed_metal('EDC36B', 'FFEFAC'),
    })
    parts = []
    def plate(c, y, front, rear, w, h, x=0, rot=None):
        add_block(parts, c, y, front, rear, w, h, x, rot)
    def tube(c, z0, z1, r):
        add_cylinder_z(parts, c, 10, z0, z1, r)
    # Brass knuckle bow, pitched rosewood stock and gilded heel.
    rake = dict(origin=[8, 8, 11], axis='x', angle=-22.5)
    plate(8, 1, 9.65, 12.55, 2.05, 7.55, rot=rake)
    for sign in (-1, 1):
        plate(4, 1.22, 9.76, 12.54, .34, 6.18, sign*1.14, rake)
        plate(6, 4.95, 10.4, 11.87, .16, 1.47, sign*1.33, rake)
        for i in range(3):
            plate(1, 2.1+i*.63, 9.83, 10.53, .09, .19, sign*1.32, rake)
    plate(1, .72, 9.47, 12.81, 2.78, .64, rot=rake)
    plate(0, 7.67, 5.55, 13.35, 2.82, 1.22)
    plate(1, 5.51, 5.64, 6.02, 1.12, 2.38)
    plate(9, 5.3, 5.65, 11.41, 1.14, .35)
    plate(3, 6.28, 8.47, 8.96, .51, 1.54)
    # Long, vented octagonal bore and stepped muzzle.
    tube(0, -2.8, 5.75, 1.09)
    tube(1, -2.89, -1.83, 1.30)
    tube(5, -2.96, -2.87, .92)
    tube(7, -3.02, -2.95, .53)
    for z in (-1.21, -.33, .55):
        tube(3, z, z+.34, 1.23)
    plate(5, 8.66, 1.4, 6.15, 2.71, 2.55)
    plate(1, 8.32, 1.14, 2.1, 3.06, 3.26)
    plate(9, 11.17, 1.95, 6.13, 1.35, .4)
    plate(0, 8.18, 5.49, 14.38, 3.19, 3.61)
    plate(2, 8.45, 13.67, 15.04, 2.89, 3.16)
    plate(1, 8.62, 14.96, 15.33, 2.42, 2.62)
    plate(7, 9.35, 15.26, 15.39, 1.25, 1.1)
    # Twin wings framing a recessed amber light channel and paired rear sights.
    for sign in (-1, 1):
        x = sign*1.70
        plate(2, 8.34, 5.33, 13.56, .35, 3.12, x)
        plate(1, 8.18, 4.81, 12.72, .34, .5, x)
        plate(9, 11.21, 4.85, 13.78, .39, .52, x)
        plate(5, 9.33, 6.2, 12.64, .17, 1.35, sign*1.91)
        plate(7, 9.8, 6.37, 12.44, .12, .41, sign*2.02)
        for i in range(3):
            plate(1, 8.55, 6.82+i*.82, 7.18+i*.82, .35, 2.85, sign*1.94)
        plate(6, 8.75, 10.22, 12.68, .41, 2.44, sign*1.96)
        plate(1, 11.7, 11.12, 14.1, .66, 1.03, sign*.83)
        plate(7, 12.19, 14.06, 14.19, .36, .34, sign*.83)
        for z in (2.43, 3.66):
            plate(7, 9.33, z, z+.64, .15, 1.23, sign*1.38)
    plate(3, 11.56, 1.25, 2.42, .42, .86)
    def transform(r, t, scale):
        return dict(rotation=r, translation=t, scale=[scale]*3)
    displays = dict(gui=transform([16, 66, -18], [-.6, .37, 0], .83),
                    ground=transform([0, 0, 0], [0, 3, 0], .35),
                    fixed=transform([0, 90, 0], [0, 0, 0], .6))
    for arm in ('righthand', 'lefthand'):
        displays['firstperson_'+arm] = transform([0, 0, 0], [0, -.81, .27], .56)
        displays['thirdperson_'+arm] = transform([0, 0, 0], [0, -.4, -.7], .60)
    save_model('last_word', parts, displays)


if __name__ == '__main__':
    build()

"""Generate the Delta-7B with its booster and the Umbaran's paired loop wings."""
from math import cos, pi, radians, sin, tan

from fighterkit import (
    AMBER, BLACK, BLUE, BRONZE, CHARCOAL, CHROME, CONSOLE, COPPER, CYAN, GLASS,
    GOLD, GREEN, GUN, ICE, INK, JET, LIME, NAVY, PLUM, RED, RUBBER, SCREEN,
    SEAT, SILVER, VENT, WHITE, YELLOW, box, save,
)

SIDES = (-1, 1)


def drum(tile, x, y, z, r, depth, group=None):
    """An octagonal section, with bevels along its four corners."""
    for i, a in enumerate((0, 45, -45, 0)):
        w, h = 2*r, 2*r*tan(pi/8)
        if i == 3:
            w, h = h, w
        # Small offsets on end faces keep the overlapping facets from flickering.
        box(tile, x, y, z, w, h, depth + i*.003, a, 'z', group)


def bucket(y, z):
    box(CHARCOAL, 0, y-.94, z, .78, .21, .76, group=4)
    box(SEAT, 0, y-.48, z-.41, .82, 1.06, .17, 22.5, group=4)
    box(SEAT, 0, y+.11, z-.62, .53, .30, .22, group=4)
    for s in SIDES:
        box(RUBBER, s*.42, y-.77, z-.10, .11, .29, .65, group=4)


def booster():
    # The docking ring uses a regular hexadecagon. Each strip follows the same
    # inside and outside radii. The cabin is aft of the crossbeam, clear of it.
    for i in range(16):
        angle = i*22.5
        a = radians(angle)
        def panel(mat, radius, h, z, d, fraction=1, group=None):
            length = 2*(radius+h/2)*tan(pi/16)*fraction
            rotation = (angle + 45) % 90 - 45
            w, h = (length, h) if (angle-rotation) % 180 == 0 else (h, length)
            box(mat, -radius*sin(a), 4.68+radius*cos(a), z, w, h, d, rotation, 'z', group)

        panel(GUN, 4.45, .38, -.30, .92 + (i%2)*.01)
        panel(GOLD if i in (1, 2, 6, 10, 14, 15) else SILVER, 4.45, .45, .136, .13 + (i%2)*.01, .97)
        panel(YELLOW if i in (0, 4, 8, 12) else CHARCOAL, 4.45, .46, -.344, .733 + (i%2)*.01, .955)
        panel(GOLD, 4.288, .12, -.756, .16 + (i%2)*.01)
        # The aft rim fills from the crown as the hyperdrive charges. The
        # two segments under the pods run across the outer engine cowls.
        if i in (4, 12):
            panel(INK, 5.602, .208, -1.747, .075, .334)
            panel(ICE, 5.602, .111, -1.795, .048, .258, group=10+i)
        else:
            panel(INK, 4.49, .247, -.751, .112, .875)
            panel(ICE, 4.49, .142, -.817, .053, .762, group=10+i)
        if i % 4 == 0:
            panel(INK, 4.43, .32, .20, .12, .52)
            panel(ICE, 4.43, .071, .27, .05, .3)

    for s in SIDES:
        x = s*4.82
        # A rigid clamp and its black coupler mate the wing to the drive.
        box(GUN, s*3.02, 4.44, -.37, 2.65, .26, 1.24)
        box(CHROME, s*3.04, 4.605, -.36, 2.56, .09, .98)
        box(YELLOW, s*3.26, 4.671, -.36, 2.18, .108, .75)
        box(INK, s*2.35, 4.619, -.36, .32, .32, 1.02)
        box(GOLD, s*2.82, 4.684, -.36, .15, .192, .78)
        box(GUN, s*4.21, 4.68, -.31, 1.05, 1.23, 1.87)
        # Vented yellow nacelles with machined intakes and ion exhausts.
        for tile,z,r,depth in (
            (YELLOW, .18, .965, 2.28), (CHARCOAL, .56, .983, .17),
            (GUN, 1.06, 1.00, .45), (GOLD, 1.38, 1.02, .22),
            (CHROME, 1.55, .99, .15), (INK, 1.625, .84, .135),
            (BLACK, 1.70, .68, .08), (GUN, -.93, 1.025, .29),
            (GOLD, -1.21, .975, .27), (CHARCOAL, -1.49, .955, .35),
            (CHROME, -1.69, .935, .10), (INK, -1.746, .816, .09),
            (JET, -1.802, .712, .064), (ICE, -1.834, .413, .032),
        ):
            drum(tile, x, 4.68, z, r, depth)
        for dy in (-.32, 0, .32):
            box(GUN, x, 4.68+dy, 1.74, 1.16 if dy else 1.32, .048, .05)
        box(VENT, x, 5.645, -.15, .62, .075, 1.02)
        box(CHARCOAL, x+s*.957, 4.68, -.18, .09, .53, 1.24)
        box(AMBER, x+s*1.003, 4.68, -.18, .046, .09, .67)


def delta():
    booster()
    # Swept leading edges cover the stepped sides of the triangular body.
    slope = tan(pi/8)
    for i in range(14):
        z = 3.84 - i*.535
        w = 2*(4.28-z)*slope
        box(GUN, 0, 4.295, z, w, .169+.001*i, .56)
        box(YELLOW, 0, 4.43, z, w+.04, .168+.001*i, .57)
    box(GUN, 0, 4.12, -.74, 1.57, .34, 5.12)
    box(GOLD, 0, 4.399, 4.014, .163, .226, .409)
    box(SILVER, 0, 4.49, 1.46, .46, .16, 4.67)
    box(CHARCOAL, 0, 4.58, 1.35, .19, .087, 4.74)
    for s in SIDES:
        def rail(tile, z, inset, y, w, h, length):
            box(tile, s*((4.28-z)*slope-inset), y, z, w, h, length, -22.5*s, 'y')

        rail(GOLD, .265, .01, 4.37, .288, .265, 7.81)
        rail(YELLOW, .149, .115, 4.491, .23, .18, 7.503)
        rail(CHARCOAL, -.37, .405, 4.53, .41, .108, 6.38)
        rail(SILVER, -.46, .374, 4.596, .081, .04, 5.8)
        rail(YELLOW, -.91, .842, 4.56, .53, .117, 4.97)
        rail(GUN, -2.56, 1.38, 4.49, .78, .39, 1.75)
        for z in (-1.92, -2.19, -2.46):
            rail(GOLD, z, .41, 4.596, .36, .055, .13)
        box(GUN, s*.796, 4.642, -.865, .176, .177, 2.49)
        box(INK, s*.796, 4.663, .588, .124, .139, 1.44)
        box(SILVER, s*.796, 4.663, 1.214, .166, .151, .257)
        box(BLACK, s*.796, 4.663, 1.397, .111, .111, .167)
        box(AMBER, s*.796, 4.663, 1.492, .079, .079, .041)
        for tile,z,r,d in (
            (GUN,-2.61,.494,1.27), (YELLOW,-2.76,.511,.56),
            (SILVER,-3.291,.456,.24), (INK,-3.45,.405,.20),
            (JET,-3.567,.327,.072), (ICE,-3.611,.185,.032),
        ):
            drum(tile, s*1.33, 4.51, z, r, d)
    # Raked yellow dorsal fin with stripe and a rear beacon.
    box(GUN, 0, 4.82, -3.05, .97, .70, 1.01)
    box(YELLOW, 0, 5.16, -3.483, .21, 1.52, 1.09, -22.5)
    box(CHARCOAL, 0, 5.575, -3.655, .235, .225, 1.11, -22.5)
    box(GOLD, 0, 5.819, -3.756, .242, .152, 1.11, -22.5)
    box(RED, 0, 5.55, -4.225, .109, .118, .104)
    # Astromech droid and optical sensor, tucked below line of sight.
    box(INK, 0, 4.608, .66, .539, .20, .589)
    box(WHITE, 0, 4.733, .66, .49, .17, .49)
    box(BLUE, 0, 4.854, .66, .467, .105, .47)
    box(SILVER, 0, 4.921, .66, .338, .098, .337)
    box(INK, .083, 4.855, .907, .144, .145, .084)
    box(RED, .083, 4.855, .954, .049, .049, .022)
    # Framed, faceted canopy. All dark glazing clears from the pilot's view.
    box(CHARCOAL, 0, 4.608, -1.656, 1.5, .28, 2.905)
    box(GLASS, 0, 5.079, -1.779, 1.39, .92, 1.491)
    box(GLASS, 0, 5.378, -1.792, .996, .72, 1.373)
    box(GLASS, 0, 5.087, -.921, 1.27, 1.49, .629, -45)
    box(GLASS, 0, 5.091, -2.578, 1.19, 1.33, .589, 45)
    for s in SIDES:
        box(GUN, s*.65, 5.094, -2.361, .095, 1.08, .111, 22.5)
        box(GUN, s*.703, 4.763, -1.639, .091, .113, 2.29)
        box(GUN, s*.421, 4.798, -.965, .375, .289, .36, -22.5)
        box(CONSOLE, s*.421, 4.91, -.992, .352, .113, .324, -22.5)
    box(GUN, 0, 5.636, -2.541, 1.05, .195, .583, -22.5)
    box(INK, 0, 4.781, -.909, .61, .202, .379)
    box(SCREEN, 0, 4.896, -.957, .523, .071, .308, -22.5)
    bucket(5.23, -1.64)
    save('delta_7b')


def loops(s):
    # Each bend sweeps farther aft, then returns forward along the narrow
    # lower boom. Use local coordinates for raised armour and running lights.
    def band(x, y, angle, tile, offset, normal, z, length, h, depth):
        a = radians(angle)
        x += offset*cos(a) - normal*sin(a)
        y += offset*sin(a) + normal*cos(a)
        rotation = (angle + 45) % 90 - 45
        w, h = (length, h) if (angle-rotation) % 180 == 0 else (h, length)
        box(tile, s*x, y, z, w, h, depth, s*rotation, 'z')

    def upper(*args):
        band(.65, 6.45, -22.5, *args)

    upper(PLUM,  .92,  .00,  .44, 2.22, 1.01, 3.08)
    upper(BRONZE, .93, .03, 1.92, 1.98, .76, .34)
    upper(BRONZE, .94, .00, -.48, 2.43, .98, 2.15)
    upper(COPPER, .99, .48, .22, 1.52, .073, 1.57)
    upper(PLUM, 2.54,  .04, -.36, 1.82, .767, 3.04)
    upper(BRONZE, 2.59, .079, 1.081, 1.67, .58, .204)
    upper(PLUM, 3.67,  .02, -.91, 1.66, .594, 2.13)
    upper(BRONZE, 3.66, .05, .113, 1.61, .43, .19)
    upper(COPPER, 3.89, .312, -.37, .54, .056, .96)
    upper(INK, 1.12, .10, 2.11, .44, .26, .123)
    upper(GREEN, 1.12, .10, 2.183, .21, .155, .071)
    upper(BRONZE, 2.44, .08, -1.866, 1.89, .578, .114)
    upper(VENT, 2.45, .08, -1.924, 1.089, .341, .073)
    upper(GREEN, 2.53, .08, -1.97, .51, .051, .046)
    # Angled elbow at the outboard bend.
    band(4.56, 4.84, -45, PLUM,  .94, .01, -1.32, 2.33, .65, 1.73)
    band(4.56, 4.84, -45, BRONZE, .93, .05, -.501, 2.20, .47, .17)
    band(4.56, 4.84, -45, COPPER, 1.06, .32, -1.05, 1.37, .079, .95)

    def outer(*args):
        band(4.57, .42, 67.5, *args)

    outer(PLUM, 1.05, 0, -.74, 2.21, .775, 1.65)
    outer(PLUM, 2.51, 0, -1.36, 2.16, .84, 2.06)
    outer(BRONZE, .99, 0, .082, 1.94, .61, .184)
    outer(BRONZE, 2.51, 0, -.32, 2.18, .66, .18)
    outer(BRONZE, 2.25, -.406, -1.31, 2.11, .104, 1.85)
    outer(GOLD, 2.59, -.456, -1.31, .85, .073, .87)
    outer(GOLD, 2.59, -.461, -1.31, .62, .08, 1.12)
    outer(BRONZE, 2.59, -.508, -1.31, .37, .06, .42)
    for d in (1.44, 1.83):
        outer(GOLD, d, -.451, -1.31, .193, .088, 1.44)
    outer(GOLD, 1.71, .01, .146, .22, .71, .073)
    outer(GOLD, 1.34, .01, .146, .14, .71, .073)
    outer(BRONZE, 2.49, -.02, -2.398, 1.86, .568, .11)
    outer(GOLD, 2.78, -.02, -2.457, .285, .473, .052)
    outer(GOLD, 2.39, -.02, -2.463, .161, .477, .053)
    # Landing toe and its navigation light.
    box(PLUM, s*4.49, .336, -.569, .837, .654, 1.584)
    box(CHARCOAL, s*4.482, .085, -.56, .74, .17, 1.49)
    box(INK, s*4.49, .35, .236, .396, .33, .105)
    box(GREEN, s*4.49, .35, .301, .221, .18, .067)

    def lower(*args):
        band(.652, 4.23, -45, *args)

    lower(PLUM, .65, .02, .25, 1.96, .878, 2.64)
    lower(BRONZE, .75, -.05, 1.517, 1.84, .662, .24)
    lower(PLUM, 2.15, .01, .13, 1.98, .53, 1.96)
    lower(BRONZE, 2.14, .01, 1.072, 1.93, .33, .18)
    lower(PLUM, 3.91, .01, -.136, 2.92, .476, 1.214)
    lower(BRONZE, 3.87, -.04, .447, 2.86, .29, .21)
    lower(COPPER, 4.59, .22, -.17, .88, .096, .769)
    lower(CHARCOAL, 3.02, 0, .079, 1.17, .677, 1.653)
    # The deep blue missile pods straddle each descending rib.
    x = s*2.84
    box(NAVY, x, 2.09, .248, 1.34, .49, 1.853)
    box(NAVY, x, 2.09, .139, 1.82, .295, 1.451)
    box(BLUE, x, 2.329, .177, .87, .173, 1.599)
    box(PLUM, x, 2.111, -.781, .944, .424, .529)
    box(INK, x, 2.09, 1.197, .96, .393, .159)
    for dx in (-.268, .268):
        box(GUN, x+dx, 2.09, 1.299, .195, .215, .179)
        box(GREEN, x+dx, 2.09, 1.394, .13, .13, .043)

    # The pair of dorsal fins flare upward and aft from the engine cowls.
    def fin(*args):
        band(.42, 6.879, 45, *args)

    fin(PLUM, .663, .08, -.746, 1.647, .616, 2.93)
    fin(BRONZE, .608, .057, .666, 1.683, .408, .255)
    fin(PLUM, 1.542, .012, -1.643, 1.47, .507, 3.447)
    fin(BRONZE, 1.511, .003, .059, 1.419, .35, .163)
    fin(PLUM, 2.447, .002, -2.859, 1.39, .462, 2.92)
    fin(BRONZE, 2.558, .014, -1.469, 1.14, .328, .258)
    fin(GOLD, 2.908, .021, -2.907, .439, .514, 2.747)
    fin(PLUM, 3.112, .018, -3.362, .228, .569, 1.949)
    fin(COPPER, 2.61, .01, -4.282, .911, .347, .134)
    fin(GREEN, 2.71, .02, -4.365, .319, .134, .051)
    fin(GREEN, .619, -.083, .808, .223, .108, .074)


def umbaran():
    # Spinal fairing and belly fork frame the high-mounted eye.
    box(PLUM, 0, 5.88, -.083, 2.36, 1.97, 3.88)
    box(BRONZE, 0, 6.466, -.261, 2.03, 1.229, 3.88)
    box(PLUM, 0, 6.548, -.277, 1.18, 1.594, 3.52)
    box(COPPER, 0, 7.348, -.359, .401, .078, 2.881)
    box(PLUM, 0, 5.08, .46, 1.839, 1.74, 2.88)
    box(BRONZE, 0, 4.457, .384, 1.486, 1.49, 2.56, -22.5)
    box(PLUM, 0, 4.77, -.814, 1.123, .81, 2.18, 22.5)
    box(VENT, 0, 5.34, -2.033, 1.69, .641, .14)
    box(INK, 0, 5.34, -2.14, 1.14, .201, .085)
    box(GREEN, 0, 5.34, -2.19, .837, .095, .053)
    for s in SIDES:
        loops(s)
        for tile,z,r,d in (
            (PLUM,-1.965,.582,.72), (COPPER,-2.304,.542,.197),
            (CHARCOAL,-2.434,.509,.244), (INK,-2.559,.43,.103),
            (JET,-2.618,.37,.053), (GREEN,-2.661,.241,.046),
        ):
            drum(tile, s*.6, 6.38, z, r, d)

    # Globe glazing is removable as a unit. The hand displays underneath are
    # mounted on nodes of the curved cradle, either side of the centre line.
    drum(PLUM, 0, 6.30, 1.793, 1.235, .614, group=1)
    drum(COPPER, 0, 6.30, 2.021, 1.193, .272, group=1)
    drum(CYAN, 0, 6.30, 2.514, 1.118, .901)
    drum(CYAN, 0, 6.30, 3.104, .96, .446)
    box(CYAN, 0, 6.30, 3.204, 1.43, 1.403, .61)
    box(PLUM, 0, 6.093, 3.524, 1.456, .072, .082, group=1)
    box(INK, 0, 5.826, 3.534, .093, .52, .088, group=1)
    box(PLUM, 0, 5.314, 2.36, 1.554, .627, 1.75)
    box(INK, 0, 5.662, 2.79, 1.468, .327, .805)
    box(INK, 0, 5.89, 3.069, .596, .22, .333, -22.5)
    box(SCREEN, 0, 5.988, 3.026, .512, .062, .302, -22.5)
    bucket(6.30, 2.40)
    for s in SIDES:
        box(CHARCOAL, s*.52, 5.761, 2.987, .411, .346, .322, -22.5)
        box(INK, s*.52, 5.923, 2.943, .371, .112, .303, -22.5)
        # Each raised touch pad has a different set of lit bars.
        for i, length in enumerate((.12, .21, .16, .26)):
            index = i if s == 1 else 3-i
            h = 5.939 + index*.025
            z = 2.828 + index*.061
            box(GREEN if i < 3 else ICE, s*(.352+length/2), h, z, length, .027, .04, -22.5)
        box(GREEN, s*.289, 5.976, 3.012, .028, .079, .283, -22.5)
        box(INK, s*.649, 5.581, 3.228, .194, .251, .455, 45)
        box(INK, s*.541, 5.862, 3.547, .081, .503, .087, -22.5*s, 'z', group=1)
        box(PLUM, s*.812, 6.093, 3.323, .372, .082, .099, 45*s, 'y', group=1)
    # Underslung twin emitters and a ring of sensors below the bubble.
    box(CHARCOAL, 0, 5.236, 3.421, 1.091, .41, .656)
    for s in SIDES:
        box(BRONZE, s*.288, 5.23, 3.76, .455, .408, .647)
        box(GUN, s*.288, 5.23, 4.073, .39, .355, .198)
        box(INK, s*.288, 5.23, 4.21, .341, .287, .158)
        box(LIME, s*.288, 5.23, 4.302, .185, .157, .052)
    save('umbaran_starfighter')


if __name__ == '__main__':
    delta()
    umbaran()

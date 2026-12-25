"""Generate the Y-wing bomber and N-1 interceptor. Coordinates are in flight-space metres."""

from math import sqrt

from fighterkit import (AMBER, BLACK, BLUE, CHARCOAL, CHROME, CONSOLE, COPPER,
                        GLASS, GOLD, GUN, ICE, INK, JET, RED, RUBBER, SCREEN,
                        SEAT, SILVER, VENT, WHITE, YELLOW, box, save)

SIDES = (-1, 1)


def cylinder(tile, x, y, z, diameter, length):
    """Four interlocking strips make a regular octagonal cylinder along Z."""
    edge = diameter * (sqrt(2) - 1)
    # Slightly stagger the four overlapping end faces.
    box(tile, x, y, z, edge, diameter, length)
    box(tile, x, y, z, diameter, edge, length + .003)
    for s in SIDES:
        box(tile, x, y, z, edge, diameter, length + .009 + .003*s, s*45, 'z')


def cockpit(z, trim):
    """Pilot eye at (0, 1.85, z). The dark exterior glazing and seat disappear from inside."""
    box(SEAT, 0, 1.75, z-.37, .61, .81, .16, 0, 'x', 4)
    box(RUBBER, 0, 1.99, z-.35, .41, .26, .18, 0, 'x', 4)
    box(INK, 0, 1.36, z, 1.01, .075, 1.56)
    box(CHARCOAL, 0, 1.405, z+.81, .94, .35, .29, 22.5)
    box(INK, 0, 1.469, z+.622, .91, .26, .08, 22.5)
    box(SCREEN, 0, 1.491, z+.584, .325, .215, .045, 22.5)
    for s in SIDES:
        box(CONSOLE, s*.32, 1.493, z+.582, .241, .207, .043, 22.5)
        box(trim, s*.525, 1.47, z+.02, .13, .21, 1.62)
        box(INK, s*.44, 1.422, z+.01, .119, .12, 1.37)
        box(CONSOLE, s*.427, 1.49, z+.19, .122, .047, .56)
        box(GUN, s*.26, 1.36, z+.33, .068, .24, .071, 22.5)
        box(RUBBER, s*.26, 1.425, z+.36, .09, .17, .085, 22.5)
        box(AMBER if s < 0 else ICE, s*.26, 1.529, z+.40, .054, .068, .053, 22.5)


def socket(z, y, trim):
    """Astromech dome with a sensor port and flight-ready beacon."""
    box(GUN, 0, y, z, .64, .17, .63)
    box(WHITE, 0, y+.105, z, .48, .153, .482)
    box(trim, 0, y+.194, z, .479, .062, .48)
    box(SILVER, 0, y+.279, z, .445, .129, .442)
    box(trim, 0, y+.362, z, .295, .068, .303)
    box(INK, .037, y+.286, z+.224, .158, .123, .062)
    box(ICE, .056, y+.285, z+.258, .055, .052, .012)
    box(AMBER, -.12, y+.278, z-.226, .067, .047, .022)


def gear(x, z, height):
    box(RUBBER, x, .055, z, .34, .11, .69, group=9)
    box(GUN, x, .134, z, .26, .11, .49, group=9)
    box(CHROME, x, (height+.1)/2, z, .119, height-.1, .129, group=9)
    box(CHARCOAL, x, height*.78, z, .185, height*.53, .243, group=9)


def y_wing():
    # The armoured forward module is detachable from the exposed service spine.
    box(GUN, 0, .862, 4.098, 1.49, .57, 3.54)
    box(WHITE, 0, 1.07, 4.087, 1.903, .49, 3.83)
    box(WHITE, 0, 1.281, 4.03, 1.727, .207, 3.75)
    box(CHARCOAL, 0, .751, 4.52, 1.901, .219, 2.671)
    box(SILVER, 0, .698, 5.07, 1.68, .21, 1.758)
    box(GUN, 0, 1.046, 5.98, 1.621, .573, .172)
    box(WHITE, 0, 1.237, 5.972, 1.615, .223, .264)
    box(GOLD, 0, 1.374, 5.451, .597, .07, 1.228)
    box(YELLOW, 0, 1.287, 6.063, .59, .226, .146)
    box(INK, 0, 1.03, 6.077, .356, .181, .04)
    gear(0, 5.01, .66)
    for s in SIDES:
        box(WHITE, s*.982, 1.122, 3.617, .399, .388, 2.912)
        box(SILVER, s*1.024, .945, 3.81, .304, .33, 2.582)
        box(WHITE, s*1.101, 1.209, 3.761, .22, .184, 2.521, -s*45, 'z')
        box(WHITE, s*1.013, 1.078, 5.239, .27, .503, .995, -s*22.5, 'y')
        box(SILVER, s*.897, 1.384, 3.405, .278, .037, 1.292)
        box(VENT, s*.905, 1.407, 3.306, .183, .035, .748)
        box(GOLD, s*.606, 1.395, 4.02, .175, .076, 1.601)
        box(YELLOW, s*.419, 1.408, 5.218, .177, .077, .996, -s*22.5, 'y')
        box(INK, s*1.188, 1.073, 3.539, .061, .12, .745)
        box(AMBER, s*1.22, 1.073, 3.8, .021, .067, .136)
        # Chin-mounted twin laser cannons with ribbed breeches and inset muzzles.
        x = s*.425
        box(INK, x, .924, 6.086, .326, .308, .305)
        box(SILVER, x, .924, 6.214, .231, .238, .331)
        box(CHARCOAL, x, .924, 6.831, .094, .094, 1.314)
        for z in (6.4, 6.51, 7.405):
            box(GUN, x, .924, z, .145, .145, .077)
        box(RUBBER, x, .924, 7.513, .138, .138, .174)
        box(RED, x, .924, 7.597, .071, .069, .015)

    cockpit(4.05, WHITE)
    box(GLASS, 0, 1.831, 4.022, .971, .643, 1.12)
    box(GLASS, 0, 1.815, 4.6, .955, .816, .253, -45)
    box(WHITE, 0, 1.801, 3.421, 1.078, .784, .374, 22.5)
    box(WHITE, 0, 2.161, 3.933, 1.023, .119, 1.064)
    for s in SIDES:
        box(SILVER, s*.493, 1.835, 4.607, .081, .863, .135, -45)
        box(WHITE, s*.499, 1.826, 3.613, .099, .704, .11)
    # Low-profile swivel turret above the canopy.
    box(GUN, 0, 2.239, 3.841, .58, .113, .535)
    box(SILVER, 0, 2.35, 3.844, .446, .212, .443)
    for s in SIDES:
        box(GUN, s*.137, 2.426, 4.108, .11, .116, .856)
        box(CHARCOAL, s*.137, 2.433, 4.841, .059, .071, .728)
    socket(2.698, 1.401, BLUE)

    # Salvaged plating, pressure vessels and external coolant runs on the open chassis.
    box(CHARCOAL, 0, 1.178, -.726, 1.369, .84, 6.201)
    box(GUN, 0, 1.11, -1.591, 2.075, .89, 4.515)
    box(SILVER, 0, .76, -1.362, 1.865, .32, 4.501)
    box(VENT, 0, 1.585, -1.518, 1.929, .135, 3.984)
    box(INK, 0, 1.046, -3.885, 1.553, .472, .166)
    box(VENT, 0, 1.062, -3.984, .825, .274, .058)
    box(SILVER, 0, 1.682, -1.511, .474, .187, 4.324)
    box(CHARCOAL, 0, 1.582, .956, .79, .18, 1.27)
    box(VENT, 0, 1.667, 1.213, .493, .1, .64)
    for s in SIDES:
        box(COPPER, s*.285, 1.748, -1.128, .125, .109, 4.601)
        box(WHITE, s*.501, 1.607, 1.423, .257, .262, 1.543)
        box(GUN, s*.727, 1.085, 1.304, .194, .34, 1.856)
        box(COPPER, s*.829, 1.161, 1.355, .097, .086, 1.969)
        for i, z in enumerate((-.023, -1.238, -2.469, -3.432)):
            box(SILVER if i % 2 else GUN, s*.719, 1.702, z, .442, .18, .639)
            box(WHITE if i % 2 else GUN, s*.771, 1.806, z, .192, .074, .487)
            box(GUN, s*.247, 1.784, z, .206, .128, .112)
        box(RED, s*.631, 1.142, -3.978, .167, .066, .079)
        box(GUN, s*1.613, 1.178, -1.309, 2.19, .514, 3.117)
        box(SILVER, s*1.763, 1.457, -1.397, 1.982, .204, 2.793)
        box(WHITE, s*1.899, 1.592, -1.395, 1.688, .079, 1.812)
        box(GOLD, s*2.391, 1.641, -1.394, .227, .042, 1.764)
        box(CHARCOAL, s*1.877, 1.542, -.197, 1.788, .172, .284)
        box(COPPER, s*1.815, 1.589, -2.671, 1.921, .133, .115)
        gear(s*1.571, -1.347, .947)
        y_engine(s)
    save('y_wing')


def y_engine(s):
    x, y = s*3.38, 1.37
    cylinder(GUN, x, y, -1.098, 1.467, 4.33)
    cylinder(WHITE, x, y, 1.228, 1.69, 1.51)
    cylinder(SILVER, x, y, 2.022, 1.407, .366)
    cylinder(WHITE, x, y, 2.278, .971, .253)
    cylinder(WHITE, x, y, 2.406, .525, .113)
    cylinder(GOLD, x, y, .726, 1.73, .341)
    cylinder(BLACK, x, y, .367, 1.56, .226)
    cylinder(SILVER, x, y, -1.723, 1.588, .284)
    cylinder(CHARCOAL, x, y, -2.871, 1.614, .836)
    cylinder(SILVER, x, y, -3.124, 1.642, .193)
    cylinder(BLACK, x, y, -3.311, 1.173, .154)
    cylinder(JET, x, y, -3.4, .972, .054)
    cylinder(ICE, x, y, -3.432, .589, .037)

    # The far ring is hollow. Four trusses bridge the gap back to the main nacelle.
    r = .779
    for k in SIDES:
        box(SILVER, x+k*r, y, -3.557, .101, .121, 7.789)
        box(SILVER, x, y+k*r, -3.554, .125, .096, 7.786)
        box(COPPER, x+k*.309, y+.673, -1.349, .094, .096, 3.423)
        box(GUN, x+k*r, y, -7.406, .129, .692, .392)
        box(GUN, x, y+k*r, -7.406, .692, .129, .392)
        for j in SIDES:
            box(SILVER, x+k*r/sqrt(2), y+j*r/sqrt(2), -7.406, .691, .12, .374, -j*k*45, 'z')
    box(AMBER, x+s*.847, y, -7.391, .053, .165, .204)
    box(GUN, x, y+.852, 1.143, .509, .092, .432)
    box(VENT, x, y+.906, 1.147, .326, .057, .284)


def n1_engine(s):
    x, y = s*4.45, 1.28
    # The polished intake tapers upward from the lance to a pair of collar bands.
    cylinder(SILVER, x, y, 3.126, 1.249, 2.347)
    cylinder(CHROME, x, y, 4.597, 1.017, .681)
    cylinder(SILVER, x, y, 5.171, .782, .505)
    cylinder(CHROME, x, y, 5.588, .508, .363)
    cylinder(INK, x, y, 5.768, .371, .109)
    box(AMBER, x, y, 5.839, .157, .157, .09)
    cylinder(INK, x, y, 2.13, 1.287, .142)
    cylinder(YELLOW, x, y, 1.294, 1.229, 1.528)
    cylinder(GOLD, x, y, .427, 1.052, .326)
    cylinder(GUN, x, y, .118, .917, .363)
    cylinder(INK, x, y, -.161, .791, .307)
    cylinder(JET, x, y, -.329, .683, .063)
    cylinder(ICE, x, y, -.37, .475, .046)
    cylinder(GUN, x, y, -.561, .249, .391)
    box(CHROME, x, y, -1.217, .129, .132, 1.161)
    box(SILVER, x, y, -2.087, .071, .074, .829)
    box(GOLD, x, 1.908, 2.892, .172, .062, 1.27)
    box(VENT, x, 1.891, 1.512, .324, .064, .628)
    box(GUN, x+s*.609, y, 2.421, .06, .265, .238)
    box(AMBER, x+s*.64, y, 2.421, .037, .125, .141)


def n1_starfighter():
    # Chromium skin under an unbroken yellow dorsal fairing.
    box(SILVER, 0, .778, 1.249, 1.201, .631, 5.277)
    box(CHROME, 0, .93, 3.982, .96, .457, 2.041)
    box(SILVER, 0, 1.047, 4.697, .669, .379, 1.408)
    box(CHROME, 0, 1.084, 5.361, .495, .317, .835)
    box(YELLOW, 0, 1.157, 1.023, 1.471, .433, 5.376)
    box(GOLD, 0, 1.195, 3.878, 1.063, .287, 1.167)
    box(CHROME, 0, 1.261, 4.965, .963, .28, 1.501)
    box(SILVER, 0, 1.302, 5.844, .549, .219, .437)
    box(GUN, 0, 1.274, 6.05, .214, .103, .069)
    box(ICE, 0, 1.271, 6.081, .131, .049, .029)
    box(YELLOW, 0, 1.41, 2.498, 1.005, .145, 1.997)
    box(GOLD, 0, 1.405, 3.593, .682, .116, .682)
    box(YELLOW, 0, 1.413, 4.046, .393, .071, .471)
    box(GOLD, 0, 1.477, 2.438, .155, .046, 1.83)
    gear(0, 3.331, .686)

    # Clipped, swept leading edges, bright tips and recessed paired cannons.
    for s in SIDES:
        a = s*22.5
        box(CHROME, s*.673, .871, 1.213, .43, .552, 4.867, -s*45, 'z')
        box(YELLOW, s*.766, 1.166, 1.234, .376, .371, 4.702, -s*22.5, 'z')
        box(GOLD, s*.921, 1.029, 1.137, .129, .114, 4.231)
        box(VENT, s*.979, 1.089, .031, .044, .15, 1.07)
        box(YELLOW, s*.711, 1.273, 3.273, .337, .188, 1.016, -a, 'y')
        box(SILVER, s*2.422, 1.071, 3.152, 4.455, .253, 1.731, a, 'y')
        box(CHROME, s*2.505, 1.205, 3.482, 4.734, .216, 1.383, a, 'y')
        box(SILVER, s*2.699, 1.157, 4.147, 4.616, .163, .551, a, 'y')
        box(CHROME, s*2.761, 1.168, 4.411, 4.399, .071, .308, a, 'y')
        box(YELLOW, s*2.334, 1.166, 2.63, 4.456, .213, .582, a, 'y')
        box(GOLD, s*2.146, 1.135, 2.206, 4.313, .147, .374, a, 'y')
        box(GUN, s*2.283, 1.044, 2.029, 2.303, .122, .32, a, 'y')
        box(GOLD, s*1.115, 1.314, 3.332, .698, .039, 1.479, a, 'y')
        box(YELLOW, s*1.786, 1.319, 3.468, .103, .025, .977, a, 'y')
        box(CHROME, s*3.897, 1.249, 2.998, .359, .28, 2.35)
        box(INK, s*1.286, 1.093, 5.02, .325, .198, .372)
        box(GUN, s*1.286, 1.089, 5.264, .147, .131, .459)
        box(ICE, s*1.286, 1.089, 5.495, .099, .083, .058)
        gear(s*.651, -.829, .951)
        n1_engine(s)

    cockpit(.6, YELLOW)
    box(GLASS, 0, 1.788, .613, 1.036, .645, 1.074)
    box(GLASS, 0, 1.791, 1.191, 1.013, .779, .321, -45)
    box(GLASS, 0, 1.786, .042, 1.009, .762, .279, 45)
    box(GLASS, 0, 2.096, .588, .766, .129, .885)
    box(GOLD, 0, 2.091, .321, 1.028, .12, .074)
    for s in SIDES:
        box(GOLD, s*.509, 1.81, .32, .064, .632, .079)
        box(YELLOW, s*.51, 1.732, .018, .069, .722, .098, 45)
        box(YELLOW, s*.514, 1.773, 1.199, .067, .775, .095, -45)
    # Raised turtledeck, socket and the long needle tail.
    box(GOLD, 0, 1.542, -.596, .98, .477, 1.057)
    box(YELLOW, 0, 1.469, -1.352, 1.213, .33, 1.375)
    box(YELLOW, 0, 1.158, -1.98, 1.136, .615, 1.222)
    socket(-.758, 1.791, BLUE)
    for s in SIDES:
        box(YELLOW, s*.635, 1.222, -1.57, .321, .558, 1.734, s*22.5, 'y')
        box(GOLD, s*.392, 1.579, -1.552, .175, .188, 1.183, s*22.5, 'y')
    box(GOLD, 0, 1.254, -2.516, .854, .535, 1.103)
    box(YELLOW, 0, 1.324, -3.184, .625, .416, 1.493)
    box(GOLD, 0, 1.357, -3.977, .453, .292, 1.144)
    box(YELLOW, 0, 1.374, -4.797, .251, .203, 1.495)
    box(CHROME, 0, 1.386, -5.833, .133, .123, 1.227)
    box(SILVER, 0, 1.395, -6.442, .059, .067, .697)
    save('n1_starfighter')


if __name__ == '__main__':
    y_wing()
    n1_starfighter()

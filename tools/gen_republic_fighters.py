"""Republic fighters. All positions are in blocks, +Z toward the nose."""
from math import cos, radians, sin, tan

from fighterkit import (AMBER, BLACK, CHROME, CONSOLE, GLASS, GUN, ICE, INK, PINK,
                        RED, RUBBER, SCREEN, SEAT, SILVER, VENT, WHITE, WINE, box, save)

SIDES = (-1, 1)
SWEEP = radians(22.5)


def drum(tile, x, y, z, diameter, length):
    """Octagonal tube along Z. Stagger the end faces to keep the caps unambiguous."""
    box(tile, x, y, z, diameter, .414 * diameter, length)
    box(tile, x, y, z, .414 * diameter, diameter, length + .008)
    box(tile, x, y, z, diameter, .414 * diameter, length + .016, 45, 'z')
    box(tile, x, y, z, diameter, .414 * diameter, length + .024, -45, 'z')


def swept(tile, side, start, end, y, z, height, chord):
    """22.5 degree wing strip given the X range and Z of its leading inside corner."""
    x = (start + end - chord * sin(SWEEP)) / 2
    z -= ((end - start) * tan(SWEEP) + chord * cos(SWEEP)) / 2
    box(tile, side * x, y, z, (end - start) / cos(SWEEP), height, chord, side * 22.5, 'y')


def station(eye, z):
    # Three recessed instruments, slanted back toward the crew. No frame crosses the horizon.
    box(INK, 0, eye - .55, z + .94, 1.05, .43, .26, 22.5)
    box(SCREEN, 0, eye - .465, z + .812, .47, .263, .035, 22.5)
    box(SEAT, 0, eye - .748, z, .79, .2, .72, group=4)
    box(RUBBER, 0, eye - .4, z - .37, .72, .85, .16, group=4)
    box(SEAT, 0, eye - .01, z - .375, .44, .28, .175, group=4)
    for s in SIDES:
        box(CONSOLE, s * .372, eye - .48, z + .807, .208, .258, .035, 22.5)
        box(AMBER if s < 0 else ICE, s * .372, eye - .339, z + .867, .192, .033, .038, 22.5)
        box(GUN, s * .55, eye - .68, z + .17, .18, .23, 1.42)
        box(CONSOLE, s * .55, eye - .558, z + .38, .14, .037, .71)


def canopy(eye, front, rear):
    # Chamfered canopy ends. The contiguous glass is removed for the first-person view.
    mid = (front + rear) / 2
    span = front - rear
    box(GLASS, 0, eye - .11, mid, 1.14, 1.02, span)
    for direction, z in ((1, front), (-1, rear)):
        box(GLASS, 0, eye - .414, z, 1.138, 1.155, 1.155, 45)
        box(SILVER, 0, eye + .391, z, 1.247, .104, .133)
        for s in SIDES:
            box(GUN, s * .577, eye - .036, z + direction * .407,
                .092, 1.31, .13, -45 * direction)
    for s in SIDES:
        box(INK, s * .563, eye + .386, mid, .121, .105, span + .05)
        box(WHITE, s * .621, eye - .577, mid, .165, .165, span + 1.91)


def leg(x, z, height):
    box(RUBBER, x, .067, z, .39, .134, .82, group=9)
    box(CHROME, x, height / 2, z, .118, height, .14, group=9)
    box(GUN, x, height * .73, z, .23, height * .56, .27, group=9)


def nacelle(x, y, front, rear, diameter):
    """Fluted intake, exposed core, pink ion throat. Rear is the exhaust outlet."""
    pod_start = rear + 1.36
    length = front - pod_start - .51
    mid = pod_start + length / 2
    drum(WHITE, x, y, mid, diameter, length + .05)
    drum(WINE, x, y, front - .34, 1.025 * diameter, .36)
    drum(RED, x, y, front - .215, 1.05 * diameter, .132)
    drum(CHROME, x, y, front - .097, 1.023 * diameter, .13)
    drum(BLACK, x, y, front - .031, .852 * diameter, .062)
    for angle in (0, 45):
        for w, h in ((.81, .055), (.055, .81)):
            box(GUN, x, y, front + .015, w * diameter, h * diameter, .044, angle, 'z')
    drum(SILVER, x, y, front + .035, .395 * diameter, .14)
    box(INK, x, y, front + .109, .19 * diameter, .19 * diameter, .07, 45, 'z')
    box(AMBER, x, y, front + .145, .07 * diameter, .07 * diameter, .021, 45, 'z')
    box(SILVER, x, y + diameter * .504, mid, diameter * .36, .067, length * .93)
    box(VENT, x, y + diameter * .531, mid - length * .235, diameter * .27, .042, length * .33)
    drum(GUN, x, y, rear + 1.18, .92 * diameter, .41)
    drum(VENT, x, y, rear + .84, .787 * diameter, .33)
    drum(CHROME, x, y, rear + .59, .851 * diameter, .194)
    drum(INK, x, y, rear + .32, .74 * diameter, .37)
    drum(PINK, x, y, rear + .126, .615 * diameter, .095)
    drum(ICE, x, y, rear + .06, .374 * diameter, .12)


def arc_wing(s):
    # Main load-bearing wing with a swept leading edge, pennants and a heavy outboard cannon.
    box(SILVER, s * 5.33, 1.54, -2.32, 6.67, .242, 1.67)
    box(WHITE, s * 5.32, 1.556, -2.224, 6.44, .247, 1.52)
    swept(WHITE, s, 2.18, 8.62, 1.555, .92, .27, 1.25)
    swept(WHITE, s, 2.1, 5.84, 1.55, -.406, .237, 1.31)
    swept(SILVER, s, 2.13, 8.59, 1.545, .944, .214, .144)
    swept(WINE, s, 5.03, 8.25, 1.555, -.358, .282, .29)
    for x, length in ((7.15, 1.82), (7.58, 1.65), (8.01, 1.46)):
        box(WINE, s * x, 1.555, -2.999 + length / 2, .28, .306, length)
    box(RED, s * 8.47, 1.552, -2.395, .423, .357, 1.517)
    box(GUN, s * 8.5, 1.31, -1.592, .382, .431, 2.51)
    box(INK, s * 8.5, 1.252, -.621, .434, .469, 1.37)
    box(CHROME, s * 8.5, 1.26, .123, .337, .349, .335)
    box(GUN, s * 8.5, 1.26, 1.081, .233, .236, 1.683)
    box(INK, s * 8.5, 1.26, 2.714, .167, .161, 1.816)
    box(CHROME, s * 8.5, 1.26, 1.885, .245, .249, .127)
    box(GUN, s * 8.5, 1.26, 3.751, .194, .196, .373)
    box(AMBER, s * 8.5, 1.26, 3.944, .083, .082, .028)
    box(ICE if s < 0 else AMBER, s * 8.686, 1.551, -2.87, .062, .094, .246)

    # The four narrow radiators splay above and below the main plane on separate hinges.
    for d in SIDES:
        # Renderer groups 5..8 are ordered by side, then lower / upper foil.
        group = 5 + (2 if s > 0 else 0) + (1 if d > 0 else 0)

        def vane(tile, offset, z, width, thickness, chord):
            box(tile, s * (2.335 + cos(SWEEP) * offset), 1.56 + d * sin(SWEEP) * offset,
                z, width, thickness, chord, s * d * 22.5, 'z', group=group)
        vane(GUN, .64, -1.434, 1.28, .329, 1.39)
        vane(WHITE, 2.07, -1.313, 2.74, .215, 1.17)
        vane(SILVER, 1.71, -2.016, 2.06, .124, .282)
        vane(WINE, 2.33, -.959, 2.23, .244, .35)
        vane(RED, 3.29, -1.32, .308, .257, 1.22)
        vane(WHITE, 3.575, -1.323, .277, .18, .88)


def arc_170():
    # Broad keel, tandem cockpit, third crew station and aft turret.
    box(GUN, 0, .914, -.474, 1.506, .817, 7.975)
    box(SILVER, 0, 1.15, -.594, 1.905, .653, 7.118)
    box(WHITE, 0, 1.385, -.51, 1.716, .459, 7.624)
    box(VENT, 0, 1.097, -4.251, 1.56, .611, .524)
    box(GUN, 0, 1.611, -4.1, 1.03, .753, 1.007)
    box(INK, 0, 1.774, -4.39, .846, .713, .659, 45, 'z')
    for z in (1.7, 0, -2.8):
        station(2.2, z)
    canopy(2.2, 2.26, -.504)
    canopy(2.2, -2.56, -3.129)
    box(SILVER, 0, 2.595, .826, 1.215, .119, .16)
    box(WHITE, 0, 1.656, -1.43, 1.531, .236, 1.002)
    box(INK, 0, 1.79, -1.554, .842, .138, .755)
    box(CHROME, 0, 1.92, -1.554, .594, .277, .598)
    box(WINE, 0, 2.001, -1.554, .614, .098, .611)
    box(BLACK, 0, 2.034, -1.253, .167, .155, .065)
    box(ICE, 0, 2.039, -1.214, .071, .069, .025)

    # Blunt hooked prow, wine cheek plates, rangefinder and recessed ventral torpedo ports.
    box(SILVER, 0, 1.136, 3.984, 1.471, .774, 2.258)
    box(WHITE, 0, 1.508, 3.72, 1.649, .239, 1.719)
    box(WHITE, 0, 1.192, 4.762, 1.388, .597, 1.537, 22.5)
    box(RED, 0, 1.44, 4.988, 1.475, .09, .416, 22.5)
    box(WHITE, 0, .914, 5.428, .866, .515, 1.077, 22.5)
    box(GUN, 0, .679, 5.794, .684, .205, .453, 22.5)
    box(INK, 0, .728, 5.983, .498, .132, .094, 22.5)
    box(ICE, 0, .734, 6.038, .254, .042, .025, 22.5)
    for s in SIDES:
        box(WINE, s * .941, 1.315, -.492, .178, .342, 6.989)
        box(WHITE, s * .888, 1.535, 1.201, .181, .18, 3.863)
        box(WINE, s * .788, 1.247, 3.738, .267, .687, 1.684)
        box(RED, s * .682, 1.079, 4.974, .214, .712, 1.264, 22.5)
        box(WINE, s * .416, .867, 5.661, .192, .576, .687, 22.5)
        box(INK, s * .582, .945, 4.544, .328, .263, 1.631)
        box(VENT, s * .975, 1.466, -2.542, .176, .287, 1.419)
        box(INK, s * .282, 1.777, -5.009, .17, .176, 1.119)
        box(GUN, s * .282, 1.777, -5.703, .102, .11, .451)
        box(GUN, s * 1.4, 1.35, -.764, 1.41, .656, 3.777)
        box(WHITE, s * 1.329, 1.637, -.553, 1.177, .316, 3.585)
        nacelle(s * 2.097, 1.533, 1.982, -4.453, 1.77)
        arc_wing(s)
        leg(s * 2.097, -1.658, .767)
    leg(0, 3.283, .863)
    save('arc_170')


def z95_headhunter():
    # The Clone Z-95 has a long scarlet lance and two widely spaced turbines.
    box(GUN, 0, .785, -1.689, 1.439, .656, 6.433)
    box(WHITE, 0, 1.082, -1.688, 1.643, .422, 6.298)
    box(VENT, 0, .927, -4.916, 1.11, .522, .347)
    box(SILVER, 0, 1.305, -3.498, 1.372, .29, 2.49)
    box(WHITE, 0, 1.515, -3.144, .878, .245, 1.703)
    box(VENT, 0, 1.463, -4.346, .794, .067, .574)
    box(GUN, 0, 1.803, -3.322, .106, .476, .437, -22.5)
    station(1.85, -1.3)
    canopy(1.85, -.697, -1.932)
    box(SILVER, 0, 2.242, -1.694, 1.182, .109, .093)
    box(INK, 0, .929, 2.534, .935, .68, 3.54)
    box(WHITE, 0, 1.239, 2.414, 1.168, .239, 2.812)
    box(WINE, 0, 1.314, 2.431, .896, .214, 3.097)
    box(RED, 0, 1.407, 2.432, .493, .057, 3.101)
    box(RED, 0, 1.303, 4.242, .78, .162, 1.695)
    box(WINE, 0, 1.014, 4.528, .856, .599, 1.667)
    box(RED, 0, 1.091, 5.531, .568, .406, 1.136)
    box(WINE, 0, 1.097, 6.128, .342, .252, .711)
    box(GUN, 0, 1.099, 6.526, .296, .214, .168)
    box(AMBER, 0, 1.105, 6.611, .091, .061, .029)
    for s in SIDES:
        box(INK, s * .81, .964, -1.29, .183, .378, 5.23)
        box(WINE, s * .841, 1.156, -.317, .17, .197, 3.18)
        box(WHITE, s * .808, 1.32, .949, .159, .128, 1.483)
        box(SILVER, s * .536, 1.005, 2.108, .199, .431, 2.46)
        box(WHITE, s * .438, 1.156, 3.779, .328, .275, .784)
        box(WHITE, s * .501, .928, 3.505, .339, .147, .675, -22.5 * s, 'z')
        box(GUN, s * .437, .923, 4.047, .153, .228, .624)
        box(GUN, s * .943, 1.136, -2.95, 1.273, .477, 3.114)
        box(WHITE, s * 1.047, 1.345, -2.856, .949, .236, 3.187)
        nacelle(s * 1.897, 1.289, -.341, -6.294, 1.46)
        leg(s * 1.897, -3.83, .687)

        # Broad white planes with clipped roots, crimson wingtip caps and short laser barrels.
        box(SILVER, s * 4.347, 1.151, -3.301, 4.964, .226, 2.939)
        box(WHITE, s * 4.342, 1.173, -3.201, 4.886, .235, 2.761)
        swept(WHITE, s, 2.117, 5.193, 1.163, -.591, .268, 1.278)
        swept(SILVER, s, 2.114, 5.167, 1.158, -.555, .187, .167)
        box(VENT, s * 2.842, 1.302, -3.858, .398, .068, 1.266)
        box(WINE, s * 5.483, 1.304, -4.5, 2.171, .073, .265)
        box(SILVER, s * 5.187, 1.311, -2.311, .092, .053, .937)
        box(RED, s * 6.588, 1.179, -3.312, .194, .278, 2.964)
        box(WINE, s * 6.924, 1.148, -3.328, .514, .392, 2.976)
        box(GUN, s * 7.104, 1.161, -2.36, .281, .353, 1.893)
        box(INK, s * 7.104, 1.161, -1.14, .134, .134, .871)
        box(CHROME, s * 7.104, 1.161, -.768, .167, .166, .22)
        box(ICE if s < 0 else AMBER, s * 7.188, 1.145, -4.441, .052, .112, .313)
    leg(0, 2.487, .714)
    save('z95_headhunter')


if __name__ == '__main__':
    arc_170()
    z95_headhunter()

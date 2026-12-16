"""Draws every planet landmark to one contact sheet without starting Minecraft. Requires Pillow and a JDK 17.

python tools/preview_planets.py out.png [seed]
"""
import os
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1]
out, seed = Path(sys.argv[1]), sys.argv[2] if len(sys.argv) > 2 else '7'
jdk = Path(os.environ.get('JAVA_HOME_17', 'C:/Program Files/Java/jdk-17.0.4')) / 'bin'
DUMP = '''
import com.pinnacle.pop.planet.Shapes;
import java.util.*;
public class Dump {
    public static void main(String[] a) {
        for (var kind : Shapes.Kind.values()) {
            System.out.println("# "+kind);
            var cells = new HashMap<List<Integer>,Shapes.Part>();
            int writes[] = {0};
            Shapes.build(kind,new Shapes.Canvas() {
                public int ground(int x,int z) { return (int)Math.round(1.1*Math.sin(x*.21)+1.1*Math.cos(z*.17)-1.1); }
                public void set(int x,int y,int z,Shapes.Part p) { cells.put(List.of(x,y,z),p); writes[0]++; }
            },new Random(Long.parseLong(a[0])));
            cells.forEach((k,p) -> System.out.println(k.get(0)+" "+k.get(1)+" "+k.get(2)+" "+p));
            System.err.println(kind+" blocks "+cells.size()+" writes "+writes[0]);
        }
    }
}'''
COLORS = dict(
    ROCK='b98d5c', ROCK_BAND='d8c48e', SAND='dccf9f', BONE_X='e6e0c8', BONE_Y='e6e0c8', BONE_Z='e6e0c8', MUD='a47b55',
    MUD_TRIM='8d6743', BEAM_X='6b4d2e', BEAM_Z='6b4d2e', POST='6b4d2e', AWNING='c9713a', AWNING_STRIPE='e5d9b6',
    WATER='3f76c4', LANTERN='ffc861', LOOT='b5823c', HULL='8e979e', HULL_DARK='5c646c', RUST='9c5838', GRATE='777777',
    ORE='c0805a', SUNSPINE='d49a3a', ICE='8db4f5', DEEP_ICE='5f93ee', SNOW='f4f9fb', GLIMMER='c9f2ee', PANE='a5dcf2',
    BEACON='ff7a2a', RIME='b8f3ff', LOG_X='5b4228', LOG_Y='5b4228', LOG_Z='5b4228', WOOD='4a3520', MOSS='5c7a2f',
    MOSS_CARPET='6c8c36', STONE='858585', MOSSY='6f7f60', STEM='cfc9b6', CAP='96704e', CAP_GLOW='f2a35e',
    LANTERN_FERN='7dffa0', BOARDS='976a4a', RAIL='704727', CANOPY='315035', THATCH='c7983a',
    BASALT='555562', BLACKSTONE='282431', MAGMA='d64913', CRUST='42414c', CORE='ff9e49')
GROUNDS = dict(WIND='d9c893', STONE_ARCH='d9c893', COLOSSUS='d9c893', ORE='d9c893', ICE='e9f1f5', PRESSURE='e9f1f5',
               CREVASSE='e9f1f5', RELAY='e9f1f5', BASALT='362c38', FUMAROLE='362c38')

with tempfile.TemporaryDirectory() as work:
    (Path(work) / 'Dump.java').write_text(DUMP)
    subprocess.run([jdk / 'javac', '-d', work, root / 'src/main/java/com/pinnacle/pop/planet/Shapes.java',
                    Path(work) / 'Dump.java'], check=True)
    text = subprocess.run([jdk / 'java', '-cp', work, 'Dump', seed], check=True, stdout=subprocess.PIPE, text=True).stdout


def rgb(h, k=1.0):
    return tuple(min(255, int(int(h[i:i + 2], 16) * k)) for i in (0, 2, 4))


def ground(x, z):
    from math import cos, sin
    return int(1.1 * sin(x * .21) + 1.1 * cos(z * .17) - 1.1 + 100.5) - 100


W, H, u = 420, 400, 6
kinds = [b.split('\n') for b in text.split('# ')[1:]]
sheet = Image.new('RGB', (W * 5, H * ((len(kinds)+4)//5)), (38, 42, 50))
for n, (name, *rows) in enumerate(kinds):
    name = name.strip()
    u = 5 if name in ("ICE_CATHEDRAL","FOREST_LODGE","BASALT_PIPES") else 6
    tint = next((c for k, c in GROUNDS.items() if name.startswith(k)), '5f7d3a')
    cells = {(x, y, z): tint for x in range(-15, 16) for z in range(-15, 16) for y in range(-17, ground(x, z))}
    for row in rows:
        if not row.strip():
            continue
        x, y, z, part = row.split()
        key = int(x), int(y), int(z)
        if part == 'AIR':
            cells.pop(key, None)
        else:
            cells[key] = COLORS[part]
    tile = Image.new('RGB', (W, H), (150, 178, 205))
    pen = ImageDraw.Draw(tile)
    if name == 'CREVASSE' or name == 'ICE_GROTTO' or name == 'HOLLOW_STUMP':  # cut away the near corner
        cells = {k: v for k, v in cells.items() if k[0] + k[2] <= 1}
    for x, y, z in sorted(cells, key=lambda k: (k[0] + k[2], k[1])):
        if (x + 1, y, z) in cells and (x, y + 1, z) in cells and (x, y, z + 1) in cells:
            continue
        c, px, py = cells[x, y, z], W / 2 + (x - z) * u, H * .64 + (x + z) * u / 2 - y * u
        if (x, y + 1, z) not in cells:
            pen.polygon([(px, py - u), (px + u, py - u / 2), (px, py), (px - u, py - u / 2)], rgb(c, 1.06))
        if (x, y, z + 1) not in cells:
            pen.polygon([(px - u, py - u / 2), (px, py), (px, py + u), (px - u, py + u / 2)], rgb(c, .84))
        if (x + 1, y, z) not in cells:
            pen.polygon([(px + u, py - u / 2), (px, py), (px, py + u), (px + u, py + u / 2)], rgb(c, .66))
    pen.text((8, 8), name, (10, 10, 10))
    sheet.paste(tile, (n % 5 * W, n // 5 * H))
sheet.save(out)

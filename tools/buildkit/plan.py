"""Column runs shared with com.pinnacle.pop.planet.ColumnPlan."""
import gzip
import struct


def write_plan(b, path):
    solved = b.solve()
    columns = {}
    for (x, y, z), s in solved.items():
        if s == "air" and y > 0: continue
        columns.setdefault((x, z), {})[y] = s
    states = sorted({s for col in columns.values() for s in col.values()})
    index = {s: i for i, s in enumerate(states)}
    with path.open("wb") as out, gzip.GzipFile(fileobj=out, mode="wb", mtime=0) as stream:
        def w(fmt, *v): stream.write(struct.pack(">"+fmt, *v))
        w("H", len(states))
        for s in states:
            name = s if ":" in s else "minecraft:"+s
            w("H", len(name)); stream.write(name.encode("ascii"))
        w("i", len(columns))
        for (x, z), col in sorted(columns.items()):
            runs = []
            for y in sorted(col):
                if runs and runs[-1][0]+runs[-1][1] == y and runs[-1][2] == col[y]: runs[-1][1] += 1
                else: runs.append([y, 1, col[y]])
            w("hhH", x, z, len(runs))
            for y, n, s in runs: w("hHH", y, n, index[s])
    print(len(solved), "cells,", len(columns), "columns,", len(states), "states ->", path)

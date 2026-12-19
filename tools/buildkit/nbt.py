"""Reads and writes the gzipped NBT used by structure files."""
import gzip, struct


class Int(int): pass


def read(path):
    data = path.read() if hasattr(path, "read") else open(path, "rb").read()
    d, at = gzip.decompress(data) if data[:2] == b"\x1f\x8b" else data, [0]

    def take(fmt):
        v = struct.unpack_from(">"+fmt, d, at[0]); at[0] += struct.calcsize(">"+fmt); return v[0]

    def text():
        n = take("H"); s = d[at[0]:at[0]+n].decode("utf-8", "replace"); at[0] += n; return s

    def tag(t):
        if t in (1, 2, 3, 4, 5, 6): return take(" bhiqfd"[t])
        if t == 7: n = take("i"); v = d[at[0]:at[0]+n]; at[0] += n; return v
        if t == 8: return text()
        if t == 9: k = take("b"); return [tag(k) for _ in range(take("i"))]
        if t == 10:
            m = {}
            while (k := take("b")): name = text(); m[name] = tag(k)
            return m
        if t in (11, 12): return [take("i" if t == 11 else "q") for _ in range(take("i"))]
        raise ValueError(f"bad tag {t}")

    take("b"); text()
    return tag(10)


def write(path, root):
    """dict, list, str, int and float cover everything a structure needs."""
    out = bytearray()

    def kind(v):
        return 10 if isinstance(v, dict) else 9 if isinstance(v, list) else 8 if isinstance(v, str) else 3 if isinstance(v, int) else 6

    def text(s): b = s.encode(); out.extend(struct.pack(">H", len(b))+b)

    def put(v):
        t = kind(v)
        if t == 10:
            for k, x in v.items(): out.append(kind(x)); text(k); put(x)
            out.append(0)
        elif t == 9:
            out.append(kind(v[0]) if v else 0); out.extend(struct.pack(">i", len(v)))
            for x in v: put(x)
        elif t == 8: text(v)
        else: out.extend(struct.pack(">i" if t == 3 else ">d", v))

    out.append(10); text(""); put(root)
    with open(path, "wb") as f: f.write(gzip.compress(bytes(out), mtime=0))

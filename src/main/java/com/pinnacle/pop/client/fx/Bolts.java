package com.pinnacle.pop.client.fx;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** One connected ribbon per fork keeps the pale core continuous even at arm's length. */
public final class Bolts {
    private static final List<Bolt> BOLTS = new ArrayList<>();

    private static final class Bolt {
        final Vec3 a, b;
        final float power;
        final int life;
        int age;
        final List<List<Vec3>> lines = new ArrayList<>();
        final List<Float> widths = new ArrayList<>();
        final RandomSource rand = RandomSource.create();

        Bolt(Vec3 a, Vec3 b, float power, int life) { this.a = a; this.b = b; this.power = power; this.life = life; regenerate(); }

        void regenerate() {
            lines.clear(); widths.clear();
            double len = a.distanceTo(b);
            List<Vec3> main = displace(a, b, len > 6 ? 6 : 5, len * 0.13, rand);
            lines.add(main); widths.add(1f);
            if (len > 2.5) {
                int branches = 1 + rand.nextInt(power > 0.6f ? 4 : 2);
                Vec3 dir = b.subtract(a).normalize();
                for (int i = 0; i < branches; i++) {
                    int idx = (int) (main.size() * (0.12 + rand.nextDouble() * 0.6));
                    Vec3 s = main.get(idx);
                    Vec3 bd = dir.add(perp(dir, rand).scale(0.7 + rand.nextDouble() * 0.6)).normalize();
                    double bl = len * (0.12 + rand.nextDouble() * 0.25);
                    lines.add(displace(s, s.add(bd.scale(bl)), 4, bl * 0.18, rand));
                    widths.add(0.45f);
                }
            }
        }
    }

    public static void add(Vec3 a, Vec3 b, float power, int life) { BOLTS.add(new Bolt(a, b, power, life)); }

    static boolean hasActive() { return !BOLTS.isEmpty(); }

    static void tick() {
        for (int i = BOLTS.size() - 1; i >= 0; i--) {
            Bolt bolt = BOLTS.get(i);
            bolt.age++;
            if (bolt.age > bolt.life) { BOLTS.remove(i); continue; }
            if (bolt.age == 2 || bolt.age == 4) bolt.regenerate();
        }
    }

    static void emissive(GlowBatch batch, float partial) {
        for (Bolt bolt : BOLTS) {
            float alpha = Math.min(1, Math.max(0, (bolt.life - bolt.age + 1 - partial) / 3));
            if (bolt.age == 1 || bolt.age == 3) alpha *= .72f;
            for (int i = 0; i < bolt.lines.size(); i++)
                batch.arc(bolt.lines.get(i), (.023f + .025f * bolt.power) * bolt.widths.get(i), alpha, 0x53FF64);
        }
    }

    static List<Vec3> displace(Vec3 a, Vec3 b, int depth, double offset, RandomSource r) {
        List<Vec3> pts = new ArrayList<>(List.of(a, b));
        for (int d = 0; d < depth; d++) {
            List<Vec3> next = new ArrayList<>(pts.size() * 2);
            for (int i = 0; i < pts.size() - 1; i++) {
                Vec3 p = pts.get(i), q = pts.get(i + 1);
                next.add(p);
                Vec3 mid = p.add(q).scale(0.5);
                next.add(mid.add(perp(q.subtract(p), r).scale((r.nextDouble() * 2 - 1) * offset)));
            }
            next.add(pts.get(pts.size() - 1));
            pts = next;
            offset *= 0.55;
        }
        return pts;
    }

    static Vec3 perp(Vec3 dir, RandomSource r) {
        Vec3 n = dir.normalize();
        Vec3 any = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 p1 = n.cross(any).normalize(), p2 = n.cross(p1).normalize();
        double ang = r.nextDouble() * Math.PI * 2;
        return p1.scale(Math.cos(ang)).add(p2.scale(Math.sin(ang)));
    }

    static void clear() { BOLTS.clear(); }

    private Bolts() {}
}

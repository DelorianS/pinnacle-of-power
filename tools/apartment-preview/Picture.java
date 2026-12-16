package com.pinnacle.pop.city;

import com.google.gson.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;
import java.util.zip.ZipFile;

/** Ray-traced stills of the generated city from its real block models, with the game's block light, face shading and smooth lighting. */
public final class Picture {
    record Shot(double x, double y, double z, double yaw, double pitch, double fov, double sky) {}
    static final Map<String, Shot> SHOTS = Map.ofEntries(
            Map.entry("cheap", new Shot(98.1,-12.15,86.4,-112,3,80,.8)),
            Map.entry("cheap2", new Shot(111.2,-12.3,100.6,58,4,78,.8)),
            Map.entry("luxury", new Shot(95.4,159.75,-101.7,180,2,74,1)),
            Map.entry("luxury2", new Shot(101.6,150.4,-89.2,34,6,74,1)),
            Map.entry("bedroom", new Shot(79.5,150.4,-106.5,-60,10,80,1)),
            Map.entry("lounge", new Shot(113.5,150.6,-98,160,12,80,1)),
            Map.entry("lobby", new Shot(96.5,86.62,-84.5,172,2,78,1)),
            Map.entry("tower", new Shot(112,108,-12,170,-12,80,1)),
            Map.entry("corridor", new Shot(114.5,-12.38,96.5,90,2,74,.8)));

    static final class Face { int[] px; int tw, th; float u0, v0, u1, v1; int glow = -1; boolean tint, cull; }
    static final class Element { double[] lo, hi, origin; int axis = -1; double cos, sin, stretch = 1; Face[] faces = new Face[6]; double rx, ry; boolean shade = true; }
    static final class Placed { int x, y, z; Element e; int light; boolean full; }

    static final Map<BlockState, List<Element>> MODELS = new HashMap<>();
    static final Map<String, BufferedImage> TEX = new HashMap<>();
    static ZipFile vanilla;
    static Audit.World world;
    static final int R = 330, SIDE = 2*R+1;
    static int cx, cz;
    static short[] cells;
    static final List<BlockState> palette = new ArrayList<>();
    static List<Element>[] shapes;
    static boolean[] opaque;
    static byte[] blockLight, skyLight;
    static final int LB = 40;
    static int lx, ly, lz;
    static final Map<Long, List<Placed>> spill = new HashMap<>();
    static Shot shot;

    static InputStream open(String path) throws IOException {
        var own = Path.of("src/main/resources/assets",path);
        if (Files.exists(own)) return Files.newInputStream(own);
        var entry = vanilla.getEntry("assets/"+path);
        return entry == null ? null : vanilla.getInputStream(entry);
    }
    static JsonObject json(String kind, String id) throws IOException {
        String[] p = id.contains(":") ? id.split(":") : new String[]{"minecraft",id};
        try (var in = open(p[0]+"/"+kind+"/"+p[1]+".json")) {
            if (in == null) throw new FileNotFoundException(kind+" "+id);
            return JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
        }
    }
    static BufferedImage texture(String id) {
        return TEX.computeIfAbsent(id,k -> {
            String[] p = k.contains(":") ? k.split(":") : new String[]{"minecraft",k};
            try (var in = open(p[0]+"/textures/"+p[1]+".png")) { return ImageIO.read(in); }
            catch (Exception e) { throw new RuntimeException("texture "+k,e); }
        });
    }
    static double[] vec(JsonArray a) { return new double[]{a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble()}; }

    static void model(String id, double rx, double ry, List<Element> out) throws IOException {
        var textures = new HashMap<String, String>();
        JsonArray elements = null;
        for (String at = id; at != null;) {
            if (at.contains("builtin")) break;
            var m = json("models",at);
            if (m.has("textures")) for (var e : m.getAsJsonObject("textures").entrySet()) textures.putIfAbsent(e.getKey(),e.getValue().getAsString());
            if (elements == null && m.has("elements")) elements = m.getAsJsonArray("elements");
            at = m.has("parent") ? m.get("parent").getAsString() : null;
        }
        if (elements == null) return;
        for (var item : elements) {
            var o = item.getAsJsonObject();
            var e = new Element();
            e.lo = vec(o.getAsJsonArray("from")); e.hi = vec(o.getAsJsonArray("to"));
            e.rx = rx; e.ry = ry;
            if (o.has("shade")) e.shade = o.get("shade").getAsBoolean();
            if (o.has("rotation")) {
                var r = o.getAsJsonObject("rotation");
                e.origin = vec(r.getAsJsonArray("origin"));
                e.axis = "xyz".indexOf(r.get("axis").getAsString());
                double a = Math.toRadians(r.get("angle").getAsDouble());
                e.cos = Math.cos(a); e.sin = Math.sin(a);
                if (r.has("rescale") && r.get("rescale").getAsBoolean()) e.stretch = 1/Math.cos(a);
            }
            int glow = o.has("forge_data") ? o.getAsJsonObject("forge_data").get("block_light").getAsInt() : -1;
            for (var f : o.getAsJsonObject("faces").entrySet()) {
                var j = f.getValue().getAsJsonObject();
                String t = j.get("texture").getAsString();
                while (t.startsWith("#")) t = textures.get(t.substring(1));
                var image = texture(t);
                var face = new Face();
                face.tw = image.getWidth(); face.th = Math.min(image.getHeight(),image.getWidth());
                face.px = image.getRGB(0,0,face.tw,face.th,null,0,face.tw);
                int d = List.of("down","up","north","south","west","east").indexOf(f.getKey());
                if (j.has("uv")) {
                    var uv = j.getAsJsonArray("uv");
                    face.u0 = uv.get(0).getAsFloat(); face.v0 = uv.get(1).getAsFloat(); face.u1 = uv.get(2).getAsFloat(); face.v1 = uv.get(3).getAsFloat();
                } else {
                    double[] a = e.lo, b = e.hi;
                    double[] uv = switch (d) {
                        case 0 -> new double[]{a[0],16-b[2],b[0],16-a[2]};
                        case 1 -> new double[]{a[0],a[2],b[0],b[2]};
                        case 2 -> new double[]{16-b[0],16-b[1],16-a[0],16-a[1]};
                        case 3 -> new double[]{a[0],16-b[1],b[0],16-a[1]};
                        case 4 -> new double[]{a[2],16-b[1],b[2],16-a[1]};
                        default -> new double[]{16-b[2],16-b[1],16-a[2],16-a[1]};
                    };
                    face.u0 = (float) uv[0]; face.v0 = (float) uv[1]; face.u1 = (float) uv[2]; face.v1 = (float) uv[3];
                }
                face.glow = j.has("forge_data") ? j.getAsJsonObject("forge_data").get("block_light").getAsInt() : glow;
                face.tint = j.has("tintindex");
                face.cull = j.has("cullface");
                e.faces[d] = face;
            }
            out.add(e);
        }
    }

    static boolean matches(String rule, Map<String, String> props) {
        if (rule.isEmpty()) return true;
        for (String part : rule.split(",")) {
            var kv = part.split("=");
            if (!Arrays.asList(kv[1].split("\\|")).contains(props.get(kv[0]))) return false;
        }
        return true;
    }
    static boolean when(JsonObject w, Map<String, String> props) {
        if (w.has("OR")) { for (var o : w.getAsJsonArray("OR")) if (when(o.getAsJsonObject(),props)) return true; return false; }
        for (var e : w.entrySet()) if (!Arrays.asList(e.getValue().getAsString().split("\\|")).contains(props.get(e.getKey()))) return false;
        return true;
    }
    static void apply(JsonElement v, List<Element> out) throws IOException {
        var o = (v.isJsonArray() ? v.getAsJsonArray().get(0) : v).getAsJsonObject();
        model(o.get("model").getAsString(),o.has("x") ? o.get("x").getAsDouble() : 0,o.has("y") ? o.get("y").getAsDouble() : 0,out);
    }

    static List<Element> shape(BlockState s) {
        return MODELS.computeIfAbsent(s,k -> {
            var out = new ArrayList<Element>();
            if (k.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE) return out;
            try {
                // Roof slopes use a mesh file. A step stands in for them.
                if (k.getBlock() instanceof SlopeBlock) { model(new String[]{"pinnacleofpower:block/titanium_panel","pinnacleofpower:block/dark_panel","minecraft:block/smooth_sandstone"}
                        [k.is(Coruscant.TITANIUM_SLOPE.get()) ? 0 : k.is(Coruscant.CARBON_SLOPE.get()) ? 1 : 2],0,0,out); return out; }
                if (k.getBlock() instanceof BedBlock) { bed(out,k.getValue(BedBlock.PART).getSerializedName().equals("head"),k.getValue(BedBlock.FACING),
                        BuiltInRegistries.BLOCK.getKey(k.getBlock()).getPath().startsWith("white") ? "white" : "gray"); return out; }
                var id = BuiltInRegistries.BLOCK.getKey(k.getBlock());
                var states = json("blockstates",id.toString());
                var props = new HashMap<String, String>();
                k.getValues().forEach((p,v) -> props.put(p.getName(),((net.minecraft.world.level.block.state.properties.Property) p).getName((Comparable) v)));
                if (states.has("variants")) {
                    for (var e : states.getAsJsonObject("variants").entrySet()) if (matches(e.getKey(),props)) { apply(e.getValue(),out); break; }
                    if (out.isEmpty()) throw new IOException("no variant for "+k);
                } else for (var e : states.getAsJsonArray("multipart")) {
                    var part = e.getAsJsonObject();
                    if (!part.has("when") || when(part.getAsJsonObject("when"),props)) apply(part.get("apply"),out);
                }
            } catch (IOException e) { throw new UncheckedIOException(e); }
            return out;
        });
    }
    /** The game draws beds as entities, so the preview stands in a simple one. */
    static void bed(List<Element> out, boolean head, Direction way, String wool) throws IOException {
        double[][] boxes = head ? new double[][]{{0,3,0,16,9,16},{1.5,9,1,14.5,11,7}} : new double[][]{{0,3,0,16,9,16},{0,9,0,16,9.6,16}};
        for (int k=0; k<2; k++) {
            var e = new Element();
            e.lo = new double[]{boxes[k][0],boxes[k][1],boxes[k][2]}; e.hi = new double[]{boxes[k][3],boxes[k][4],boxes[k][5]};
            e.ry = switch (way) { case EAST -> 90; case SOUTH -> 180; case WEST -> 270; default -> 0; };
            var image = texture("minecraft:block/"+(k == 1 && head ? "white" : wool)+"_wool");
            for (int d=0; d<6; d++) { var f = new Face(); f.tw = f.th = 16; f.px = image.getRGB(0,0,16,16,null,0,16); f.u1 = f.v1 = 16; e.faces[d] = f; }
            out.add(e);
        }
    }

    static int index(int x, int y, int z) { return ((x-cx+R)*SIDE+(z-cz+R))*384+y+64; }
    static boolean within(int x, int y, int z) { return y >= -64 && y < 320 && Math.abs(x-cx) <= R && Math.abs(z-cz) <= R; }
    static int cell(int x, int y, int z) { return within(x,y,z) ? cells[index(x,y,z)] : 0; }
    static long key(int x, int y, int z) { return ((long) (x+4096) << 40) | ((long) (z+4096) << 16) | (y+64); }

    static int li(int x, int y, int z) { return ((x-lx+LB)*(2*LB+1)+(y-ly+LB))*(2*LB+1)+(z-lz+LB); }
    static boolean lit(int x, int y, int z) { return Math.abs(x-lx) <= LB && Math.abs(y-ly) <= LB && Math.abs(z-lz) <= LB; }
    static void flood(byte[] field) {
        var queue = new ArrayDeque<int[]>();
        for (int x=lx-LB; x<=lx+LB; x++) for (int y=ly-LB; y<=ly+LB; y++) for (int z=lz-LB; z<=lz+LB; z++) if (field[li(x,y,z)] > 1) queue.add(new int[]{x,y,z});
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int l = field[li(p[0],p[1],p[2])];
            for (var d : Direction.values()) {
                int x = p[0]+d.getStepX(), y = p[1]+d.getStepY(), z = p[2]+d.getStepZ();
                if (!lit(x,y,z)) continue;
                int next = l-Math.max(1,dim[cell(x,y,z)]);
                if (next > field[li(x,y,z)]) { field[li(x,y,z)] = (byte) next; queue.add(new int[]{x,y,z}); }
            }
        }
    }
    static int[] dim;

    public static void main(String[] args) throws Exception {
        Audit.boot();
        shot = SHOTS.get(args[0]);
        int w = Integer.parseInt(args[1]), h = Integer.parseInt(args[2]);
        for (String part : Files.readString(Path.of("build/apartment-preview/classpath.txt")).split(";"))
            if (part.contains("client-extra")) vanilla = new ZipFile(part);
        world = new Audit.World(new CityColumn()).furnish();
        cx = (int) Math.floor(shot.x); cz = (int) Math.floor(shot.z);
        cells = new short[SIDE*SIDE*384];
        var ids = new HashMap<BlockState, Integer>();
        palette.add(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()); ids.put(palette.get(0),0);
        var city = new CityColumn();
        for (int x=cx-R; x<=cx+R; x++) for (int z=cz-R; z<=cz+R; z++) {
            var column = HomePlan.lot(x,z) != 0 ? world.column(x,z) : city.build(x,z);
            for (int y=-64; y<320; y++) {
                var s = column[y+64];
                int id = ids.computeIfAbsent(s,k -> { palette.add(k); return palette.size()-1; });
                cells[index(x,y,z)] = (short) id;
            }
        }
        int n = palette.size();
        shapes = new List[n]; opaque = new boolean[n]; dim = new int[n];
        for (int i=0; i<n; i++) {
            var s = palette.get(i);
            shapes[i] = shape(s);
            opaque[i] = s.isSolidRender(EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
            dim[i] = s.getLightBlock(EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
        }
        for (int x=cx-40; x<=cx+40; x++) for (int z=cz-40; z<=cz+40; z++) for (int y=-64; y<320; y++) {
            int id = cell(x,y,z);
            if (id == 0 || opaque[id]) continue;
            for (var e : shapes[id]) {
                boolean big = false;
                for (int a=0; a<3; a++) big |= e.lo[a] < -.1 || e.hi[a] > 16.1;
                if (!big) continue;
                var p = new Placed(); p.x = x; p.y = y; p.z = z; p.e = e;
                for (int i=-1; i<=1; i++) for (int j=-1; j<=1; j++) for (int k=-1; k<=1; k++)
                    if (i != 0 || j != 0 || k != 0) spill.computeIfAbsent(key(x+i,y+j,z+k),q -> new ArrayList<>()).add(p);
            }
        }
        lx = cx; ly = (int) Math.floor(shot.y); lz = cz;
        int cube = 2*LB+1;
        blockLight = new byte[cube*cube*cube]; skyLight = new byte[cube*cube*cube];
        for (int x=lx-LB; x<=lx+LB; x++) for (int z=lz-LB; z<=lz+LB; z++) {
            boolean open = true;
            for (int y=319; y>=ly-LB; y--) {
                int id = cell(x,y,z);
                open &= dim[id] == 0;
                if (y > ly+LB) continue;
                blockLight[li(x,y,z)] = (byte) palette.get(id).getLightEmission();
                if (open) skyLight[li(x,y,z)] = 15;
            }
        }
        flood(blockLight); flood(skyLight);

        int ss = 2;
        var image = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        double yaw = Math.toRadians(shot.yaw), pitch = Math.toRadians(shot.pitch), t = Math.tan(Math.toRadians(shot.fov)/2);
        double[] f = {-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch)};
        double[] r = {-Math.cos(yaw),0,-Math.sin(yaw)};
        double[] up = {r[1]*f[2]-r[2]*f[1],r[2]*f[0]-r[0]*f[2],r[0]*f[1]-r[1]*f[0]};
        IntStream.range(0,h).parallel().forEach(py -> {
            for (int px=0; px<w; px++) {
                double[] sum = new double[3];
                for (int i=0; i<ss*ss; i++) {
                    double sx = ((px+(i%ss+.5)/ss)/w*2-1)*t, sy = (1-(py+(i/ss+.5)/ss)/h*2)*t*h/w;
                    double[] d = {f[0]+r[0]*sx+up[0]*sy,f[1]+r[1]*sx+up[1]*sy,f[2]+r[2]*sx+up[2]*sy};
                    double len = Math.sqrt(d[0]*d[0]+d[1]*d[1]+d[2]*d[2]);
                    for (int a=0; a<3; a++) d[a] /= len;
                    double[] c = trace(d);
                    for (int a=0; a<3; a++) sum[a] += Math.min(1,c[a]);
                }
                int rgb = 0;
                for (int a=0; a<3; a++) rgb = rgb << 8 | (int) Math.round(255*Math.min(1,sum[a]/(ss*ss)));
                image.setRGB(px,py,rgb);
            }
        });
        var out = new File(args[3]);
        if (out.getParentFile() != null) out.getParentFile().mkdirs();
        ImageIO.write(image,"png",out);
        System.out.println("wrote "+out);
        System.exit(0);
    }

    static double[] sky(double[] d) {
        double k = Math.max(0,Math.min(1,d[1]*1.7+.06));
        k = Math.pow(k,.6);
        return new double[]{(.80-.30*k)*shot.sky,(.85-.20*k)*shot.sky,(.87-.02*k)*shot.sky};
    }

    static final class Hit { double t; double[] c; double a; }

    static double[] trace(double[] d) {
        double[] o = {shot.x,shot.y,shot.z};
        int[] p = {(int) Math.floor(o[0]),(int) Math.floor(o[1]),(int) Math.floor(o[2])}, step = new int[3];
        double[] next = new double[3], delta = new double[3];
        for (int a=0; a<3; a++) {
            step[a] = d[a] > 0 ? 1 : -1;
            delta[a] = Math.abs(1/d[a]);
            next[a] = (d[a] > 0 ? p[a]+1-o[a] : o[a]-p[a])*delta[a];
        }
        double[] out = new double[3];
        double left = 1, enter = 0;
        while (within(p[0],p[1],p[2])) {
            double exit = Math.min(next[0],Math.min(next[1],next[2]));
            int id = cell(p[0],p[1],p[2]);
            List<Hit> hits = null;
            if (id != 0 && !shapes[id].isEmpty()) {
                hits = new ArrayList<>();
                for (var e : shapes[id]) hit(e,p[0],p[1],p[2],o,d,enter-1e-6,exit+1e-6,id,hits);
            }
            if (enter < 60) {
                var extra = spill.get(key(p[0],p[1],p[2]));
                if (extra != null) {
                    if (hits == null) hits = new ArrayList<>();
                    for (var q : extra) hit(q.e,q.x,q.y,q.z,o,d,enter-1e-6,exit+1e-6,cell(q.x,q.y,q.z),hits);
                }
            }
            if (hits != null && !hits.isEmpty()) {
                hits.sort(Comparator.comparingDouble(q -> q.t));
                for (var q : hits) {
                    double fog = 1-Math.exp(-Math.pow(q.t/330,1.6));
                    double[] s = sky(new double[]{d[0],Math.max(0,d[1]*.3),d[2]});
                    for (int a=0; a<3; a++) out[a] += left*q.a*(q.c[a]*(1-fog)+s[a]*fog);
                    left *= 1-q.a;
                    if (left < .01) return out;
                }
            }
            int a = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            enter = next[a];
            next[a] += delta[a];
            p[a] += step[a];
        }
        double[] s = sky(d);
        for (int a=0; a<3; a++) out[a] += left*s[a];
        return out;
    }

    static double[] turn(double[] v, int axis, double cos, double sin) {
        return switch (axis) {
            case 0 -> new double[]{v[0],v[1]*cos-v[2]*sin,v[1]*sin+v[2]*cos};
            case 1 -> new double[]{v[0]*cos+v[2]*sin,v[1],-v[0]*sin+v[2]*cos};
            default -> new double[]{v[0]*cos-v[1]*sin,v[0]*sin+v[1]*cos,v[2]};
        };
    }

    static void hit(Element e, int x, int y, int z, double[] o, double[] d, double from, double to, int id, List<Hit> hits) {
        double[] p = {(o[0]-x)*16-8,(o[1]-y)*16-8,(o[2]-z)*16-8}, q = {d[0]*16,d[1]*16,d[2]*16};
        // Undo the state's clockwise turns, then the element's own rotation.
        double ry = Math.toRadians(e.ry), rx = Math.toRadians(e.rx);
        if (e.ry != 0) { p = turn(p,1,Math.cos(ry),Math.sin(ry)); q = turn(q,1,Math.cos(ry),Math.sin(ry)); }
        if (e.rx != 0) { p = turn(p,0,Math.cos(rx),Math.sin(rx)); q = turn(q,0,Math.cos(rx),Math.sin(rx)); }
        for (int a=0; a<3; a++) p[a] += 8;
        double[] pe = p, qe = q;
        if (e.axis >= 0) {
            pe = turn(new double[]{p[0]-e.origin[0],p[1]-e.origin[1],p[2]-e.origin[2]},e.axis,e.cos,-e.sin);
            qe = turn(q,e.axis,e.cos,-e.sin);
            for (int a=0; a<3; a++) { if (a != e.axis) { pe[a] /= e.stretch; qe[a] /= e.stretch; } pe[a] += e.origin[a]; }
        }
        double near = -1e9, far = 1e9;
        int side = -1, back = -1;
        for (int a=0; a<3; a++) {
            double lo = (e.lo[a]-pe[a])/qe[a], hi = (e.hi[a]-pe[a])/qe[a];
            boolean flip = lo > hi;
            if (flip) { double s = lo; lo = hi; hi = s; }
            int base = a == 1 ? 0 : a == 2 ? 2 : 4;
            if (lo > near) { near = lo; side = base+(flip ? 1 : 0); }
            if (hi < far) { far = hi; back = base+(flip ? 0 : 1); }
        }
        if (near > far+1e-9) return;
        if (near >= from && near <= to && near > .02) face(e,side,near,pe,qe,o,d,id,hits);
    }

    static void face(Element e, int side, double t, double[] p, double[] q, double[] o, double[] d, int id, List<Hit> hits) {
        var f = e.faces[side];
        if (f == null) return;
        double[] at = {p[0]+q[0]*t,p[1]+q[1]*t,p[2]+q[2]*t}, k = new double[3];
        for (int a=0; a<3; a++) k[a] = e.hi[a] == e.lo[a] ? 0 : (at[a]-e.lo[a])/(e.hi[a]-e.lo[a]);
        double u = switch (side) { case 0,1 -> k[0]; case 2 -> 1-k[0]; case 3 -> k[0]; case 4 -> k[2]; default -> 1-k[2]; };
        double v = switch (side) { case 0 -> 1-k[2]; case 1 -> k[2]; default -> 1-k[1]; };
        int tx = Math.max(0,Math.min(f.tw-1,(int) ((f.u0+(f.u1-f.u0)*u)/16*f.tw)));
        int ty = Math.max(0,Math.min(f.th-1,(int) ((f.v0+(f.v1-f.v0)*v)/16*f.th)));
        int argb = f.px[ty*f.tw+tx];
        double alpha = (argb >>> 24)/255.;
        if (alpha < .02) return;
        double[] n = {0,0,0};
        n[side < 2 ? 1 : side < 4 ? 2 : 0] = side%2 == 0 ? -1 : 1;
        if (e.axis >= 0) n = turn(n,e.axis,e.cos,e.sin);
        if (e.rx != 0) { double r = Math.toRadians(e.rx); n = turn(n,0,Math.cos(r),-Math.sin(r)); }
        if (e.ry != 0) { double r = Math.toRadians(e.ry); n = turn(n,1,Math.cos(r),-Math.sin(r)); }
        double[] w = {o[0]+d[0]*t,o[1]+d[1]*t,o[2]+d[2]*t};
        if (f.cull && palette.get(id).getBlock() instanceof net.minecraft.world.level.block.AbstractGlassBlock glass) {
            int beyond = cell((int) Math.floor(w[0]+n[0]*.5),(int) Math.floor(w[1]+n[1]*.5),(int) Math.floor(w[2]+n[2]*.5));
            if (opaque[beyond] || palette.get(beyond).is(glass)) return;
        }
        boolean bright = f.glow >= 14 || palette.get(id).emissiveRendering(EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
        // The game picks one of four shades from the nearest axis. Blend them for turned boxes as its quads would.
        double shade = bright || !e.shade ? 1 : n[1]*n[1]*(n[1] > 0 ? 1 : .5)+n[2]*n[2]*.8+n[0]*n[0]*.6;
        double[] light = bright ? new double[]{1,1,1} : light(w,n,f.glow);
        var h = new Hit();
        h.t = t;
        h.a = alpha;
        double[] tint = f.tint ? new double[]{.47,.67,.33} : new double[]{1,1,1};
        h.c = new double[3];
        for (int a=0; a<3; a++) h.c[a] = (argb >> 16-8*a & 255)/255.*shade*light[a]*tint[a];
        hits.add(h);
    }

    static double curve(double l) { l /= 15; return l/(4-3*l); }

    static double[] light(double[] w, double[] n, int glow) {
        double[] p = {w[0]+n[0]*.51-.5,w[1]+n[1]*.51-.5,w[2]+n[2]*.51-.5};
        int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
        double block = 0, sky = 0, sum = 0, shade = 0;
        boolean near = lit(x,y,z) && lit(x+1,y+1,z+1);
        for (int i=0; i<8; i++) {
            int a = x+(i&1), b = y+(i>>1&1), c = z+(i>>2);
            double k = ((i&1) == 1 ? p[0]-x : 1-p[0]+x)*((i>>1&1) == 1 ? p[1]-y : 1-p[1]+y)*((i>>2) == 1 ? p[2]-z : 1-p[2]+z);
            if (near) {
                boolean shut = opaque[cell(a,b,c)];
                shade += k*(shut ? .2 : 1);
                if (shut) continue;
                block += k*blockLight[li(a,b,c)];
                sky += k*skyLight[li(a,b,c)];
                sum += k;
            }
        }
        if (!near) { // Distant towers: daylight by height, as the street canyons darken.
            double day = Math.max(.35,Math.min(1,.45+(w[1]+20)/150));
            return new double[]{day*shot.sky,day*shot.sky,day*shot.sky};
        }
        if (sum > 0) { block /= sum; sky /= sum; }
        block = Math.max(block,glow);
        double l = curve(block), s = curve(sky)*.95*shot.sky;
        double g = l*((l*.6+.4)*.6+.4), b = l*(l*l*.6+.4);
        double[] out = {l*1.5+s,g*1.5+s,b*1.5+s};
        for (int a=0; a<3; a++) {
            double v = Math.min(1,out[a]);
            v = .11+.89*v;
            v = v*.96+.03;
            double bright = 1-Math.pow(1-v,4);
            v = v*.5+bright*.5; // Default brightness setting.
            out[a] = v*shade;
        }
        return out;
    }
}

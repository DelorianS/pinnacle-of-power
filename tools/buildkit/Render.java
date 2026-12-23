import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;
import java.util.zip.*;

/**
 * Draws a Minecraft structure file with the game's own block models and textures. Starts no game and needs no libraries.
 * Run through buildkit.py, or: java Render.java job.json
 */
public class Render {
    // ------------------------------------------------------------------ input

    /** Small JSON reader: objects are LinkedHashMap, arrays are ArrayList, numbers are Double. */
    static final class Json {
        final String s; int i;
        Json(String s) { this.s = s; }
        static Object parse(String s) { return new Json(s).value(); }
        void space() { while (i < s.length() && (Character.isWhitespace(s.charAt(i)) || s.charAt(i) == '﻿')) i++; }
        Object value() {
            space();
            char c = s.charAt(i);
            if (c == '{') {
                var m = new LinkedHashMap<String, Object>(); i++;
                for (space(); s.charAt(i) != '}'; space()) {
                    if (s.charAt(i) == ',') { i++; continue; }
                    String k = string(); space(); i++;
                    m.put(k,value());
                }
                i++; return m;
            }
            if (c == '[') {
                var l = new ArrayList<Object>(); i++;
                for (space(); s.charAt(i) != ']'; space()) { if (s.charAt(i) == ',') { i++; continue; } l.add(value()); }
                i++; return l;
            }
            if (c == '"') return string();
            int from = i;
            while (i < s.length() && ",]} \t\r\n".indexOf(s.charAt(i)) < 0) i++;
            String w = s.substring(from,i);
            return switch (w) { case "true" -> true; case "false" -> false; case "null" -> null; default -> Double.valueOf(w); };
        }
        String string() {
            var b = new StringBuilder();
            for (i++; s.charAt(i) != '"'; i++) {
                char c = s.charAt(i);
                if (c != '\\') { b.append(c); continue; }
                c = s.charAt(++i);
                if (c == 'u') { b.append((char) Integer.parseInt(s.substring(i+1,i+5),16)); i += 4; }
                else b.append(c == 'n' ? '\n' : c == 't' ? '\t' : c);
            }
            i++; return b.toString();
        }
    }

    static Object nbt(DataInputStream in, int type) throws IOException {
        switch (type) {
            case 1: return in.readByte();
            case 2: return in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return in.readFloat();
            case 6: return in.readDouble();
            case 7: { byte[] b = new byte[in.readInt()]; in.readFully(b); return b; }
            case 8: return in.readUTF();
            case 9: { int t = in.readByte(), n = in.readInt(); var l = new ArrayList<Object>(n); for (int i=0; i<n; i++) l.add(nbt(in,t)); return l; }
            case 10: { var m = new LinkedHashMap<String, Object>(); for (int t; (t = in.readByte()) != 0;) { String k = in.readUTF(); m.put(k,nbt(in,t)); } return m; }
            case 11: { int[] a = new int[in.readInt()]; for (int i=0; i<a.length; i++) a[i] = in.readInt(); return a; }
            case 12: { long[] a = new long[in.readInt()]; for (int i=0; i<a.length; i++) a[i] = in.readLong(); return a; }
            default: throw new IOException("bad tag "+type);
        }
    }

    @SuppressWarnings("unchecked") static Map<String, Object> map(Object o) { return (Map<String, Object>) o; }
    @SuppressWarnings("unchecked") static List<Object> list(Object o) { return (List<Object>) o; }
    static double num(Object o) { return ((Number) o).doubleValue(); }
    static double num(Map<String, Object> m, String k, double d) { return m.get(k) == null ? d : num(m.get(k)); }
    static double[] vec(Object o) { return list(o).stream().mapToDouble(Render::num).toArray(); }

    // ------------------------------------------------------------------ assets

    static final List<ZipFile> jars = new ArrayList<>();
    static final List<Path> folders = new ArrayList<>();
    static final Set<String> missing = new TreeSet<>();

    static InputStream open(String path) throws IOException {
        for (var f : folders) if (Files.exists(f.resolve(path))) return Files.newInputStream(f.resolve(path));
        for (var z : jars) { var e = z.getEntry("assets/"+path); if (e != null) return z.getInputStream(e); }
        return null;
    }
    static String path(String kind, String id, String ext) {
        int c = id.indexOf(':');
        return (c < 0 ? "minecraft" : id.substring(0,c))+"/"+kind+"/"+id.substring(c+1)+ext;
    }
    static final Map<String, Object> JSONS = new HashMap<>();
    static Map<String, Object> json(String kind, String id) throws IOException {
        String p = path(kind,id,".json");
        if (!JSONS.containsKey(p)) try (var in = open(p)) {
            JSONS.put(p,in == null ? null : Json.parse(new String(in.readAllBytes(),StandardCharsets.UTF_8)));
        }
        return map(JSONS.get(p));
    }

    static final class Tex {
        int w, h;
        float[] rgb, a;
        int[] specular, normal;
        boolean solid = true;
    }
    static boolean loadMaps, labPbr;

    // Read packed channels without the sRGB conversion used for the colour texture.
    static int[] companion(String id, String suffix, Tex t) throws IOException {
        try (var in = open(path("textures",id,suffix+".png"))) {
            if (in == null) return null;
            var map = ImageIO.read(in);
            if (map == null || map.getWidth()!=t.w || map.getHeight()<t.h) return null;
            return map.getRGB(0,0,t.w,t.h,null,0,t.w);
        }
    }
    static final Map<String, Tex> TEX = new HashMap<>();
    static Tex texture(String id) throws IOException {
        var t = TEX.get(id);
        if (t != null) return t;
        BufferedImage im = null;
        try (var in = open(path("textures",id,".png"))) { if (in != null) im = ImageIO.read(in); }
        if (im == null) { missing.add("texture "+id); im = new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB); im.setRGB(0,0,0xFFFF00FF); }
        t = new Tex(); t.w = im.getWidth();
        t.h = id.contains("entity/") ? im.getHeight() : Math.min(im.getHeight(),im.getWidth()); // first animation frame
        t.rgb = new float[t.w*t.h*3]; t.a = new float[t.w*t.h];
        for (int y=0; y<t.h; y++) for (int x=0; x<t.w; x++) {
            int c = im.getRGB(x,y), k = y*t.w+x;
            t.a[k] = (c >>> 24)/255f;
            if (t.a[k] < .99f) t.solid = false;
            for (int i=0; i<3; i++) t.rgb[k*3+i] = (float) linear((c >> 16-8*i & 255)/255.);
        }
        if (loadMaps) {
            t.specular = companion(id,"_s",t);
            if (t.specular!=null) t.normal = companion(id,"_n",t);
        }
        TEX.put(id,t);
        return t;
    }
    static double linear(double v) { return v <= .04045 ? v/12.92 : Math.pow((v+.055)/1.055,2.4); }
    static double gamma(double v) { v = Math.max(0,v); return v <= .0031308 ? v*12.92 : 1.055*Math.pow(v,1/2.4)-.055; }

    // ------------------------------------------------------------------ block models

    /** A textured rectangle: corner p, edges u and v, texture coordinates t + a*tu + b*tv. */
    static final class Quad {
        double[] p, u, v, n; double uu, vv;
        double[] t, tu, tv;
        Tex tex; float[] tint; int cull = -1; double glow; boolean shade = true;
        Quad finish() {
            n = cross(v,u); double l = Math.sqrt(dot(n,n)); for (int i=0; i<3; i++) n[i] /= l;
            uu = dot(u,u); vv = dot(v,v); return this;
        }
        Quad at(int x, int y, int z) {
            var q = new Quad();
            q.p = new double[]{p[0]+x,p[1]+y,p[2]+z};
            q.u = u; q.v = v; q.n = n; q.uu = uu; q.vv = vv; q.t = t; q.tu = tu; q.tv = tv; q.tex = tex; q.tint = tint; q.cull = cull; q.glow = glow; q.shade = shade;
            return q;
        }
    }
    static double dot(double[] a, double[] b) { return a[0]*b[0]+a[1]*b[1]+a[2]*b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]}; }
    static double[] sub(double[] a, double[] b) { return new double[]{a[0]-b[0],a[1]-b[1],a[2]-b[2]}; }
    static double[] turn(double[] v, int axis, double cos, double sin) {
        return switch (axis) {
            case 0 -> new double[]{v[0],v[1]*cos-v[2]*sin,v[1]*sin+v[2]*cos};
            case 1 -> new double[]{v[0]*cos+v[2]*sin,v[1],-v[0]*sin+v[2]*cos};
            default -> new double[]{v[0]*cos-v[1]*sin,v[0]*sin+v[1]*cos,v[2]};
        };
    }

    static final List<String> SIDES = List.of("down","up","north","south","west","east");
    static final int[][] STEP = {{0,-1,0},{0,1,0},{0,0,-1},{0,0,1},{-1,0,0},{1,0,0}};
    static int side(double[] n) {
        for (int i=0; i<6; i++) if (n[0]*STEP[i][0]+n[1]*STEP[i][1]+n[2]*STEP[i][2] > .999) return i;
        return -1;
    }
    /** Top left, top right and bottom left of a box face as its texture sees it. */
    static double[][] corners(int d, double[] a, double[] b) {
        return switch (d) {
            case 0 -> new double[][]{{a[0],a[1],b[2]},{b[0],a[1],b[2]},{a[0],a[1],a[2]}};
            case 1 -> new double[][]{{a[0],b[1],a[2]},{b[0],b[1],a[2]},{a[0],b[1],b[2]}};
            case 2 -> new double[][]{{b[0],b[1],a[2]},{a[0],b[1],a[2]},{b[0],a[1],a[2]}};
            case 3 -> new double[][]{{a[0],b[1],b[2]},{b[0],b[1],b[2]},{a[0],a[1],b[2]}};
            case 4 -> new double[][]{{a[0],b[1],a[2]},{a[0],b[1],b[2]},{a[0],a[1],a[2]}};
            default -> new double[][]{{b[0],b[1],b[2]},{b[0],b[1],a[2]},{b[0],a[1],b[2]}};
        };
    }
    static double[] project(int d, double[] p) {
        double x = p[0]*16, y = p[1]*16, z = p[2]*16;
        return switch (d) {
            case 0 -> new double[]{x,16-z}; case 1 -> new double[]{x,z}; case 2 -> new double[]{16-x,16-y};
            case 3 -> new double[]{x,16-y}; case 4 -> new double[]{z,16-y}; default -> new double[]{16-z,16-y};
        };
    }
    static double[] spin(double[] p, double rx, double ry) {
        double[] q = {p[0]-.5,p[1]-.5,p[2]-.5};
        if (rx != 0) { double r = Math.toRadians(rx); q = turn(q,0,Math.cos(r),-Math.sin(r)); }
        if (ry != 0) { double r = Math.toRadians(ry); q = turn(q,1,Math.cos(r),-Math.sin(r)); }
        for (int i=0; i<3; i++) q[i] += .5;
        return q;
    }

    static void model(String id, double rx, double ry, boolean lock, float[] tint, double glow, List<Quad> out) throws IOException {
        var textures = new HashMap<String, String>();
        List<Object> elements = null;
        for (String at = id; at != null && !at.contains("builtin");) {
            var m = json("models",at);
            if (m == null) { missing.add("model "+at); return; }
            if (m.containsKey("textures")) map(m.get("textures")).forEach((k,v) -> textures.putIfAbsent(k,String.valueOf(v)));
            if (elements == null && m.containsKey("elements")) elements = list(m.get("elements"));
            at = (String) m.get("parent");
        }
        if (elements == null) return;
        for (var item : elements) {
            var o = map(item);
            double[] a = vec(o.get("from")), b = vec(o.get("to"));
            for (int i=0; i<3; i++) { a[i] /= 16; b[i] /= 16; }
            for (var f : map(o.get("faces")).entrySet()) {
                var j = map(f.getValue());
                int d = SIDES.indexOf(f.getKey());
                String t = (String) j.get("texture");
                for (int hop=0; t != null && t.startsWith("#") && hop < 9; hop++) t = textures.get(t.substring(1));
                if (t == null) { missing.add("texture slot in "+id); continue; }
                double[][] c = corners(d,a,b);
                double[] uv = j.containsKey("uv") ? vec(j.get("uv")) : null;
                if (uv == null) { double[] p = project(d,c[0]), r = project(d,c[1]), s = project(d,c[2]); uv = new double[]{p[0],p[1],r[0],s[1]}; }
                double[][] ring = {{uv[0],uv[1]},{uv[0],uv[3]},{uv[2],uv[3]},{uv[2],uv[1]}}; // from top left, against the clock
                int rot = (int) num(j,"rotation",0)/90;
                double[][] w = {ring[rot%4],ring[(3+rot)%4],ring[(1+rot)%4]};
                if (o.containsKey("rotation")) {
                    var r = map(o.get("rotation"));
                    double[] mid = vec(r.get("origin"));
                    int axis = "xyz".indexOf((String) r.get("axis"));
                    double g = Math.toRadians(num(r.get("angle"))), k = Boolean.TRUE.equals(r.get("rescale")) ? 1/Math.cos(g) : 1;
                    for (int i=0; i<3; i++) {
                        double[] q = {c[i][0]-mid[0]/16,c[i][1]-mid[1]/16,c[i][2]-mid[2]/16};
                        q = turn(q,axis,Math.cos(g),Math.sin(g));
                        for (int x=0; x<3; x++) c[i][x] = q[x]*(x == axis ? 1 : k)+mid[x]/16;
                    }
                }
                for (int i=0; i<3; i++) c[i] = spin(c[i],rx,ry);
                var q = new Quad();
                q.p = c[0]; q.u = sub(c[1],c[0]); q.v = sub(c[2],c[0]);
                if (dot(q.u,q.u) < 1e-12 || dot(q.v,q.v) < 1e-12) continue;
                q.finish();
                int way = side(q.n);
                if (lock && way >= 0) for (int i=0; i<3; i++) w[i] = project(way,c[i]);
                q.t = w[0]; q.tu = new double[]{w[1][0]-w[0][0],w[1][1]-w[0][1]}; q.tv = new double[]{w[2][0]-w[0][0],w[2][1]-w[0][1]};
                q.tex = texture(t);
                if (j.containsKey("tintindex")) q.tint = tint;
                if (j.containsKey("cullface")) q.cull = way;
                q.glow = glow;
                q.shade = !Boolean.FALSE.equals(o.get("shade"));
                out.add(q);
            }
        }
    }

    /** Plain textured box in sixteenths, for things the game draws as entities. */
    static void box(String tex, double[] a, double[] b, double ry, List<Quad> out) throws IOException {
        double[] lo = {a[0]/16,a[1]/16,a[2]/16}, hi = {b[0]/16,b[1]/16,b[2]/16};
        for (int d=0; d<6; d++) {
            double[][] c = corners(d,lo,hi), w = {project(d,c[0]),project(d,c[1]),project(d,c[2])};
            add(tex,c,w,ry,out);
        }
    }
    static Quad add(String tex, double[][] c, double[][] w, double ry, List<Quad> out) throws IOException {
        for (int i=0; i<3; i++) c[i] = spin(c[i],0,ry);
        var q = new Quad();
        q.p = c[0]; q.u = sub(c[1],c[0]); q.v = sub(c[2],c[0]); q.finish();
        q.t = w[0]; q.tu = new double[]{w[1][0]-w[0][0],w[1][1]-w[0][1]}; q.tv = new double[]{w[2][0]-w[0][0],w[2][1]-w[0][1]};
        q.tex = texture(tex);
        out.add(q);
        return q;
    }
    interface Move { double[] to(double[] p); }
    /** Box unwrapped the way entity models are. Texture size and box are in texels. */
    static void skin(String tex, double size, double u, double v, double[] at, double w, double h, double d, double ry, Move move, List<Quad> out) throws IOException {
        double x0 = at[0], y0 = at[1], z0 = at[2], x1 = x0+w, y1 = y0+h, z1 = z0+d;
        double[][] k = {{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1},{x0,y0,z0}};
        double f5 = u+d, f6 = f5+w, f7 = f6+w, f8 = f6+d, f9 = f8+w, g1 = v+d, g2 = g1+h;
        int[][] faces = {{4,3,7},{1,2,6},{7,3,6},{0,7,2},{4,0,1},{3,4,5}};
        double[][] uv = {{f5,v,f6,g1},{f6,g1,f7,v},{u,g1,f5,g2},{f5,g1,f6,g2},{f6,g1,f8,g2},{f8,g1,f9,g2}};
        for (int i=0; i<6; i++) {
            double[][] c = new double[3][];
            int[] f = faces[i];
            c[0] = k[f[1]]; c[1] = k[f[0]]; c[2] = k[f[2]];
            for (int j=0; j<3; j++) { c[j] = new double[]{c[j][0]/16,c[j][1]/16,c[j][2]/16}; if (move != null) c[j] = move.to(c[j]); }
            double s = 16/size;
            double[] r = uv[i];
            var q = add(tex,c,new double[][]{{r[0]*s,r[1]*s},{r[2]*s,r[1]*s},{r[0]*s,r[3]*s}},ry,out);
            double[] mid = {0,0,0};
            for (var p : k) { double[] m = {p[0]/16,p[1]/16,p[2]/16}; if (move != null) m = move.to(m); m = spin(m,0,ry); for (int x=0; x<3; x++) mid[x] += m[x]/8; }
            if (dot(q.n,sub(q.p,mid)) < 0) for (int x=0; x<3; x++) q.n[x] = -q.n[x]; // mirrored faces still point out
        }
    }

    static double yaw(String facing) { return switch (facing == null ? "south" : facing) { case "west" -> 90; case "north" -> 180; case "east" -> 270; default -> 0; }; }

    static boolean entity(String name, Map<String, String> p, List<Quad> out) throws IOException {
        double y = yaw(p.get("facing"));
        if (p.containsKey("rotation")) y = Integer.parseInt(p.get("rotation"))*22.5;
        if (name.endsWith("_bed")) {
            boolean head = "head".equals(p.get("part"));
            String tex = "entity/bed/"+name.substring(0,name.length()-4);
            double r = Math.toRadians(180+y);
            Move lie = q -> {
                double a = q[0]-.5, b = q[1]-.5, x = a*Math.cos(r)-b*Math.sin(r)+.5, z = a*Math.sin(r)+b*Math.cos(r)+.5;
                return new double[]{x,.5625-q[2],z};
            };
            skin(tex,64,0,head ? 0 : 22,new double[]{0,0,0},16,16,6,0,lie,out);
            double z = head ? 0 : 13;
            for (int i=0; i<2; i++) skin(tex,64,50,head ? i*12+6 : i*12,new double[]{i*13,z,6},3,3,3,0,lie,out);
            return true;
        }
        if (name.equals("chest") || name.equals("trapped_chest") || name.equals("ender_chest")) {
            String type = p.getOrDefault("type","single");
            String tex = "entity/chest/"+(name.startsWith("ender") ? "ender" : name.startsWith("trapped") ? "trapped" : "normal")+(type.equals("single") ? "" : "_"+type);
            double x = type.equals("left") ? 0 : 1, w = type.equals("single") ? 14 : 15;
            skin(tex,64,0,19,new double[]{x,0,1},w,10,14,y,null,out);
            skin(tex,64,0,0,new double[]{x,9,1},w,5,14,y,null,out);
            double lx = type.equals("single") ? 7 : type.equals("left") ? 0 : 15;
            skin(tex,64,0,0,new double[]{lx,7,15},type.equals("single") ? 2 : 1,4,1,y,null,out);
            return true;
        }
        if (name.equals("decorated_pot")) {
            box("entity/decorated_pot/decorated_pot_side",new double[]{1,0,1},new double[]{15,16,15},y,out);
            box("block/terracotta",new double[]{5,16,5},new double[]{11,17,11},y,out);
            box("block/terracotta",new double[]{4,17,4},new double[]{12,20,12},y,out);
            return true;
        }
        if (name.equals("bell")) {
            skin("entity/bell/bell_body",32,0,0,new double[]{5,6,5},6,7,6,0,null,out);
            skin("entity/bell/bell_body",32,0,13,new double[]{4,4,4},8,2,8,0,null,out);
            return false; // the frame is an ordinary model
        }
        for (String kind : List.of("_wall_hanging_sign","_hanging_sign","_wall_sign","_sign")) if (name.endsWith(kind)) {
            String wood = name.substring(0,name.length()-kind.length());
            String tex = wood.equals("bamboo") ? "block/bamboo_planks" : "block/"+wood+"_planks";
            if (kind.contains("hanging")) {
                box("block/stripped_"+wood+(wood.equals("crimson") || wood.equals("warped") ? "_stem" : wood.equals("bamboo") ? "_block" : "_log"),new double[]{1,0,7},new double[]{15,10,9},y,out);
                for (double x : new double[]{3,12}) box("block/chain",new double[]{x,10,7.9},new double[]{x+1,16,8.1},y,out);
                if (kind.contains("wall")) box(tex,new double[]{0,14,6},new double[]{16,16,10},y,out);
            } else if (kind.contains("wall")) box(tex,new double[]{0,4.5,0},new double[]{16,12.5,1.75},y,out);
            else { box(tex,new double[]{0,9,7.2},new double[]{16,17,8.8},y,out); box(tex,new double[]{7.3,0,7.3},new double[]{8.7,9,8.7},y,out); }
            return true;
        }
        if (name.endsWith("_banner")) {
            boolean wall = name.endsWith("_wall_banner");
            String tex = "block/"+name.replace("_wall_banner","").replace("_banner","")+"_wool";
            double z = wall ? 1 : 9, top = wall ? 12 : 28;
            box(tex,new double[]{1.5,top-26,z},new double[]{14.5,top,z+.8},y,out);
            box("block/oak_planks",new double[]{1,top,z-.2},new double[]{15,top+1.3,z+1.2},y,out);
            if (!wall) box("block/oak_planks",new double[]{7.3,0,7.3},new double[]{8.7,top,8.7},y,out);
            return true;
        }
        if (name.endsWith("_head") || name.endsWith("_skull")) {
            String tex = name.startsWith("wither") ? "block/coal_block" : name.startsWith("skeleton") ? "block/bone_block_side" : "block/green_wool";
            boolean wall = name.contains("_wall_");
            box(tex,wall ? new double[]{4,4,0} : new double[]{4,0,4},wall ? new double[]{12,12,8} : new double[]{12,8,12},y,out);
            return true;
        }
        return false;
    }

    static float[] hex(String s) {
        int c = Integer.parseInt(s.replace("#",""),16);
        return new float[]{(float) linear((c >> 16 & 255)/255.),(float) linear((c >> 8 & 255)/255.),(float) linear((c & 255)/255.)};
    }
    static float[] grass = hex("91BD59"), foliage = hex("77AB2F");
    static float[] tint(String n) {
        if (n.contains("spruce_leaves")) return hex("619961");
        if (n.contains("birch_leaves")) return hex("80A755");
        if (n.contains("cherry_leaves") || n.contains("azalea_leaves")) return null; // the model asks for a tint, the game gives none
        if (n.contains("leaves") || n.equals("vine")) return foliage;
        if (n.contains("water")) return hex("3F76E4");
        if (n.equals("lily_pad")) return hex("208030");
        if (n.contains("stem")) return hex("E0C71C");
        if (n.equals("redstone_wire")) return hex("6B0000");
        return grass;
    }

    static int emission(String n, Map<String, String> p) {
        if (p.containsKey("lit") && !"true".equals(p.get("lit"))) return 0;
        if (n.contains("candle")) return "true".equals(p.get("lit")) ? 3*Integer.parseInt(p.getOrDefault("candles","1")) : 0;
        if (n.equals("cave_vines") || n.equals("cave_vines_plant")) return "true".equals(p.get("berries")) ? 14 : 0;
        if (n.equals("light")) return Integer.parseInt(p.getOrDefault("level","15"));
        if (n.startsWith("soul_") && (n.contains("lantern") || n.contains("torch") || n.contains("fire"))) return 10;
        if (n.contains("redstone_torch")) return 7;
        if (n.equals("furnace") || n.equals("smoker") || n.equals("blast_furnace")) return p.containsKey("lit") ? 13 : 0;
        if (n.equals("redstone_lamp")) return p.containsKey("lit") ? 15 : 0;
        if (n.endsWith("lantern") || n.endsWith("torch") || n.equals("campfire") || n.equals("glowstone") || n.equals("shroomlight")
                || n.equals("lava") || n.equals("fire") || n.endsWith("froglight") || n.equals("end_rod") || n.equals("beacon") || n.equals("jack_o_lantern")) return n.endsWith("torch") || n.equals("end_rod") ? 14 : 15;
        if (n.endsWith("_beacon")) return 12;
        if (n.equals("route_lamp")) return 9;
        if (n.equals("dispatch_scope")) return 8;
        if (n.equals("flux_spool")) return 10;
        if (n.equals("exhaust_rotor")) return 3;
        if (n.equals("glow_lichen")) return 7;
        if (n.equals("enchanting_table") || n.equals("ender_chest")) return 7;
        if (n.equals("amethyst_cluster")) return 5;
        if (n.equals("magma_block")) return 3;
        if (n.contains("lamp") || n.contains("light") || n.startsWith("glow_panel") || n.endsWith("windows")) return 12; // this mod's fittings
        return 0;
    }

    static boolean when(Map<String, Object> w, Map<String, String> p) {
        if (w.containsKey("OR")) { for (var o : list(w.get("OR"))) if (when(map(o),p)) return true; return false; }
        if (w.containsKey("AND")) { for (var o : list(w.get("AND"))) if (!when(map(o),p)) return false; return true; }
        for (var e : w.entrySet()) if (!Arrays.asList(String.valueOf(e.getValue()).split("\\|")).contains(p.getOrDefault(e.getKey(),e.getKey().equals("facing") ? "north" : e.getKey().equals("flower_amount") ? "1" : "false"))) return false;
        return true;
    }

    /** Every look a state can take. Most have one, grass and stone have several. */
    static final class Looks { List<List<Quad>> all = new ArrayList<>(); boolean cube; int light; String name; }

    static void part(Object v, Map<String, String> p, String n, int light, List<List<Quad>> all) throws IOException {
        var picks = v instanceof List ? list(v) : List.of(v);
        var next = new ArrayList<List<Quad>>();
        for (var old : all) for (var pick : picks) {
            var m = map(pick);
            var quads = new ArrayList<>(old);
            model((String) m.get("model"),num(m,"x",0),num(m,"y",0),Boolean.TRUE.equals(m.get("uvlock")),tint(n),light >= 10 ? 1 : light/15.,quads);
            next.add(quads);
            if (next.size() >= 16) break;
        }
        all.clear(); all.addAll(next);
    }

    static Looks looks(String id, Map<String, String> p) throws IOException {
        var l = new Looks();
        String n = id.substring(id.indexOf(':')+1);
        l.name = n;
        if (n.equals("air") || n.equals("cave_air") || n.equals("void_air") || n.equals("structure_void") || n.equals("barrier") || n.equals("light") || n.equals("jigsaw")) { if (n.equals("light")) l.light = emission(n,p); return l; }
        l.light = emission(n,p);
        var quads = new ArrayList<Quad>();
        // Coruscant neon cases have ordinary block models, despite ending in "_sign".
        boolean neon = id.equals("pinnacleofpower:cyan_sign") || id.equals("pinnacleofpower:orange_sign")
                || id.equals("pinnacleofpower:pink_sign");
        if (neon) l.light = 14;
        if (!neon && entity(n,p,quads)) { l.all.add(quads); return l; }
        if (n.equals("water") || n.equals("lava")) {
            box("block/"+n+"_still",new double[]{0,0,0},new double[]{16,14.2,16},0,quads);
            for (int i=0; i<6; i++) { quads.get(i).cull = i; quads.get(i).tint = n.equals("water") ? tint(n) : null; quads.get(i).glow = l.light/15.; }
            l.all.add(quads); return l;
        }
        l.all.add(quads);
        var b = json("blockstates",id);
        if (b == null) { missing.add("block "+id); box("missing",new double[]{0,0,0},new double[]{16,16,16},0,quads); return l; }
        if (b.containsKey("variants")) {
            Object best = null; int score = -1;
            for (var e : map(b.get("variants")).entrySet()) { // unspecified properties fall to the first match
                int s = 0; boolean ok = true;
                if (!e.getKey().isEmpty()) for (String kv : e.getKey().split(",")) {
                    String[] a = kv.split("=");
                    String have = p.get(a[0]);
                    if (have == null) s += a[1].equals("false") || a[1].equals("straight") || a[1].equals("bottom") || a[1].equals("0") || a[1].equals("y") ? 1 : 0;
                    else if (have.equals(a[1])) s += 2; else ok = false;
                }
                if (ok && s > score) { score = s; best = e.getValue(); }
            }
            if (best == null) { missing.add("state "+id+p); box("missing",new double[]{0,0,0},new double[]{16,16,16},0,quads); return l; }
            part(best,p,n,l.light,l.all);
        } else for (var e : list(b.get("multipart"))) {
            var m = map(e);
            if (!m.containsKey("when") || when(map(m.get("when")),p)) part(m.get("apply"),p,n,l.light,l.all);
        }
        int full = 0;
        for (var q : l.all.get(0)) if (side(q.n) >= 0 && q.uu > .999 && q.vv > .999 && q.tex.solid) full |= 1 << side(q.n);
        l.cube = full == 63;
        return l;
    }

    // ------------------------------------------------------------------ scene

    static int nx, ny, nz;
    static Looks[] palette; static int[] blocks; // the whole structure
    static double[] origin = {0,0,0};

    static final class Scene {
        Quad[][] cells = new Quad[nx*ny*nz][];
        boolean[] opaque = new boolean[nx*ny*nz];
        byte[] light = new byte[nx*ny*nz], sky = new byte[nx*ny*nz];
    }
    static int at(int x, int y, int z) { return (y*nz+z)*nx+x; }
    static boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz; }
    static Scene scene;

    static Scene build(double[] clip) {
        var s = new Scene();
        int[] keep = blocks.clone();
        if (clip != null) for (int y=0; y<ny; y++) for (int z=0; z<nz; z++) for (int x=0; x<nx; x++)
            if (x < clip[0] || y < clip[1] || z < clip[2] || x > clip[3] || y > clip[4] || z > clip[5]) keep[at(x,y,z)] = -1;
        for (int i=0; i<keep.length; i++) s.opaque[i] = keep[i] >= 0 && palette[keep[i]].cube;
        @SuppressWarnings("unchecked") List<Quad>[] lists = new List[keep.length];
        for (int y=0; y<ny; y++) for (int z=0; z<nz; z++) for (int x=0; x<nx; x++) {
            int id = keep[at(x,y,z)];
            if (id < 0 || palette[id].all.isEmpty()) continue;
            var l = palette[id];
            int pick = Math.floorMod((x*73428767 ^ y*9122569 ^ z*43828631)>>>7,l.all.size());
            for (var q : l.all.get(pick)) {
                if (q.cull >= 0) {
                    int[] d = STEP[q.cull]; int a = x+d[0], b = y+d[1], c = z+d[2];
                    if (in(a,b,c) && keep[at(a,b,c)] >= 0) {
                        var o = palette[keep[at(a,b,c)]];
                        if (o.cube) continue;
                        if (o.name.equals(l.name) && (l.name.contains("glass") || l.name.equals("water"))) continue;
                    }
                }
                var w = q.at(x,y,z);
                double[] lo = new double[3], hi = new double[3];
                for (int i=0; i<3; i++) {
                    lo[i] = w.p[i]+Math.min(0,w.u[i])+Math.min(0,w.v[i]); hi[i] = w.p[i]+Math.max(0,w.u[i])+Math.max(0,w.v[i]);
                }
                int[] own = {x,y,z}, from = new int[3], to = new int[3];
                for (int i=0; i<3; i++) { from[i] = Math.min(own[i],(int) Math.floor(lo[i]+1e-4)); to[i] = Math.max(own[i],(int) Math.floor(hi[i]-1e-4)); }
                for (int a=from[0]; a<=to[0]; a++) for (int b=from[1]; b<=to[1]; b++) for (int c=from[2]; c<=to[2]; c++)
                    if (in(a,b,c)) { int k = at(a,b,c); if (lists[k] == null) lists[k] = new ArrayList<>(); lists[k].add(w); }
            }
        }
        for (int i=0; i<lists.length; i++) if (lists[i] != null) s.cells[i] = lists[i].toArray(new Quad[0]);
        for (int x=0; x<nx; x++) for (int z=0; z<nz; z++) for (int y=ny-1; y>=0 && !s.opaque[at(x,y,z)]; y--) s.sky[at(x,y,z)] = 15;
        for (int i=0; i<keep.length; i++) if (keep[i] >= 0) s.light[i] = (byte) palette[keep[i]].light;
        flood(s.light,s.opaque,false); flood(s.sky,s.opaque,true);
        return s;
    }
    static void flood(byte[] f, boolean[] opaque, boolean edges) {
        var q = new ArrayDeque<int[]>();
        for (int y=0; y<ny; y++) for (int z=0; z<nz; z++) for (int x=0; x<nx; x++) {
            if (edges && (x == 0 || z == 0 || x == nx-1 || z == nz-1) && !opaque[at(x,y,z)]) f[at(x,y,z)] = 15;
            if (f[at(x,y,z)] > 1) q.add(new int[]{x,y,z});
        }
        while (!q.isEmpty()) {
            int[] p = q.poll();
            int l = f[at(p[0],p[1],p[2])]-1;
            for (var d : STEP) {
                int x = p[0]+d[0], y = p[1]+d[1], z = p[2]+d[2];
                if (in(x,y,z) && !opaque[at(x,y,z)] && f[at(x,y,z)] < l) { f[at(x,y,z)] = (byte) l; q.add(new int[]{x,y,z}); }
            }
        }
    }

    // ------------------------------------------------------------------ rays

    static final class Hit { double t; Quad q; int texel; double[] n; boolean plane; }

    static boolean groundOn; static double ground; static Tex groundTex; static float[] groundTint;

    /** Nearest surface past `from`. Texels with no alpha are holes. */
    static Hit cast(double[] o, double[] d, double from, boolean back) {
        double lo = from, hi = 1e9;
        int[] size = {nx,ny,nz};
        for (int a=0; a<3; a++) {
            if (Math.abs(d[a]) < 1e-12) { if (o[a] < 0 || o[a] > size[a]) hi = -1; continue; }
            double p = -o[a]/d[a], q = (size[a]-o[a])/d[a];
            lo = Math.max(lo,Math.min(p,q)); hi = Math.min(hi,Math.max(p,q));
        }
        Hit floor = null;
        if (groundOn && d[1] < -1e-6) {
            double t = (ground-o[1])/d[1], x = o[0]+d[0]*t, z = o[2]+d[2]*t;
            if (t > from) {
                floor = new Hit(); floor.t = t; floor.plane = true; floor.n = new double[]{0,1,0};
                int u = (int) ((x-Math.floor(x))*groundTex.w), v = (int) ((z-Math.floor(z))*groundTex.h);
                floor.texel = Math.min(v,groundTex.h-1)*groundTex.w+Math.min(u,groundTex.w-1);
                if (t < lo && (x < 0 || z < 0 || x > nx || z > nz)) return floor;
            }
        }
        if (lo >= hi) return floor;
        int[] p = new int[3], step = new int[3]; double[] next = new double[3], delta = new double[3];
        for (int a=0; a<3; a++) {
            double at = o[a]+d[a]*(lo+1e-7);
            p[a] = Math.max(0,Math.min(size[a]-1,(int) Math.floor(at)));
            step[a] = d[a] > 0 ? 1 : -1; delta[a] = Math.abs(d[a]) < 1e-12 ? 1e18 : Math.abs(1/d[a]);
            next[a] = Math.abs(d[a]) < 1e-12 ? 1e18 : ((d[a] > 0 ? p[a]+1 : p[a])-o[a])/d[a];
        }
        double enter = lo;
        while (p[0] >= 0 && p[1] >= 0 && p[2] >= 0 && p[0] < nx && p[1] < ny && p[2] < nz) {
            double exit = Math.min(next[0],Math.min(next[1],next[2]));
            var qs = scene.cells[at(p[0],p[1],p[2])];
            if (qs != null) {
                Quad best = null; double bt = exit+1e-6; int texel = 0; boolean flip = false;
                for (var q : qs) {
                    double nd = q.n[0]*d[0]+q.n[1]*d[1]+q.n[2]*d[2];
                    if (nd > -1e-9 && (!back || nd < 1e-9)) continue;
                    double t = ((q.p[0]-o[0])*q.n[0]+(q.p[1]-o[1])*q.n[1]+(q.p[2]-o[2])*q.n[2])/nd;
                    if (t > bt+1e-7 || t < enter-1e-6 || t <= from) continue;
                    double x = o[0]+d[0]*t-q.p[0], y = o[1]+d[1]*t-q.p[1], z = o[2]+d[2]*t-q.p[2];
                    double a = (x*q.u[0]+y*q.u[1]+z*q.u[2])/q.uu, b = (x*q.v[0]+y*q.v[1]+z*q.v[2])/q.vv;
                    if (a < -1e-7 || b < -1e-7 || a > 1+1e-7 || b > 1+1e-7) continue;
                    a = Math.max(1e-6,Math.min(1-1e-6,a)); b = Math.max(1e-6,Math.min(1-1e-6,b));
                    int u = (int) Math.floor((q.t[0]+a*q.tu[0]+b*q.tv[0])/16*q.tex.w), v = (int) Math.floor((q.t[1]+a*q.tu[1]+b*q.tv[1])/16*q.tex.h);
                    int k = Math.max(0,Math.min(q.tex.h-1,v))*q.tex.w+Math.max(0,Math.min(q.tex.w-1,u));
                    if (q.tex.a[k] < .1f) continue;
                    best = q; bt = t; texel = k; flip = nd > 0;
                }
                if (best != null) {
                    var h = new Hit(); h.t = bt; h.q = best; h.texel = texel;
                    h.n = flip ? new double[]{-best.n[0],-best.n[1],-best.n[2]} : best.n;
                    return h;
                }
            }
            int a = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            enter = next[a]; next[a] += delta[a]; p[a] += step[a];
        }
        return floor;
    }

    static double[] sun = {0,1,0}; static double[] sunColor = {3.1,2.55,1.75};
    static double skyPower = 1, fogDistance = 240; static boolean plain;

    static double[] sky(double[] d) {
        double k = Math.pow(Math.max(0,Math.min(1,d[1]*1.25+.05)),.55);
        return new double[]{(.68-.52*k)*skyPower,(.80-.44*k)*skyPower,(.93-.13*k)*skyPower};
    }
    static double seen(double[] p, double[] d) {
        double left = 1, t = 1e-4;
        for (int i=0; i<6; i++) {
            var h = cast(p,d,t,true);
            if (h == null || h.plane) return left;
            left *= 1-h.q.tex.a[h.texel];
            if (left < .05) return 0;
            t = h.t+1e-4;
        }
        return 0;
    }
    static double[] albedo(Hit h) {
        var t = h.plane ? groundTex : h.q.tex; var c = h.plane ? groundTint : h.q.tint;
        double[] a = new double[3];
        for (int i=0; i<3; i++) a[i] = t.rgb[h.texel*3+i]*(c == null ? 1 : c[i]);
        return a;
    }
    /** Torch light and open sky around a surface point, blended between blocks as the game does. */
    static double[] levels(double[] w, double[] n) {
        double[] p = {w[0]+n[0]*.51-.5,w[1]+n[1]*.51-.5,w[2]+n[2]*.51-.5};
        int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]), z = (int) Math.floor(p[2]);
        double l = 0, s = 0, sum = 0, open = 0;
        for (int i=0; i<8; i++) {
            int a = x+(i&1), b = y+(i>>1&1), c = z+(i>>2);
            double k = ((i&1) == 1 ? p[0]-x : 1-p[0]+x)*((i>>1&1) == 1 ? p[1]-y : 1-p[1]+y)*((i>>2) == 1 ? p[2]-z : 1-p[2]+z);
            if (!in(a,b,c)) { s += 15*k; sum += k; open += k; continue; }
            int q = at(a,b,c);
            if (scene.opaque[q]) continue;
            l += k*scene.light[q]; s += k*scene.sky[q]; sum += k; open += k;
        }
        if (sum < 1e-6) return new double[]{0,0,0};
        return new double[]{l/sum,s/sum,.35+.65*open};
    }
    static double glow(double l) { l = Math.min(15,l)/15; return l*l*(.25+.75*l); }
    static final double[] WARM = {1.75,1.32,.86};

    /** Optional LabPBR preview. Approximate one glossy bounce, without parallax or screen-space effects. */
    static void reflect(double[] p, Hit h, double[] d, double[] a, double[] out, SplittableRandom rnd) {
        var q = h.q;
        int spec = q.tex.specular[h.texel];
        double rough = 1-(spec>>16 & 255)/255.;
        int f0 = spec>>8 & 255;
        if (rough>.66 || f0==0) return;
        double[] n = h.n.clone();
        if (q.tex.normal!=null) {
            int normal = q.tex.normal[h.texel];
            double tx = ((normal>>16 & 255)-128)/127., ty = ((normal>>8 & 255)-128)/127.;
            double du = (tx*Math.signum(q.tu[0])-ty*Math.signum(q.tu[1]))/Math.sqrt(q.uu);
            double dv = (tx*Math.signum(q.tv[0])-ty*Math.signum(q.tv[1]))/Math.sqrt(q.vv);
            double nz = Math.sqrt(Math.max(0,1-tx*tx-ty*ty));
            for (int i=0;i<3;i++) n[i] = n[i]*nz+q.u[i]*du+q.v[i]*dv;
        }
        for (int i=0;i<3;i++) n[i] += rough*rough*(rnd.nextDouble()-.5);
        double length = Math.sqrt(dot(n,n));
        if (length<1e-6) return;
        double cosine = Math.min(1,-dot(d,n)/length);
        if (cosine<=0) return;
        double[] ray = new double[3];
        for (int i=0;i<3;i++) ray[i] = d[i]+2*n[i]*cosine/length;
        if (dot(ray,h.n)<=0) return;
        var b = cast(p,ray,1e-4,false);
        double[] light = b==null ? sky(ray) : shade(new double[]{p[0]+ray[0]*b.t,p[1]+ray[1]*b.t,
                p[2]+ray[2]*b.t},b,ray,rnd,0,false);
        double grazing = Math.pow(1-cosine,5);
        for (int i=0;i<3;i++) {
            // Tint the approximate conductor response with the surface colour.
            double base = f0>=230 ? Math.sqrt(a[i]) : f0/255.;
            double weight = (base+(1-base)*grazing)*(1-rough*rough);
            out[i] = out[i]*(1-weight)+light[i]*weight;
        }
    }

    static double[] shade(double[] w, Hit h, double[] d, SplittableRandom r, int rays, boolean deep) {
        double[] a = albedo(h), n = h.n, out = new double[3], lv = levels(w,n);
        double g = h.plane ? 0 : h.q.glow;
        boolean mapped = labPbr && !h.plane && h.q.tex.specular!=null;
        if (mapped) {
            int emission = h.q.tex.specular[h.texel] >>> 24;
            g = emission==255 ? 0 : emission/254.;
        }
        if (plain) {
            double side = h.plane || !h.q.shade ? 1 : n[1]*n[1]*(n[1] > 0 ? 1 : .5)+n[2]*n[2]*.8+n[0]*n[0]*.6;
            double v = Math.max(g >= 1 ? 1 : 0,Math.max(Math.pow(lv[0]/15,1.4),Math.pow(lv[1]/15,1.4)))*.95+.05;
            for (int i=0; i<3; i++) out[i] = a[i]*Math.pow(side*lv[2]*v,2.2);
            return out;
        }
        double[] p = {w[0]+n[0]*1e-4,w[1]+n[1]*1e-4,w[2]+n[2]*1e-4}, e = new double[3];
        double nl = dot(n,sun);
        boolean flat = !h.plane && !h.q.shade; // plants
        if (flat) nl = Math.max(.5,nl);
        if (nl > 0) {
            double[] s = new double[3]; // a wide sun softens the far end of shadows
            for (int i=0; i<3; i++) s[i] = sun[i]+(r.nextDouble()-.5)*.022;
            double v = seen(p,s)*nl;
            for (int i=0; i<3; i++) e[i] += sunColor[i]*v;
        }
        double t = glow(lv[0]);
        for (int i=0; i<3; i++) e[i] += WARM[i]*t*(.55+.45*lv[2]);
        if (!deep) { double s = Math.pow(lv[1]/15,2)*.45*skyPower; e[0] += s*.8; e[1] += s*.9; e[2] += s; }
        else for (int k=0; k<rays; k++) {
            double u = r.nextDouble(), f = 2*Math.PI*r.nextDouble(), m = Math.sqrt(u);
            double[] x = cross(Math.abs(n[1]) < .9 ? new double[]{0,1,0} : new double[]{1,0,0},n);
            double l = Math.sqrt(dot(x,x)); for (int i=0; i<3; i++) x[i] /= l;
            double[] y = cross(n,x), q = new double[3];
            for (int i=0; i<3; i++) q[i] = x[i]*m*Math.cos(f)+y[i]*m*Math.sin(f)+n[i]*Math.sqrt(1-u);
            var b = cast(p,q,1e-4,true);
            double[] c;
            if (b == null) c = sky(new double[]{q[0],Math.max(0,q[1]),q[2]});
            else c = shade(new double[]{p[0]+q[0]*b.t,p[1]+q[1]*b.t,p[2]+q[2]*b.t},b,q,r,0,false);
            for (int i=0; i<3; i++) e[i] += c[i]/rays;
        }
        for (int i=0; i<3; i++) {
            out[i] = a[i]*(e[i]+.012);
            if (g > 0) out[i] += a[i]*g*(deep ? 2.2*(.3+a[0]+a[1]) : .6);
        }
        if (deep && mapped) reflect(p,h,d,a,out,r);
        return out;
    }

    static double[] pixel(double[] o, double[] d, SplittableRandom r, int rays) {
        double[] out = new double[3]; double left = 1, from = 1e-3;
        for (int i=0; i<10; i++) {
            var h = cast(o,d,from,false);
            if (h == null) break;
            double alpha = h.plane ? 1 : h.q.tex.a[h.texel] > .9f ? 1 : h.q.tex.a[h.texel];
            double[] w = {o[0]+d[0]*h.t,o[1]+d[1]*h.t,o[2]+d[2]*h.t};
            double[] c = shade(w,h,d,r,rays,true);
            double fog = plain ? 0 : 1-Math.exp(-Math.pow(h.t/fogDistance,1.7));
            double[] s = sky(new double[]{d[0],.02,d[2]});
            for (int k=0; k<3; k++) out[k] += left*alpha*(c[k]*(1-fog)+s[k]*fog);
            left *= 1-alpha;
            if (left < .02) return out;
            from = h.t+1e-4;
        }
        double[] s = sky(d);
        for (int k=0; k<3; k++) out[k] += left*s[k];
        return out;
    }
    static double tone(double v) { v *= .62; return v*(2.51*v+.03)/(v*(2.43*v+.59)+.14); }

    // ------------------------------------------------------------------ main

    public static void main(String[] args) throws Exception {
        var job = map(Json.parse(Files.readString(Path.of(args[0]))));
        for (var a : list(job.get("assets"))) { var p = Path.of((String) a); if (Files.isDirectory(p)) folders.add(p); else jars.add(new ZipFile(p.toFile())); }
        if (job.get("grass") != null) grass = hex((String) job.get("grass"));
        if (job.get("foliage") != null) foliage = hex((String) job.get("foliage"));
        Map<String, Object> root;
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream((String) job.get("structure")))))) {
            in.readByte(); in.readUTF(); root = map(nbt(in,10));
        }
        double[] size = vec(root.get("size"));
        nx = (int) size[0]; ny = (int) size[1]; nz = (int) size[2];
        loadMaps = list(job.get("shots")).stream().anyMatch(s -> "labpbr".equals(map(s).get("light")));
        var states = list(root.containsKey("palette") ? root.get("palette") : list(root.get("palettes")).get(0));
        palette = new Looks[states.size()];
        for (int i=0; i<palette.length; i++) {
            var s = map(states.get(i)); var p = new TreeMap<String, String>();
            if (s.containsKey("Properties")) map(s.get("Properties")).forEach((k,v) -> p.put(k,String.valueOf(v)));
            palette[i] = looks((String) s.get("Name"),p);
        }
        blocks = new int[nx*ny*nz]; Arrays.fill(blocks,-1);
        for (var b : list(root.get("blocks"))) { var m = map(b); double[] p = vec(m.get("pos")); blocks[at((int) p[0],(int) p[1],(int) p[2])] = ((Number) m.get("state")).intValue(); }
        groundOn = job.get("ground") != null;
        if (groundOn) { ground = num(job.get("ground")); groundTex = texture("block/"+job.getOrDefault("ground_texture","grass_block_top")); groundTint = job.containsKey("ground_texture") ? null : grass; }

        double[] old = null; boolean first = true;
        for (var item : list(job.get("shots"))) {
            var shot = map(item);
            double[] clip = shot.get("clip") == null ? null : vec(shot.get("clip"));
            if (first || !Arrays.equals(clip,old)) scene = build(clip);
            first = false; old = clip;
            labPbr = "labpbr".equals(shot.get("light"));
            plain = "vanilla".equals(shot.get("light")); fogDistance = num(shot,"fog",240);
            double az = Math.toRadians(num(shot,"sun_yaw",num(job,"sun_yaw",-35))), el = Math.toRadians(num(shot,"sun_height",num(job,"sun_height",38)));
            sun = new double[]{-Math.sin(az)*Math.cos(el),Math.sin(el),Math.cos(az)*Math.cos(el)};
            double day = num(shot,"day",1);
            sunColor = new double[]{3.1*day,2.55*day,1.75*day}; skyPower = Math.max(.03,day);
            shoot(shot);
        }
        for (var m : missing) System.out.println("MISSING "+m);
    }

    static void shoot(Map<String, Object> shot) throws IOException {
        int w = (int) num(shot,"w",960), h = (int) num(shot,"h",540), ss = (int) num(shot,"ss",2), rays = (int) num(shot,"rays",3);
        double[] eye = vec(shot.get("pos"));
        double yaw = Math.toRadians(num(shot,"yaw",0)), pitch = Math.toRadians(num(shot,"pitch",0));
        double half = num(shot,"ortho",0)/2, tan = Math.tan(Math.toRadians(num(shot,"fov",60))/2), expose = num(shot,"exposure",1);
        double[] f = {-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch)}, r = {-Math.cos(yaw),0,-Math.sin(yaw)}, up = cross(r,f);
        int[] rgb = new int[w*h];
        IntStream.range(0,h).parallel().forEach(py -> {
            var rnd = new SplittableRandom(py*7919L+17);
            for (int px=0; px<w; px++) {
                double[] sum = new double[3];
                for (int i=0; i<ss*ss; i++) {
                    double sx = (px+(i%ss+.5)/ss)/w*2-1, sy = (1-(py+(i/ss+.5)/ss)/h*2)*h/w;
                    double[] o = eye, d = new double[3];
                    if (half > 0) { o = new double[3]; for (int a=0; a<3; a++) { d[a] = f[a]; o[a] = eye[a]+(r[a]*sx+up[a]*sy)*half; } }
                    else { for (int a=0; a<3; a++) d[a] = f[a]+(r[a]*sx+up[a]*sy)*tan; double l = Math.sqrt(dot(d,d)); for (int a=0; a<3; a++) d[a] /= l; }
                    double[] c = pixel(o,d,rnd,rays);
                    for (int a=0; a<3; a++) sum[a] += Math.min(1,plain ? c[a] : Math.max(0,tone(c[a]*expose)));
                }
                int v = 0;
                for (int a=0; a<3; a++) v = v << 8 | (int) Math.round(255*Math.max(0,Math.min(1,gamma(sum[a]/(ss*ss)))));
                rgb[py*w+px] = v;
            }
        });
        var im = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        im.setRGB(0,0,w,h,rgb,0,w);
        ImageIO.write(im,"png",new File((String) shot.get("out")));
    }
}

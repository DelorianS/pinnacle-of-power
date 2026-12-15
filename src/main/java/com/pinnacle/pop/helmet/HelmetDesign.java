package com.pinnacle.pop.helmet;

import io.netty.handler.codec.DecoderException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Immutable custom 3D helmet specification stored on an item stack. */
public final class HelmetDesign {
    public static final String TAG = "PinnacleHelmet";
    private static final String SHELL_KEY = "S";
    private static final String PARTS_KEY = "P";
    public static final int MAX_PARTS = 24;
    private static final int PART_INTS = 15;

    public enum ShellDial {
        ROUNDNESS(0, 100, 75),
        CROWN_DOME(0, 100, 70),
        CROWN_HEIGHT(60, 150, 104),
        CROWN_POINT(0, 100, 0),
        CROWN_RIDGE(0, 100, 0),

        FACE_TAPER(0, 100, 18),
        JAW_TAPER(0, 100, 22),
        CHIN_POINT(0, 100, 15),
        FACE_SLANT(-100, 100, 8),
        CHEEK_INSET(0, 100, 25),
        NOSE_RIDGE(0, 100, 15),
        BROW_OVERHANG(0, 100, 22),
        BROW_ANGLE(-100, 100, 15),

        COVERAGE(0, 3, 0),
        NECK_FLARE(0, 100, 10),
        NECK_DROP(0, 100, 20),
        BACK_DROP(0, 100, 25),
        SCALE(85, 130, 104),

        VISOR_STYLE(0, 7, 1),
        VISOR_WIDTH(20, 100, 68),
        VISOR_HEIGHT(15, 100, 34),
        VISOR_Y(-40, 40, 4),
        VISOR_RECESS(0, 100, 45),
        VISOR_GLOW(0, 100, 20),

        TRIM_STYLE(0, 5, 1),
        FINISH(0, 5, 1),
        WEAR(0, 100, 25),

        PRIMARY_COLOR(0, 0xFFFFFF, 0x8F2323),
        SECONDARY_COLOR(0, 0xFFFFFF, 0x1A1B20),
        TRIM_COLOR(0, 0xFFFFFF, 0xC88A52),
        VISOR_COLOR(0, 0xFFFFFF, 0x10141A);

        public final int min, max, initial;

        ShellDial(int min, int max, int initial) {
            this.min = min;
            this.max = max;
            this.initial = initial;
        }

        public int clamp(int value) {
            return Mth.clamp(value, min, max);
        }

        public String langKey() {
            return "helmet.pinnacleofpower.dial." + name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Shape {
        WEDGE_FIN, CYLINDER, HORN_SPIKE, DOME, BEVEL_PLATE, CRESCENT_ARC, VENT_GRILLE, HEX_BOLT, GLOW_OPTIC;

        public String langKey() {
            return "helmet.pinnacleofpower.shape." + name().toLowerCase(Locale.ROOT);
        }
    }

    public enum MatSlot {
        PRIMARY, SECONDARY, TRIM, VISOR, CUSTOM;

        public String langKey() {
            return "helmet.pinnacleofpower.mat." + name().toLowerCase(Locale.ROOT);
        }
    }

    public record Part(
            Shape shape, MatSlot matSlot, int customColor, boolean emissive, boolean mirror,
            int x, int y, int z, int rx, int ry, int rz,
            int sx, int sy, int sz, int taper, int curve) {

        public Part {
            shape = shape == null ? Shape.WEDGE_FIN : shape;
            matSlot = matSlot == null ? MatSlot.PRIMARY : matSlot;
            customColor &= 0xFFFFFF;
            x = Mth.clamp(x, -60, 60);
            y = Mth.clamp(y, -60, 60);
            z = Mth.clamp(z, -60, 60);
            rx = Mth.clamp(rx, -180, 180);
            ry = Mth.clamp(ry, -180, 180);
            rz = Mth.clamp(rz, -180, 180);
            sx = Mth.clamp(sx, 10, 300);
            sy = Mth.clamp(sy, 10, 300);
            sz = Mth.clamp(sz, 10, 300);
            taper = Mth.clamp(taper, -100, 100);
            curve = Mth.clamp(curve, -100, 100);
        }

        public static Part defaultPart() {
            return new Part(Shape.BEVEL_PLATE, MatSlot.PRIMARY, 0xB8C4D4, false, false,
                    0, 26, 0, 0, 0, 0, 100, 100, 100, 0, 0);
        }

        public int resolveColor(HelmetDesign design) {
            return switch (matSlot) {
                case PRIMARY -> design.get(ShellDial.PRIMARY_COLOR);
                case SECONDARY -> design.get(ShellDial.SECONDARY_COLOR);
                case TRIM -> design.get(ShellDial.TRIM_COLOR);
                case VISOR -> design.get(ShellDial.VISOR_COLOR);
                case CUSTOM -> customColor;
            };
        }

        public Part withShape(Shape v) {
            return new Part(v, matSlot, customColor, emissive, mirror, x, y, z, rx, ry, rz, sx, sy, sz, taper, curve);
        }

        public Part withMatSlot(MatSlot v) {
            return new Part(shape, v, customColor, emissive, mirror, x, y, z, rx, ry, rz, sx, sy, sz, taper, curve);
        }

        public Part withCustomColor(int v) {
            return new Part(shape, matSlot, v, emissive, mirror, x, y, z, rx, ry, rz, sx, sy, sz, taper, curve);
        }

        public Part withEmissive(boolean v) {
            return new Part(shape, matSlot, customColor, v, mirror, x, y, z, rx, ry, rz, sx, sy, sz, taper, curve);
        }

        public Part withMirror(boolean v) {
            return new Part(shape, matSlot, customColor, emissive, v, x, y, z, rx, ry, rz, sx, sy, sz, taper, curve);
        }

        public Part withPos(int nx, int ny, int nz) {
            return new Part(shape, matSlot, customColor, emissive, mirror, nx, ny, nz, rx, ry, rz, sx, sy, sz, taper, curve);
        }

        public Part withRot(int nrx, int nry, int nrz) {
            return new Part(shape, matSlot, customColor, emissive, mirror, x, y, z, nrx, nry, nrz, sx, sy, sz, taper, curve);
        }

        public Part withScale(int nsx, int nsy, int nsz, int ntaper, int ncurve) {
            return new Part(shape, matSlot, customColor, emissive, mirror, x, y, z, rx, ry, rz, nsx, nsy, nsz, ntaper, ncurve);
        }

        int[] toInts() {
            int flags = (emissive ? 1 : 0) | (mirror ? 2 : 0);
            return new int[]{
                    shape.ordinal(), matSlot.ordinal(), customColor, flags,
                    x, y, z, rx, ry, rz, sx, sy, sz, taper, curve
            };
        }

        static Part fromInts(int[] a) {
            if (a == null || a.length < PART_INTS) return defaultPart();
            Shape[] shapes = Shape.values();
            MatSlot[] mats = MatSlot.values();
            Shape s = shapes[Mth.clamp(a[0], 0, shapes.length - 1)];
            MatSlot m = mats[Mth.clamp(a[1], 0, mats.length - 1)];
            int color = a[2] & 0xFFFFFF;
            boolean em = (a[3] & 1) != 0;
            boolean mir = (a[3] & 2) != 0;
            return new Part(s, m, color, em, mir, a[4], a[5], a[6], a[7], a[8], a[9], a[10], a[11], a[12], a[13], a[14]);
        }
    }

    private static final ShellDial[] DIALS = ShellDial.values();
    public static final HelmetDesign SHELL_DEFAULTS = new HelmetDesign(
            Arrays.stream(DIALS).mapToInt(d -> d.initial).toArray(), List.of());

    private final int[] dials;
    private final List<Part> parts;

    private HelmetDesign(int[] dials, List<Part> parts) {
        this.dials = dials;
        this.parts = parts;
    }

    public static HelmetDesign create(int[] rawDials, List<Part> rawParts) {
        int[] clean = new int[DIALS.length];
        for (int i = 0; i < DIALS.length; i++) {
            clean[i] = i < rawDials.length ? DIALS[i].clamp(rawDials[i]) : DIALS[i].initial;
        }
        int count = Math.min(MAX_PARTS, rawParts == null ? 0 : rawParts.size());
        List<Part> copy = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Part p = rawParts.get(i);
            copy.add(p == null ? Part.defaultPart() : p);
        }
        return new HelmetDesign(clean, List.copyOf(copy));
    }

    public static HelmetDesign defaultDesign() {
        return HelmetPresets.Preset.SITH_MASK.design();
    }

    public int get(ShellDial dial) {
        return dials[dial.ordinal()];
    }

    public float norm(ShellDial dial) {
        return dials[dial.ordinal()] * 0.01f;
    }

    public List<Part> parts() {
        return parts;
    }

    public HelmetDesign with(ShellDial dial, int value) {
        int clamped = dial.clamp(value);
        if (dials[dial.ordinal()] == clamped) return this;
        int[] copy = dials.clone();
        copy[dial.ordinal()] = clamped;
        return new HelmetDesign(copy, parts);
    }

    public HelmetDesign withParts(List<Part> nextParts) {
        int count = Math.min(MAX_PARTS, nextParts == null ? 0 : nextParts.size());
        List<Part> copy = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            copy.add(nextParts.get(i) == null ? Part.defaultPart() : nextParts.get(i));
        }
        return new HelmetDesign(dials.clone(), List.copyOf(copy));
    }

    public HelmetDesign withPart(int index, Part part) {
        if (index < 0 || index >= parts.size()) return this;
        List<Part> copy = new ArrayList<>(parts);
        copy.set(index, part == null ? Part.defaultPart() : part);
        return new HelmetDesign(dials.clone(), List.copyOf(copy));
    }

    public HelmetDesign addPart(Part part) {
        if (parts.size() >= MAX_PARTS) return this;
        List<Part> copy = new ArrayList<>(parts);
        copy.add(part == null ? Part.defaultPart() : part);
        return new HelmetDesign(dials.clone(), List.copyOf(copy));
    }

    public HelmetDesign removePart(int index) {
        if (index < 0 || index >= parts.size()) return this;
        List<Part> copy = new ArrayList<>(parts);
        copy.remove(index);
        return new HelmetDesign(dials.clone(), List.copyOf(copy));
    }

    private static final class CacheEntry {
        CompoundTag ref;
        CompoundTag snap;
        HelmetDesign design;
    }

    private static final class DesignCache {
        final CacheEntry[] entries = new CacheEntry[8];
        int next;
    }

    private static final ThreadLocal<DesignCache> CACHE = ThreadLocal.withInitial(DesignCache::new);

    public static HelmetDesign read(ItemStack stack) {
        CompoundTag root = stack.getTag();
        if (root == null || !root.contains(TAG, Tag.TAG_COMPOUND)) {
            return defaultDesign();
        }
        CompoundTag raw = root.getCompound(TAG);
        DesignCache cache = CACHE.get();
        for (CacheEntry e : cache.entries) {
            if (e != null && e.ref == raw && e.snap.equals(raw)) {
                return e.design;
            }
        }
        HelmetDesign loaded = fromTag(raw);
        CacheEntry slot = new CacheEntry();
        slot.ref = raw;
        slot.snap = raw.copy();
        slot.design = loaded;
        cache.entries[cache.next] = slot;
        cache.next = (cache.next + 1) & 7;
        return loaded;
    }

    public static HelmetDesign fromTag(CompoundTag tag) {
        int[] rawShell = tag.contains(SHELL_KEY, Tag.TAG_INT_ARRAY)
                ? tag.getIntArray(SHELL_KEY) : new int[0];
        List<Part> loadedParts = new ArrayList<>();
        if (tag.contains(PARTS_KEY, Tag.TAG_LIST)) {
            ListTag list = tag.getList(PARTS_KEY, Tag.TAG_INT_ARRAY);
            int limit = Math.min(MAX_PARTS, list.size());
            for (int i = 0; i < limit; i++) {
                loadedParts.add(Part.fromInts(list.getIntArray(i)));
            }
        }
        return create(rawShell, loadedParts);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray(SHELL_KEY, dials.clone());
        ListTag list = new ListTag();
        for (Part part : parts) {
            list.add(new IntArrayTag(part.toInts()));
        }
        tag.put(PARTS_KEY, list);
        return tag;
    }

    public void apply(ItemStack stack) {
        if (equals(defaultDesign())) {
            stack.removeTagKey(TAG);
        } else {
            stack.getOrCreateTag().put(TAG, toTag());
        }
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarIntArray(dials);
        buf.writeVarInt(parts.size());
        for (Part part : parts) {
            buf.writeVarIntArray(part.toInts());
        }
    }

    public static HelmetDesign decode(FriendlyByteBuf buf) {
        int[] rawShell = buf.readVarIntArray(DIALS.length);
        if (rawShell.length != DIALS.length) {
            throw new DecoderException("Invalid helmet shell dial count: " + rawShell.length);
        }
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_PARTS) {
            throw new DecoderException("Invalid helmet part count: " + count);
        }
        List<Part> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int[] rawPart = buf.readVarIntArray(PART_INTS);
            if (rawPart.length != PART_INTS) {
                throw new DecoderException("Invalid helmet part length: " + rawPart.length);
            }
            list.add(Part.fromInts(rawPart));
        }
        return create(rawShell, list);
    }

    public String toBlueprint() {
        StringBuilder sb = new StringBuilder("POPH1:");
        for (int i = 0; i < dials.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(dials[i]);
        }
        sb.append('|');
        for (int p = 0; p < parts.size(); p++) {
            if (p > 0) sb.append(';');
            int[] vals = parts.get(p).toInts();
            for (int i = 0; i < vals.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(vals[i]);
            }
        }
        return sb.toString();
    }

    public static Optional<HelmetDesign> parseBlueprint(String text) {
        if (text == null || text.length() > 4096 || !text.startsWith("POPH1:")) {
            return Optional.empty();
        }
        String body = text.substring(6);
        int bar = body.indexOf('|');
        if (bar < 0) return Optional.empty();
        String shellStr = body.substring(0, bar);
        String partsStr = body.substring(bar + 1);
        String[] shellFields = shellStr.split(",", -1);
        if (shellFields.length != DIALS.length) return Optional.empty();
        try {
            int[] shell = new int[DIALS.length];
            for (int i = 0; i < DIALS.length; i++) {
                shell[i] = DIALS[i].clamp(Integer.parseInt(shellFields[i]));
            }
            List<Part> parsedParts = new ArrayList<>();
            if (!partsStr.isEmpty()) {
                String[] chunks = partsStr.split(";", -1);
                if (chunks.length > MAX_PARTS) return Optional.empty();
                for (String chunk : chunks) {
                    String[] pFields = chunk.split(",", -1);
                    if (pFields.length != PART_INTS) return Optional.empty();
                    int[] ints = new int[PART_INTS];
                    for (int i = 0; i < PART_INTS; i++) {
                        ints[i] = Integer.parseInt(pFields[i]);
                    }
                    parsedParts.add(Part.fromInts(ints));
                }
            }
            return Optional.of(create(shell, parsedParts));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof HelmetDesign other
                && Arrays.equals(dials, other.dials)
                && parts.equals(other.parts);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(dials) + parts.hashCode();
    }
}

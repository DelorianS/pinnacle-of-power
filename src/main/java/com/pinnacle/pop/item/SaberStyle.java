package com.pinnacle.pop.item;

import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/** Cosmetics and audio only. The server accepts a small set of choices, never a client-supplied item or tag. */
public record SaberStyle(int crystal, int finish, int energy, int grip, int tuning, SaberTuning fine) {
    public SaberStyle(int crystal, int finish, int energy, int grip, int tuning) {
        this(crystal, finish, energy, grip, tuning, SaberTuning.DEFAULT);
    }

    public SaberStyle with(SaberTuning.Dial dial, int value) {
        return new SaberStyle(crystal, finish, energy, grip, tuning, fine.with(dial, value));
    }

    public SaberStyle withFine(SaberTuning value) {
        return new SaberStyle(crystal, finish, energy, grip, tuning, value);
    }

    public SaberStyle(int crystal, int finish, int energy, int grip) {
        this(crystal, finish, energy, grip, 0);
    }

    // The low 16 bits remain compatible with existing stacks. Extra built-in packs use SaberTuning dials.
    public enum Setting {
        CORE(0, 4), WIDTH(2, 4), HALO(4, 4), HUM(6, 4), SWITCH(8, 5), PITCH(10, 4), VOLUME(12, 4);
        final int shift;
        public final int choices;
        Setting(int shift, int choices) { this.shift = shift; this.choices = choices; }
    }

    public int get(Setting setting) {
        if (setting == Setting.SWITCH) {
            int extra = fine.get(SaberTuning.Dial.IGNITE_PACK);
            if (extra > 0) return 3 + extra;
        }
        return tuning >> setting.shift & 3;
    }

    public SaberStyle with(Setting setting, int option) {
        if (setting == Setting.SWITCH) {
            if (option >= 4) {
                int cleared = tuning & ~(3 << setting.shift);
                return new SaberStyle(crystal, finish, energy, grip, cleared,
                        fine.with(SaberTuning.Dial.IGNITE_PACK, Math.min(option - 3, SaberTuning.Dial.IGNITE_PACK.max)));
            }
            int updated = (tuning & ~(3 << setting.shift)) | ((option & 3) << setting.shift);
            return new SaberStyle(crystal, finish, energy, grip, updated, fine.with(SaberTuning.Dial.IGNITE_PACK, 0));
        }
        int updated = (tuning & ~(3 << setting.shift)) | ((option & 3) << setting.shift);
        return new SaberStyle(crystal, finish, energy, grip, updated, fine);
    }

    public float pitch(Design design) {
        return design.pitch * switch (get(Setting.PITCH)) {
            case 1 -> .78f; case 2 -> 1.14f; case 3 -> 1.31f; default -> 1f;
        };
    }

    public float humGain() {
        return switch (get(Setting.VOLUME)) {
            case 1 -> .4f; case 2 -> 1.45f; case 3 -> 0f; default -> 1f;
        };
    }

    public float widthScale() {
        return fine.scale(SaberTuning.Dial.WIDTH) * switch (get(Setting.WIDTH)) {
            case 1 -> .62f; case 2 -> 1.32f; case 3 -> 1.62f; default -> 1f;
        };
    }
    private static final String TAG = "PinnacleSaber";
    public static final SaberStyle DEFAULT = new SaberStyle(0, 0, 0, 0);
    public static final int CRYSTALS = 9, FINISHES = 16, ENERGIES = 4, GRIPS = 8;

    // Grip IDs 0–3 belong to legacy designs. Leave their original geometry untouched.
    public SaberStyle withGrip(int id) {
        if (id<0 || id>=GRIPS) throw new IllegalArgumentException("Unknown grip");
        return new SaberStyle(crystal, finish, energy, id, tuning, fine);
    }

    public SaberStyle classic(int index) {
        if (index<0 || index>=4) throw new IllegalArgumentException("Unknown hilt set");
        int part=6+index;
        return withGrip(4+index).with(SaberTuning.Dial.CROWN,part)
                .with(SaberTuning.Dial.COLLAR,part).with(SaberTuning.Dial.POMMEL,part);
    }
    private static final int[] HOT = {0, 0x65FAFF, 0x448CFF, 0xAE59FF, 0xFF3582, 0xFF283C, 0xFFAC19, 0x45FF88, 0xFAFFFF};
    private static final int[] EDGE = {0, 0x008DFF, 0x4724FF, 0xFF379C, 0x960AFF, 0xFF6D12, 0xFF4610, 0x00ADA2, 0x84A5FF};

    public int color(Design design) { return fine.color(crystal == 0 ? design.color : HOT[crystal], false); }
    public int edge(Design design) { return fine.color(crystal == 0 ? design.edge : EDGE[crystal], true); }

    public int core(int blade, int edge) {
        int base = switch (get(Setting.CORE)) {
            case 1 -> blade;
            case 2 -> 0x100C21;
            case 3 -> edge;
            default -> 0xFFFFFF;
        };
        return fine.rgb(base, SaberTuning.Dial.CORE_RED);
    }

    /** A portable cosmetic preset. Never serialize the item itself, forms, files or arbitrary NBT. */
    public String blueprint() {
        var text = new StringBuilder("POP2:").append(packed());
        for (var dial : SaberTuning.Dial.values()) text.append(',').append(fine.get(dial));
        return text.toString();
    }

    public static java.util.Optional<SaberStyle> parseBlueprint(String text) {
        boolean legacy = text.startsWith("POP1:");
        if (text.length() > 512 || (!legacy && !text.startsWith("POP2:"))) return java.util.Optional.empty();
        String[] fields = text.substring(5).split(",", -1);
        var dials = SaberTuning.Dial.values();
        int count = legacy ? SaberTuning.Dial.PROFILE.ordinal() : dials.length;
        if (fields.length != count + 1) return java.util.Optional.empty();
        try {
            int preset = Integer.parseInt(fields[0]);
            if (!valid(preset)) return java.util.Optional.empty();
            var style = decode(preset);
            for (int i = 0; i < count; i++) style = style.with(dials[i], Integer.parseInt(fields[i + 1]));
            return java.util.Optional.of(style);
        } catch (IllegalArgumentException invalid) {
            return java.util.Optional.empty();
        }
    }

    public int packed() { return crystal | finish << 4 | energy << 8 | grip << 12 | tuning << 16; }

    public static boolean valid(int value) {
        return value >>> 30 == 0 && (value >> 12 & 15) < GRIPS && (value >> 8 & 15) < ENERGIES
                && (value >> 4 & 15) < FINISHES && (value & 15) < CRYSTALS;
    }

    public static SaberStyle decode(int value) {
        if (value == 0 || !valid(value)) return DEFAULT;
        return new SaberStyle(value & 15, value >> 4 & 15, value >> 8 & 15, value >> 12 & 15, value >>> 16);
    }

    private static final class CacheEntry {
        int packed;
        int[] rawRef;
        int[] rawSnap;
        SaberStyle style;
    }

    private static final class StyleCache {
        final CacheEntry[] entries = new CacheEntry[8];
        int next;
    }

    private static final ThreadLocal<StyleCache> CACHE = ThreadLocal.withInitial(StyleCache::new);

    public static SaberStyle read(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null) return DEFAULT;
        int packed = tag.getInt(TAG);
        boolean hasDials = tag.contains(SaberTuning.TAG, 11);
        if (packed == 0 && !hasDials) return DEFAULT;

        StyleCache cache = CACHE.get();
        if (!hasDials) {
            for (CacheEntry e : cache.entries) {
                if (e != null && e.rawRef == null && e.packed == packed) return e.style;
            }
            SaberStyle style = decode(packed);
            CacheEntry slot = new CacheEntry();
            slot.packed = packed;
            slot.style = style;
            cache.entries[cache.next] = slot;
            cache.next = (cache.next + 1) & 7;
            return style;
        }

        int[] raw = tag.getIntArray(SaberTuning.TAG);
        for (CacheEntry e : cache.entries) {
            if (e != null && e.packed == packed && e.rawRef == raw && Arrays.equals(e.rawSnap, raw)) {
                return e.style;
            }
        }
        SaberStyle style = decode(packed).withFine(SaberTuning.fromRaw(raw));
        CacheEntry slot = new CacheEntry();
        slot.packed = packed;
        slot.rawRef = raw;
        slot.rawSnap = raw.clone();
        slot.style = style;
        cache.entries[cache.next] = slot;
        cache.next = (cache.next + 1) & 7;
        return style;
    }

    public void apply(ItemStack stack) {
        fine.apply(stack);
        if (packed() == 0) stack.removeTagKey(TAG);
        else stack.getOrCreateTag().putInt(TAG, packed());
    }
}

package com.pinnacle.pop.item;

import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.world.item.ItemStack;

/** Cosmetics and audio only. The server accepts a small set of choices, never a client-supplied item or tag. */
public record SaberStyle(int crystal, int finish, int energy, int grip, int tuning) {
    public SaberStyle(int crystal, int finish, int energy, int grip) {
        this(crystal, finish, energy, grip, 0);
    }

    // The low 16 bits remain compatible with existing stacks. Each setting has four choices.
    public enum Setting {
        CORE(0), WIDTH(2), HALO(4), HUM(6), SWITCH(8), PITCH(10), VOLUME(12);
        final int shift;
        Setting(int shift) { this.shift = shift; }
    }

    public int get(Setting setting) { return tuning >> setting.shift & 3; }

    public SaberStyle with(Setting setting, int option) {
        int updated = (tuning & ~(3 << setting.shift)) | ((option & 3) << setting.shift);
        return new SaberStyle(crystal, finish, energy, grip, updated);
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
        return switch (get(Setting.WIDTH)) {
            case 1 -> .62f; case 2 -> 1.32f; case 3 -> 1.62f; default -> 1f;
        };
    }
    private static final String TAG = "PinnacleSaber";
    public static final SaberStyle DEFAULT = new SaberStyle(0, 0, 0, 0);
    public static final int CRYSTALS = 9, FINISHES = 4, ENERGIES = 4, GRIPS = 4;
    private static final int[] HOT = {0, 0x65FAFF, 0x448CFF, 0xAE59FF, 0xFF3582, 0xFF283C, 0xFFAC19, 0x45FF88, 0xFAFFFF};
    private static final int[] EDGE = {0, 0x008DFF, 0x4724FF, 0xFF379C, 0x960AFF, 0xFF6D12, 0xFF4610, 0x00ADA2, 0x84A5FF};

    public int color(Design design) { return crystal == 0 ? design.color : HOT[crystal]; }
    public int edge(Design design) { return crystal == 0 ? design.edge : EDGE[crystal]; }

    public int packed() { return crystal | finish << 4 | energy << 8 | grip << 12 | tuning << 16; }

    public static boolean valid(int value) {
        return value >>> 30 == 0 && (value >> 12 & 15) < GRIPS && (value >> 8 & 15) < ENERGIES
                && (value >> 4 & 15) < FINISHES && (value & 15) < CRYSTALS;
    }

    public static SaberStyle decode(int value) {
        if (value == 0 || !valid(value)) return DEFAULT;
        return new SaberStyle(value & 15, value >> 4 & 15, value >> 8 & 15, value >> 12 & 15, value >>> 16);
    }

    public static SaberStyle read(ItemStack stack) {
        var tag = stack.getTag();
        return tag == null ? DEFAULT : decode(tag.getInt(TAG));
    }

    public void apply(ItemStack stack) {
        if (equals(DEFAULT)) stack.removeTagKey(TAG);
        else stack.getOrCreateTag().putInt(TAG, packed());
    }
}

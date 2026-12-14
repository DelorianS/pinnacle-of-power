package com.pinnacle.pop.item;

import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.world.item.ItemStack;

/** Appearance only. The server accepts a small set of choices, never a client-supplied item or tag. */
public record SaberStyle(int crystal, int finish, int energy, int grip) {
    private static final String TAG = "PinnacleSaber";
    public static final SaberStyle DEFAULT = new SaberStyle(0, 0, 0, 0);
    public static final int CRYSTALS = 9, FINISHES = 4, ENERGIES = 4, GRIPS = 4;
    private static final int[] HOT = {0, 0x65FAFF, 0x448CFF, 0xAE59FF, 0xFF3582, 0xFF283C, 0xFFAC19, 0x45FF88, 0xFAFFFF};
    private static final int[] EDGE = {0, 0x008DFF, 0x4724FF, 0xFF379C, 0x960AFF, 0xFF6D12, 0xFF4610, 0x00ADA2, 0x84A5FF};

    public int color(Design design) { return crystal == 0 ? design.color : HOT[crystal]; }
    public int edge(Design design) { return crystal == 0 ? design.edge : EDGE[crystal]; }

    public int packed() { return crystal | finish << 4 | energy << 8 | grip << 12; }

    public static boolean valid(int value) {
        return value >= 0 && value >> 12 < GRIPS && (value >> 8 & 15) < ENERGIES
                && (value >> 4 & 15) < FINISHES && (value & 15) < CRYSTALS;
    }

    public static SaberStyle decode(int value) {
        if (value == 0 || !valid(value)) return DEFAULT;
        return new SaberStyle(value & 15, value >> 4 & 15, value >> 8 & 15, value >> 12);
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

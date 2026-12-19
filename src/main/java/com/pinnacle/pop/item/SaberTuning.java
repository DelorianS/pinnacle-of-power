package com.pinnacle.pop.item;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/** Immutable, per-stack fine adjustments. Append controls to keep the saved array stable. */
public final class SaberTuning {
    static final String TAG = "PinnacleSaberDials";

    public enum Dial {
        RED(-1,255,-1), GREEN(-1,255,-1), BLUE(-1,255,-1),
        EDGE_RED(-1,255,-1), EDGE_GREEN(-1,255,-1), EDGE_BLUE(-1,255,-1),
        LENGTH(60,135,100), WIDTH(50,160,100), TIP(0,200,100), HALO(0,200,100),
        PULSE(0,300,100), RATE(0,250,100), IGNITION(1,24,6),
        TRAIL(0,200,100), LINGER(1,7,3),
        HILT(70,140,100), BANDS(0,12,0), ACCENT(-1,359,-1), GUARDS(50,150,100),
        MASTER(0,150,100), TONE(-1200,1200,0), MOTION(0,200,100),
        HUM_FILE(0,8,0), HUM_GAIN(0,200,100), HUM_PITCH(-1200,1200,0),
        IGNITE_FILE(0,8,0), IGNITE_GAIN(0,200,100), IGNITE_PITCH(-1200,1200,0),
        RETRACT_FILE(0,8,0), RETRACT_GAIN(0,200,100), RETRACT_PITCH(-1200,1200,0),
        SWING_FILE(0,8,0), SWING_GAIN(0,200,100), SWING_PITCH(-1200,1200,0),
        CLASH_FILE(0,8,0), CLASH_GAIN(0,200,100), CLASH_PITCH(-1200,1200,0),
        RICOCHET_FILE(0,8,0), RICOCHET_GAIN(0,200,100), RICOCHET_PITCH(-1200,1200,0),
        LOCK_FILE(0,8,0), LOCK_GAIN(0,200,100), LOCK_PITCH(-1200,1200,0),
        CORE_RED(-1,255,-1), CORE_GREEN(-1,255,-1), CORE_BLUE(-1,255,-1),
        CORE_WIDTH(60,140,100), FLARE(0,180,100), GLOW(0,100,100),
        PROFILE(0,5,0), TAPER(15,180,100), BOW(-100,100,0), POINT(0,45,0),
        CROWN(0,3,0), FINS(2,8,4), FIN_LENGTH(50,165,100), SPLAY(-10,48,10),
        COLLAR(0,3,0), COLLAR_SIZE(70,145,100), POMMEL(0,3,0), RIB(30,170,100),
        IGNITE_PACK(0,1,0);

        public final int min, max, initial;
        Dial(int min, int max, int initial) {
            this.min = min;
            this.max = max;
            this.initial = initial;
        }
        boolean accepts(int value) { return value >= min && value <= max; }
    }

    private static final Dial[] DIALS = Dial.values();
    public static final SaberTuning DEFAULT = new SaberTuning(Arrays.stream(DIALS).mapToInt(d -> d.initial).toArray());
    private final int[] values;

    private SaberTuning(int[] values) { this.values = values; }
    public int get(Dial dial) { return values[dial.ordinal()]; }
    public float scale(Dial dial) { return get(dial) * .01f; }
    public SaberTuning with(Dial dial, int value) {
        if (!dial.accepts(value)) throw new IllegalArgumentException(dial.name());
        int[] copy = values.clone();
        copy[dial.ordinal()] = value;
        return new SaberTuning(copy);
    }

    public int color(int base, boolean edge) {
        return rgb(base, edge ? Dial.EDGE_RED : Dial.RED);
    }

    int rgb(int base, Dial first) {
        int rgb = 0;
        for (int i = 0; i < 3; i++) {
            int channel = values[first.ordinal() + i];
            int shift = 16 - 8*i;
            rgb |= channel == -1 ? base & (255 << shift) : channel << shift;
        }
        return rgb;
    }

    static SaberTuning read(ItemStack stack) {
        if (!stack.hasTag() || !stack.getTag().contains(TAG, 11)) return DEFAULT;
        return fromRaw(stack.getTag().getIntArray(TAG));
    }

    static SaberTuning fromRaw(int[] raw) {
        int[] copy = DEFAULT.values.clone();
        for (int i = 0; i < Math.min(raw.length, copy.length); i++)
            if (DIALS[i].accepts(raw[i])) copy[i] = raw[i];
        return new SaberTuning(copy);
    }

    void apply(ItemStack stack) {
        if (equals(DEFAULT)) stack.removeTagKey(TAG);
        else stack.getOrCreateTag().putIntArray(TAG, values.clone());
    }

    public void write(FriendlyByteBuf buf) { buf.writeVarIntArray(values); }

    public static SaberTuning decode(FriendlyByteBuf buf) {
        int[] raw = buf.readVarIntArray(DIALS.length);
        if (raw.length != DIALS.length) throw new DecoderException("Wrong saber dial count");
        for (Dial d : DIALS)
            if (!d.accepts(raw[d.ordinal()])) throw new DecoderException("Invalid saber dial " + d);
        return new SaberTuning(raw);
    }

    @Override public boolean equals(Object other) {
        return other instanceof SaberTuning tuning && Arrays.equals(values, tuning.values);
    }
    @Override public int hashCode() { return Arrays.hashCode(values); }
    @Override public String toString() { return Arrays.toString(values); }
}

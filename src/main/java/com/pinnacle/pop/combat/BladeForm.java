package com.pinnacle.pop.combat;

import net.minecraft.util.RandomSource;

/**
 * Where a blade goes to meet a cut. The server picks one that fits the incoming line, and every view draws from this table:
 * Epic Fight clips, the vanilla model, the first-person hand and the point where the sparks fly.
 */
public enum BladeForm {
    /** Outside line, blade upright past the sword shoulder. */
    RIGHT(.21f, -.13f, -.41f, -.66f, -.30f, -.09f, .04f, .46f, 1, 1, .01f, -.34f, .10f, -1.52f, -.62f),
    /** Across the body. */
    LEFT(-.14f, -.18f, -.41f, .88f, .30f, .09f, .04f, .46f, -1, -1, -.12f, 1.08f, .10f, -1.52f, .38f),
    /** Level overhead, knees taking the weight. */
    HIGH(.16f, .15f, -.40f, 1.30f, .10f, 0, -.10f, .78f, 1, 1, .20f, 1.42f, .58f, -2.25f, -.42f),
    /** Hilt high, point hanging. The cut slides off toward the floor. */
    HANG(.04f, .21f, -.38f, 2.36f, .36f, .10f, -.04f, .40f, -1, -1.25f, -.10f, 2.36f, .72f, -2.42f, .12f),
    /** Point down past the lead knee. */
    LOW(.25f, -.33f, -.37f, -2.32f, -.32f, -.08f, .24f, .88f, 1, 1.2f, -.62f, -1.76f, .22f, -.86f, -.30f),
    /** A thrust is gathered in a circle of the wrist and led away. */
    WRAP(.10f, -.12f, -.45f, .55f, .12f, 0, .04f, .52f, 1, .4f, -.18f, .72f, .16f, -1.46f, -.12f);

    /** Incoming lines, named from the attacker's side. */
    public static final int ANY = 0, FOREHAND = 1, BACKHAND = 2, OVERHEAD = 3, RISING = 4, THRUST = 5;

    /** Hand from the chest: right, up, back. Then the blade's tilt toward the left shoulder. */
    public final float x, y, z, tilt;
    /** Shoulders: turn, sideways lean, forward bend. Then knee depth and which foot leads (1 right, -1 left). */
    public final float turn, lean, bend, knee;
    public final int lead;
    /** Contact point: defender's right, and height from the eyes. */
    public final float side, height;
    /** First person: roll and lift. Vanilla model: sword arm pitch and yaw. */
    public final float roll, lift, armX, armY;

    BladeForm(float x, float y, float z, float tilt, float turn, float lean, float bend, float knee, int lead,
              float side, float height, float roll, float lift, float armX, float armY) {
        this.x = x; this.y = y; this.z = z; this.tilt = tilt;
        this.turn = turn; this.lean = lean; this.bend = bend; this.knee = knee; this.lead = lead;
        this.side = side; this.height = height;
        this.roll = roll; this.lift = lift; this.armX = armX; this.armY = armY;
    }

    private static final BladeForm[] ALL = values();

    /** Network code. Zero means no form. */
    public int code() { return ordinal() + 1; }
    public static BladeForm of(int code) { return ALL[Math.max(1, Math.min(ALL.length, code)) - 1]; }

    /** A forehand crosses to the defender's left, a backhand to the right. Each side has a high and a low answer. */
    static BladeForm answer(int line, int beat, RandomSource random) {
        if (line == ANY) line = beat == 3 ? OVERHEAD : beat == 2 ? FOREHAND : BACKHAND;
        return switch (line) {
            case FOREHAND -> random.nextFloat() < .42f ? HANG : LEFT;
            case BACKHAND -> random.nextFloat() < .34f ? LOW : RIGHT;
            case RISING -> LOW;
            case THRUST -> WRAP;
            default -> HIGH;
        };
    }
}

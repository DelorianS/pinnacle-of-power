package com.pinnacle.pop.space;

import net.minecraft.world.phys.Vec3;

/** The server advances one frame per tick. Keep vanilla vehicle pitch within its normal range. */
public enum Aerobatics {
    LEFT(-1, false), RIGHT(1, false), LOOP(-1, true), OUTSIDE(1, true);

    public final boolean vertical;
    private final int direction;

    Aerobatics(int direction, boolean vertical) {
        this.direction = direction;
        this.vertical = vertical;
    }

    public int duration(boolean heavy) { return (vertical ? 48 : 28) + (heavy ? 12 : 0); }

    public float angle(int tick, boolean heavy) {
        float t = (float) tick / duration(heavy);
        // Ease the roll at entry and exit. Loops need constant angular speed to close the circle.
        return direction * 360 * (vertical ? t : t * t * (3 - 2 * t));
    }

    /** Steer existing momentum around the local wing axis without creating speed. */
    public Vec3 redirect(Vec3 velocity, float yaw, float pitch) {
        return vertical ? Vec3.directionFromRotation(pitch, yaw).scale(velocity.length()) : velocity;
    }
}

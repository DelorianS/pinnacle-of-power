package com.pinnacle.pop.space;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;

/** Ship coordinates are +X port, +Y up and +Z forward. Only vanilla's view and vehicle packets need Euler angles. */
public final class FlightAttitude {
    public record Angles(float yaw, float pitch, float roll) {}

    public static Quaternionf of(float yaw, float pitch, float roll) {
        return new Quaternionf().rotationYXZ(-yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD, roll * Mth.DEG_TO_RAD);
    }

    /** Post-multiply so pulling up always turns toward the canopy, even upside down. */
    public static Quaternionf steer(Quaternionfc attitude, float yaw, float pitch, float roll) {
        return new Quaternionf(attitude).mul(of(yaw, pitch, roll)).normalize();
    }

    public static Vec3 rotate(Quaternionfc attitude, Vec3 local) {
        return new Vec3(attitude.transform(local.toVector3f()));
    }

    public static Angles angles(Quaternionfc attitude, float lastYaw) {
        var nose = attitude.transformPositiveZ(new org.joml.Vector3f());
        var port = attitude.transformPositiveX(new org.joml.Vector3f());
        var up = attitude.transformPositiveY(new org.joml.Vector3f());
        double horizontal = Math.hypot(nose.x, nose.z);
        // At either pole yaw and bank share an axis. Retain the previous heading and solve
        // for bank from the wings instead of dividing by a vanishing horizontal component.
        double yaw = horizontal < 1e-5 ? Math.toRadians(lastYaw) : Math.atan2(-nose.x, nose.z);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double roll = Math.atan2(-(up.x * cos + up.z * sin), port.x * cos + port.z * sin);
        return new Angles((float)Math.toDegrees(yaw), (float)Math.toDegrees(Math.atan2(-nose.y, horizontal)),
                (float)Math.toDegrees(roll));
    }

    private FlightAttitude() {}
}

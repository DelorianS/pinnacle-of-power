package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.AttitudePacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.space.Aerobatics;
import com.pinnacle.pop.space.FlightAttitude;
import com.pinnacle.pop.space.IonDrive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.ViewportEvent;
import org.joml.Quaternionf;

/** Input for this client's seat only. The ship owns the orientation shared with the other seats. */
public final class ManualFlight {
    private static Starship active;
    private static float mouseYaw, mousePitch, lookYaw, lookPitch;

    static void reset() {
        active = null;
        mouseYaw = mousePitch = lookYaw = lookPitch = 0;
    }

    static void toggle(Starship ship, LocalPlayer player) {
        reset();
        if (ship.manualFlight()) {
            var angles = FlightAttitude.angles(ship.rotation(1), ship.getYRot());
            ship.rollO = ship.roll = angles.roll();
            align(ship, player, angles);
            ship.yRotO = ship.getYRot();
            ship.xRotO = ship.getXRot();
            publish(ship, null);
        } else {
            // Capture the current attitude even partway through an assisted maneuver.
            var orientation = ship.rotation(1);
            publish(ship, orientation);
            align(ship, player, FlightAttitude.angles(orientation, ship.getYRot()));
            active = ship;
        }
    }

    private static void publish(Starship ship, Quaternionf attitude) {
        ship.setAttitude(attitude);
        Network.CH.sendToServer(new AttitudePacket(ship.getId(), attitude));
    }

    private static void align(Starship ship, LocalPlayer player, FlightAttitude.Angles a) {
        ship.setYRot(a.yaw());
        ship.setXRot(a.pitch());
        player.setYRot(a.yaw());
        player.setXRot(a.pitch());
        player.yRotO = a.yaw();
        player.xRotO = a.pitch();
    }

    public static boolean turn(LocalPlayer player, double dx, double dy) {
        if (!(player.getVehicle() instanceof Starship ship) || !ship.manualFlight()) return false;
        if (active != ship) {
            reset();
            active = ship;
        }
        var mc = Minecraft.getInstance();
        if (mc.screen != null || !mc.isWindowActive()) return true;
        // Entity.turn scales sensitivity-adjusted mouse displacement by 0.15 degrees.
        if (ship.getControllingPassenger() != player || SpaceClient.LOOK.isDown()) {
            lookYaw = Mth.wrapDegrees(lookYaw + (float)dx * .15f);
            lookPitch = Mth.clamp(lookPitch + (float)dy * .15f, -90, 90);
        } else {
            mouseYaw += (float)dx * .15f;
            mousePitch += (float)dy * .15f;
        }
        return true;
    }

    private static int held(Aerobatics direction) {
        return SpaceClient.MOVES.get(direction).isDown() ? 1 : 0;
    }

    static void fly(Starship ship, LocalPlayer player, boolean free, boolean brake, boolean boost) {
        if (!ship.lookingAround) lookYaw = lookPitch = 0;
        var rotation = ship.rotation(1);
        if (free && !ship.lookingAround) {
            // Opposed throttles hold station. Also allow one-degree trim for docking and lining up shots.
            float rate = ship.isFalcon() ? 4 : 6;
            float pitch = mousePitch + (brake ? 1 : rate) * (held(Aerobatics.OUTSIDE) - held(Aerobatics.LOOP));
            float roll = (brake ? 1 : 1.5f * rate) * (held(Aerobatics.RIGHT) - held(Aerobatics.LEFT));
            if (pitch != 0 || mouseYaw != 0 || roll != 0) {
                rotation = FlightAttitude.steer(rotation, Mth.clamp(mouseYaw,-18,18), Mth.clamp(pitch,-18,18), roll);
                publish(ship, rotation);
            }
        }
        mouseYaw = mousePitch = 0;
        align(ship, player, FlightAttitude.angles(rotation, ship.getYRot()));
        ship.setDeltaMovement(IonDrive.velocity(ship.getDeltaMovement(), rotation, free ? player.input.forwardImpulse : 0,
                free ? player.input.leftImpulse : 0, free && player.input.jumping, brake || !free,
                ship.isFalcon(), (ship.driveStatus() & IonDrive.ORBIT) != 0, boost));
    }

    static void camera(Starship ship, ViewportEvent.ComputeCameraAngles e, float partial, boolean mirrored) {
        var view = ship.rotation(partial);
        if (ship == active) view = FlightAttitude.steer(view, lookYaw, lookPitch, 0);
        if (mirrored) view.rotateY(Mth.PI);
        var angles = FlightAttitude.angles(view, ship.getYRot());
        e.setYaw(angles.yaw());
        e.setPitch(angles.pitch());
        e.setRoll(angles.roll());
    }

    private ManualFlight() {}
}

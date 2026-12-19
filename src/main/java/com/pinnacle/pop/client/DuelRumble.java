package com.pinnacle.pop.client;

import com.pinnacle.pop.combat.BladeLock;
import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Optional, client-only Windows gamepad support. The stop must run even if Minecraft pauses. */
final class DuelRumble {
    private static volatile boolean disabled = !com.sun.jna.Platform.isWindows();
    private static final ScheduledExecutorService motor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "Saber rumble");
        thread.setDaemon(true);
        return thread;
    });
    private static Function vibration;
    private static int serial;

    static void pulse(int kind) {
        var mc = Minecraft.getInstance();
        if (disabled || !mc.isWindowActive() || mc.screen!=null || kind==BladeLock.CANCEL) return;
        float gain = mc.options.damageTiltStrength().get().floatValue();
        if (gain<=0 || !GLFW.glfwJoystickIsGamepad(GLFW.GLFW_JOYSTICK_1)) return;
        int intensity = (int)(gain * (kind==BladeLock.GUARD ? 4400 : kind==BladeLock.BREAK ? 11600 : 8100));
        motor.execute(() -> {
            int id=++serial;
            if (!send(intensity/2,intensity)) return;
            motor.schedule(() -> { if (id==serial) send(0,0); },
                    kind==BladeLock.LOCK ? 95 : kind==BladeLock.GUARD ? 30 : 58, TimeUnit.MILLISECONDS);
        });
    }

    private static boolean send(int low,int high) {
        try {
            if (vibration==null) vibration=NativeLibrary.getInstance("XInput9_1_0").getFunction("XInputSetState",Function.ALT_CONVENTION);
            return vibration.invokeInt(new Object[]{0,new short[]{(short)low,(short)high}})==0;
        } catch (LinkageError | RuntimeException unavailable) {
            disabled=true;
            return false;
        }
    }
    private DuelRumble() {}
}

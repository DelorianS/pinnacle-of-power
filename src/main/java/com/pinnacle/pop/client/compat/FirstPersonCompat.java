package com.pinnacle.pop.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Soft-dependency bridge for the First-Person Model mod ({@code firstperson}).
 * Prevents back/torso accessories like the jetpack from obstructing or clipping into the camera
 * during the local player's first-person body render pass, while keeping third-person,
 * inventory GUI previews, and other players completely intact.
 */
public final class FirstPersonCompat {
    private static Boolean loaded;
    private static boolean resolved;
    private static Method apiIsRenderingPlayer;
    private static Field coreIsRenderingField;

    private FirstPersonCompat() {}

    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded("firstperson");
        }
        return loaded;
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        if (!isLoaded()) return;
        try {
            Class<?> api = Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI");
            apiIsRenderingPlayer = api.getMethod("isRenderingPlayer");
        } catch (Throwable ignored) {
            apiIsRenderingPlayer = null;
        }
        if (apiIsRenderingPlayer == null) {
            try {
                Class<?> core = Class.forName("dev.tr7zw.firstperson.FirstPersonModelCore");
                coreIsRenderingField = core.getField("isRenderingPlayer");
            } catch (Throwable ignored) {
                coreIsRenderingField = null;
            }
        }
    }

    /** True while First-Person Model is actively rendering the local player's body in first-person view. */
    public static boolean isRenderingFirstPersonPlayer() {
        if (!isLoaded()) return false;
        resolve();
        try {
            if (apiIsRenderingPlayer != null) {
                return Boolean.TRUE.equals(apiIsRenderingPlayer.invoke(null));
            }
            if (coreIsRenderingField != null) {
                return coreIsRenderingField.getBoolean(null);
            }
        } catch (Throwable ignored) {
            // Fail open rather than crashing if an upstream update alters the API.
        }
        return false;
    }

    /**
     * Returns true when a torso/back layer (such as the jetpack) should be suppressed for {@code entity}
     * because First-Person Model is rendering the local camera entity in first-person perspective.
     */
    public static boolean shouldHideInFirstPerson(LivingEntity entity) {
        if (entity == null || !isLoaded()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (entity != mc.player && entity != mc.getCameraEntity()) return false;
        if (!mc.options.getCameraType().isFirstPerson()) return false;
        return isRenderingFirstPersonPlayer();
    }
}

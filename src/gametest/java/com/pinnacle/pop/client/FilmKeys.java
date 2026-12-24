package com.pinnacle.pop.client;

import net.minecraft.client.Minecraft;

/** The attack button, for a preview window that has no focus. */
public final class FilmKeys {
    public static void press(Minecraft mc) { CombatHud.strike(mc.player); }
    private FilmKeys() {}
}

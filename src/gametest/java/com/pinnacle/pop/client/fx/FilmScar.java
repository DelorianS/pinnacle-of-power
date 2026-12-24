package com.pinnacle.pop.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Blade paths across the wall in front of the player, for {@code DuelPreview} view 8. */
public final class FilmScar {
    public static void cut(Minecraft mc, int n) {
        var eye = mc.player.getEyePosition();
        for (int i = 0; i < 5; i++) {
            double x = -.9 + i * .36;
            BladeSparks.scrape(mc.level, mc.player, eye.add(x, .5 - n * .35 + x * .3, 2.9), eye.add(x + .3, .5 - n * .35 + (x + .3) * .3, 3.9), 0x46C8FF);
        }
    }
    private FilmScar() {}
}

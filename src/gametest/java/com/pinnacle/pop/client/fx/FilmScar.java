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
    /** A tip trailed through the floor beside the player. */
    public static void drag(Minecraft mc, int n) {
        var way = mc.player.getForward().multiply(1, 0, 1).normalize();
        var side = way.yRot(-1.5708f);
        for (int i = 0; i < 2; i++) {
            double t = n * .9 + i * .45;
            var at = mc.player.position().add(way.scale(-.6 + t)).add(side.scale(1.5 - .13 * t * t));
            BladeSparks.scrape(mc.level, mc.player, at.add(0, .2, 0), at.add(way.scale(.4)).add(0, -.25, 0), 0x46C8FF);
        }
    }
    private FilmScar() {}
}

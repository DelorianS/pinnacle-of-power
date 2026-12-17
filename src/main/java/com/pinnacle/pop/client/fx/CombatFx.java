package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.client.CombatHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import java.awt.Color;
import static com.pinnacle.pop.client.fx.Lode.*;

final class CombatFx {
    static void plasma(ClientLevel level, Vec3 pos, Vec3 dir, int rgb, float power, int shooter, int handSide) {
        var mc = Minecraft.getInstance();
        boolean impact = shooter == -1;
        boolean local = !impact && mc.player != null && mc.player.getId() == shooter;
        if (local) CombatHud.shot(power);
        if (!impact && level.getEntity(shooter) instanceof net.minecraft.world.entity.player.Player player)
            com.pinnacle.pop.client.WeaponMotion.fired(player, power, handSide);
        if (!impact) {
            pos = pos.add(dir.scale(.92));
            if (local && mc.options.getCameraType().isFirstPerson()) {
                int mainSign = mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
                double hand = handSide != 0 ? handSide * mainSign : mainSign;
                pos = pos.add(dir.cross(new Vec3(0,1,0)).normalize().scale(hand * (.27 - power * .13))).add(0,-.08,0);
            } else if (com.pinnacle.pop.compat.Compat.epicFight()
                    && level.getEntity(shooter) instanceof net.minecraft.world.entity.player.Player player) {
                pos = SaberSockets.muzzle(player, mc.getFrameTime(), pos, handSide);
            }
        }
        Color color = new Color(rgb);
        float size = (impact ? .56f : .26f) * (1 + power);
        glow(level, pos, Vec3.ZERO, Color.WHITE, color, size, 4, .92f);
        glow(level, pos, Vec3.ZERO, color, color, size * 2, 6, .49f);
        for (int i = 0; i < (impact ? 13 + power * 14 : 6); i++) {
            Vec3 vel = randomUnit().scale(range(.04f, .23f)).add(dir.scale(impact ? -.14 : .15));
            spark(level, pos, vel, Color.WHITE, color, .28f + power * .37f, .024f, impact ? 10 : 4, .4f);
        }
        if (impact) {
            for (int i = 0; i < 4; i++)
                smoke(level, pos, randomUnit().scale(.04).add(0,.05,0), color.darker(), .34f, 15, .43f);
            if (power > .7f) PowerFx.shake(pos, .14f, 5, .025f);
        }
    }

    static void kick(ClientLevel level, Vec3 pos, Vec3 launch, int id, int rgb) {
        if (level.getEntity(id) instanceof net.minecraft.world.entity.player.Player p)
            com.pinnacle.pop.client.WallFlip.start(p);
        Color color = new Color(rgb);
        Vec3 side = launch.cross(new Vec3(0,1,0)).normalize();
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            Vec3 radial = side.scale(Math.cos(angle)).add(0, Math.sin(angle), 0);
            glow(level, pos.add(radial.scale(.16)), radial.scale(.1), Color.WHITE, color, .14f, 7, .74f);
            if (i % 2 == 0) spark(level, pos, radial.scale(.18).add(launch.scale(.16)),
                    Color.WHITE, color, .34f, .024f, 7, .6f);
        }
        for (int i = 0; i < 6; i++) smoke(level, pos, randomUnit().scale(.07), Color.GRAY, .48f, 14, .55f);
    }

    static void rift(ClientLevel level, Vec3 pos, Vec3 dir, int rgb, double tilt, double width) {
        Color color = new Color(rgb);
        Vec3 right = dir.cross(Math.abs(dir.y) > .98 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 axis = right.scale(Math.cos(tilt)).add(right.cross(dir).scale(Math.sin(tilt)));
        for (int i = -22; i <= 22; i++) {
            double u = i / 22d;
            Vec3 pt = pos.add(axis.scale(width * u)).subtract(dir.scale(1.28 * u * u));
            if (Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(pt) < 2.4) continue;
            float edge = (float)(1 - .83 * u * u);
            glow(level, pt, dir.scale(.44), Color.WHITE, color, .20f * edge, 4, .66f);
            glow(level, pt, dir.scale(.18), color, color, .48f * edge, 5, .41f);
            if (i % 4 == 0) spark(level, pt, randomUnit().scale(.13).subtract(dir.scale(.1)),
                    Color.WHITE, color, .52f, .035f, 8, 0);
        }
    }
}

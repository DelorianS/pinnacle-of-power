package com.pinnacle.pop.combat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.phys.Vec3;

public final class ReturnShot {
    private ReturnShot() {}

    public static boolean hostile(ServerPlayer player, Projectile shot) {
        if (!(shot instanceof Arrow || shot instanceof SpectralArrow || shot instanceof Fireball
                || shot instanceof WitherSkull || shot instanceof ThrownPotion || shot instanceof Snowball
                || shot instanceof LlamaSpit || shot instanceof com.pinnacle.pop.entity.PlasmaBolt)) return false;
        if (!(shot.getOwner() instanceof LivingEntity shooter) || !shooter.isAlive() || shooter == player
                || player.isAlliedTo(shooter) || shooter instanceof Player other && !player.canHarmPlayer(other)) return false;

        return true;
    }

    public static Vec3 launch(ServerPlayer player, LivingEntity shooter, Projectile shot, Vec3 contact) {
        double speed = Mth.clamp(shot.getDeltaMovement().length() * 1.35, 2.4, 3.7);
        Vec3 target = shooter.getBoundingBox().getCenter().subtract(contact);
        double ticks = target.length() / speed;
        double gravity = shot.isNoGravity() || shot instanceof AbstractHurtingProjectile ? 0
                : shot instanceof Snowball || shot instanceof LlamaSpit ? .03 : .05;
        Vec3 aim = target.add(shooter.getDeltaMovement().multiply(1, 0, 1).scale(Math.min(8, ticks)))
                .add(0, gravity * ticks * Math.max(0, ticks - 1) / 2, 0).normalize();

        // Sneak on a perfect deflection to send the shot down the sightline, including into cover.
        if (player.isShiftKeyDown()) aim = player.getLookAngle();
        if (!(shot.getType().create(player.serverLevel()) instanceof Projectile returned)) return aim;
        CompoundTag data = shot.saveWithoutId(new CompoundTag());
        data.remove("UUID");
        data.remove("Owner");
        data.remove("LeftOwner");
        returned.load(data);
        returned.setOwner(player);
        if (returned instanceof AbstractArrow arrow) arrow.pickup = ((AbstractArrow) shot).pickup;
        returned.setPos(contact);
        returned.shoot(aim.x, aim.y, aim.z, (float) speed, 0);
        if (returned instanceof AbstractHurtingProjectile fire) {
            fire.xPower = aim.x * .1;
            fire.yPower = aim.y * .1;
            fire.zPower = aim.z * .1;
        }
        player.serverLevel().addFreshEntity(returned);
        return aim;
    }
}

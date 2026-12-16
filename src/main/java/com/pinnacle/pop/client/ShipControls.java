package com.pinnacle.pop.client;

import com.pinnacle.pop.entity.Starship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Client flight model, engine visuals and engine sound. The ship follows the pilot's view. */
public final class ShipControls {
    public static void tick(Starship ship, boolean piloting) {
        var mc = Minecraft.getInstance();
        if (ship.tickCount == 1) mc.getSoundManager().play(new Engine(ship));
        ship.rollO = ship.roll;
        ship.powerO = ship.power;
        if (piloting && mc.player != null) fly(ship, mc);

        float turn = Mth.wrapDegrees(ship.getYRot() - ship.yRotO);
        ship.roll += (Mth.clamp(turn * 7, -38, 38) - ship.roll) * .16f;
        double speed = piloting ? ship.getDeltaMovement().length() : ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo));
        float target = !ship.isVehicle() ? 0 : ship.jumpTicks() > 0 ? 1 : (float) Math.min(1, .2 + speed * .5);
        ship.power += (target - ship.power) * .15f;
        if (ship.power < .25f || ship.tickCount % 2 != 0) return;
        for (int side : new int[]{-1, 1}) {
            Vec3 at = ship.local(ship.isFalcon() ? new Vec3(side*1.25,1.4,-5.27) : new Vec3(side * .62, .75, -3.35));
            Vec3 back = Vec3.directionFromRotation(ship.getXRot(), ship.getYRot()).scale(-.12 - ship.power * .2);
            ship.level().addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, back.x, back.y, back.z);
        }
    }

    private static void fly(Starship ship, Minecraft mc) {
        var p = mc.player;
        Vec3 v = ship.getDeltaMovement();
        if (ship.jumpTicks() > 0) {
            // The computer has the controls: level out and climb away.
            ship.setXRot(ship.getXRot() * .9f);
            ship.setDeltaMovement(v.x * .9, Math.min(1.5, v.y * .98 + .035), v.z * .9);
            return;
        }
        ship.setYRot(ship.getYRot() + Mth.clamp(Mth.wrapDegrees(p.getYRot() - ship.getYRot()) * .16f, -6, 6));
        float pitch = ship.onGround() ? 0 : Mth.clamp(p.getXRot(), -60, 60);
        ship.setXRot(ship.getXRot() + Mth.clamp((pitch - ship.getXRot()) * .14f, -4, 4));

        boolean typing = mc.screen != null;
        double thrust = typing ? 0 : p.input.forwardImpulse * (mc.options.keySprint.isDown() ? .12 : .06);
        if (thrust < 0) thrust *= .4;
        double strafe = typing ? 0 : p.input.leftImpulse * .025;
        double lift = !typing && p.input.jumping ? .05 : 0;
        Vec3 ahead = Vec3.directionFromRotation(ship.getXRot(), ship.getYRot());
        Vec3 left = new Vec3(Mth.cos(ship.getYRot() * Mth.DEG_TO_RAD), 0, Mth.sin(ship.getYRot() * Mth.DEG_TO_RAD));
        ship.setDeltaMovement(v.scale(.945).add(ahead.scale(thrust)).add(left.scale(strafe)).add(0, lift, 0));
    }

    private static final class Engine extends AbstractTickableSoundInstance {
        private final Starship ship;

        Engine(Starship ship) {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.ship = ship;
            looping = true;
            delay = 0;
            volume = .001f;
        }

        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            if (ship.isRemoved()) { stop(); return; }
            x = ship.getX(); y = ship.getY(); z = ship.getZ();
            volume = ship.power * .45f;
            pitch = .45f + ship.power * .5f;
        }
    }

    private ShipControls() {}
}

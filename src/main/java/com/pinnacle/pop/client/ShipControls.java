package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.entity.Starship;
import org.lwjgl.glfw.GLFW;
import com.pinnacle.pop.net.BoostPacket;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.space.IonDrive;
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
        ship.burnO = ship.burn;
        boolean active = (ship.driveStatus() & IonDrive.ACTIVE) != 0;
        ship.burn = Mth.approach(ship.burn,active ? 1 : 0,.19f);
        if (ship.burnO == 0 && active) ship.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH,.64f,.62f);
        if (piloting && mc.player != null) fly(ship, mc);

        float turn = Mth.wrapDegrees(ship.getYRot() - ship.yRotO);
        ship.roll += (Mth.clamp(turn * 5 - (piloting && mc.player!=null && mc.screen==null ? mc.player.input.leftImpulse * 16 : 0), -42, 42) - ship.roll) * .16f;
        double speed = piloting ? ship.getDeltaMovement().length() : ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo));
        float target = !ship.isVehicle() ? 0 : ship.jumpTicks() > 0 ? 1 : (float) Math.min(1, .2 + speed * .5);
        ship.power += (target - ship.power) * .15f;
        if (ship.power < .25f || !active && ship.tickCount % 2 != 0) return;
        for (int side : new int[]{-1, 1}) {
            Vec3 at = ship.local(ship.isFalcon() ? new Vec3(side*2.5,2.8,-10.54) : new Vec3(side * .62, .75, -3.35));
            Vec3 back = Vec3.directionFromRotation(ship.getXRot(), ship.getYRot()).scale(-.12 - ship.power * .2 - ship.burn * .56);
            ship.level().addParticle(active ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD, at.x, at.y, at.z, back.x, back.y, back.z);
        }
    }

    // Toggle Sprint is common on foot. A held thruster must still cut out on key-up.
    private static boolean boostHeld(Minecraft mc) {
        var key=mc.options.keySprint.getKey();
        long window=mc.getWindow().getWindow();
        if (key.getValue()<0) return false;
        return switch(key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window,key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window,key.getValue())==GLFW.GLFW_PRESS;
            default -> mc.options.keySprint.isDown();
        };
    }

    private static void fly(Starship ship, Minecraft mc) {
        var p = mc.player;
        Vec3 v = ship.getDeltaMovement();
        boolean free = mc.screen==null && mc.isWindowActive() && ship.jumpTicks()==0;
        boolean request = free && p.input.forwardImpulse > 0 && boostHeld(mc);
        if (request != ship.requestingBoost || request && ship.tickCount%6==0) {
            ship.requestingBoost = request;
            Network.CH.sendToServer(new BoostPacket(ship.getId(),request));
        }
        if (ship.jumpTicks() > 0) {
            ship.setXRot(ship.getXRot() * .9f);
            ship.setDeltaMovement(v.x * .9, Math.min(1.5, v.y * .98 + .035), v.z * .9);
            return;
        }
        int status = ship.driveStatus();
        boolean boost = request && (status & IonDrive.ACTIVE)!=0;
        boolean brake = free && mc.options.keyUp.isDown() && mc.options.keyDown.isDown();
        float rate = (ship.isFalcon() ? 6.5f : 9f) * (boost ? .8f : brake ? 1.4f : 1);
        float turn = Mth.wrapDegrees(p.getYRot()-ship.getYRot());
        ship.setYRot(ship.getYRot()+Mth.clamp(turn*.24f,-rate,rate));
        float pitch = ship.onGround() ? 0 : Mth.clamp(p.getXRot(),-72,72);
        ship.setXRot(ship.getXRot()+Mth.clamp((pitch-ship.getXRot())*.21f,-rate*.75f,rate*.75f));
        ship.setDeltaMovement(IonDrive.velocity(v,ship.getYRot(),ship.getXRot(),
                free ? p.input.forwardImpulse : 0, free ? p.input.leftImpulse : 0,free && p.input.jumping,
                brake || !free,ship.isFalcon(),(status & IonDrive.ORBIT)!=0,boost));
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
            volume = ship.power * .45f + ship.burn * .18f;
            pitch = .45f + ship.power * .5f + ship.burn * .34f;
        }
    }

    private ShipControls() {}
}

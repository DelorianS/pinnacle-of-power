package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.BoostPacket;
import com.pinnacle.pop.net.AerobaticsPacket;
import com.pinnacle.pop.space.Aerobatics;
import com.pinnacle.pop.space.FlightAttitude;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.registry.ShipSounds;
import com.pinnacle.pop.space.IonDrive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Client flight model, engine visuals and engine sound. The ship follows the pilot's view. */
public final class ShipControls {
    public static void tick(Starship ship, boolean piloting) {
        var mc = Minecraft.getInstance();
        sounds(ship, mc);
        ship.rollO = ship.roll;
        ship.powerO = ship.power;
        ship.burnO = ship.burn;
        boolean active = (ship.driveStatus() & IonDrive.ACTIVE) != 0;
        ship.burn = Mth.approach(ship.burn,active ? 1 : 0,.19f);
        if (ship.burnO == 0 && active) ship.level().playLocalSound(ship.getX(), ship.getY(), ship.getZ(),
                (ship.isFalcon() ? ShipSounds.FALCON_BOOST : ShipSounds.WAYFARER_BOOST).get(), ship.getSoundSource(),
                ship.isFalcon() ? 1.6f : 1.2f, .95f + ship.level().random.nextFloat() * .1f, false);
        if (piloting && mc.player != null) fly(ship, mc);
        else ship.lookingAround = false;
        ship.aisleO = ship.aisle;
        if (!ship.lookingAround || !mc.options.getCameraType().isFirstPerson()) ship.aisleTarget = 0;
        ship.aisle = Mth.approach(ship.aisle, ship.aisleTarget, ship.lookingAround ? .25f : .8f);

        float turn = Mth.wrapDegrees(ship.getYRot() - ship.yRotO);
        float bank = !ship.manualFlight() && ship.maneuver() == null ? Mth.clamp(turn * 4 - (piloting && mc.player != null && mc.screen == null
                ? mc.player.input.leftImpulse * 14 : 0), -36, 36) : 0;
        ship.roll += (bank - ship.roll) * .19f;
        double speed = piloting ? ship.getDeltaMovement().length() : ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo));
        float target = !ship.isVehicle() ? 0 : ship.jumpTicks() > 0 ? 1 : (float) Math.min(1, .2 + speed * .5);
        ship.power += (target - ship.power) * .15f;
        if (ship.power < .25f || !active && ship.tickCount % 2 != 0) return;
        Vec3 back = FlightAttitude.rotate(ship.rotation(1), new Vec3(0,0,1)).scale(-.12 - ship.power * .2 - ship.burn * .56);
        for (int side : new int[]{-1, 1}) {
            Vec3 at = ship.local(ship.fighter() ? ship.exhaust(side) : ship.isShuttle() ? new Vec3(side*2.52,1.22,-4.95) : ship.isFalcon() ? new Vec3(side*2.5,2.8,-10.54) : new Vec3(side * .62, .75, -3.35));
            ship.level().addParticle(active ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD, at.x, at.y, at.z, back.x, back.y, back.z);
        }
    }

    static void buttons(Minecraft mc) {
        Aerobatics pressed = null;
        for (var entry : SpaceClient.MOVES.entrySet()) {
            while (entry.getValue().consumeClick()) pressed = entry.getKey();
        }
        while (SpaceClient.LOOK.consumeClick()) { /* hold binding */ }
        boolean toggle = false;
        while (SpaceClient.MANUAL.consumeClick()) toggle = true;
        if (mc.player == null || !(mc.player.getVehicle() instanceof Starship ship) || !ship.manualFlight())
            ManualFlight.reset();
        if (mc.screen != null || !mc.isWindowActive() || mc.player == null
                || !(mc.player.getVehicle() instanceof Starship ship) || ship.getControllingPassenger() != mc.player
                || !ship.acceptsSteering()) return;
        if (toggle) ManualFlight.toggle(ship, mc.player);
        else if (pressed != null && !ship.manualFlight() && ship.maneuver() == null)
            Network.CH.sendToServer(new AerobaticsPacket(ship.getId(), pressed));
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
        boolean look = free && SpaceClient.LOOK.isDown();
        if (ship.lookingAround && !look) {
            p.setYRot(ship.getYRot());
            p.setXRot(ship.getXRot());
            p.yRotO = p.getYRot();
            p.xRotO = p.getXRot();
        }
        ship.lookingAround = look;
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
        if (ship.manualFlight()) {
            ManualFlight.fly(ship, p, free, brake, boost);
            return;
        }
        float rate = (ship.isFalcon() ? 6.5f : 9f) * (boost ? .8f : brake ? 1.4f : 1);
        Aerobatics move = ship.maneuver();
        boolean loop = move != null && move.vertical;
        if (!look && !loop && free) {
            float turn = Mth.wrapDegrees(p.getYRot()-ship.getYRot());
            ship.setYRot(ship.getYRot()+Mth.clamp(turn*.24f,-rate,rate));
            float pitch = ship.onGround() ? 0 : Mth.clamp(p.getXRot(),-85,85);
            ship.setXRot(ship.getXRot()+Mth.clamp((pitch-ship.getXRot())*.21f,-rate*.75f,rate*.75f));
        }
        float pitch = ship.getXRot() + ship.loop(1);
        if (loop) v = move.redirect(v, ship.getYRot(), pitch);
        ship.setDeltaMovement(IonDrive.velocity(v,ship.getYRot(),pitch,
                free ? p.input.forwardImpulse : 0, free ? p.input.leftImpulse : 0,free && p.input.jumping,
                brake || !free,ship.isFalcon(),(status & IonDrive.ORBIT)!=0,boost,
                move != null && !loop ? ship.bank(1) : 0));
    }

    /** Keeps one engine loop per ship, of the right model, and a hyperdrive charge while the countdown runs. */
    private static void sounds(Starship ship, Minecraft mc) {
        var sounds = mc.getSoundManager();
        // A loop can be culled (out of range, channel limit) or belong to the wrong hull once the Falcon flag syncs.
        if (!(ship.engineSound instanceof Engine e) || e.isStopped() || e.falcon != ship.isFalcon()
                || ship.tickCount % 20 == 0 && !sounds.isActive(e)) {
            if (ship.engineSound instanceof Engine old) old.end();
            var next = new Engine(ship);
            ship.engineSound = next;
            sounds.play(next);
        }
        if (ship.jumpTicks() > 0 && !(ship.chargeSound instanceof Charge c && !c.isStopped())) {
            var charge = new Charge(ship);
            ship.chargeSound = charge;
            sounds.play(charge);
        }
    }

    /** The drive loop. Volume follows engine output and pitch climbs with speed and boost. */
    private static final class Engine extends AbstractTickableSoundInstance {
        private final Starship ship;
        final boolean falcon;

        Engine(Starship ship) {
            super((ship.isFalcon() ? ShipSounds.FALCON_ENGINE : ShipSounds.WAYFARER_ENGINE).get(), SoundSource.NEUTRAL,
                    SoundInstance.createUnseededRandom());
            this.ship = ship;
            falcon = ship.isFalcon();
            looping = true;
            delay = 0;
            volume = .001f;
            x = ship.getX(); y = ship.getY(); z = ship.getZ();
        }

        void end() { stop(); }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            if (ship.isRemoved() || ship.engineSound != this) { stop(); return; }
            x = ship.getX(); y = ship.getY(); z = ship.getZ();
            float charge = ship.jumpTicks() > 0 ? 1 - ship.jumpTicks() / (float) Starship.JUMP_TICKS : 0;
            if (falcon) {
                volume = ship.power * .75f + ship.burn * .3f;
                pitch = .62f + ship.power * .38f + ship.burn * .26f + charge * .15f;
            } else {
                volume = ship.power * .6f + ship.burn * .22f;
                pitch = .6f + ship.power * .5f + ship.burn * .32f + charge * .2f;
            }
            volume = Math.max(.001f, volume);
        }
    }

    /** Hyperdrive charge, tied to the countdown so an aborted jump stops it. */
    private static final class Charge extends AbstractTickableSoundInstance {
        private final Starship ship;

        Charge(Starship ship) {
            super(ShipSounds.HYPERSPACE_CHARGE.get(), ship.getSoundSource(), SoundInstance.createUnseededRandom());
            this.ship = ship;
            delay = 0;
            volume = 1.8f;
            pitch = ship.isFalcon() ? .85f : 1;
            x = ship.getX(); y = ship.getY(); z = ship.getZ();
        }

        @Override public void tick() {
            if (ship.isRemoved() || ship.jumpTicks() <= 0 || ship.chargeSound != this) { stop(); return; }
            x = ship.getX(); y = ship.getY(); z = ship.getZ();
        }
    }

    private ShipControls() {}
}

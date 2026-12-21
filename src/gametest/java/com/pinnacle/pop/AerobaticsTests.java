package com.pinnacle.pop;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Aerobatics;
import com.pinnacle.pop.space.IonDrive;
import com.pinnacle.pop.space.FlightAttitude;
import org.joml.Quaternionf;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class AerobaticsTests {
    @GameTest(template="arena")
    public static void loopsAndRolls(GameTestHelper h) {
        for (boolean heavy : new boolean[]{false,true}) {
            for (var move : Aerobatics.values()) {
                int duration = move.duration(heavy);
                var v = new Vec3(0,0,1.78 * (heavy ? .92 : 1));
                var position = Vec3.ZERO;
                for (int tick = 1; tick <= duration; tick++) {
                    float angle = move.angle(tick, heavy);
                    float pitch = move.vertical ? angle : 0;
                    v = IonDrive.velocity(move.redirect(v,0,pitch),0,pitch,1,0,false,false,heavy,false,false,
                            move.vertical ? 0 : angle);
                    position = position.add(v);
                    h.assertTrue(v.length() < 3.81,"Flight speed bounded");
                    if (tick == duration/2) {
                        h.assertTrue(Math.abs(angle) == 180,"Inverted at midpoint");
                        if (move.vertical) h.assertTrue(v.z < 0 && (move == Aerobatics.LOOP ? position.y > 15 : position.y < -15),
                                "Loop reverses heading and changes altitude");
                    }
                }
                h.assertTrue(Math.abs(move.angle(duration, heavy)) == 360 && v.z > 1.6,"Full rotation recovers forward thrust");
                if (move.vertical) h.assertTrue(position.length() < .05,"Cruise loop closes");
            }
        }
        var jet = IonDrive.velocity(Vec3.ZERO,0,0,0,1,false,false,false,false,false,90);
        h.assertTrue(jet.y > .09 && Math.abs(jet.x) < .001,"Roll rotates lateral thrust");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void manualSteering(GameTestHelper h) {
        // Euler angles are only a presentation of the attitude. Check the complete basis at both poles.
        for (float pitch : new float[]{-270,-180,-125,-90.01f,-90,-89.99f,0,74,90,100,180,270}) {
            for (float bank : new float[]{-135,0,35,90,180}) {
                var rotation = FlightAttitude.of(67, pitch, bank);
                var a = FlightAttitude.angles(rotation, -29);
                var reconstructed = FlightAttitude.of(a.yaw(), a.pitch(), a.roll());
                h.assertTrue(Math.abs(rotation.dot(reconstructed)) > .99999f, "View follows ship at " + pitch + "/" + bank);
            }
        }
        var q = new Quaternionf();
        for (int i=0; i<15; i++) q = FlightAttitude.steer(q,0,-6,0);
        var forward = IonDrive.velocity(Vec3.ZERO,q,1,0,false,false,false,false,false);
        h.assertTrue(forward.y > .18 && forward.horizontalDistance() < .0001,"Vertical thrust");
        for (int i=0; i<15; i++) q = FlightAttitude.steer(q,0,-6,0);
        var lift = IonDrive.velocity(Vec3.ZERO,q,0,0,true,false,false,false,false);
        h.assertTrue(lift.y < -.14,"Lift points down after half a loop");
        var banked = FlightAttitude.of(0,0,90);
        var pitchUp = FlightAttitude.steer(banked,0,-30,0);
        h.assertTrue(FlightAttitude.rotate(pitchUp,new Vec3(0,0,1)).x < -.49,"Pulling up turns toward the bank");
        var yawRight = FlightAttitude.steer(banked,30,0,0);
        h.assertTrue(FlightAttitude.rotate(yawRight,new Vec3(0,0,1)).y < -.49,"Yaw follows the wings");
        for (int i=0; i<10000; i++) q = FlightAttitude.steer(q,2.12f,-3.15f,4.6f);
        h.assertTrue(Math.abs(q.lengthSquared()-1) < .00001f, "Combined rotations remain normalized");
        h.succeed();
    }

    @GameTest(template="arena")
    public static void ternCrew(GameTestHelper h) {
        var ship = ModEntities.STARSHIP.get().create(h.getLevel());
        ship.setHull(Starship.Hull.TERN);
        // The arena can be below ground. Exercise the airborne checks in clear sky on every seed.
        var at = h.absoluteVec(new Vec3(3,0,3));
        ship.moveTo(at.x,h.getLevel().getMaxBuildHeight() - 16,at.z,0,0);
        h.getLevel().addFreshEntity(ship);
        try {
            ship.startManeuver(Aerobatics.RIGHT);
            h.assertTrue(ship.maneuver() == null,"An empty ship cannot roll");
            for (int i=0; i<5; i++) h.assertTrue(h.makeMockPlayer().startRiding(ship),"Tern seat " + i);
            h.assertFalse(h.makeMockPlayer().startRiding(ship),"No sixth seat");
            ship.startManeuver(Aerobatics.RIGHT);
            h.assertTrue(ship.maneuver() == Aerobatics.RIGHT,"Roll starts in clear air");
            ship.startManeuver(Aerobatics.LOOP);
            h.assertTrue(ship.maneuver() == Aerobatics.RIGHT,"Can't override an active roll");
            ship.setAttitude(new Quaternionf(Float.NaN,0,0,1));
            ship.setAttitude(new Quaternionf(3,4,0,0));
            h.assertFalse(ship.manualFlight(),"Bad rotations are rejected");
            var held = FlightAttitude.of(46,-123,37);
            ship.setAttitude(held);
            ship.startManeuver(Aerobatics.OUTSIDE);
            h.assertTrue(ship.manualFlight() && ship.maneuver() == null, "Manual steering takes over from assisted rolls");
            h.assertTrue(Math.abs(held.dot(ship.rotation(1))) > .99999f, "Arbitrary angle held");
            var tag = ship.saveWithoutId(new CompoundTag());
            var restored = ModEntities.STARSHIP.get().create(h.getLevel());
            restored.load(tag);
            h.assertTrue(restored.isShuttle() && !restored.isFalcon() && restored.getBbWidth() == 5.8f
                    && restored.getPickResult().is(SpaceRegistry.TERN.get()) && restored.maneuver() == null && !restored.manualFlight(),
                    "Reload preserves hull but clears transient move");
            ship.getControllingPassenger().stopRiding();
            h.assertTrue(ship.maneuver() == null && !ship.manualFlight(),"Pilot departure levels the ship");
        } finally {
            ship.ejectPassengers();
            ship.discard();
        }
        h.succeed();
    }
}

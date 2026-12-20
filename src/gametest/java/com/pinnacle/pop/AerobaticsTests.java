package com.pinnacle.pop;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Aerobatics;
import com.pinnacle.pop.space.IonDrive;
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
    public static void ternCrew(GameTestHelper h) {
        var ship = ModEntities.STARSHIP.get().create(h.getLevel());
        ship.setHull(Starship.Hull.TERN);
        // Arena height varies with terrain and batch placement. Keep the crew in open sky.
        var at = h.absoluteVec(new Vec3(3,0,3));
        ship.moveTo(at.x,h.getLevel().getMaxBuildHeight()-16,at.z,0,0);
        h.getLevel().addFreshEntity(ship);
        try {
            ship.startManeuver(Aerobatics.RIGHT);
            h.assertTrue(ship.maneuver() == null,"An empty ship cannot roll");
            for (int i=0; i<5; i++) h.assertTrue(h.makeMockPlayer().startRiding(ship),"Tern seat " + i);
            h.assertFalse(h.makeMockPlayer().startRiding(ship),"No sixth seat");
            ship.startManeuver(Aerobatics.RIGHT);
            ship.startManeuver(Aerobatics.LOOP);
            h.assertTrue(ship.maneuver() == Aerobatics.RIGHT,"Can't override an active roll");
            var tag = ship.saveWithoutId(new CompoundTag());
            var restored = ModEntities.STARSHIP.get().create(h.getLevel());
            restored.load(tag);
            h.assertTrue(restored.isShuttle() && !restored.isFalcon() && restored.getBbWidth() == 5.8f
                    && restored.getPickResult().is(SpaceRegistry.TERN.get()) && restored.maneuver() == null,
                    "Reload preserves hull but clears transient move");
            ship.getControllingPassenger().stopRiding();
            h.assertTrue(ship.maneuver() == null,"Pilot departure levels the ship");
        } finally {
            ship.ejectPassengers();
            ship.discard();
        }
        h.succeed();
    }
}

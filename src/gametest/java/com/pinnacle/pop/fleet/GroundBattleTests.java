package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class GroundBattleTests {
    @GameTest(template="arena", batch="ground_sortie", timeoutTicks=300)
    public static void captainSortie(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var deck = Galaxy.level(server, FleetCommand.DECK);
        var storage = server.overworld().getDataStorage();
        var previousFleet = FleetCommand.get(server);
        var previousBattle = GroundBattle.get(server);
        var director = new GroundBattle();
        var origin = new BlockPos(2048,96,2048);
        var entry = Vec3.atBottomCenterOf(origin.offset(FlightDeck.ENTRY));
        var captain = FleetCrewTests.player(deck,"SortiePilot",entry,new ArrayList<>());
        FleetCrewTests.commission(captain);
        var berth = FleetCrewTests.berth(captain.getUUID(),origin);
        var ships = new ListTag();
        ships.add(berth);
        var data = new CompoundTag();
        data.put("Ships",ships);
        storage.set("pop_venators",FleetCommand.load(data));
        storage.set("pop_defences",director);
        try {
            h.assertTrue(GroundBattle.deploy(captain)==1 && captain.level()==Galaxy.level(server,Coruscant.CITY)
                    && captain.blockPosition().closerThan(Coruscant.PORT,16),"Dispatch from a saved carrier berth");
            var saved = FleetCommand.get(server).save(new CompoundTag());
            storage.set("pop_venators",FleetCommand.load(saved));
            h.assertTrue(FleetCommand.awaitingExtraction(captain),"Extraction survives carrier reload");
            h.assertTrue(server.getCommands().performPrefixedCommand(captain.createCommandSourceStack(),"venator extract")==1
                    && captain.level()==deck && captain.position().distanceTo(entry)<.01,"Extract to the same bridge");
            var after = FleetCommand.get(server).save(new CompoundTag()).getList("Ships",10).getCompound(0);
            h.assertTrue(!after.getBoolean("OnSortie") && after.getUUID("Docked").equals(berth.getUUID("Docked"))
                    && after.getString("Home").equals(berth.getString("Home")),"Recovery preserves the docked ship and return world");
        } finally {
            captain.discard();
            for(int i=0;i<30;i++) director.update(server);
            storage.set("pop_defences",previousBattle);
            storage.set("pop_venators",previousFleet);
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="planet_defence", timeoutTicks=300)
    public static void reinforcements(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = Galaxy.level(server, Naboo.WORLD);
        var storage = server.overworld().getDataStorage();
        var previous = GroundBattle.get(server);
        var director = new GroundBattle();
        storage.set("pop_defences", director);
        var pad = Naboo.PORT;
        var area = new AABB(pad).inflate(60);
        for (int dx : new int[]{-8,8}) for (int dz : new int[]{-24,-8,8,24})
            level.getChunkAt(pad.offset(dx,0,dz));
        var captain = FleetCrewTests.player(level,"LandingTeam",Vec3.atBottomCenterOf(pad),new ArrayList<>());
        Runnable cleanup = () -> {
            level.getEntitiesOfClass(Entity.class, area, e -> e.getPersistentData().getBoolean(GroundBattle.UNIT)).forEach(Entity::discard);
            captain.discard();
            storage.set("pop_defences", previous);
        };
        try {
            var commands = server.getCommands();
            var source = captain.createCommandSourceStack();
            h.assertTrue(commands.performPrefixedCommand(source,"venator deploy") == 1, "Dispatch from Theed");
            h.assertTrue(commands.performPrefixedCommand(source,"venator deploy") == 0, "Repeated call rejected");
            h.assertTrue(!FleetCommand.awaitingExtraction(captain), "Local caller has no berth ticket");
            h.assertTrue(CloneOrders.squad(captain).isEmpty(), "No squad before touchdown");
            h.runAfterDelay(120, () -> {
                try {
                    h.assertTrue(CloneOrders.squad(captain).size() == 4, "Flight delivers four clones");
                    h.assertTrue(commands.performPrefixedCommand(source,"clones follow blue") == 2, "Order Blue");
                    for (var clone : CloneOrders.squad(captain))
                        h.assertTrue(clone.following() == (clone.slot() < 2), "Gold holds position");
                    // Run the director's half-second pulses without simulating three minutes of combat.
                    int waves = 0;
                    for (int pulse = 0; pulse < 80; pulse++) {
                        director.update(server);
                        var wave = level.getEntitiesOfClass(BattleDroid.class, area,
                                d -> d.getPersistentData().getBoolean(GroundBattle.UNIT));
                        if (wave.isEmpty()) continue;
                        waves++;
                        h.assertTrue(wave.size() == 2+2*waves, "Escalating ground wave " + waves);
                        wave.forEach(Entity::discard);
                    }
                    h.assertTrue(waves == 3 && Credits.get(captain) == 120, "One successful defence payout");
                    h.assertTrue(CloneOrders.squad(captain).isEmpty(), "Squad recalled after victory");
                    storage.set("pop_defences", GroundBattle.load(director.save(new CompoundTag())));
                    h.assertTrue(GroundBattle.deploy(captain) == 0, "Cooldown persists after reload");
                    h.succeed();
                } finally {
                    cleanup.run();
                }
            });
        } catch (RuntimeException | AssertionError failed) {
            cleanup.run();
            throw failed;
        }
    }
}

package com.pinnacle.pop.naboo;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class OtohTests {
    @GameTest(template = "arena", batch = "naboo")
    public static void submergedCouncil(GameTestHelper h) {
        var column = new NabooColumn();
        h.assertTrue(column.build(0, 500)[31 - NabooColumn.MIN].isAir(), "Dry council aisle");
        h.assertTrue(column.build(0, 512)[60 - NabooColumn.MIN].getFluidState().is(Fluids.WATER),
                "Lake water covers the council crown");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "naboo")
    public static void lakeApproach(GameTestHelper h) {
        var column = new NabooColumn();
        for (int z = 190; z <= 420; z++) {
            int x = (int)Math.round(14 * Math.sin((z - 195) * .036));
            for (int u = -1; u <= 1; u++) {
                var states = column.build(x + u, z);
                h.assertTrue(states[NabooColumn.SEA_Y - NabooColumn.MIN].is(Blocks.WATER)
                        && states[NabooColumn.SEA_Y + 1 - NabooColumn.MIN].isAir(),
                        "Unobstructed boat route south of the quays at Z " + z);
            }
        }
        var dive = column.build(0, 454);
        for (int y = 38; y <= NabooColumn.SEA_Y; y++)
            h.assertTrue(dive[y - NabooColumn.MIN].is(Blocks.WATER), "Vertical swim to the entrance at " + y);
        for (var lamp : Naboo.lamps())
            h.assertTrue(column.build(lamp.getX(), lamp.getZ())[lamp.getY() - NabooColumn.MIN]
                    .is(Blocks.OCHRE_FROGLIGHT), "Missing lamp at " + lamp);
        h.succeed();
    }

    @GameTest(template = "arena", batch = "naboo", timeoutTicks = 400)
    public static void moonpool(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(), Naboo.WORLD);
        var gate = new BlockPos(0, 38, 458);
        var hall = new BlockPos(0, 37, 470);
        var chunks = ChunkPos.rangeClosed(new ChunkPos(hall.offset(-12, 0, -12)),
                new ChunkPos(hall.offset(12, 0, 12))).toList();
        var forced = new ArrayList<ChunkPos>();
        for (var c : chunks) if (level.setChunkForced(c.x, c.z, true)) forced.add(c);
        Runnable release = () -> forced.forEach(c -> level.setChunkForced(c.x, c.z, false));
        h.runAtTickTime(399, release);

        h.startSequence().thenWaitUntil(() -> {
            for (var c : chunks)
                h.assertTrue(level.isPositionEntityTicking(c.getWorldPosition()), "Loading Moonpool " + c);
            // Check the original inhabitants before they wander onto the causeways.
            var locals = level.getEntitiesOfClass(Inhabitant.class, new AABB(hall).inflate(12),
                    mob -> mob.kind == Species.GUNGAN_RESIDENT && mob.isAlive() && mob.isPersistenceRequired());
            h.assertTrue(!locals.isEmpty(), "Expected a persistent Gungan in the Moonpool hall");
        }).thenExecute(() -> level.scheduleTick(gate.north(), Fluids.WATER, 1))
                .thenExecuteAfter(100, () -> {
                    try {
                        var state = level.getBlockState(gate);
                        h.assertTrue(state.getBlock() instanceof BubbleGate, "Gate survived the water update");
                        h.assertTrue(state.getCollisionShape(level, gate, CollisionContext.of(h.makeMockSurvivalPlayer()))
                                .isEmpty(), "Players can pass through the gate");
                        h.assertTrue(level.getFluidState(gate.north()).is(Fluids.WATER), "Wet approach to the gate");
                        h.assertTrue(level.isEmptyBlock(gate.south()), "Moonpool entrance stayed dry for five seconds");
                    } finally {
                        release.run();
                    }
                }).thenSucceed();
    }
}

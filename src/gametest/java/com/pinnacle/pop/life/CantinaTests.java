package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.CantinaMusician;
import com.pinnacle.pop.planet.PlanetRegistry;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class CantinaTests {
    @GameTest(template = "arena", batch = "cantina_band", timeoutTicks = 400)
    public static void mosEisleyCantinaBandAndStage(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(), TatooineTowns.WORLD);
        if (level == null) { h.succeed(); return; }
        var origin = new BlockPos(CantinaBand.CANTINA_X, TatooineTowns.portFloor(level), CantinaBand.CANTINA_Z);
        var chunks = ChunkPos.rangeClosed(new ChunkPos(origin.offset(-14, 0, -14)),
                new ChunkPos(origin.offset(14, 0, 14))).toList();
        for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, true);

        h.startSequence().thenWaitUntil(() -> {
            for (var chunk : chunks) h.assertTrue(level.isPositionEntityTicking(chunk.getWorldPosition()), "Cantina loading");
        }).thenExecute(() -> {
            try {
                // Verify upgraded Cantina structure landmarks & Gingar floor invariant
                h.assertTrue(level.getBlockState(origin.offset(8, 0, 0)).is(Blocks.PACKED_MUD), "Gingar floor is packed_mud");
                h.assertTrue(level.getBlockState(origin.offset(-6, 1, 0)).is(PlanetRegistry.FLUTED.get()), "Bandstand fluted bronze rim");
                BlockPos jukebox = origin.offset(-7, 2, -4);
                h.assertTrue(level.getBlockState(jukebox).is(Blocks.JUKEBOX), "Stage jukebox present");

                // Deterministic band population (twice -> no duplicates)
                CantinaBand.populate(level, origin);
                CantinaBand.populate(level, origin);

                for (CantinaBand.Member m : CantinaBand.MEMBERS) {
                    var ent = level.getEntity(m.id());
                    h.assertTrue(ent instanceof CantinaMusician mus
                            && mus.instrument() == m.instrument()
                            && mus.isPlaying()
                            && !mus.shouldBeSaved()
                            && mus.blockPosition().equals(origin.offset(m.dx(), m.dy(), m.dz())),
                            "Missing or misplaced band member " + m.name());
                }
                var all = level.getEntitiesOfClass(CantinaMusician.class, new AABB(origin).inflate(16),
                        CantinaMusician::isStageResident);
                h.assertTrue(all.size() == CantinaBand.MEMBERS.length, "Exact 5-member ensemble");

                // Inserting a disc into the stage jukebox pauses all musicians
                level.setBlock(jukebox, Blocks.JUKEBOX.defaultBlockState().setValue(JukeboxBlock.HAS_RECORD, true), 3);
                CantinaBand.populate(level, origin);
                for (CantinaBand.Member m : CantinaBand.MEMBERS) {
                    var mus = (CantinaMusician) level.getEntity(m.id());
                    h.assertTrue(mus != null && !mus.isPlaying(), m.name() + " should pause when jukebox has record");
                }
                // Removing the disc resumes the set
                level.setBlock(jukebox, Blocks.JUKEBOX.defaultBlockState().setValue(JukeboxBlock.HAS_RECORD, false), 3);
                CantinaBand.populate(level, origin);
                for (CantinaBand.Member m : CantinaBand.MEMBERS) {
                    var mus = (CantinaMusician) level.getEntity(m.id());
                    h.assertTrue(mus != null && mus.isPlaying(), m.name() + " should resume when jukebox clears");
                }
            } finally {
                for (CantinaBand.Member m : CantinaBand.MEMBERS) {
                    var ent = level.getEntity(m.id());
                    if (ent != null) ent.discard();
                }
                for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false);
            }
        }).thenSucceed();
    }
}

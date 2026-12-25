package com.pinnacle.pop.naboo;

import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.planet.ColumnPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The plan, glow anchors and residents share one source of coordinates in tools/gen_otoh.py. */
final class OtohGunga {
    // A remote client only needs the small light index.
    private static final class Terrain {
        static final ColumnPlan CITY = new ColumnPlan("otoh", 96);
    }

    static final List<BlockPos> LAMPS;
    private static final List<BlockPos> LOCALS;

    static {
        var data = OtohGunga.class.getResourceAsStream("/data/pinnacleofpower/otoh.points");
        try (var stream = new DataInputStream(Objects.requireNonNull(data))) {
            LAMPS = positions(stream);
            LOCALS = positions(stream);
        } catch (IOException e) {
            throw new IllegalStateException("Invalid Otoh Gunga layout", e);
        }
    }

    private static List<BlockPos> positions(DataInputStream stream) throws IOException {
        int count = stream.readUnsignedShort();
        List<BlockPos> points = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
            points.add(new BlockPos(stream.readByte(), stream.readByte(), Naboo.LAKE_Z + stream.readByte()));
        return List.copyOf(points);
    }

    static void apply(BlockState[] column, int x, int z) {
        Terrain.CITY.apply(column, x, z - Naboo.LAKE_Z, NabooColumn.SEA_Y - NabooColumn.MIN);
    }

    static void populate(WorldGenRegion region) {
        var chunk = region.getCenter();
        for (var at : LOCALS) {
            if (chunk.x != at.getX() >> 4 || chunk.z != at.getZ() >> 4) continue;
            var local = Species.GUNGAN_RESIDENT.type().create(region.getLevel());
            if (local == null) continue;
            local.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, region.getRandom().nextFloat() * 360, 0);
            local.setPersistenceRequired();
            region.addFreshEntity(local);
        }
    }

    private OtohGunga() {}
}

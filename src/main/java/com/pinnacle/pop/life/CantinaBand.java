package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.CantinaMusician;
import com.pinnacle.pop.planet.PlanetRegistry;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Deterministic 5-member Bith Cantina Band (Figrin D'an and the Modal Nodes) on the west stage
 * of the Mos Eisley Cantina. Shares the stage jukebox break rule with Jabba's palace band.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class CantinaBand {
    public static final int CANTINA_X = TatooineTowns.EISLEY - 24;
    public static final int CANTINA_Z = TatooineTowns.LATITUDE + 25;

    public record Member(String name, int instrument, int dx, int dy, int dz, float facing, UUID id) {
        Member(String name, int instrument, int dx, int dy, int dz, float facing) {
            this(name, instrument, dx, dy, dz, facing,
                    UUID.nameUUIDFromBytes(("pinnacleofpower:cantina_band/" + name).getBytes(StandardCharsets.UTF_8)));
        }
    }

    public static final Member[] MEMBERS = {
            new Member("Figrin D'an", CantinaMusician.KLOO_HORN, -7, 2, 0, -90f),
            new Member("Doikk Na'ts", CantinaMusician.BANDFILL, -7, 2, -2, -75f),
            new Member("Nalan Cheel", CantinaMusician.FANFAR, -7, 2, 2, -105f),
            new Member("Ickabel G'ont", CantinaMusician.FANFAR, -8, 2, -1, -85f),
            new Member("Tedn Dahai", CantinaMusician.KLOO_HORN, -8, 2, 1, -95f),
    };

    private CantinaBand() {}

    @SubscribeEvent
    public static void visit(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime() % 40 != 0
                || !level.dimension().location().equals(TatooineTowns.WORLD)) {
            return;
        }
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()
                    || Math.abs(player.getX() - CANTINA_X) > 48
                    || Math.abs(player.getZ() - CANTINA_Z) > 48) {
                continue;
            }
            populate(level, new BlockPos(CANTINA_X, TatooineTowns.portFloor(level), CANTINA_Z));
            return;
        }
    }

    /** Spawns or refreshes the deterministic 5-member Bith band when the new Cantina stage is present. */
    public static void populate(ServerLevel level, BlockPos origin) {
        BlockPos rim = origin.offset(-6, 1, 0);
        if (!level.hasChunkAt(rim) || !level.getBlockState(rim).is(PlanetRegistry.FLUTED.get())) return;

        BlockPos jukeboxPos = origin.offset(-7, 2, -4);
        boolean jukeboxBusy = level.hasChunkAt(jukeboxPos)
                && level.getBlockState(jukeboxPos).is(Blocks.JUKEBOX)
                && level.getBlockState(jukeboxPos).getValue(JukeboxBlock.HAS_RECORD);
        boolean playing = !jukeboxBusy;

        for (Member m : MEMBERS) {
            BlockPos feet = origin.offset(m.dx, m.dy, m.dz);
            var existing = level.getEntity(m.id);
            if (existing instanceof CantinaMusician mus) {
                mus.setPlaying(playing);
                continue;
            }
            if (!level.isPositionEntityTicking(feet)
                    || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) {
                continue;
            }
            Vec3 at = Vec3.atBottomCenterOf(feet);
            var type = ModEntities.CANTINA_MUSICIAN.get();
            var box = type.getDimensions().makeBoundingBox(at);
            if (!level.noCollision(box) || !level.getEntities(null, box).isEmpty()) continue;

            CantinaMusician mus = type.create(level);
            if (mus == null) continue;
            mus.setUUID(m.id);
            mus.setInstrument(m.instrument);
            mus.setPlaying(playing);
            mus.setCustomName(Component.literal(m.name));
            mus.moveTo(at.x, at.y, at.z, m.facing, 0f);
            mus.markStageResident(m.facing);
            level.addFreshEntity(mus);
        }
    }
}

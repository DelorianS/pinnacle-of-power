package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.fleet.CloneCrew;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/** The same addresses drive world generation, directions and server-side proximity checks. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Ports {
    public static final BlockPos CORUSCANT_CUSTOMS = new BlockPos(106,85,-30);
    public static final BlockPos CORUSCANT_BROKER = new BlockPos(86,85,30);
    public static final BlockPos NABOO_CUSTOMS = new BlockPos(6,124,61);
    public static final BlockPos NABOO_BROKER = new BlockPos(-6,124,44);
    private static final String STAFF = "PinnaclePortStaff";

    private Ports() {}

    @Nullable public static BlockPos customs(ResourceLocation dimension) {
        return Coruscant.CITY.equals(dimension) ? CORUSCANT_CUSTOMS : Naboo.WORLD.equals(dimension) ? NABOO_CUSTOMS : null;
    }

    @Nullable public static BlockPos broker(ResourceLocation dimension) {
        return Coruscant.CITY.equals(dimension) ? CORUSCANT_BROKER : Naboo.WORLD.equals(dimension) ? NABOO_BROKER : null;
    }

    private static Direction front(boolean city,boolean inspector) {
        if (city) return inspector ? Direction.SOUTH : Direction.NORTH;
        return inspector ? Direction.WEST : Direction.EAST;
    }

    /** Populate once in the normal entity pass. The NPC stands one block behind the interactive counter. */
    public static void staff(WorldGenRegion region) {
        var dimension=region.getLevel().dimension().location();
        var chunk=region.getCenter();
        boolean inspector=contains(chunk,customs(dimension));
        var terminal=inspector ? customs(dimension) : broker(dimension);
        if (!contains(chunk,terminal)) return;
        Mob local=attendant(region.getLevel(),inspector);
        if (local!=null) region.addFreshEntity(local);
    }

    @Nullable static Mob attendant(ServerLevel level,boolean inspector) {
        var dimension=level.dimension().location();
        var terminal=inspector ? customs(dimension) : broker(dimension);
        if (terminal==null) return null;
        boolean city=Coruscant.CITY.equals(dimension);
        Direction facing=front(city,inspector);
        var home=terminal.relative(facing.getOpposite());
        Mob local=inspector ? ModEntities.CLONE_CREW.get().create(level) : Species.ORRI_BROKER.type().create(level);
        if (local==null) return null;
        if (local instanceof CloneCrew officer) officer.station(city ? 0 : 4,home);
        float yaw=facing.toYRot();
        local.moveTo(home.getX()+.5,home.getY(),home.getZ()+.5,yaw,0);
        local.setYHeadRot(yaw);
        local.setYBodyRot(yaw);
        local.getPersistentData().putBoolean(STAFF,true);
        local.setNoAi(true);
        local.setPersistenceRequired();
        local.setInvulnerable(true);
        String role=inspector ? city ? "coruscant_inspector" : "naboo_inspector" : "factor";
        local.setCustomName(Component.translatable("smuggling.pinnacleofpower."+role)
                .withStyle(s -> s.withColor(inspector ? city ? 0x70E5FF : 0xFFD271 : 0xFF94C3)));
        local.setCustomNameVisible(true);
        return local;
    }

    @SubscribeEvent public static void talk(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Mob mob)
                || !mob.isNoAi() || !mob.getPersistentData().getBoolean(STAFF)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        boolean inspector=mob instanceof CloneCrew;
        var id=p.level().dimension().location();
        var terminal=inspector ? customs(id) : broker(id);
        if (terminal==null || !terminal.closerToCenterThan(p.position(),6) || !p.level().hasChunkAt(terminal)
                || !p.level().getBlockState(terminal).is(inspector ? SmugglingRegistry.CUSTOMS.get() : SmugglingRegistry.BROKER.get())) return;
        if (mob instanceof com.pinnacle.pop.life.Inhabitant factor) factor.speakToVisitor();
        else mob.playSound(SoundEvents.AMETHYST_BLOCK_HIT,.4f,1.4f);
        Smuggling.open(p);
    }

    private static boolean contains(ChunkPos chunk,@Nullable BlockPos pos) {
        return pos!=null && pos.getX()>>4==chunk.x && pos.getZ()>>4==chunk.z;
    }

    /** Only retrofit terminals in previously visited ports. Never replace a block or rebuild a removed desk. */
    @SubscribeEvent public static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var id=level.dimension().location();
        var at=chunk.getPos();
        boolean inspector=contains(at,customs(id));
        var terminal=inspector ? customs(id) : broker(id);
        if (!contains(at,terminal)) return;
        boolean fresh=event.isNewChunk();
        level.getServer().execute(() -> Scheduler.later(2,() -> {
            if (level.getChunkSource().getChunkNow(at.x,at.z)!=chunk) return;
            var data=level.getDataStorage().computeIfAbsent(Visits::load,Visits::new,"pinnacle_port_desks");
            int bit=inspector ? 1 : 2;
            if ((data.checked & bit)!=0) return;
            if (!fresh && untouched(chunk,terminal,Coruscant.CITY.equals(id),inspector)) {
                if (!level.getEntities(null,new AABB(terminal)).isEmpty()) return;
                var desk=inspector ? SmugglingRegistry.CUSTOMS.get() : SmugglingRegistry.BROKER.get();
                level.setBlock(terminal,desk.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            data.checked|=bit;
            data.setDirty();
        }));
    }

    private static boolean untouched(LevelChunk chunk,BlockPos pos,boolean city,boolean inspector) {
        var floor=city ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_SANDSTONE;
        for (int side=-1;side<=1;side++) for (int step=0;step<=1;step++) {
            var sample=pos.relative(front(city,inspector),step).relative(city ? Direction.EAST : Direction.SOUTH,side);
            if (!contains(chunk.getPos(),sample) || !chunk.getBlockState(sample.below()).is(floor)
                    || !chunk.getBlockState(sample).isAir() || !chunk.getBlockState(sample.above()).isAir()) return false;
        }
        return true;
    }

    private static final class Visits extends SavedData {
        int checked;
        static Visits load(CompoundTag tag) {
            Visits data=new Visits();
            data.checked=tag.getInt("Checked");
            return data;
        }
        @Override public CompoundTag save(CompoundTag tag) {
            tag.putInt("Checked",checked);
            return tag;
        }
    }
}

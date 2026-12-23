package com.pinnacle.pop.construction;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.space.PortMarkets;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Sanctuaries {
    private static boolean near(BlockPos at, BlockPos center, int radius) {
        long x=(long)at.getX()-center.getX(), z=(long)at.getZ()-center.getZ();
        return x*x+z*z <= radius*radius;
    }

    /** Vertical columns prevent tunnelling below landmarks and building directly above them. */
    public static boolean protectedAt(ServerLevel level, BlockPos at) {
        if (level.dimension()==Level.OVERWORLD) return near(at,level.getSharedSpawnPos(),24);
        var id=level.dimension().location();
        var port=PortMarkets.port(id);
        if (port!=null && near(at,port.landing(),48)) return true;
        if (id.equals(TrialGenerator.KAMINO) || id.equals(TrialGenerator.ILUM)) return near(at,BlockPos.ZERO,64);
        if (id.equals(Coruscant.CITY)) return near(at,Coruscant.PORTAL,32)
                || at.getY()>=81 && near(at,Coruscant.PRISON,60) && Coruscant.prisonFoundation(level,at);
        if (id.equals(TatooineTowns.WORLD)) return TatooineTowns.inTown(at);
        return (id.equals(Naboo.WORLD) || id.equals(Geonosis.WORLD)) && near(at,BlockPos.ZERO,80);
    }

    private static void refuse(Entity who) {
        if (who instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal("Protected landmark • Move outside the reserve to build or mine."),true);
    }

    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level && protectedAt(level,e.getPos())) {
            e.setCanceled(true);
            refuse(e.getPlayer());
        }
    }

    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        boolean denied=protectedAt(level,e.getPos());
        if (e instanceof BlockEvent.EntityMultiPlaceEvent many)
            for (var snapshot:many.getReplacedBlockSnapshots()) denied |= protectedAt(level,snapshot.getPos());
        if (denied) {
            e.setCanceled(true);
            refuse(e.getEntity());
        }
    }

    @SubscribeEvent public static void tool(BlockEvent.BlockToolModificationEvent e) {
        if (e.getLevel() instanceof ServerLevel level && protectedAt(level,e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent public static void bucket(FillBucketEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getTarget() instanceof BlockHitResult hit
                && hit.getType()==HitResult.Type.BLOCK && (protectedAt(level,hit.getBlockPos())
                || protectedAt(level,hit.getBlockPos().relative(hit.getDirection())))) {
            e.setCanceled(true);
            refuse(e.getEntity());
        }
    }

    @SubscribeEvent public static void blast(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel level) e.getAffectedBlocks().removeIf(p->protectedAt(level,p));
    }

    @SubscribeEvent public static void mob(LivingDestroyBlockEvent e) {
        if (e.getEntity().level() instanceof ServerLevel level && protectedAt(level,e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent public static void piston(PistonEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (protectedAt(level,e.getPos()) || protectedAt(level,e.getFaceOffsetPos())) {
            e.setCanceled(true);
            return;
        }
        var moved=e.getStructureHelper();
        if (moved==null || !moved.resolve()) return;
        for (var pos:moved.getToPush()) if (protectedAt(level,pos) || protectedAt(level,pos.relative(moved.getPushDirection())))
            e.setCanceled(true);
        for (var pos:moved.getToDestroy()) if (protectedAt(level,pos)) e.setCanceled(true);
    }
}

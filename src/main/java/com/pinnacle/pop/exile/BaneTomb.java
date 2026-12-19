package com.pinnacle.pop.exile;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Reward;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The eclipse sarcophagus is beyond the three story echoes. Only an explicit challenge wakes it. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class BaneTomb {
    static final BlockPos RUNE = new BlockPos(0,83,-27);
    static final AABB CRYPT = new AABB(-10,80,-33,11,89,-16);
    private static final AABB DOORWAY = new AABB(-3,80,-16,4,89,-11);
    private BaneTomb() {}

    private static boolean eligible(ServerPlayer p) {
        return p.level().dimension()==ExileWorlds.MORABAND
                && !p.isPassenger() && !p.isSpectator() && p.isAlive() && !p.isRemoved() && !p.hasDisconnected();
    }

    static boolean inside(ServerPlayer p) { return eligible(p) && CRYPT.contains(p.position()); }
    static boolean inDoorway(ServerPlayer p) { return eligible(p) && DOORWAY.contains(p.position()); }

    @SubscribeEvent public static void arrival(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getTo()==ExileWorlds.MORABAND && e.getEntity() instanceof ServerPlayer p)
            Reward.DISCOVERY.send(p,"Darth Bane",Component.translatable("bane.pinnacleofpower.crypt"));
    }

    @SubscribeEvent public static void whisper(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount%20!=0
                || !inside(p) || !RUNE.closerToCenterThan(p.position(),9) || occupied(p)) return;
        p.serverLevel().sendParticles(p,ParticleTypes.FLAME,true,.5,84.15,-26.5,7,.22,.1,.22,.02);
        Reward.DISCOVERY.flash(p,"Darth Bane",Component.translatable("bane.pinnacleofpower.touch"));
    }

    private static boolean occupied(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(BaneSpirit.class,CRYPT.inflate(4)).isEmpty();
    }

    @SubscribeEvent public static void touch(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension()!=ExileWorlds.MORABAND
                || e.getHand()!=InteractionHand.MAIN_HAND || !e.getPos().equals(RUNE)
                || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        challenge(p);
    }

    static boolean challenge(ServerPlayer p) {
        if (!inside(p) || !RUNE.closerToCenterThan(p.position(),5)) return false;
        var level = p.serverLevel();
        if (level.getDifficulty()==Difficulty.PEACEFUL) return refuse(p,"peaceful");
        if (occupied(p)) return refuse(p,"occupied");
        BaneSpirit bane = ModEntities.BANE_SPIRIT.get().create(level);
        if (bane==null) return false;
        Vec3 spawn = Vec3.atBottomCenterOf(RUNE.above());
        bane.moveTo(spawn);
        if (bane.getBoundingBox().intersects(p.getBoundingBox()) || !level.noCollision(bane)
                || !level.addFreshEntity(bane)) return refuse(p,"blocked");
        bane.awaken(p);
        return true;
    }

    private static boolean refuse(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("bane.pinnacleofpower."+key));
        return false;
    }
}

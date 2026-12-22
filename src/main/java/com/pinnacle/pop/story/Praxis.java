package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.Predicate;

/** A Separatist saber detail and the Republic fighters sent to intercept it. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Praxis {
    public enum Blade {
        RUNNER, BREAKER, PREFECT, KNIGHT, MASTER
    }

    public static SaberDuelist deploy(ServerLevel level, BlockPos at, Blade blade, String name,
                                      int health, Predicate<ServerPlayer> opponents, ServerPlayer target) {
        if (!level.hasChunkAt(at) || !level.getWorldBorder().isWithinBounds(at)
                || !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),net.minecraft.core.Direction.UP)) return null;
        var type = switch (blade) {
            case RUNNER -> ModEntities.TIDE;
            case BREAKER -> ModEntities.ASH;
            case PREFECT -> ModEntities.SITH_LORD;
            case KNIGHT -> ModEntities.JEDI_KNIGHT;
            case MASTER -> ModEntities.JEDI_MASTER;
        };
        var fighter = type.get().create(level);
        if (fighter == null) return null;
        fighter.moveTo(Vec3.atBottomCenterOf(at));
        var box = fighter.getBoundingBox();
        if (!level.noCollision(fighter) || level.containsAnyLiquid(box)
                || !level.getEntitiesOfClass(LivingEntity.class,box).isEmpty()) return null;
        boolean dark = blade != Blade.KNIGHT && blade != Blade.MASTER;
        if (dark) {
            var crimson = new SaberStyle(5, 1, 2, 0);
            crimson.apply(fighter.getMainHandItem());
            if (fighter.paired()) crimson.apply(fighter.getOffhandItem());
        }
        fighter.setCustomName(Component.literal((dark ? "Praxis  /  " : "Jedi  /  ")+name)
                .withStyle(s -> s.withColor(dark ? 0xFF536C : 0x64DBFF)));
        fighter.setCustomNameVisible(true);
        fighter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        fighter.setHealth(health);
        fighter.setDropChance(EquipmentSlot.MAINHAND,0);
        fighter.setDropChance(EquipmentSlot.OFFHAND,0);
        fighter.setPersistenceRequired();
        fighter.assignOpponents(opponents);
        if (target != null && fighter.canAttack(target)) fighter.setTarget(target);
        return level.addFreshEntity(fighter) ? fighter : null;
    }

    // Epic Fight can sweep through bystanders even with a valid primary target.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void collateral(LivingAttackEvent e) {
        if (e.getSource().getEntity() instanceof SaberDuelist fighter && !fighter.acceptsOpponent(e.getEntity()))
            e.setCanceled(true);
    }

    private Praxis() {}
}

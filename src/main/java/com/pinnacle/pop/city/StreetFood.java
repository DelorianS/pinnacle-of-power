package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.space.Credits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Both lit panels of a street cabinet vend the same meal, including in existing worlds. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class StreetFood {
    enum Meal {
        TEA("tea",4), BUN("bun",6), NOODLES("noodles",8);
        final String key;
        final int food;
        Meal(String key, int food) { this.key = key; this.food = food; }
    }

    static Meal menu(Level level, BlockPos pos) {
        if (pos.getY() != -55 && pos.getY() != -56) return null;
        BlockPos panel = pos.atY(-56);
        var state = level.getBlockState(panel);
        if (!state.is(Coruscant.CYAN.get()) && !state.is(Coruscant.ROSE.get()) && !state.is(Coruscant.EMBER.get())) return null;
        if (level.getBlockState(panel.above()) != state || !level.getBlockState(panel.below()).is(Coruscant.DARK.get())
                || !level.getBlockState(panel.above(2)).is(Coruscant.DARK.get())) return null;
        return state.is(Coruscant.CYAN.get()) ? Meal.TEA : state.is(Coruscant.ROSE.get()) ? Meal.BUN : Meal.NOODLES;
    }

    public static boolean cabinet(Level level, BlockPos pos) { return menu(level,pos) != null; }

    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand()!=InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || !Coruscant.CITY.equals(event.getLevel().dimension().location())) return;
        var pos = event.getPos();
        var meal = menu(event.getLevel(),pos);
        if (meal == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !p.isAlive()
                || p.isSpectator() || Police.detained(p) || p.distanceToSqr(pos.getCenter())>36) return;
        int price = meal.food*2;
        var dish = Component.translatable("works.pinnacleofpower."+meal.key);
        if (!p.isShiftKeyDown()) {
            p.displayClientMessage(Component.translatable("works.pinnacleofpower.menu",dish,price,meal.food/2),true);
        } else if (!p.canEat(false)) {
            p.displayClientMessage(Component.translatable("works.pinnacleofpower.full"),true);
        } else if (!Credits.spend(p,price)) {
            p.displayClientMessage(Component.translatable("homes.pinnacleofpower.deal.poor"),true);
        } else {
            p.getFoodData().eat(meal.food,.65f);
            p.serverLevel().playSound(null,pos,SoundEvents.GENERIC_EAT,SoundSource.BLOCKS,.6f,1.2f);
            p.serverLevel().sendParticles(ParticleTypes.CLOUD,pos.getX()+.5,-53.95,pos.getZ()+.5,6,.1,.1,.1,.03);
            p.displayClientMessage(Component.translatable("works.pinnacleofpower.served",dish,price),true);
        }
    }

    private StreetFood() {}
}

package com.pinnacle.pop.bounty;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ManaItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class HunterToxin {
    private static final UUID PENALTY=UUID.fromString("ad6d987b-6cb4-4cad-a267-92bd0a9e0981");
    private static final String AGE="hunter_toxin", SOAK="bacta_ticks";
    static final int STAGE=20*60, TREATMENT=100;

    static boolean infected(ServerPlayer p) { return PowerData.root(p).contains(AGE); }

    static void infect(ServerPlayer p) {
        if (infected(p)) return;
        PowerData.root(p).putInt(AGE,0);
        apply(p,1);
        p.sendSystemMessage(Component.translatable("bacta.pinnacleofpower.poison").withStyle(ChatFormatting.GREEN));
        var recipe=p.server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                PinnacleOfPower.MODID,"bacta_tank"));
        recipe.ifPresent(r->p.awardRecipes(java.util.List.of(r)));
    }

    private static void apply(ServerPlayer p,int stage) {
        var hp=p.getAttribute(Attributes.MAX_HEALTH);
        var old=hp.getModifier(PENALTY);
        double amount=-.10*stage;
        if (old!=null && old.getAmount()==amount) return;
        hp.removeModifier(PENALTY);
        hp.addTransientModifier(new AttributeModifier(PENALTY,"Hunter toxin",amount,AttributeModifier.Operation.MULTIPLY_TOTAL));
        p.setHealth(Math.min(p.getHealth(),p.getMaxHealth()));
        p.displayClientMessage(Component.translatable("bacta.pinnacleofpower.stage",stage*10).withStyle(ChatFormatting.GREEN),true);
    }

    static boolean inside(ServerPlayer p) {
        var pos=p.blockPosition();
        var tank=ManaItems.TANK.get();
        var lower=p.level().getBlockState(pos);
        var upper=p.level().getBlockState(pos.above());
        return lower.is(tank) && lower.getValue(DoublePlantBlock.HALF)==DoubleBlockHalf.LOWER
                && upper.is(tank) && upper.getValue(DoublePlantBlock.HALF)==DoubleBlockHalf.UPPER;
    }

    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        var fresh=PowerData.root(e.getEntity());
        for (String key:new String[]{AGE,Ambush.WAIT}) if (old.contains(key)) fresh.putInt(key,old.getInt(key));
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        e.getEntity().getPersistentData().remove(SOAK);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase==TickEvent.Phase.END && event.player instanceof ServerPlayer p && p.isAlive()) update(p);
    }

    static void update(ServerPlayer p) {
        var root=PowerData.root(p);
        if (!root.contains(AGE)) return;
        int age=Math.min(3*STAGE,root.getInt(AGE)+1);
        root.putInt(AGE,age);
        apply(p,1+age/STAGE);
        var data=p.getPersistentData();
        if (!inside(p)) {
            data.remove(SOAK);
            if (p.tickCount%600==0) p.displayClientMessage(Component.translatable("bacta.pinnacleofpower.stage",
                    10*(1+age/STAGE)).withStyle(ChatFormatting.GREEN),true);
            return;
        }
        int soak=data.getInt(SOAK)+1;
        data.putInt(SOAK,soak);
        if (soak%4==0) {
            p.serverLevel().sendParticles(ParticleTypes.BUBBLE_POP,p.getX(),p.getY()+.94,p.getZ(),8,.24,.56,.24,.025);
            p.displayClientMessage(Component.translatable("bacta.pinnacleofpower.progress",soak).withStyle(ChatFormatting.AQUA),true);
        }
        if (soak<TREATMENT) return;
        root.remove(AGE);
        data.remove(SOAK);
        p.getAttribute(Attributes.MAX_HEALTH).removeModifier(PENALTY);
        p.heal(p.getMaxHealth());
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,.65f,1.45f);
        p.sendSystemMessage(Component.translatable("bacta.pinnacleofpower.cured").withStyle(ChatFormatting.AQUA));
    }

    private HunterToxin() {}
}

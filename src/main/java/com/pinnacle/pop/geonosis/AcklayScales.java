package com.pinnacle.pop.geonosis;

import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quests;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class AcklayScales extends Item {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    public static final RegistryObject<Item> ITEM = ITEMS.register("acklay_scales", AcklayScales::new);
    private static final String GUARD = "chitin_guard";
    private static final UUID ID = UUID.fromString("d2bc4d0c-4926-4105-819a-e28698e315fc");

    private AcklayScales() { super(new Properties().rarity(Rarity.RARE)); }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(AcklayScales::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(ITEM.get());
    }

    public static boolean hardened(Player p) { return PowerData.root(p).getBoolean(GUARD); }

    private static void apply(Player p) {
        var armor = p.getAttribute(Attributes.ARMOR);
        if (armor != null && armor.getModifier(ID) == null)
            armor.addPermanentModifier(new AttributeModifier(ID, GUARD, 2, AttributeModifier.Operation.ADDITION));
    }

    @SubscribeEvent public static void restore(PlayerEvent.Clone e) {
        if (e.getEntity() instanceof ServerPlayer p && hardened(e.getOriginal())) {
            PowerData.root(p).putBoolean(GUARD, true);
            apply(p);
        }
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && hardened(p)) apply(p);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        var stack = user.getItemInHand(hand);
        if (user instanceof ServerPlayer p) {
            boolean first = !hardened(p);
            if (first && stack.getCount() < 3) {
                p.displayClientMessage(Component.translatable("item.pinnacleofpower.acklay_scales.need", stack.getCount()), true);
                return InteractionResultHolder.fail(stack);
            }
            if (first) {
                PowerData.root(p).putBoolean(GUARD, true);
                apply(p);
                Reward.LOOT.send(p,"Chitin Guard",Component.translatable("item.pinnacleofpower.acklay_scales.bound"));
                Quests.refresh(p);
            } else if (!p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0))) {
                return InteractionResultHolder.fail(stack);
            }
            if (!p.getAbilities().instabuild) stack.shrink(first ? 3 : 1);
            p.getCooldowns().addCooldown(this, first ? 30 : 600);
            p.serverLevel().sendParticles(ParticleTypes.WAX_ON, p.getX(), p.getY()+1, p.getZ(), 25, .4, .6, .4, .05);
            level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE, SoundSource.PLAYERS, 1, .85f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.pinnacleofpower.acklay_scales.hint").withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("item.pinnacleofpower.acklay_scales.spare").withStyle(ChatFormatting.GRAY));
    }
}

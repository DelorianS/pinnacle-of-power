package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** The default quest reward. Studying one uses it up and grants a skill point. */
public final class JediHolocron extends Item {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    public static final RegistryObject<Item> ITEM = ITEMS.register("jedi_holocron", JediHolocron::new);

    private JediHolocron() { super(new Properties().rarity(Rarity.RARE)); }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(JediHolocron::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(ITEM.get());
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            PowerData.setSkillPoints(p, PowerData.skillPoints(p) + 1);
            if (!p.getAbilities().instabuild) stack.shrink(1);
            p.getCooldowns().addCooldown(this, 10);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getEyeY() - .25, p.getZ(), 18, .35, .35, .35, .04);
            level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.2f);
            p.displayClientMessage(Component.translatable("item.pinnacleofpower.jedi_holocron.studied", PowerData.skillPoints(p))
                    .withStyle(ChatFormatting.AQUA), true);
            PowerManager.sync(p);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.pinnacleofpower.jedi_holocron.hint").withStyle(ChatFormatting.GRAY));
    }
}

package com.pinnacle.pop.exile;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.relic.RelicArts;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.util.Reward;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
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

public final class BaneRelics {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    public static final RegistryObject<Item> HOLOCRON = ITEMS.register("sith_holocron", () -> new Relic(true));
    public static final RegistryObject<Item> ESSENCE = ITEMS.register("dark_essence", () -> new Relic(false));
    public static final RegistryObject<ArmorItem> HELMET = ITEMS.register("bane_helmet", () ->
            new ArmorItem(ArmorMaterials.NETHERITE, ArmorItem.Type.HELMET, new Item.Properties().fireResistant().rarity(Rarity.EPIC)) {
                // HelmetLayer draws the actual trophy on the vanilla or Epic Fight head joint.
                @Override public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
                    return "pinnacleofpower:textures/models/armor/empty.png";
                }
            });

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey()==CreativeModeTabs.COMBAT) e.accept(HELMET.get());
            if (e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(HOLOCRON.get());
                e.accept(ESSENCE.get());
            }
        });
    }

    private static final class Relic extends Item {
        private final boolean holocron;
        Relic(boolean holocron) {
            super(new Properties().rarity(holocron ? Rarity.EPIC : Rarity.RARE));
            this.holocron = holocron;
        }

        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId()+".hint").withStyle(ChatFormatting.GOLD));
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p) {
                if (p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
                String line=".used";
                if (holocron) {
                    if (RelicArts.study(p)) line=".learned";
                } else {
                    boolean step=p.isShiftKeyDown() && RelicArts.learned(p);
                    if (!(step ? RelicArts.step(p) : RelicArts.vanish(p))) {
                        p.displayClientMessage(Component.translatable(getDescriptionId()+(step ? ".blocked" : ".full")),true);
                        return InteractionResultHolder.fail(stack);
                    }
                    if (step) line=".step";
                }
                if (!p.getAbilities().instabuild) stack.shrink(1);
                p.getCooldowns().addCooldown(this,holocron ? 10 : 200);
                p.serverLevel().sendParticles(ParticleTypes.FLAME,p.getX(),p.getY()+1,p.getZ(),23,.35,.6,.35,.025);
                level.playSound(null,p.blockPosition(),SoundEvents.SOUL_ESCAPE,SoundSource.PLAYERS,1,.7f);
                Reward.SKILL.flash(p,holocron ? "Sith Holocron" : "Dark Essence",Component.translatable(getDescriptionId()+line));
                PowerManager.sync(p);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
    private BaneRelics() {}
}

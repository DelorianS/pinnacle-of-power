package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsolePacket;
import com.pinnacle.pop.net.PlayerIdPacket;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Exchange;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Starship, trade datapad and credit chip items. */
public final class SpaceRegistry {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);

    public static final RegistryObject<Item> STARSHIP = ITEMS.register("starship", () -> shipItem(Starship.Hull.WAYFARER));
    public static final RegistryObject<Item> FALCON = ITEMS.register("fillennium_falcon", () -> shipItem(Starship.Hull.FALCON));

    public static final RegistryObject<Item> TERN = ITEMS.register("tern_shuttle", () -> shipItem(Starship.Hull.TERN));

    private static final List<RegistryObject<Item>> FIGHTERS = java.util.Arrays.stream(Starship.Hull.values())
            .filter(Starship.Hull::nativeFighter)
            .map(hull -> ITEMS.register(hull.item.getPath(), () -> shipItem(hull)))
            .toList();

    private static Item shipItem(Starship.Hull hull) {
        return new Hinted(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()) {
            @Override public InteractionResult useOn(UseOnContext c) {
                return deploy(c,hull);
            }
        };
    }

    public static InteractionResult deploy(UseOnContext c, Starship.Hull hull) {
        var pos = c.getClickedPos().relative(c.getClickedFace());
        if (c.getLevel().isClientSide) return InteractionResult.SUCCESS;
        Starship ship = ModEntities.STARSHIP.get().create(c.getLevel());
        if (ship == null) return InteractionResult.FAIL;
        ship.setHull(hull);
        ship.restoreHull(c.getItemInHand());
        ship.moveTo(pos.getX() + .5, pos.getY() + .02, pos.getZ() + .5, c.getRotation(), 0);
        if (!c.getLevel().noCollision(ship, ship.deploymentBounds())) {
            if (c.getPlayer() != null) c.getPlayer().displayClientMessage(
                    Component.translatable("starship.pinnacleofpower.no_room").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        if (c.getItemInHand().hasCustomHoverName()) ship.setCustomName(c.getItemInHand().getHoverName());
        if (!c.getLevel().addFreshEntity(ship)) return InteractionResult.FAIL;
        if (c.getPlayer() instanceof ServerPlayer sp) ship.claim(sp);
        if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild) c.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    public static final RegistryObject<Item> DATAPAD = ITEMS.register("trade_datapad", () ->
            new Hinted(new Item.Properties().stacksTo(1)) {
                @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
                    if (p instanceof ServerPlayer sp) ConsolePacket.send(sp, ConsolePacket.Page.EXCHANGE, true);
                    return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
                }
            });

    public static final RegistryObject<Item> NUTRITION_BAR = ITEMS.register("nutrition_bar", () ->
            new Hinted(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(6).saturationMod(.65f).fast().build())));

    public static final RegistryObject<Item> CHIP = ITEMS.register("credit_chip", () ->
            new Hinted(new Item.Properties().rarity(Rarity.UNCOMMON)) {
                @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
                    ItemStack stack = p.getItemInHand(hand);
                    if (p instanceof ServerPlayer sp) {
                        int wanted = p.isShiftKeyDown() ? stack.getCount() : 1;
                        int count = Math.min(wanted, (Credits.MAX - Credits.get(sp)) / Exchange.CHIP);
                        if (count < 1) return InteractionResultHolder.fail(stack);
                        Credits.add(sp, count * Exchange.CHIP);
                        stack.shrink(count);
                        level.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .4f, 1.1f);
                        p.displayClientMessage(Component.translatable("credits.pinnacleofpower.balance", Credits.amount(Credits.get(sp))), true);
                    }
                    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
                }
            });

    public static final RegistryObject<Item> PLAYER_ID = ITEMS.register("player_id", () ->
            new Hinted(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
                @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
                    if (p instanceof ServerPlayer sp) PlayerIdPacket.send(sp, sp);
                    return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
                }

                @Override public InteractionResult interactLivingEntity(ItemStack stack, Player p, LivingEntity target, InteractionHand hand) {
                    if (!(target instanceof ServerPlayer other) || other.isSpectator()) return InteractionResult.PASS;
                    if (p instanceof ServerPlayer sp) PlayerIdPacket.send(sp, other);
                    return InteractionResult.sidedSuccess(p.level().isClientSide);
                }
            });

    private static class Hinted extends Item {
        Hinted(Properties properties) { super(properties); }
        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flag) {
            text.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
        }
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) e.accept(NUTRITION_BAR);
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            e.accept(STARSHIP.get());
            e.accept(FALCON.get());
            e.accept(TERN.get());
            FIGHTERS.forEach(item -> e.accept(item.get()));
            e.accept(DATAPAD.get());
            e.accept(CHIP.get());
            e.accept(PLAYER_ID.get());
        });
    }

    private SpaceRegistry() {}
}

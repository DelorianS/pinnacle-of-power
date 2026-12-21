package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.ManaItem;
import com.pinnacle.pop.bounty.BactaTank;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ManaItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, PinnacleOfPower.MODID);
    public static final RegistryObject<BactaTank> TANK = BLOCKS.register("bacta_tank",BactaTank::new);
    private static final RegistryObject<BlockItem> TANK_ITEM = ITEMS.register("bacta_tank",
            () -> new BlockItem(TANK.get(),new Item.Properties()));

    public static final RegistryObject<ManaItem> MANA_SHARD = ITEMS.register("mana_shard",
            () -> new ManaItem(ManaItem.Kind.SHARD, new Item.Properties().stacksTo(64).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<ManaItem> MANA_ELIXIR = ITEMS.register("mana_elixir",
            () -> new ManaItem(ManaItem.Kind.ELIXIR, new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final RegistryObject<ManaItem> MANA_CRYSTAL = ITEMS.register("mana_crystal",
            () -> new ManaItem(ManaItem.Kind.CRYSTAL, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(ManaItems::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        var tab = event.getTabKey();
        if (tab == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(TANK_ITEM.get());
        if (tab == CreativeModeTabs.INGREDIENTS || tab == CreativeModeTabs.COMBAT) {
            event.accept(MANA_SHARD.get());
            event.accept(MANA_ELIXIR.get());
            event.accept(MANA_CRYSTAL.get());
        }
    }

    private ManaItems() {}
}

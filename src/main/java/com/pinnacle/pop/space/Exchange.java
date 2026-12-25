package com.pinnacle.pop.space;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** Config-driven trade desk. Goods from mods that are not installed are simply left out. */
public final class Exchange {
    public static final int CHIP = 100;

    public record Offer(Item item, int price, boolean buying) {
        public void encode(FriendlyByteBuf b) {
            b.writeRegistryIdUnsafe(ForgeRegistries.ITEMS, item); b.writeVarInt(price); b.writeBoolean(buying);
        }
        public static Offer decode(FriendlyByteBuf b) {
            return new Offer(b.readRegistryIdUnsafe(ForgeRegistries.ITEMS), b.readVarInt(), b.readBoolean());
        }
    }

    /** {@code buying} means the player buys the item from the desk. */
    public static List<Offer> offers() {
        var out = new ArrayList<Offer>();
        read(Config.EXCHANGE_GOODS.get(), false, out);
        read(Config.EXCHANGE_STOCK.get(), true, out);
        // Separate keys give existing worlds the new catalog without replacing custom prices.
        var additions = new ArrayList<Offer>();
        read(Config.EXCHANGE_IMPORTS.get(), true, additions);
        read(Config.EXCHANGE_SALVAGE.get(), false, additions);
        int next = 0;
        for (var offer : additions) {
            if (out.stream().anyMatch(old -> old.item == offer.item && (old.buying == offer.buying
                    || (offer.buying ? old.price >= offer.price : old.price <= offer.price)))) continue;
            out.add(next++, offer);
        }
        return out;
    }

    public static List<Offer> offers(Player player) {
        var offers=offers();
        var base=List.copyOf(offers);
        PortMarkets.stock(player,offers);
        PortMarkets.shop(NightLine.shop(player),offers);
        if (player instanceof ServerPlayer p && PortMarkets.port(p.level().dimension().location())!=null)
            com.pinnacle.pop.holonet.Reputation.price(p,offers,base);
        return offers;
    }

    private static void read(List<? extends String> lines, boolean buying, List<Offer> out) {
        for (String line : lines) {
            int split = line.lastIndexOf('=');
            if (split < 0) continue;
            var id = ResourceLocation.tryParse(line.substring(0, split).trim());
            if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) continue;
            try {
                int price = Integer.parseInt(line.substring(split + 1).trim());
                if (price > 0) out.add(new Offer(ForgeRegistries.ITEMS.getValue(id), price, buying));
            } catch (NumberFormatException ignored) {}
        }
    }

    public static boolean canUse(Player p) {
        return p.isAlive() && !p.isSpectator() && (p.getVehicle() instanceof Starship
                || p.getMainHandItem().is(SpaceRegistry.DATAPAD.get()) || p.getOffhandItem().is(SpaceRegistry.DATAPAD.get())
                || !p.level().getEntitiesOfClass(com.pinnacle.pop.life.Inhabitant.class, p.getBoundingBox().inflate(6),
                        local -> local.tradingWith(p)).isEmpty());
    }

    private static Offer find(Player p, ResourceLocation id, boolean buying) {
        Item item = ForgeRegistries.ITEMS.getValue(id);
        for (Offer o : offers(p)) if (o.buying == buying && o.item == item) return o;
        return null;
    }

    /** Sells up to {@code amount} plain copies. Renamed or otherwise tagged items are never taken. */
    public static int sell(ServerPlayer p, ResourceLocation id, int amount) {
        Offer offer = find(p, id, false);
        if (offer == null || amount < 1 || !canUse(p)) return 0;
        int room = (Credits.MAX - Credits.get(p)) / offer.price;
        int wanted = Math.min(Math.min(amount, 64), room);
        if (wanted < 1) return 0;
        int sold = p.getInventory().clearOrCountMatchingItems(s -> s.is(offer.item) && !s.hasTag(), wanted, p.inventoryMenu.getCraftSlots());
        if (sold > 0) {
            Credits.add(p, sold * offer.price);
            done(p);
        }
        return sold;
    }

    public static int buy(ServerPlayer p, ResourceLocation id, int amount) {
        if (!Smuggling.canPurchase(p)) return 0;
        Offer offer = find(p, id, true);
        if (offer == null || amount < 1 || !canUse(p)) return 0;
        int count = Math.min(Math.min(amount, offer.item.getDefaultInstance().getMaxStackSize()), Credits.get(p) / offer.price);
        if (count < 1 || !Credits.spend(p, count * offer.price)) return 0;
        var bought = new ItemStack(offer.item, count);
        String dish = PortMarkets.dish(offer.item);
        if (dish!=null && NightLine.shop(p)==NightLine.Stop.DINER)
            bought.setHoverName(net.minecraft.network.chat.Component.literal(dish));
        p.getInventory().placeItemBackInInventory(bought);
        done(p);
        return count;
    }

    /** Turns balance into chips that can be traded, stored or dropped. */
    public static boolean withdraw(ServerPlayer p, int chips) {
        if (chips < 1 || chips > 64 || !canUse(p) || !Smuggling.canPurchase(p) || !Credits.spend(p, chips * CHIP)) return false;
        p.getInventory().placeItemBackInInventory(new ItemStack(SpaceRegistry.CHIP.get(), chips));
        done(p);
        return true;
    }

    private static void done(ServerPlayer p) {
        p.containerMenu.broadcastChanges();
        p.level().playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .35f, .8f);
    }

    private Exchange() {}
}

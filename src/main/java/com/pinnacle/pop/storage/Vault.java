package com.pinnacle.pop.storage;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.smuggling.FalconCabin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;
import java.util.function.BiConsumer;

/** Private account storage. The serialized one-item prototype is the entire merge key, including capabilities. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class Vault {
    public static final int LIMIT = 540, MAX = 9999;
    private static final String KEY = "pop_vault";

    static CompoundTag data(Player p) {
        var root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.contains(KEY)) saved.put(KEY,new CompoundTag());
        return saved.getCompound(KEY);
    }

    static CompoundTag stock(Player p) {
        var vault = data(p);
        if (!vault.contains("stock")) vault.put("stock",new CompoundTag());
        return vault.getCompound("stock");
    }

    public static boolean ship(ItemStack s) {
        return com.pinnacle.pop.compat.ExpansionShips.hull(s)!=null || s.is(SpaceRegistry.STARSHIP.get()) || s.is(SpaceRegistry.TERN.get()) || s.is(SpaceRegistry.FALCON.get());
    }

    public static void ships(Player p, BiConsumer<ItemStack,Integer> receiver) {
        var rows = stock(p);
        for (String key : rows.getAllKeys()) {
            var row = rows.getCompound(key);
            if (row.getBoolean("ship")) receiver.accept(ItemStack.of(row.getCompound("item")),row.getInt("n"));
        }
    }

    private static String match(CompoundTag rows, CompoundTag item) {
        for (String key : rows.getAllKeys())
            if (rows.getCompound(key).getCompound("item").equals(item)) return key;
        return null;
    }

    // Atomic deposit. A rejected stack stays exactly where it was.
    public static boolean deposit(Player p, ItemStack stack, boolean existingOnly) {
        if (stack.isEmpty() || stack.getCount() > MAX) return false;
        var item = stack.copyWithCount(1).save(new CompoundTag());
        var rows = stock(p);
        String key = match(rows,item);
        if (key == null) {
            if (existingOnly || rows.size() >= LIMIT || item.sizeInBytes() > 32768
                    || rows.sizeInBytes() + item.sizeInBytes() > 700000) return false;
            var vault = data(p);
            int next = vault.getInt("serial")+1;
            vault.putInt("serial",next);
            key = Integer.toString(next);
            var row = new CompoundTag();
            row.put("item",item);
            row.putBoolean("ship",ship(stack));
            rows.put(key,row);
        }
        var row = rows.getCompound(key);
        int total = row.getInt("n")+stack.getCount();
        if (total > MAX) return false;
        row.putInt("n",total);
        stack.setCount(0);
        return true;
    }

    public static int withdraw(Player p, int id, boolean single) {
        var rows = stock(p);
        String key = Integer.toString(id);
        var row = rows.getCompound(key);
        var item = ItemStack.of(row.getCompound("item"));
        if (item.isEmpty()) return 0;
        int count = row.getInt("n");
        int amount = Math.min(count,single ? 1 : item.getMaxStackSize());
        // Inventory.add silently voids overflow in creative. Fill compatible slots explicitly.
        int left = amount;
        var inv = p.getInventory();
        for (int pass=0; pass<2 && left>0; pass++) {
            for (int i=0; i<36 && left>0; i++) {
                var at = inv.getItem(i);
                if (pass==0 && !at.isEmpty() && ItemStack.isSameItemSameTags(at,item)) {
                    int n = Math.min(left,Math.max(0,at.getMaxStackSize()-at.getCount()));
                    at.grow(n);
                    left -= n;
                } else if (pass==1 && at.isEmpty()) {
                    inv.setItem(i,item.copyWithCount(left));
                    left = 0;
                }
            }
        }
        int moved = amount-left;
        if (count==moved) rows.remove(key);
        else row.putInt("n",count-moved);
        return moved;
    }

    /** Top up existing supplies, never consume an empty slot or change loadout order. */
    public static int restock(Player p) {
        var rows = stock(p);
        int moved = 0;
        for (var stack : p.getInventory().items) {
            if (stack.isEmpty() || !stack.isStackable() || stack.getCount()>=stack.getMaxStackSize()) continue;
            String key = match(rows,stack.copyWithCount(1).save(new CompoundTag()));
            if (key==null) continue;
            var row = rows.getCompound(key);
            int n = Math.min(row.getInt("n"),stack.getMaxStackSize()-stack.getCount());
            stack.grow(n);
            moved += n;
            if (row.getInt("n")==n) rows.remove(key);
            else row.putInt("n",row.getInt("n")-n);
        }
        return moved;
    }

    public static String dock(ServerPlayer p, UUID id) {
        if (!(p.serverLevel().getEntity(id) instanceof Starship s) || !s.isAlive()
                || !p.getUUID().equals(s.owner()) || p.distanceToSqr(s)>32*32
                || p.level().dimension().location().equals(FleetCommand.DECK))
            return "Move within 32 blocks of your ship";
        if (s.isVehicle() || s.isPassenger() || s.jumpTicks()!=0 || s.getDeltaMovement().lengthSqr()>.01)
            return "Empty the seats and stop the ship first";
        if (s.isFalcon() && FalconCabin.hasDeck(s)) return "Private cabin linked • leave this ship deployed";
        if (!deposit(p,s.packedHull(),false)) return "Hangar full";
        s.discard();
        return "Ship secured in hangar";
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void overflow(EntityItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive()) return;
        var drop = event.getItem();
        var stack = drop.getItem();
        var inv = p.getInventory();
        if (stack.isEmpty() || drop.hasPickUpDelay() || inv.getFreeSlot()!=-1 || inv.getSlotWithRemainingSpace(stack)!=-1
                || data(p).getBoolean("manual")) return;
        // Forge fires this hook before vanilla checks the reserved pickup UUID.
        var tag = drop.saveWithoutId(new CompoundTag());
        if (tag.hasUUID("Owner") && !p.getUUID().equals(tag.getUUID("Owner"))) return;
        var copy = stack.copy();
        if (!deposit(p,copy,false)) return;
        event.setCanceled(true);
        net.minecraftforge.event.ForgeEventFactory.firePlayerItemPickupEvent(p,drop,stack.copy());
        p.take(drop,stack.getCount());
        p.awardStat(net.minecraft.stats.Stats.ITEM_PICKED_UP.get(stack.getItem()),stack.getCount());
        p.onItemPickup(drop);
        drop.discard();
        p.displayClientMessage(Component.literal("§bVault  §f+"+stack.getCount()+" "+stack.getHoverName().getString()+"  §7[U • 7]"),true);
    }

    private Vault() {}
}

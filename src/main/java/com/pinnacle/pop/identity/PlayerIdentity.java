package com.pinnacle.pop.identity;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent player chain-code identity: species, affiliation, rank, criminal record, and owned starships.
 * Unset fields remain blank so future systems can populate them cleanly.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlayerIdentity {
    private static final String KEY = "identity";
    private static final String SHIPS_KEY = "deployed_ships";
    private static final int MAX_LIST = 64;

    public record ShipEntry(String name, String dimensionId, int count) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(name, 64);
            buf.writeUtf(dimensionId, 64);
            buf.writeVarInt(count);
        }

        public static ShipEntry decode(FriendlyByteBuf buf) {
            return new ShipEntry(buf.readUtf(64), buf.readUtf(64), Math.max(1, buf.readVarInt()));
        }
    }

    public record Snapshot(
            UUID playerId,
            String playerName,
            String chainCode,
            int dialCode,
            String species,
            String affiliation,
            String rank,
            List<ShipEntry> ships,
            List<String> crimes
    ) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(playerId);
            buf.writeUtf(playerName, 64);
            buf.writeUtf(chainCode, 32);
            buf.writeVarInt(dialCode);
            buf.writeUtf(species, 64);
            buf.writeUtf(affiliation, 64);
            buf.writeUtf(rank, 64);
            int shipCount = Math.min(ships.size(), MAX_LIST);
            buf.writeVarInt(shipCount);
            for (int i = 0; i < shipCount; i++) ships.get(i).encode(buf);
            int crimeCount = Math.min(crimes.size(), MAX_LIST);
            buf.writeVarInt(crimeCount);
            for (int i = 0; i < crimeCount; i++) buf.writeUtf(crimes.get(i), 128);
        }

        public static Snapshot decode(FriendlyByteBuf buf) {
            UUID id = buf.readUUID();
            String name = buf.readUtf(64);
            String code = buf.readUtf(32);
            int dial = buf.readVarInt();
            String species = buf.readUtf(64);
            String affiliation = buf.readUtf(64);
            String rank = buf.readUtf(64);
            int shipCount = Math.min(buf.readVarInt(), MAX_LIST);
            List<ShipEntry> ships = new ArrayList<>(shipCount);
            for (int i = 0; i < shipCount; i++) ships.add(ShipEntry.decode(buf));
            int crimeCount = Math.min(buf.readVarInt(), MAX_LIST);
            List<String> crimes = new ArrayList<>(crimeCount);
            for (int i = 0; i < crimeCount; i++) crimes.add(buf.readUtf(128));
            return new Snapshot(id, name, code, dial, species, affiliation, rank, List.copyOf(ships), List.copyOf(crimes));
        }
    }

    private static CompoundTag data(Player p) {
        CompoundTag root = PowerData.root(p);
        if (!root.contains(KEY, Tag.TAG_COMPOUND)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    private static String getText(Player p, String field) {
        return data(p).getString(field);
    }

    private static void setText(Player p, String field, String value) {
        CompoundTag tag = data(p);
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) tag.remove(field);
        else tag.putString(field, trimmed);
    }

    public static String species(Player p) { return getText(p, "species"); }
    public static void setSpecies(Player p, String value) { setText(p, "species", value); }

    public static String affiliation(Player p) { return getText(p, "affiliation"); }
    public static void setAffiliation(Player p, String value) { setText(p, "affiliation", value); }

    public static String rank(Player p) { return getText(p, "rank"); }
    public static void setRank(Player p, String value) { setText(p, "rank", value); }

    public static List<String> crimes(Player p) {
        ListTag list = data(p).getList("crimes", Tag.TAG_STRING);
        List<String> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size() && i < MAX_LIST; i++) {
            String entry = list.getString(i).trim();
            if (!entry.isEmpty()) out.add(entry);
        }
        return List.copyOf(out);
    }

    public static void addCrime(Player p, String crime) {
        if (crime == null) return;
        String trimmed = crime.trim();
        if (trimmed.isEmpty()) return;
        CompoundTag tag = data(p);
        ListTag list = tag.getList("crimes", Tag.TAG_STRING);
        if (list.size() < MAX_LIST) {
            list.add(StringTag.valueOf(trimmed));
            tag.put("crimes", list);
        }
    }

    private static final String SPICE = "Spice trafficking - ";

    public static boolean spiceCharge(String entry) { return entry.startsWith(SPICE); }

    public static void chargeSpice(Player p,String city) {
        var list=data(p).getList("crimes",Tag.TAG_STRING);
        // Keep unrelated history even when the card's visible rows are full.
        if (list.size()>=MAX_LIST) {
            for (int i=list.size()-1;i>=0;i--) {
                if (spiceCharge(list.getString(i))) { list.remove(i); break; }
            }
        }
        list.add(0,StringTag.valueOf(SPICE+city));
        data(p).put("crimes",list);
        if (p instanceof ServerPlayer sp) Police.customs(sp);
    }

    public static void clearSpiceCharges(Player p) {
        var list=data(p).getList("crimes",Tag.TAG_STRING);
        for (int i=list.size()-1;i>=0;i--) if (spiceCharge(list.getString(i))) list.remove(i);
        Police.clearCustoms(p);
    }

    public static void clearCrimes(Player p) {
        data(p).remove("crimes");
        Police.clear(p);
    }

    public static String chainCode(UUID id) {
        return String.format(Locale.ROOT, "CC-%04X-%04X",
                (int) ((id.getMostSignificantBits() >>> 16) & 0xFFFF),
                (int) (id.getLeastSignificantBits() & 0xFFFF));
    }

    public static int dialCode(UUID id) {
        return Math.floorMod(id.hashCode(), 99) + 1;
    }

    public static void registerShip(ServerPlayer owner, Starship ship) {
        if (owner == null || ship.vesselId() == null) return;
        CompoundTag tag = data(owner);
        CompoundTag deployed = tag.getCompound(SHIPS_KEY);
        CompoundTag entry = new CompoundTag();
        entry.putString("name", shipName(ship));
        entry.putString("dimension", ship.level().dimension().location().toString());
        entry.putString("model",ship.fighter() ? ship.model().item.toString() : ship.isFalcon() ? "falcon" : ship.isShuttle() ? "tern" : "wayfarer");
        entry.putLong("position",ship.blockPosition().asLong());
        entry.putInt("hull",Math.round(ship.hull()*100));
        deployed.put(ship.vesselId().toString(), entry);
        tag.put(SHIPS_KEY, deployed);
    }

    /** Private navigation data is never included in public ID cards. */
    public static CompoundTag deployedShips(ServerPlayer owner) {
        return data(owner).getCompound(SHIPS_KEY).copy();
    }

    private static ServerPlayer findOwner(MinecraftServer server, UUID ownerId) {
        if (server == null || ownerId == null) return null;
        ServerPlayer player = server.getPlayerList().getPlayer(ownerId);
        if (player != null) return player;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getPlayerByUUID(ownerId) instanceof ServerPlayer sp) return sp;
        }
        return null;
    }

    /** Deployed or stowed. Unlike {@link #snapshot}, this never claims the ship the player is sitting in. */
    public static boolean ownsShip(Player p) {
        if (!data(p).getCompound(SHIPS_KEY).isEmpty()) return true;
        Map<String, Integer> stowed = new LinkedHashMap<>();
        collectStowed(p.getInventory().items, stowed);
        collectStowed(p.getInventory().offhand, stowed);
        collectContainer(p.getEnderChestInventory(), stowed);
        com.pinnacle.pop.storage.Vault.ships(p, (stack,n) -> countStack(stack.copyWithCount(n),stowed));
        return !stowed.isEmpty();
    }

    public static void updateShipLocation(MinecraftServer server, Starship ship) {
        if (server == null || ship.owner() == null || ship.vesselId() == null) return;
        ServerPlayer owner = findOwner(server, ship.owner());
        if (owner != null) registerShip(owner, ship);
    }

    public static void unregisterShip(MinecraftServer server, UUID ownerId, UUID vesselId) {
        if (server == null || ownerId == null || vesselId == null) return;
        ServerPlayer owner = findOwner(server, ownerId);
        if (owner == null) return;
        CompoundTag tag = data(owner);
        if (!tag.contains(SHIPS_KEY, Tag.TAG_COMPOUND)) return;
        CompoundTag deployed = tag.getCompound(SHIPS_KEY);
        deployed.remove(vesselId.toString());
        if (deployed.isEmpty()) tag.remove(SHIPS_KEY);
        else tag.put(SHIPS_KEY, deployed);
    }

    public static Snapshot snapshot(ServerPlayer target) { return snapshot(target,false); }

    public static Snapshot snapshot(ServerPlayer target, boolean publicScan) {
        boolean masked=publicScan && com.pinnacle.pop.smuggling.Smuggling.spoofed(target);
        if (target.getVehicle() instanceof Starship mounted && mounted.owner() == null) {
            mounted.claim(target);
        }

        List<ShipEntry> ships = new ArrayList<>();
        CompoundTag tag = data(target);
        if (tag.contains(SHIPS_KEY, Tag.TAG_COMPOUND)) {
            CompoundTag deployed = tag.getCompound(SHIPS_KEY);
            for (String key : deployed.getAllKeys()) {
                if (ships.size() >= MAX_LIST) break;
                CompoundTag entry = deployed.getCompound(key);
                String name = entry.getString("name");
                String dim = entry.getString("dimension");
                ships.add(new ShipEntry(name.isEmpty() ? "Wayfarer" : name, dim, 1));
            }
        }

        Map<String, Integer> stowed = new LinkedHashMap<>();
        collectStowed(target.getInventory().items, stowed);
        collectStowed(target.getInventory().offhand, stowed);
        collectContainer(target.getEnderChestInventory(), stowed);
        com.pinnacle.pop.storage.Vault.ships(target, (stack,n) -> countStack(stack.copyWithCount(n),stowed));
        for (var entry : stowed.entrySet()) {
            if (ships.size() >= MAX_LIST) break;
            ships.add(new ShipEntry(entry.getKey(), "", entry.getValue()));
        }

        return new Snapshot(
                target.getUUID(),
                target.getGameProfile().getName(),
                masked ? com.pinnacle.pop.smuggling.Smuggling.coverCode(target) : chainCode(target.getUUID()),
                dialCode(target.getUUID()),
                species(target),
                affiliation(target),
                rank(target),
                List.copyOf(ships),
                masked ? crimes(target).stream().filter(c -> !spiceCharge(c)).toList() : crimes(target)
        );
    }

    private static String shipName(Starship ship) {
        return ship.hasCustomName() ? ship.getCustomName().getString() : ship.fighter() ? ship.model().label : ship.isShuttle() ? "Tern Shuttle" : ship.isFalcon() ? "Fillennium Falcon" : "Wayfarer";
    }

    private static void collectStowed(List<ItemStack> stacks, Map<String, Integer> counts) {
        for (ItemStack stack : stacks) countStack(stack, counts);
    }

    private static void collectContainer(Container container, Map<String, Integer> counts) {
        for (int i = 0; i < container.getContainerSize(); i++) countStack(container.getItem(i), counts);
    }

    private static void countStack(ItemStack stack, Map<String, Integer> counts) {
        if (stack.isEmpty() || !com.pinnacle.pop.storage.Vault.ship(stack)) return;
        var fighter=com.pinnacle.pop.compat.ExpansionShips.hull(stack);
        String label = stack.hasCustomHoverName() ? stack.getHoverName().getString() : fighter!=null ? fighter.label : stack.is(SpaceRegistry.TERN.get()) ? "Tern Shuttle" : stack.is(SpaceRegistry.FALCON.get()) ? "Fillennium Falcon" : "Wayfarer";
        counts.merge(label, stack.getCount(), Integer::sum);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        CompoundTag oldRoot = PowerData.root(e.getOriginal());
        if (oldRoot.contains(KEY, Tag.TAG_COMPOUND)) {
            PowerData.root(e.getEntity()).put(KEY, oldRoot.getCompound(KEY).copy());
        }
    }

    private PlayerIdentity() {}
}

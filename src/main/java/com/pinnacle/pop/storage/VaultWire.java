package com.pinnacle.pop.storage;

import com.pinnacle.pop.client.VaultScreen;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

public final class VaultWire {
    private static final net.minecraftforge.network.simple.SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("pinnacleofpower","vault"),()->"1","1"::equals,"1"::equals);
    public enum Action { OPEN, STORE, TAKE, ONE, PIN, TIDY, MATCH, AUTO, DOCK, RESTOCK }
    public record Request(Action action, int index, UUID target) {}
    public record Row(int id, ItemStack item, int count) {}
    public record Contact(UUID id, ItemStack icon, int hull, int range, BlockPos pos, String world, boolean known) {}
    public record Page(List<Row> rows,List<Contact> deployed,long pins,boolean auto,String message,boolean opening) {
        void encode(FriendlyByteBuf b) {
            b.writeCollection(rows,(buf,r)->{
                buf.writeInt(r.id);
                buf.writeItem(r.item);
                buf.writeVarInt(r.count);
            });
            b.writeCollection(deployed,(buf,c)->{
                buf.writeUUID(c.id);
                buf.writeItem(c.icon);
                buf.writeByte(c.hull).writeByte(c.range);
                buf.writeBlockPos(c.pos);
                buf.writeUtf(c.world);
                buf.writeBoolean(c.known);
            });
            b.writeLong(pins).writeBoolean(auto);
            b.writeUtf(message);
            b.writeBoolean(opening);
        }
        static Page decode(FriendlyByteBuf b) {
            return new Page(b.readList(buf->new Row(buf.readInt(),buf.readItem(),buf.readVarInt())),
                    b.readList(buf->new Contact(buf.readUUID(),buf.readItem(),buf.readUnsignedByte(),
                            buf.readUnsignedByte(),buf.readBlockPos(),buf.readUtf(),buf.readBoolean())),
                    b.readLong(),b.readBoolean(),b.readUtf(),b.readBoolean());
        }
    }

    public static String apply(ServerPlayer p,Request r) {
        var data = Vault.data(p);
        var inv = p.getInventory();
        int slot = r.index;
        long pins = data.getLong("pins");
        return switch (r.action) {
            case OPEN -> "";
            case AUTO -> {
                data.putBoolean("manual",!data.getBoolean("manual"));
                yield data.getBoolean("manual") ? "Overflow disabled" : "Full pack • loot goes to vault";
            }
            case PIN, STORE -> {
                if (slot<0 || slot>=36) yield "Unknown slot";
                if (r.action==Action.PIN) {
                    data.putLong("pins",pins ^ (1L<<slot));
                    yield (pins & (1L<<slot))==0 ? "Slot protected" : "Slot released";
                }
                if ((pins & (1L<<slot))!=0) yield "Right-click to release this slot";
                yield Vault.deposit(p,inv.getItem(slot),false) ? "Stack secured" : "Empty slot or storage limit";
            }
            case TAKE, ONE -> {
                int moved = Vault.withdraw(p,slot,r.action==Action.ONE);
                yield moved==0 ? "No room or item unavailable" : "Retrieved ×"+moved;
            }
            case TIDY, MATCH -> {
                int n=0;
                for (int i=9;i<36;i++) {
                    var s=inv.getItem(i);
                    if ((pins & (1L<<i))!=0 || s.isEmpty()) continue;
                    if (r.action==Action.TIDY && !(s.isStackable() && !s.hasTag() && !s.isEdible() || Vault.ship(s))) continue;
                    if (Vault.deposit(p,s,r.action==Action.MATCH)) n++;
                }
                yield n==0 ? "Nothing eligible or storage full" : "Stored "+n+" stacks • hotbar kept";
            }
            case RESTOCK -> "Supplies replenished ×"+Vault.restock(p);
            case DOCK -> Vault.dock(p,r.target);
        };
    }

    private static final Map<ServerPlayer,Integer> lastReply=new WeakHashMap<>();

    static void respond(ServerPlayer p,Request r) {
        if (p==null || !p.isAlive() || p.isSpectator() || p.containerMenu!=p.inventoryMenu
                || !p.inventoryMenu.getCarried().isEmpty()) return;
        if (lastReply.getOrDefault(p,-1)==p.tickCount) return;
        lastReply.put(p,p.tickCount);
        String result=apply(p,r);
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        var rows=new ArrayList<Row>();
        var stock=Vault.stock(p);
        for (var key:stock.getAllKeys()) {
            var row=stock.getCompound(key);
            rows.add(new Row(Integer.parseInt(key),ItemStack.of(row.getCompound("item")),row.getInt("n")));
        }
        var deployed=PlayerIdentity.deployedShips(p);
        var ships=new ArrayList<Contact>();
        p.level().getEntitiesOfClass(Starship.class,p.getBoundingBox().inflate(32),
                        s->p.getUUID().equals(s.owner()) && p.distanceToSqr(s)<=1024).stream()
                .sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(32)
                .forEach(s->{
                    if (s.vesselId()!=null) deployed.remove(s.vesselId().toString());
                    ships.add(new Contact(s.getUUID(),s.getPickResult(),Math.round(100*s.hull()),Math.round(p.distanceTo(s)),
                            s.blockPosition(),s.level().dimension().location().toString(),true));
                });
        for (String key:deployed.getAllKeys()) {
            if (ships.size()>=256) break;
            var tag=deployed.getCompound(key);
            var icon=new ItemStack(switch (tag.getString("model")) {
                case "falcon" -> SpaceRegistry.FALCON.get();
                case "tern" -> SpaceRegistry.TERN.get();
                default -> SpaceRegistry.STARSHIP.get();
            });
            for (var hull:Starship.Hull.values())
                if (hull.item!=null && hull.item.toString().equals(tag.getString("model")) && hull.available())
                    icon=new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(hull.item));
            icon.setHoverName(Component.literal(tag.getString("name")));
            ships.add(new Contact(new UUID(0,0),icon,tag.getInt("hull"),255,
                    BlockPos.of(tag.getLong("position")),tag.getString("dimension"),tag.contains("position")));
        }
        var data=Vault.data(p);
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Page(rows,ships,data.getLong("pins"),
                !data.getBoolean("manual"),result,r.action==Action.OPEN));
    }

    public static void send(Action action,int slot,UUID id) {
        CHANNEL.sendToServer(new Request(action,slot,id==null ? new UUID(0,0) : id));
    }

    public static void register() {
        CHANNEL.registerMessage(0,Request.class,(r,b)->{
            b.writeEnum(r.action);
            b.writeInt(r.index);
            b.writeUUID(r.target);
        },b->new Request(b.readEnum(Action.class),b.readInt(),b.readUUID()),(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->respond(context.getSender(),m));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Page.class,Page::encode,Page::decode,(m,ctx)->{
            var context=ctx.get();
            context.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->VaultScreen.accept(m)));
            context.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}

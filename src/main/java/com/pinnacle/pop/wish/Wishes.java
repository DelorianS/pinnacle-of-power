package com.pinnacle.pop.wish;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.util.Reward;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.WeakHashMap;

import static com.pinnacle.pop.wish.Prism.Kind;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Wishes {
    public static final BlockPos TIP = new BlockPos(192,90,0);
    public static final int REVEAL=84, DELIVERY=100, END=146;
    private static final String KEY="PrismaticWishes", PENDING="Offering";
    private record Invite(long ticket,InteractionHand hand,long expires) {}
    private static final WeakHashMap<ServerPlayer,Invite> invites=new WeakHashMap<>();
    private static final WeakHashMap<ServerLevel,Long> busy=new WeakHashMap<>();

    // Forge copies this subtree on death. The sealed roll and all worn items travel with the character.
    private static CompoundTag data(Player p) {
        var root=p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var saved=root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.contains(KEY)) saved.put(KEY,new CompoundTag());
        return saved.getCompound(KEY);
    }

    public static boolean atCrystal(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.level().dimension().location().equals(Coruscant.CITY)
                && p.getY()>=84 && p.getY()<=93 && TIP.closerToCenterThan(p.position(),17)
                && p.level().getBlockState(TIP).is(Blocks.SEA_LANTERN)
                && p.level().getBlockState(TIP.above(8)).is(Blocks.SEA_LANTERN);
    }

    public static boolean performing(ServerLevel level) {
        return busy.getOrDefault(level,0L)>level.getGameTime();
    }
    private static boolean ready(ServerPlayer p,InteractionHand hand) {
        if (!p.getItemInHand(hand).is(Prism.HOLOCRON.get())) return false;
        if (!atCrystal(p)) {
            p.displayClientMessage(Component.literal("Jedi Temple  •  Coruscant  •  Stand on the south star at 192, 85, 12"),true);
            return false;
        }
        if (data(p).contains(PENDING) || performing(p.serverLevel())) {
            p.displayClientMessage(Component.literal("The crystal is answering a wish. Try again shortly."),true);
            return false;
        }
        return true;
    }

    static long invite(ServerPlayer p,InteractionHand hand) {
        if (!ready(p,hand)) return 0;
        var offer=new Invite(p.getRandom().nextLong(),hand,p.level().getGameTime()+1200);
        invites.put(p,offer);
        Network.CH.send(PacketDistributor.PLAYER.with(()->p),new WishWire.Open(offer.ticket));
        return offer.ticket;
    }

    static void confirm(ServerPlayer p,WishWire.Choice choice) {
        var offer=invites.get(p);
        if (offer==null || offer.ticket!=choice.ticket()) return;
        invites.remove(p);
        long now=p.level().getGameTime();
        if (now>offer.expires) {
            p.displayClientMessage(Component.literal("Use your holocron again to renew the wish."),true);
            return;
        }
        if (!ready(p,offer.hand)) return;
        var result=choice.kind().stack(Prism.Finish.roll(p.getRandom()));
        // Commit payment and outcome together. No completion packet or delayed inventory lookup.
        p.getItemInHand(offer.hand).shrink(1);
        var state=data(p);
        state.put(PENDING,result.save(new CompoundTag()));
        state.putLong("DeliverAt",now+DELIVERY);
        busy.put(p.serverLevel(),now+END);
        p.displayClientMessage(Component.empty(),true);
        p.containerMenu.broadcastChanges();
        p.level().playSound(null,p.blockPosition(),SoundEvents.BEACON_ACTIVATE,SoundSource.BLOCKS,.75f,1.3f);
        var target=new PacketDistributor.TargetPoint(TIP.getX(),TIP.getY(),TIP.getZ(),64,p.level().dimension());
        Network.CH.send(PacketDistributor.NEAR.with(()->target),new WishWire.Reveal(p.getUUID(),now,p.position(),result));
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        if (!p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(KEY)) return;
        var state=data(p);
        if (!state.contains(PENDING)) return;
        long left=state.getLong("DeliverAt")-p.server.overworld().getGameTime();
        if (left>0) {
            if (left==DELIVERY-REVEAL && atCrystal(p))
                p.level().playSound(null,TIP,SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.BLOCKS,1.5f,.7f);
            return;
        }
        var slot=p.getInventory().getFreeSlot();
        if (slot<0) {
            if (left%80==0) p.displayClientMessage(Component.literal("Wish held safely. Free one inventory slot to receive it."),true);
            return;
        }
        var item=ItemStack.of(state.getCompound(PENDING));
        p.getInventory().setItem(slot,item);
        state.remove(PENDING);
        state.remove("DeliverAt");
        p.containerMenu.broadcastChanges();
        var finish=Prism.Finish.of(item);
        Reward.LOOT.send(p,finish.grade().title,Component.empty().append(item.getHoverName())
                .append("  •  "+finish.condition()+"  "+finish.number()+"  •  #"+finish.stamp()));
    }

    static ItemStack worn(ServerPlayer p,Kind k) {
        if (!data(p).contains(k.saveKey)) return ItemStack.EMPTY;
        var stack=ItemStack.of(data(p).getCompound(k.saveKey));
        return stack.is(k.item()) ? stack : ItemStack.EMPTY;
    }

    static void equip(ServerPlayer p,Kind k,InteractionHand hand) {
        var item=p.getItemInHand(hand);
        if (!item.is(k.item())) return;
        var previous=worn(p,k);
        data(p).put(k.saveKey,item.copyWithCount(1).save(new CompoundTag()));
        p.setItemInHand(hand,previous);
        sync(p);
        p.sendSystemMessage(Reward.link(Reward.LOOT.line("Equipped",item.getHoverName()).append("  [Remove]"),
                "/wish remove "+k.id(),"Return to inventory"));
    }

    static int remove(ServerPlayer p,Kind k) {
        var slot=p.getInventory().getFreeSlot();
        var item=worn(p,k);
        if (!p.isAlive() || p.isSpectator() || item.isEmpty() || slot<0) {
            p.displayClientMessage(Component.literal(slot<0 ? "Free an inventory slot first." : "No "+k.title+" equipped."),true);
            return 0;
        }
        data(p).remove(k.saveKey);
        p.getInventory().setItem(slot,item);
        sync(p);
        return 1;
    }

    private static WishWire.Wardrobe view(ServerPlayer p) {
        return new WishWire.Wardrobe(p.getUUID(),worn(p,Kind.MASK),worn(p,Kind.SABERS),worn(p,Kind.DROID));
    }
    private static void sync(ServerPlayer p) {
        Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),view(p));
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer subject)
            Network.CH.send(PacketDistributor.PLAYER.with(()->viewer),view(subject));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if(e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { if(e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public static void travel(PlayerEvent.PlayerChangedDimensionEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) { invites.remove(p); sync(p); }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        var remove=Commands.literal("remove");
        for (var k : Kind.values()) remove.then(Commands.literal(k.id()).executes(ctx->remove(ctx.getSource().getPlayerOrException(),k)));
        e.getDispatcher().register(Commands.literal("wish").then(remove).executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            p.sendSystemMessage(Reward.link(Component.literal("Earn a Prismatic Jedi Holocron in World → The Prism Vigil.  [Quests]"),
                    "/quests wishes","Open The Prism Vigil"));
            p.sendSystemMessage(Component.literal("Use it by the Jedi Temple crystal on Coruscant at 192, 85, 12."));
            for (var k : Kind.values()) {
                var item=worn(p,k);
                if (!item.isEmpty()) p.sendSystemMessage(Reward.link(Component.empty().append(item.getHoverName()).append("  [Remove]"),
                        "/wish remove "+k.id(),"Return to inventory"));
            }
            return 1;
        }));
    }
}

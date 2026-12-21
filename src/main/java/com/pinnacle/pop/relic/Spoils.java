package com.pinnacle.pop.relic;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.exile.BaneSpirit;
import com.pinnacle.pop.geonosis.Acklay;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.relic.SpoilsWire.Page;
import com.pinnacle.pop.util.Reward;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import static com.pinnacle.pop.relic.SpoilsWire.Mode.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Spoils {
    private static final String KEY="boss_spoils", PENDING="pending", FOUND="found";
    private static final int LIMIT=32;

    private static CompoundTag data(ServerPlayer p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }
    private static ListTag queue(CompoundTag data) {
        if (!data.contains(PENDING)) data.put(PENDING,new ListTag());
        return data.getList(PENDING,Tag.TAG_COMPOUND);
    }
    private static int found(CompoundTag data) {
        int mask=0;
        for (var r:Relic.values()) if (data.getCompound(FOUND).getBoolean(r.name())) mask|=1<<r.ordinal();
        return mask;
    }

    private static boolean belongs(LivingEntity boss,Relic relic) {
        return switch (relic) {
            case HELM,BOOK,ESSENCE -> boss instanceof BaneSpirit;
            case PISTOL -> boss instanceof MandaloreSpirit;
            case SCALES -> boss instanceof Acklay;
        };
    }

    /** Capture the actual table results once. Keep modded extras and unrelated drops in the world. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drops(LivingDropsEvent event) {
        var boss=event.getEntity();
        if (!(boss instanceof BaneSpirit || boss instanceof MandaloreSpirit || boss instanceof Acklay)
                || !(event.getSource().getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer
                || p.isSpectator() || p.level()!=boss.level()) return;
        if (boss.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT))
            BossRelics.roll(p,boss,boss.getRandom());
        var page=seal(p,boss,event.getDrops());
        if (page!=null) {
            page.send(p);
            remind(p,page.pending());
        }
    }

    static Page seal(ServerPlayer p,LivingEntity boss,Collection<ItemEntity> drops) {
        var loot=new ArrayList<ItemStack>();
        var q=queue(data(p));
        for (var it=drops.iterator();it.hasNext();) {
            var drop=it.next();
            var stack=drop.getItem();
            var relic=Relic.of(stack);
            if (relic==null || !belongs(boss,relic)) continue;
            TrophyLedger.stamp(p,stack,relic);
            if (q.size()>=LIMIT || loot.size()>=Relic.values().length) {
                drop.setTarget(p.getUUID());
                p.sendSystemMessage(Component.literal("§6Spoils full. Retrieve "+stack.getHoverName().getString()+" at the fallen boss."));
                continue;
            }
            loot.add(stack.copy());
            it.remove();
        }
        if (loot.isEmpty()) return null;
        loot.sort(Comparator.comparingInt(s->Relic.of(s).odds));
        long ticket;
        do { ticket=p.getRandom().nextLong(); } while (ticket==0);
        var bundle=new CompoundTag();
        var items=new ListTag();
        for (var stack:loot) items.add(stack.save(new CompoundTag()));
        bundle.put("items",items);
        bundle.putLong("ticket",ticket);
        q.add(bundle);
        return new Page(NOTICE,0,found(data(p)),q.size(),List.copyOf(loot));
    }

    private static void remind(ServerPlayer p,int count) {
        Reward.LOOT.send(p,"Spoils awaiting claim",Component.literal(count+" sealed   ").append(
                Reward.link(Component.literal("[Open spoils]"),"/spoils","Inspect and claim your boss rewards")));
    }

    public static Page view(ServerPlayer p) {
        var data=data(p);
        var q=queue(data);
        if (q.isEmpty()) return new Page(COLLECTION,0,found(data),0,
                Arrays.stream(Relic.values()).map(r->new ItemStack(r.item.get())).toList());
        var front=q.getCompound(0);
        var items=front.getList("items",Tag.TAG_COMPOUND).stream().map(t->ItemStack.of((CompoundTag)t)).toList();
        return new Page(READY,front.getLong("ticket"),found(data),q.size(),items);
    }

    /** Simulate the full bundle against main inventory only. Never drop overflow or overwrite equipment. */
    static boolean deposit(ServerPlayer p,List<ItemStack> loot) {
        var slots=p.getInventory().items;
        var plan=slots.stream().map(ItemStack::copy).toArray(ItemStack[]::new);
        for (var stack:loot) {
            int left=stack.getCount();
            for (var slot:plan) {
                if (left==0) break;
                if (slot.isEmpty() || !ItemStack.isSameItemSameTags(slot,stack)) continue;
                int move=Math.min(left,Math.max(0,slot.getMaxStackSize()-slot.getCount()));
                slot.grow(move);
                left-=move;
            }
            for (int i=0;left>0 && i<plan.length;i++) if (plan[i].isEmpty()) {
                int move=Math.min(left,stack.getMaxStackSize());
                plan[i]=stack.copyWithCount(move);
                left-=move;
            }
            if (left>0) return false;
        }
        for (int i=0;i<plan.length;i++) if (!ItemStack.matches(slots.get(i),plan[i])) slots.set(i,plan[i]);
        p.getInventory().setChanged();
        return true;
    }

    public static Page claim(ServerPlayer p,long ticket) {
        var page=view(p);
        if (ticket==0 || page.ticket()!=ticket || !allowed(p)) return null;
        if (!deposit(p,page.items())) return new Page(FULL,ticket,page.found(),page.pending(),page.items());
        var data=data(p);
        queue(data).remove(0);
        var collection=data.getCompound(FOUND);
        for (var item:page.items()) collection.putBoolean(Relic.of(item).name(),true);
        data.put(FOUND,collection);
        p.inventoryMenu.broadcastChanges();
        var best=page.items().get(0);
        if (Relic.of(best).numbered) {
            p.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING,p.getX(),p.getY()+1,p.getZ(),75,.45,.75,.45,.22);
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,1,.85f);
            for (var other:p.serverLevel().players()) if (other.distanceToSqr(p)<64*64)
                Reward.LOOT.send(other,"Relic claimed",best.getHoverName().copy().append("   "+Relic.lineage(best)));
        }
        return new Page(OBTAINED,0,page.found(),page.pending()-1,page.items());
    }

    private static boolean allowed(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isSleeping() && !Police.detained(p)
                && p.containerMenu==p.inventoryMenu;
    }

    static void respond(ServerPlayer p,long ticket) {
        if (!allowed(p)) return;
        var page=ticket==0 ? view(p) : claim(p,ticket);
        if (page!=null) page.send(p);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("spoils").executes(ctx->{
            respond(ctx.getSource().getPlayerOrException(),0);
            return 1;
        }));
    }

    @SubscribeEvent public static void copy(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        if (old.contains(KEY)) PowerData.root(e.getEntity()).put(KEY,old.getCompound(KEY).copy());
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && PowerData.root(p).contains(KEY)) {
            int count=queue(data(p)).size();
            if (count>0) remind(p,count);
        }
    }
    private Spoils() {}
}

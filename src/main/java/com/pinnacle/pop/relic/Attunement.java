package com.pinnacle.pop.relic;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.power.Playtest;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.pinnacle.pop.relic.ForceRelic.*;
import static com.pinnacle.pop.relic.RelicWire.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Attunement {
    private static final String KEY="force_relics";
    private static final Map<ServerPlayer,Attunement> sessions=new WeakHashMap<>();
    final CompoundTag data;
    final boolean testing;
    int gear,echo,level;
    int revision;
    long lockUntil;
    final RelicCombat.Combo combo=new RelicCombat.Combo();

    static CompoundTag saved(ServerPlayer p) {
        var root=PowerData.root(p);
        if (!root.contains(KEY)) root.put(KEY,new CompoundTag());
        return root.getCompound(KEY);
    }
    private Attunement(ServerPlayer p) {
        testing=Playtest.active(p);
        data=testing?new CompoundTag():saved(p);
        level=testing?GalacticLevel.MAX:GalacticLevel.at(GalacticLevel.total(p)).level();
        for (var r:ALL) {
            if (data.getCompound("gear").getBoolean(r.name()) && owned(p,r)
                    && Integer.bitCount(gear)<slots(level)) gear|=r.bit();
            if (data.getCompound("echo").getBoolean(r.name()) && !r.in(gear) && owned(p,r)
                    && mastery(r)==4 && spent(echo)+r.cost<=focus(level)) echo|=r.bit();
        }
        revision=data.getInt("revision");
        apply(p);
    }
    static Attunement get(ServerPlayer p) {
        var s=sessions.get(p);
        if (s==null || s.testing!=Playtest.active(p)) {
            s=new Attunement(p);
            sessions.put(p,s);
        }
        return s;
    }
    private static boolean complete(ServerPlayer p,Quest quest) {
        return Quests.progress(p,quest)>=quest.need || Quests.status(p,quest)==Quests.Status.CLAIMED;
    }
    private boolean owned(ServerPlayer p,ForceRelic r) {
        if (r.bossDrop()) return testing || data.getCompound("drops").getBoolean(r.name());
        return testing || (r.quest==null ? level>=r.level :
                complete(p,r.quest) || r==VAULT && complete(p,Quest.LORD_OF_ASH));
    }
    int mastery(ForceRelic r) {
        return testing?4:Math.max(0,Math.min(4,data.getInt(r.name())));
    }
    boolean has(ForceRelic r) { return r.in(gear|echo); }

    private void apply(ServerPlayer p) {
        for (var stat:Stat.values()) {
            var attr=p.getAttribute(stat.attribute);
            if (attr==null) continue;
            var key=UUID.nameUUIDFromBytes(("pop:attunement/"+stat.name()).getBytes(StandardCharsets.UTF_8));
            int count=0;
            for (var r:ALL) if (r.stat==stat && r.in(gear)) count++;
            attr.removeModifier(key);
            if (count>0) attr.addTransientModifier(new AttributeModifier(key,"Force relics",count*stat.value,
                    stat==Stat.AGILITY?AttributeModifier.Operation.MULTIPLY_BASE:AttributeModifier.Operation.ADDITION));
        }
        if (p.getHealth()>p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
    private void store(String key,int mask) {
        var tag=new CompoundTag();
        for (var r:ALL) if (r.in(mask)) tag.putBoolean(r.name(),true);
        data.put(key,tag);
    }
    private void refreshLevel(ServerPlayer p) {
        int next=testing?GalacticLevel.MAX:GalacticLevel.at(GalacticLevel.total(p)).level();
        if (next==level) return;
        if (next>level && slots(next)>slots(level))
            p.sendSystemMessage(Component.literal("§b✦ Force Relics   §f"+slots(next)+" slots available   §7/forcerelics"));
        level=next;
    }

    String change(ServerPlayer p,Action action,ForceRelic r,int expected) {
        refreshLevel(p);
        if (expected!=revision) return "Loadout changed. Select again.";
        if (!p.isAlive() || p.isSpectator()) return "Return to your body first.";
        if (p.level().getGameTime()<lockUntil) return "Leave combat for five seconds.";
        if (!owned(p,r)) return r.source();
        if (action==Action.EQUIP) {
            if (!r.in(gear) && Integer.bitCount(gear)>=slots(level)) return "Remove a relic to free a slot.";
            gear^=r.bit();
            echo&=~r.bit();
        } else if (action==Action.IMPRINT) {
            if (mastery(r)<4) return "Equip it and defeat four hostiles.";
            if (!r.in(echo) && spent(echo)+r.cost>focus(level)) return "Release an imprint to free Focus.";
            echo^=r.bit();
            gear&=~r.bit();
        } else return "";
        store("gear",gear);
        store("echo",echo);
        data.putInt("revision",++revision);
        combo.reset();
        apply(p);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.55f,r.in(gear)?1.3f:r.in(echo)?1.7f:.75f);
        return "";
    }

    void win(ServerPlayer p) {
        if (testing) return;
        StringBuilder learned=new StringBuilder();
        for (var r:ALL) if (r.in(gear) && mastery(r)<4) {
            data.putInt(r.name(),mastery(r)+1);
            if (mastery(r)==4) {
                if (!learned.isEmpty()) learned.append(", ");
                learned.append(r.title);
            }
        }
        if (!learned.isEmpty()) {
            p.sendSystemMessage(Component.literal("§6✦ Mastered   §f"+learned+"§7   •   Imprint with /forcerelics"));
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP,SoundSource.PLAYERS,.7f,1.45f);
        }
    }

    Page page(ServerPlayer p,String notice,boolean open) {
        refreshLevel(p);
        int unlocked=0;
        byte[] wins=new byte[ALL.length];
        for (var r:ALL) {
            if (owned(p,r)) unlocked|=r.bit();
            wins[r.ordinal()]=(byte)mastery(r);
        }
        return new Page(level,testing,revision,unlocked,gear,echo,wins,notice,open);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("forcerelics").executes(c->{
            var p=c.getSource().getPlayerOrException();
            get(p).page(p,"",true).send(p);
            return 1;
        }));
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        var old=PowerData.root(e.getOriginal());
        if (old.contains(KEY)) PowerData.root(e.getEntity()).put(KEY,old.getCompound(KEY).copy());
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) get(p);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) get(p).apply(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) sessions.remove(p);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive()) return;
        var s=get(p);
        if (p.tickCount%20==0) s.refreshLevel(p);
        if (s.has(STILL)) {
            if (!p.onGround() || p.isPassenger() || p.getDeltaMovement().horizontalDistanceSqr()>.0004) s.combo.still=0;
            else if (++s.combo.still>=60 && s.combo.still%20==0) PowerData.addMana(p,2);
        }
    }
}

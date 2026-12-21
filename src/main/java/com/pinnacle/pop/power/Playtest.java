package com.pinnacle.pop.power;

import com.mojang.brigadier.CommandDispatcher;
import com.pinnacle.pop.law.WatchUpdate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** Session-local overrides. Never serialize borrowed abilities, ranks or selection. */
public final class Playtest {
    private static final Map<ServerPlayer,Playtest> sessions=new WeakHashMap<>();
    int selection;

    private Playtest(ServerPlayer p) { selection=PowerData.selected(p); }

    static Playtest session(Player player) {
        if (!(player instanceof ServerPlayer p)) return null;
        var session=sessions.get(p);
        return session!=null && p.hasPermissions(2)?session:null;
    }

    public static boolean active(Player p) { return session(p)!=null; }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String name:new String[]{"restrictions","restricts"}) {
            dispatcher.register(Commands.literal(name)
                    .requires(s->s.hasPermission(2) && s.getEntity() instanceof ServerPlayer p && p.hasPermissions(2))
                    .executes(c->status(c.getSource()))
                    .then(Commands.literal("status").executes(c->status(c.getSource())))
                    .then(Commands.literal("remove").executes(c->change(c.getSource(),true)))
                    .then(Commands.literal("restore").executes(c->change(c.getSource(),false))));
        }
    }

    private static int status(CommandSourceStack source) {
        var p=(ServerPlayer)source.getEntity();
        source.sendSuccess(()->Component.literal(active(p)
                ? "Playtest active • powers, mana, cooldowns, fleet, fares, Force visions and Watch limits lifted. /restrictions restore"
                : "Normal restrictions active. Use /restrictions remove for this life."),false);
        return 1;
    }

    private static int change(CommandSourceStack source,boolean enable) {
        var p=(ServerPlayer)source.getEntity();
        if (enable && !active(p)) {
            PowerManager.stopChannels(p);
            sessions.put(p,new Playtest(p));
            WatchUpdate.clear(p);
        } else if (!enable) end(p);
        PowerManager.sync(p);
        return status(source);
    }

    static void end(ServerPlayer p) {
        if (!sessions.containsKey(p)) return;
        PowerManager.stopChannels(p);
        sessions.remove(p);
        SkillTree.ensureSelectable(p);
    }

    static void check(ServerPlayer p) {
        if (sessions.containsKey(p) && !p.hasPermissions(2)) {
            end(p);
            PowerManager.sync(p);
        }
    }
}

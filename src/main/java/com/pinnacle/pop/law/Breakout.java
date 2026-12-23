package com.pinnacle.pop.law;

import com.pinnacle.pop.power.PowerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3f;

import static net.minecraft.ChatFormatting.*;

/** Each inmate remembers a kindness across cases. A promise to run together lasts one sentence. */
final class Breakout {
    static final String FRIENDS="prison_friends";
    private static final DustParticleOptions CHALK=new DustParticleOptions(new Vector3f(.15f,.95f,1),.95f);
    private static final BlockPos[] BENDS={Prison.at(-5,11,20),Prison.at(-5,11,25),Prison.at(5,11,25),
            Prison.at(5,11,30),Prison.at(-2,11,30),Prison.at(-2,11,33)};
    private Breakout() {}

    enum Ally {
        NIX("Nix","nix","northeast","I'll bring the wrench. Signal a riot and I'll trip the laundry lock without a workshop override."),
        PELL("Pell","pell","southwest","I'll loop the scanners for the whole run. Bring a wrench and an override for a quiet exit.");

        final String name,key,cell,offer;

        Ally(String name,String key,String cell,String offer) {
            this.name=name;
            this.key=key;
            this.cell=cell;
            this.offer=offer;
        }

        boolean friend(ServerPlayer p) { return PowerData.root(p).getCompound(FRIENDS).getBoolean(key); }
        boolean joined(CompoundTag s) { return s.getBoolean(key); }

        void befriend(ServerPlayer p) {
            if (friend(p)) return;
            var root=PowerData.root(p);
            if (!root.contains(FRIENDS)) root.put(FRIENDS,new CompoundTag());
            root.getCompound(FRIENDS).putBoolean(key,true);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.PLAYERS,.7f,1.25f);
            Prison.say(p,"New friend • "+name+" will remember you. Sneak + use again to plan a break together.",LIGHT_PURPLE);
        }

        String invite(ServerPlayer p,CompoundTag s) {
            if (!friend(p)) return this==NIX ? "Bring me a spare ration from the north mess first." :
                    "Play Eleven with me first. Roll with use, then sneak + use to bank 8–11.";
            if (!joined(s)) {
                s.putBoolean(key,true);
                if (this==NIX) {
                    s.remove("ration");
                    s.putBoolean("tool",true);
                }
                p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.5f,.85f);
            }
            plan(p,s);
            return "I'm in. "+offer+" Meet me on the Night Line.";
        }
    }

    static boolean planned(CompoundTag s) { return Ally.NIX.joined(s) || Ally.PELL.joined(s); }

    static boolean ready(CompoundTag s,boolean riot) {
        return s.getBoolean("tool") && (s.getBoolean("override") || riot && Ally.NIX.joined(s));
    }

    static void depart(ServerPlayer p,CompoundTag s) {
        if (Ally.NIX.joined(s)) Prison.say(p,"Nix • Follow my blue marks. I'll take the service shaft.",AQUA);
        if (Ally.PELL.joined(s)) Prison.say(p,"Pell • The guards are watching yesterday's feed. See you at Skyport Central!",LIGHT_PURPLE);
    }

    /** Only the mechanic's partners can see the marks, and only while the fan is stopped. */
    static void guide(ServerPlayer p,CompoundTag s) {
        if (!Ally.NIX.joined(s)) return;
        for (var bend:BENDS) {
            if (bend.closerToCenterThan(p.position(),11))
                p.serverLevel().sendParticles(p,CHALK,false,bend.getX()+1,bend.getY()+.35,bend.getZ()+.6,6,.12,.12,.12,0);
        }
    }

    static void plan(ServerPlayer p,CompoundTag s) {
        if (planned(s)) {
            String crew=Ally.NIX.joined(s) ? Ally.PELL.joined(s) ? "Nix + Pell" : "Nix" : "Pell";
            Prison.say(p,"Breakout • "+crew+"   /   "+(Ally.NIX.joined(s) ? "Wrench + riot bypass" :
                    s.getBoolean("tool") ? "Wrench ready" : "Bring a wrench")+
                    (Ally.PELL.joined(s) ? "   /   Scanners covered" : ""),LIGHT_PURPLE);
        } else {
            for (var ally:Ally.values()) if (ally.friend(p))
                Prison.say(p,ally.name+" remembers you • Sneak + use in the "+ally.cell+" cell to team up.",LIGHT_PURPLE);
            if (!Ally.NIX.friend(p) && !Ally.PELL.friend(p))
                Prison.say(p,"Make friends • Share a ration with Nix or bank a win with Pell. Sneak + use a friend to plan a break.",LIGHT_PURPLE);
        }
        if (s.getBoolean("incited") || PrisonAlert.phase(p.serverLevel())!=PrisonAlert.Phase.QUIET) return;
        int wait=PrisonAlert.waitSeconds(p.serverLevel());
        if (wait>0) Prison.say(p,"Guards on high alert • Next riot possible in "+wait+"s.",GRAY);
        else if (!planned(s)) Prison.say(p,"Sneak + use the north mess to start a riot. Lockdown follows in 20s.",GOLD);
        else
            p.sendSystemMessage(Component.empty().append(Component.literal("[Signal riot]").withStyle(style->style.withColor(GOLD).withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/law riot"))))
                    .append(Component.literal("  /law riot • Best from laundry. Lockdown in 20s.").withStyle(WHITE)));
    }
}

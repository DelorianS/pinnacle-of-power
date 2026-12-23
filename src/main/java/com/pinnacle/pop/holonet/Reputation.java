package com.pinnacle.pop.holonet;

import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.story.Starlight;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class Reputation {
    private Reputation() {}
    static boolean dark(ServerPlayer p) {
        return Campaign.sith(p) || GalacticProfile.pledgedRank(p,GalacticFaction.SITH_COVENANT)>=1;
    }
    static boolean rescued(ServerPlayer p) {
        return Quests.progress(p,Quest.PRISON_BREAK)>=4;
    }
    static boolean honored(ServerPlayer p) {
        return Police.warrant(p)==0 && !dark(p) && (Campaign.jediKnight(p)
                || GalacticProfile.pledgedRank(p,GalacticFaction.JEDI_ORDER)>=1);
    }
    static boolean bazaar(ServerPlayer p) {
        return NightLine.shop(p)!=null && LocalCycle.at(p.level(),0)==LocalCycle.MARKET;
    }
    static String promotion(ServerPlayer p) {
        if (bazaar(p)) return "Night market rates until 03:36.";
        int dock=Manifest.discount(p);
        if (dock==22) return "Crimson contacts save 22% on local stock.";
        if (honored(p)) return "Jedi courtesy rates applied.";
        if (dock==12) return "Union charter • 12% off local stock.";
        return "Ask for local supplies.";
    }

    /** Only discount local stock. Never undercut any of the configured or local buyback bids. */
    public static void price(ServerPlayer p,List<Exchange.Offer> offers,List<Exchange.Offer> base) {
        int percent=Math.max(Manifest.discount(p),bazaar(p)?20:honored(p)?15:0);
        if (percent==0) return;
        for (int i=0;i<offers.size();i++) {
            var o=offers.get(i);
            if (!o.buying() || base.contains(o)) continue;
            int floor=1;
            for (var b:base) if (!b.buying() && b.item()==o.item()) floor=Math.max(floor,b.price());
            for (var b:offers) if (!b.buying() && b.item()==o.item()) floor=Math.max(floor,b.price());
            int price=Math.max(floor,o.price()-Math.max(1,(int)((long)o.price()*percent/100)));
            if (price<o.price()) offers.set(i,new Exchange.Offer(o.item(),price,true));
        }
    }

    static String line(ServerPlayer p,int variant) {
        boolean alt=(variant&1)!=0;
        if (Police.warrant(p)>0) return alt?"Keep walking. Your face is on every relay.":"Don’t look up. The Watch has your chain code.";
        if (LivingForce.shadow(p)>=2 && (variant%4)<2) return alt?"Your eyes… I saw the same fire in the tombs.":"The lights dip when you breathe. What did you bring back?";
        if (!Starlight.ending(p).isEmpty() && alt) return "I heard the Vault recording. They called you "+Starlight.ending(p)+".";
        if (variant%3==0) {
            if (Dockwire.decision(p)==1) return "My brother called from Kessel. They tore up his debt papers after your broadcast.";
            if (Dockwire.decision(p)==2) return "Sixteen empty bunks. Sixteen brand-new chain codes. I know when to look away.";
            if (Dockwire.echoes(p)>0) return "The ore boats tap out a station name. Coil & Coupler. Ask on the Night Line.";
        }
        if (rescued(p) && (alt || !dark(p))) return alt?"Korruk said you’d come through here. He still wears the broken collar.":"West first. Then east. They sing it on the ore boats now.";
        if (dark(p)) return "A broker in Mos Eisley buys silence. Ask at the cantina about a kill contract.";
        if (honored(p)) return alt?"You wear the Order’s colours well. Check your prices at the port.":"A Jedi! My daughter keeps asking when she can build her first saber.";
        return null;
    }
    public static boolean greet(ServerPlayer p,Inhabitant npc,int index) {
        String line=StreetLife.greeting(npc);
        if (line==null && index%2==0) line=line(p,index/2);
        if (line==null) return false;
        p.sendSystemMessage(Component.literal("§b"+npc.getName().getString()+"   §7"+line));
        return true;
    }
    static void whispers(ServerPlayer p) {
        if (p.isSpectator() || p.tickCount%640!=81 || p.isPassenger() || Police.detained(p)) return;
        var line=line(p,p.tickCount/640);
        if (line==null) return;
        for (var local:p.level().getEntitiesOfClass(Inhabitant.class,p.getBoundingBox().inflate(7),
                n->n.kind.citizen() && n.isAlive() && !n.isPassenger() && n.hasLineOfSight(p))) {
            local.getLookControl().setLookAt(p,45,30);
            local.speakToVisitor();
            p.displayClientMessage(Component.literal("§7“"+line+"”"),true);
            return;
        }
    }
}

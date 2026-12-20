package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mmo.GalacticLevel;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A brief, coalesced XP receipt. The book and skill tree always show the exact balance. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, value=Dist.CLIENT)
public final class LevelMeter {
    private static int total=-1, gained;
    private static long lastGain;
    private static float start;
    private static GalacticLevel current=GalacticLevel.at(0);

    static GalacticLevel current() { return current; }

    static void receive(int xp) {
        if (total==xp) return;
        var next=GalacticLevel.at(xp);
        if (total>=0 && xp>total) {
            long now=Util.getMillis();
            gained=(now-lastGain<1800 ? gained : 0)+xp-total;
            start=next.level()==current.level() ? animated(now) : 0;
            lastGain=now;
        } else gained=0;
        current=next;
        total=xp;
    }

    private static float animated(long now) {
        float f=Mth.clamp((now-lastGain)/450f,0,1);
        return Mth.lerp(1-(1-f)*(1-f),start,current.fraction());
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        total=-1;
        gained=0;
        current=GalacticLevel.at(0);
    }

    static void bar(GuiGraphics g,int x,int y,int w,int color) {
        g.fill(x,y,x+w,y+2,0xFF38445B);
        int end=x+Math.round(w*animated(Util.getMillis()));
        if (end>x) g.fill(x,y,end,y+2,color);
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        long age=Util.getMillis()-lastGain;
        if (gained==0 || age>=2600) return;
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.screen!=null || mc.options.hideGui || mc.options.renderDebug
                || mc.player.isSpectator() || !mc.player.isAlive()) return;
        var g=event.getGuiGraphics();
        int w=112;
        int x=event.getWindow().getGuiScaledWidth()-w-8+(int)(w*Math.pow(Math.max(0,age-2350)/250d,2));
        int y=event.getWindow().getGuiScaledHeight()-93;
        String amount="+"+gained+" XP";
        g.fillGradient(x,y,x+w,y+21,0xED101C32,0xC009101C);
        g.drawString(mc.font,"LV "+current.level(),x+6,y+4,0xFFFFD27A,false);
        g.drawString(mc.font,amount,x+w-6-mc.font.width(amount),y+4,0xFFA1F8ED,false);
        bar(g,x+6,y+15,w-12,0xFF69DFD8);
    }

    private LevelMeter() {}
}

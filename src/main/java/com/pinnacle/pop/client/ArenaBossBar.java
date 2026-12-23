package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Forge still lays out the boss stack. Only our arena bosses get a crest. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class ArenaBossBar {
    private static final ResourceLocation MASK = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/gui/mandalore_crest.png");
    private static final ResourceLocation CREST = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/gui/acklay_crest.png");
    private static final ResourceLocation BANE = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"textures/gui/bane_crest.png");
    private static UUID current;
    private static boolean fightingKun;

    // Boss bars render between the GUI's Pre event and the objective trackers in Post.
    @SubscribeEvent public static void reset(RenderGuiEvent.Pre event) { fightingKun=false; }
    static boolean fightingKun() { return fightingKun; }

    private static float trail, lastTick;

    @SubscribeEvent public static void draw(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = event.getBossEvent();
        if (!(boss.getName().getContents() instanceof TranslatableContents title)) return;
        boolean spirit = title.getKey().startsWith("boss.pinnacleofpower.mandalore.");
        boolean bane = title.getKey().startsWith("boss.pinnacleofpower.bane.");
        boolean kun = title.getKey().startsWith("boss.pinnacleofpower.exar_kun.");
        if (!kun && !bane && !spirit && !title.getKey().startsWith("boss.pinnacleofpower.acklay.")) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if(kun) fightingKun=true;
        event.setCanceled(true);
        event.setIncrement(40);
        var g = event.getGuiGraphics();
        var font = mc.font;
        int w = Math.min(246, event.getWindow().getGuiScaledWidth()-54);
        int x = event.getX()+91-(w-30)/2, y = event.getY()-7;
        int r = x+w;
        float hp = Mth.clamp(boss.getProgress(),0,1);
        float now = mc.level.getGameTime()%100000 + event.getPartialTick();
        if (!boss.getId().equals(current) || now<lastTick) trail = hp;
        current = boss.getId();
        trail = Math.max(hp,trail-.006f*(now-lastTick));
        lastTick = now;
        boolean stunned = boss.getColor()==BossEvent.BossBarColor.BLUE;
        boolean rage = boss.getColor()==BossEvent.BossBarColor.RED;
        int bright = stunned ? 0xFF9CFAFF : rage ? 0xFFFF785B : kun ? 0xFFB496FF : bane ? 0xFFFFAD58 : spirit ? 0xFFFFDC76 : 0xFFC9EF79;
        int base = stunned ? 0xFF22789D : rage ? 0xFF9E2430 : kun ? 0xFF522BAB : bane ? 0xFF772338 : spirit ? 0xFFBC5720 : 0xFF527F40;
        int brass = 0xFFDCAB63;
        // Stepped brass casing, recessed health rail and phase markers.
        g.fill(x-9,y,r-5,y+32,0xE710171E);
        for (int i=0;i<5;i++) g.fill(r-5+i,y+i+1,r-4+i,y+31-i,0xE710171E);
        g.fill(x-10,y,r-5,y+1,brass);
        g.fill(x-10,y+31,r-5,y+32,0xFF96663F);
        g.fill(x-4,y+12,r-4,y+21,0xFF04080D);
        int span = w-9;
        int end = x+Math.round(hp*span);
        g.fill(x,y+13,x+Math.round(trail*span),y+20,0xFFFFD4A2);
        if (hp>0) {
            g.fillGradient(x,y+13,end,y+20,bright,base);
            g.fill(x,y+13,end,y+14,0x70FFFFFF);
            g.fill(end-1,y+13,end,y+20,0xFFFFF8DC);
        }
        for (int i=1;i<10;i++) {
            int at = x+span*i/10;
            g.fill(at,y+13,at+1,y+20,0xA0111318);
        }
        int phases = kun || bane ? 3 : 2;
        for (int n=1;n<phases;n++) {
            int at = x+span*n/phases;
            for (int i=0;i<3;i++) g.fill(at-2+i,y+12+i,at+3-i,y+13+i,0xFFFFD086);
        }
        if (kun) templeSeal(g,x-20,y+16,bright);
        else g.blit(bane ? BANE : spirit ? MASK : CREST,x-37,y-1,0,0,35,35,35,35);
        var name = Component.translatable(kun ? "entity.pinnacleofpower.exar_kun" : bane ? "entity.pinnacleofpower.bane_spirit" : spirit ? "entity.pinnacleofpower.mandalore_spirit" :
                "entity.pinnacleofpower.acklay").withStyle(s->s.withBold(true));
        g.drawString(font,name,x,y+3,0xFFFFE6AC);
        String amount = Mth.ceil(hp*100)+"%";
        g.drawString(font,amount,r-8-font.width(amount),y+3,bright);
        String phase = kun ? (stunned ? "OPEN" : rage ? "ECLIPSE" : hp<=2f/3 ? "TEMPEST" : "YAVIN IV") : stunned ? "EXPOSED" : bane ? "MORABAND" : rage ? "FRENZY" : spirit ? "SPIRIT" : "PETRANAKI";
        int left = Math.max(x+font.width(name)+5,x+(span-font.width(phase))/2);
        if (left+font.width(phase)<r-13-font.width(amount))
            g.drawString(font,phase,left,y+3,stunned || rage ? bright : 0xFFC1A888);
        String cue = boss.getName().getString();
        int separator = cue.indexOf('◆');
        if (separator>=0) cue = cue.substring(separator+1).strip();
        g.drawCenteredString(font,font.plainSubstrByWidth(cue,span),x+span/2,y+22,0xFFFFF3DC);
    }

    // A split obsidian diamond around a twin blue blade, in the brass frame of the other bosses.
    private static void templeSeal(GuiGraphics g,int x,int y,int color) {
        for(int i=-16;i<=16;i++) {
            int w=16-Math.abs(i);
            g.fill(x-w,y+i,x+w+1,y+i+1,0xFFDCAB63);
            if(w>1) g.fill(x-w+2,y+i,x+w-1,y+i+1,0xFF101324);
            if(w>5) g.fill(x-w+5,y+i,x+w-4,y+i+1,color);
            if(w>7) g.fill(x-w+7,y+i,x+w-6,y+i+1,0xFF101324);
        }
        g.fill(x-1,y-13,x+2,y+14,0xFF419FFF);
        g.fill(x,y-12,x+1,y+13,0xFFE9FAFF);
        g.fill(x-2,y-4,x+3,y+5,0xFFDCAB63);
        g.fill(x-1,y-3,x+2,y+4,0xFF171827);
    }
}

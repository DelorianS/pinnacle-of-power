package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.story.StoryGuide;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class StoryHud {
    private static StoryGuide cue;
    public static void receive(StoryGuide guide) { cue = guide.title().isEmpty() ? null : guide; }
    @SubscribeEvent public static void clear(ClientPlayerNetworkEvent.LoggingOut e) { cue = null; }

    static String chapter() { return cue == null ? "Campaign & choices" : cue.title(); }
    public static boolean showing() { return cue!=null; }

    static String key() {
        var binding = ClientEvents.STORY;
        return binding.isUnbound() ? "/story" : "[" + binding.getTranslatedKeyMessage().getString() + "]";
    }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (cue == null || ArenaBossBar.fightingKun() || CampaignScreen.current()!=null || mc.player == null || !mc.player.isAlive() || mc.player.isSpectator()
                || mc.screen != null || mc.options.hideGui || mc.options.renderDebug || mc.player.isPassenger()) return;
        var g = event.getGuiGraphics();
        var font = mc.font;
        var title = Wayfinder.type(cue.title());
        String prompt = key() + " Story";
        if (font.width(prompt)>70) prompt = "/story";
        int ideal = Math.max(font.width(cue.task())+18, Math.round(font.width(title)*.84f)+font.width(prompt)+36);
        int width = Math.min(ideal, Math.min(210,event.getWindow().getGuiScaledWidth()/2-10));
        int accent = 0xFFFFCF80;
        var lines = font.split(Component.literal(cue.task()),width-16);
        int bottom = 29 + 10*lines.size();
        int right = 8 + width;
        g.pose().pushPose();
        g.pose().scale(.78f,.78f,1);
        g.fillGradient(8,8,right,bottom,0xE40B1829,0xB5091220);
        g.fill(8,8,10,bottom,accent);
        g.fill(10,8,33,9,accent);
        g.drawString(font, Wayfinder.Seal.SUN.glyph,14,13,accent,false);
        float scale = Math.min(.84f,(width-34-font.width(prompt))/(float)font.width(title));
        g.pose().pushPose();
        g.pose().translate(28,14,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,title,0,0,accent,false);
        g.pose().popPose();
        g.drawString(font,prompt,right-5-font.width(prompt),13,0xFF9DE6FF,false);
        int y=26;
        for (var line:lines) {
            g.drawString(font,line,15,y,0xFFFFF2DD,false);
            y+=10;
        }
        g.pose().popPose();
    }
    private StoryHud() {}
}

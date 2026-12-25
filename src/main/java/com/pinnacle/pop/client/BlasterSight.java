package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BlasterHandling;
import com.pinnacle.pop.entity.Rancor;
import com.pinnacle.pop.item.BlasterItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local sight picture. Hit confirmations are only sent after the server observes damage. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class BlasterSight {
    private static BlasterHandling handling=new BlasterHandling();
    private static Player last;
    private static float prevFocus,climb,drift,returnPitch,returnYaw,frame;
    private static int hit,ink,sequence,shot;
    private static final int CYAN=0xFF76ECFF, AMBER=0xFFFFBA56, RED=0xFFFF6151;

    static void tick(Player p,boolean aim) {
        if (last!=p || !(p.getMainHandItem().getItem() instanceof BlasterItem)) {
            if (last!=null) handling=new BlasterHandling();
            last=null;
            prevFocus=climb=drift=returnPitch=returnYaw=0;
            sequence=hit=0;
            frame=p.tickCount;
        }
        if (p.getMainHandItem().getItem() instanceof BlasterItem gun) {
            last=p;
            prevFocus=handling.focus();
            handling.update(p,gun,aim);
        }
    }

    static float focus(float partial) {
        float a=Mth.lerp(partial,prevFocus,handling.focus());
        return a*a*(3-2*a);
    }

    static void kick(Player p,int side,float power) {
        if (!(p.getMainHandItem().getItem() instanceof BlasterItem main)) return;
        var gun=side<0 && p.getOffhandItem().getItem() instanceof BlasterItem off?off:main;
        float rise=switch(gun.profile) {
            case DLT19X -> 2.8f;
            case DL44, LAST_WORD -> 2.05f;
            case AURORA -> .85f+power*1.55f;
            case E11 -> .94f;
            case KESTREL -> 1.3f;
            default -> .78f;
        };
        if (p.tickCount-shot>gun.profile.cadence+5) sequence=0;
        shot=p.tickCount;
        boolean paired=BlasterItem.isDualWielding(p);
        float yaw=paired?.34f*side:switch(sequence%6) {
            case 0 -> .04f;
            case 1,2 -> .21f;
            case 3 -> .08f;
            default -> -.17f;
        };
        rise*=(1-.33f*handling.focus())*(p.isShiftKeyDown()?.76f:1)*(1+.07f*Math.min(sequence,4));
        sequence++;
        climb+=rise;
        drift+=rise*yaw;
    }

    // Integrate deltas rather than setting an absolute camera angle. Pulling down during
    // a burst still works, and a deliberate tap recovers most of its own climb.
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent e) {
        if (e.phase!=TickEvent.Phase.START || last==null) return;
        var mc=Minecraft.getInstance();
        if (mc.player!=last || mc.isPaused()) return;
        float now=last.tickCount+e.renderTickTime;
        float dt=Mth.clamp(now-frame,0,3);
        frame=now;
        if (mc.screen!=null || mc.getCameraEntity()!=last || !last.isAlive()
                || !(last.getMainHandItem().getItem() instanceof BlasterItem)) {
            climb=drift=returnPitch=returnYaw=0;
            return;
        }
        float impulse=1-(float)Math.exp(-dt*2.35);
        float recovery=1-(float)Math.exp(-dt*.22);
        float pitch=climb*impulse, yaw=drift*impulse;
        float down=returnPitch*recovery, back=returnYaw*recovery;
        climb-=pitch;
        drift-=yaw;
        float recover=sequence<=1?.92f:.55f;
        returnPitch+=pitch*recover-down;
        returnYaw+=yaw*recover-back;
        if (Math.abs(yaw-back)+Math.abs(pitch-down)>.0001f)
            last.turn((yaw-back)/.15,(down-pitch)/.15);
    }

    @SubscribeEvent public static void overlay(RenderGuiOverlayEvent.Pre e) {
        var mc=Minecraft.getInstance();
        if (e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && mc.player!=null
                && mc.screen==null && !mc.player.isSpectator() && mc.getCameraEntity()==mc.player
                && mc.player.getMainHandItem().getItem() instanceof BlasterItem
                && !DuelCamera.inDuel(mc) && !(mc.player.getVehicle() instanceof Rancor)
                && !(mc.player.getVehicle() instanceof com.pinnacle.pop.racing.Pod))
            e.setCanceled(true);
    }

    public static void contact(boolean precision,boolean kill) {
        var p=Minecraft.getInstance().player;
        if (p==null) return;
        hit=p.tickCount+(kill?10:6);
        ink=kill?RED:precision?AMBER:0xFFFFFFFF;
        p.playSound(kill?SoundEvents.EXPERIENCE_ORB_PICKUP:SoundEvents.ARROW_HIT_PLAYER,
                precision?.48f:.26f,kill?1.2f:precision?1.85f:1.15f);
    }

    static void marker(GuiGraphics g,Player p,int x,int y) {
        int ticks=hit-p.tickCount;
        if (ticks<=0 || ticks>10) return;
        int color=(ink&0xFFFFFF)|Math.min(255,ticks*85)<<24;
        for (int i=4;i<8;i++) for (int dx=-1;dx<=1;dx+=2) for (int dy=-1;dy<=1;dy+=2) {
            int a=x+dx*i,b=y+dy*i;
            g.fill(a-1,b-1,a+2,b+2,0x55020A10);
            g.fill(a,b,a+1,b+1,color);
        }
    }

    static void reticle(Minecraft mc,GuiGraphics g,int x,int y,BlasterItem gun,int heat,float charge) {
        var p=mc.player;
        float angle=handling.cone(p,p.getMainHandItem(),gun.profile,BlasterItem.isDualWielding(p));
        int gap=Mth.clamp(Math.round(3+angle*3.3f),3,21);
        int tint=heat>78?RED:charge>=1?0xFF9AFFA1:angle<.35f?CYAN:0xFFE8F5FD;
        g.fill(x-1,y-1,x+2,y+2,0xB6091621);
        g.fill(x,y,x+1,y+1,tint);
        for (int s=-1;s<=1;s+=2) {
            int a=x+s*gap,b=y+s*gap;
            if (s<0) { a-=4; b-=2; }
            g.fill(a-1,y-1,a+6,y+2,0x92081722);
            g.fill(a,y,a+5,y+1,tint);
            g.fill(x-1,b-1,x+2,b+4,0x92081722);
            g.fill(x,b,x+1,b+3,tint);
        }
        marker(g,p,x,y);
    }

    static void cooling(Minecraft mc,GuiGraphics g,int x,int y,int heat) {
        var p=mc.player;
        var active=BlasterItem.venting(p);
        if (active.isEmpty()) {
            if (heat>0) CombatHud.meter(g,x,y,heat,heat>=80?RED:heat>=55?AMBER:CYAN);
            return;
        }
        int duration=BlasterItem.ventLength(active);
        int start=BlasterItem.windowStart(active);
        float age=BlasterItem.ventAge(active,p.level())+mc.getFrameTime();
        int pos=x-36+Math.round(72*age/duration);
        boolean missed=BlasterItem.tried(active) || age>=start+BlasterItem.WINDOW;
        g.fill(x-38,y-3,x+39,y+5,0xE208131F);
        g.fill(x-36,y,x+37,y+2,0xFF6B4240);
        if (!missed) g.fill(x-36+72*start/duration,y-1,x-36+72*(start+BlasterItem.WINDOW)/duration,y+3,CYAN);
        g.fill(pos-1,y-3,pos+1,y+5,0xFFFFFFFF);
        var prompt=missed?Component.translatable("hud.pinnacleofpower.vent"):
                Component.translatable("hud.pinnacleofpower.quick_vent",WeaponMotion.MODE.getTranslatedKeyMessage());
        g.drawCenteredString(mc.font,prompt,x,y+6,missed?RED:CYAN);
    }
}

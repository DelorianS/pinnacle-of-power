package com.pinnacle.pop.client;

import com.pinnacle.pop.fleet.FleetCommand;
import com.pinnacle.pop.fleet.FleetFrame;
import com.pinnacle.pop.net.FleetPacket.View;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;

import static com.pinnacle.pop.fleet.FleetFrame.*;

/** Delayed, local hull conduction. Each viewer hears the same contacts on the same side of the deck. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class BridgeFeedback {
    private record Strike(float at,float side,boolean shield) {}
    private static final ArrayList<Strike> pending=new ArrayList<>();
    private static float lastHit=-100,lastSalvo=-100,lastBlast=-100,lastDrive=-100;
    private static float direction,force;
    private static boolean shielded;
    private static int lastCharge;

    static void reset() {
        pending.clear();
        lastHit=lastSalvo=lastBlast=lastDrive=-100;
        lastCharge=0;
        force=0;
    }

    static void receive(View view,float now) {
        FleetFrame f=view.frame();
        var ship=f.find(0);
        var port=ship.local(1,0,0).subtract(ship.pos());
        for(var flash:f.flashes()) {
            if(flash.kind()==IMPACT && pending.size()<16) {
                float side=(float)flash.to().subtract(ship.pos()).dot(port);
                float travel=Mth.clamp((float)flash.from().distanceTo(flash.to())/120,3,11);
                pending.add(new Strike(now+travel+1,side>=0?1:-1,f.shield()>0));
            } else if(view.mode()==View.WINDOW) {
                if((flash.kind()==GUN || flash.kind()==BLUE) && now-lastSalvo>=9) {
                    lastSalvo=now;
                    sound(Arsenal.SALVO.get(),.32f,.74f,(float)Math.signum(flash.from().subtract(ship.pos()).dot(port)));
                } else if(flash.kind()==SHATTER && now-lastBlast>=14) {
                    lastBlast=now;
                    sound(Arsenal.COLLAPSE.get(),.54f,.81f,0);
                }
            }
        }
        if(view.charge()>0 && lastCharge==0) sound(Arsenal.ENGINE.get(),.53f,.63f,0);
        if(view.charge()>0 && view.charge()<=34 && lastCharge>34)
            sound(SoundEvents.BEACON_ACTIVATE,.75f,.54f,0);
        if(view.charge()==0 && lastCharge>0 && lastCharge<=4) {
            sound(Arsenal.COLLAPSE.get(),.42f,.56f,0);
            lastHit=now;
            direction=0;
            force=.48f;
            shielded=true;
        }
        lastCharge=view.charge();
        if(view.mode()==View.WINDOW && Math.abs(ship.speed())>.5 && now-lastDrive>=36) {
            sound(Arsenal.ENGINE.get(),.21f,.69f+Math.abs(ship.speed())*.05f,0);
            lastDrive=now;
        }
    }

    private static void sound(SoundEvent sound,float gain,float pitch,float side) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        var p=mc.player.position();
        mc.level.playLocalSound(p.x+3*side,p.y+1.6,p.z+1.8,sound,SoundSource.PLAYERS,gain,pitch,false);
    }

    private static boolean aboard(Minecraft mc) {
        return mc.player!=null && mc.level!=null && mc.level.dimension().location().equals(FleetCommand.DECK);
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || pending.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(!aboard(mc)) {reset();return;}
        float now=mc.player.tickCount;
        for(int i=pending.size()-1;i>=0;i--) {
            var hit=pending.get(i);
            if(hit.at>now) continue;
            pending.remove(i);
            if(now-hit.at>6 || now-lastHit<4) continue;
            direction=hit.side;
            lastHit=now;
            shielded=hit.shield;
            force=shielded?.67f:1;
            sound(shielded?Arsenal.SHIELD.get():Arsenal.BURST.get(),.65f,.72f,direction);
            sound(SoundEvents.GENERIC_EXPLODE,.38f*force,.52f,direction);
            sound(SoundEvents.IRON_TRAPDOOR_CLOSE,.45f,.69f,-direction);
        }
    }

    private static float impulse() {
        float age=FleetScreen.clock()-lastHit;
        if(age<0 || age>11) return 0;
        float fade=1-age/11;
        return fade*fade*force*Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
    }

    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e) {
        if(!aboard(Minecraft.getInstance()) || FleetScreen.coversDeck()) return;
        float f=impulse();
        if(f<=0) return;
        float t=FleetScreen.clock()-lastHit;
        e.setRoll(e.getRoll()+direction*f*1.7f*Mth.cos(1.55f*t));
        e.setPitch(e.getPitch()+f*.86f*Mth.sin(1.87f*t));
        e.setYaw(e.getYaw()+f*direction*.46f*Mth.sin(t*2.1f));
    }

    static void edges(GuiGraphics g,int w,int h) {
        float f=impulse();
        if(f<=0) return;
        int tint=shielded?0x60dfff:0xff6a34;
        int hot=((int)(64*f)<<24)|tint;
        g.fillGradient(0,0,w,h/5,hot,tint);
        g.fillGradient(0,h*4/5,w,h,tint,hot);
        if(direction!=0) {
            int x=direction>0?0:w-3;
            g.fill(x,h/4,x+3,h*3/4,((int)(210*f)<<24)|tint);
        }
    }
}

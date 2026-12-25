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
    private record Strike(float at,float side,int kind) {}
    private static final ArrayList<Strike> pending=new ArrayList<>();
    private static float lastHit=-100,lastSalvo=-100,lastBlast=-100,lastBreakup=-100,lastDrive=-100;
    private static float direction,force;
    private static boolean shielded;
    private static int lastCharge,lastWindup,lastFrame=-1;

    static void reset() {
        pending.clear();
        lastHit=lastSalvo=lastBlast=lastBreakup=lastDrive=-100;
        lastCharge=lastWindup=0;
        lastFrame=-1;
        force=0;
    }

    static void receive(View view,float now) {
        FleetFrame f=view.frame();
        var ship=f.find(0);
        var port=ship.local(1,0,0).subtract(ship.pos());
        // Closing a station freezes the battle clock. Drop contacts that are no longer on screen.
        if(view.mode()==View.OPEN || f.time()<=lastFrame || f.time()-lastFrame>10) pending.clear();
        lastFrame=f.time();
        int windup=f.ordnance().windup();
        if(windup>lastWindup && windup>=SIEGE_TICKS-2) sound(Arsenal.CHARGE.get(),.55f,.86f,0);
        lastWindup=windup;
        for(var flash:f.flashes()) switch(flash.kind()) {
            case IMPACT,HULL_HIT,BLAST,SHATTER -> {
                boolean breakup=flash.kind()==SHATTER;
                if(pending.size()>=(breakup?24:16)) continue;
                float side=(float)flash.to().subtract(ship.pos()).dot(port);
                // Frames interpolate one tick behind the flash. The core erupts after the first ruptures.
                pending.add(new Strike(now+1+flash.travel()+(breakup?5:0),Math.signum(side),flash.kind()));
            }
            case TORPEDO_LAUNCH -> sound(Arsenal.JETPACK_MISSILE.get(),.49f,.98f,0);
            case TORPEDO_HIT -> sound(Arsenal.JETPACK_EXPLODE.get(),.45f,.89f,
                    (float)Math.signum(flash.to().subtract(ship.pos()).dot(port)));
            case SIEGE_BEAM -> sound(Arsenal.LANCE.get(),.63f,.65f,
                    (float)Math.signum(flash.from().subtract(ship.pos()).dot(port)));
            case GUN,BLUE -> {
                if(view.mode()==View.WINDOW && now-lastSalvo>=9) {
                    lastSalvo=now;
                    sound(Arsenal.SALVO.get(),.32f,.74f,(float)Math.signum(flash.from().subtract(ship.pos()).dot(port)));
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
            if(now-hit.at>6) continue;
            if(hit.kind==SHATTER) {
                if(now-lastBreakup<14) continue;
                lastBreakup=now;
                sound(Arsenal.COLLAPSE.get(),.72f,.91f,hit.side);
                continue;
            }
            if(hit.kind==BLAST) {
                if(now-lastBlast<5 || now-lastBreakup<8) continue;
                lastBlast=now;
                sound(Arsenal.BURST.get(),.32f,.73f,hit.side);
                continue;
            }
            if(now-lastHit<4) continue;
            direction=hit.side;
            lastHit=now;
            shielded=hit.kind==IMPACT;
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

package com.pinnacle.pop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static com.pinnacle.pop.fleet.FleetFrame.*;
import static org.lwjgl.glfw.GLFW.*;

/** Set POP_BATTLE_PREVIEW=1 with -PinstinctTests -PlandingPreview runClient.
 * LandingPreview supplies the disposable world and boards both stations. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class FleetPreview {
    private static int start=-1, target=-1, destroyed=-1, launch=-1, last=-20;
    private static boolean braced,switched;
    private static String camera="bridge", pending;

    public static boolean fly(FleetScreen station,boolean kite) {
        var frame=DeckView.scene().frame;
        if(frame==null || kite!=(frame.seat()!=0)) return false;
        int now=frame.time();
        if(start<0) {
            start=now;
            station.keyPressed(GLFW_KEY_F,0,0);
            station.mouseClicked(-100,-100,0); // Hold fire without picking a different contact.
        }
        if(frame.phase()!=ACTIVE) return false;
        if(kite) {
            if(launch<0) {
                launch=now;
                camera="kite";
                station.mouseClicked(-100,-100,0);
                station.keyPressed(GLFW_KEY_R,0,0);
            }
            int flight=now-launch;
            if(flight>=40 && camera.equals("kite")) view(station,"cockpit");
            if(flight>=116 && camera.equals("cockpit")) view(station,"overview");
            if(flight>=142) return true;
            capture(now,flight>=60 && flight<=110?3:8);
        } else {
            if(target<0) target=frame.target();
            var cruiser=frame.find(target);
            if(cruiser==null && destroyed<0) {
                destroyed=now;
                org.slf4j.LoggerFactory.getLogger("FleetPreview").info("Cruiser {} down at tick {}",target,now);
            }
            int t=now-start;
            if(t>=30 && camera.equals("bridge")) view(station,"chase");
            if(!braced && t>=85) {
                station.keyPressed(GLFW_KEY_B,0,0);
                braced=true;
            }
            // Switch to the charging ship after the second volley launches.
            // The torpedoes should still destroy the opening target.
            if(!switched && t>=104 && frame.ordnance().flight()>0 && frame.ordnance().windup()>0) {
                station.mouseClicked(station.width/2d,30,0);
                switched=true;
            }
            if(destroyed>=0 && now-destroyed>=64 && camera.equals("chase")) view(station,"tactical");
            if(destroyed>=0 && now-destroyed>=86) return true;
            // Follow received battle ticks, even if terrain loading slows the server.
            boolean volley=t>=LOCK_TICKS-6 && t<=LOCK_TICKS+FLIGHT_TICKS+10;
            boolean beam=t>=SIEGE_TICKS-10 && t<=SIEGE_TICKS+16;
            boolean kill=cruiser==null ? now-destroyed<64 : cruiser.health()<=230;
            capture(now,volley || beam || kill?2:10);
        }
        return false;
    }

    private static void view(FleetScreen station,String name) {
        station.keyPressed(GLFW_KEY_C,0,0);
        camera=name;
    }
    private static void capture(int tick,int gap) {
        if(tick-last<gap) return;
        last=tick;
        pending=String.format("battle-%04d-%s.png",tick,camera);
    }
    @SubscribeEvent public static void render(TickEvent.RenderTickEvent event) {
        if(pending==null || event.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory,pending,mc.getMainRenderTarget(),c->{});
        pending=null;
    }
}

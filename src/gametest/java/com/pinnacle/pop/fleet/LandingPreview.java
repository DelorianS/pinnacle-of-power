package com.pinnacle.pop.fleet;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.client.BridgeControls;
import com.pinnacle.pop.client.FleetPreview;
import com.pinnacle.pop.client.FleetScreen;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.Consumer;

/** Opt-in integrated client smoke test. Only runs in a fresh disposable world. */
@Mod.EventBusSubscriber(modid="pinnacleofpower", value=Dist.CLIENT)
public final class LandingPreview {
    private static final boolean ENABLED=Boolean.getBoolean("pop.landingPreview");
    private static final boolean BATTLE="1".equals(System.getenv("POP_BATTLE_PREVIEW"));
    private static boolean started,ashore;
    private static int loadingScreens;
    private static volatile boolean ready;
    private static int age,time,stage;

    private static void note(Object value) {
        org.slf4j.LoggerFactory.getLogger("LandingPreview").info("FLIGHT {}:{} {}",stage,time,value);
    }
    @SubscribeEvent public static void screen(ScreenEvent.Opening e) {
        if(started) note("screen "+e.getNewScreen());
        if(stage==2 && (e.getNewScreen() instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen
                || e.getNewScreen() instanceof net.minecraft.client.gui.screens.ProgressScreen)) loadingScreens++;
    }
    private static void server(Consumer<ServerPlayer> fn) {
        var server=Minecraft.getInstance().getSingleplayerServer();
        server.execute(()->fn.accept(server.getPlayerList().getPlayers().get(0)));
    }
    private static void shot(String name) {
        var mc=Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory,"flight-"+name+".png",mc.getMainRenderTarget(),c->{});
    }
    private static void press(int x,int y) {
        var screen=Minecraft.getInstance().screen;
        if(screen instanceof BridgeControls) screen.mouseClicked(screen.width/2d+x,screen.height/2d+y,0);
        else note("Missing panel "+screen);
    }
    private static void next() { time=0; stage++; }

    private static void battle(Minecraft mc) {
        mc.setWindowActive(true);
        if(stage==1 && time==2) mc.player.connection.sendCommand("venator helm");
        if(stage==2 && time==12) server(q->{
            var at=FlightDeck.BAYS.get(0).offset(0,96,0);
            var level=q.serverLevel();
            q.teleportTo(level,at.getX()+.5,at.getY(),at.getZ()-6,0,0);
            var fighter=level.getEntitiesOfClass(DockedFighter.class,new net.minecraft.world.phys.AABB(at),DockedFighter::parked);
            if(!fighter.isEmpty()) FleetCommand.launch(q,fighter.get(0));
            else note("Missing fighter on first pad");
        });
        if(mc.screen instanceof FleetScreen station && FleetPreview.fly(station,stage==2)) {
            station.onClose();
            if(stage==2) { note("Battle complete"); mc.stop(); }
            else next();
        }
    }

    @SubscribeEvent public static void update(TickEvent.ClientTickEvent e) {
        if(!ENABLED || e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if(++age>3500) { note("Timeout"); mc.stop(); return; }
        if(!started && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            started=true;
            mc.options.pauseOnLostFocus=false;
            if(BATTLE) mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.createWorldOpenFlows().createFreshLevel("Flight"+System.currentTimeMillis(),
                    new LevelSettings("Flight",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(10L,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET)
                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        var p=mc.player;
        if(!started || p==null || mc.level==null || mc.getSingleplayerServer()==null) return;
        if(BATTLE && mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen) mc.setScreen(null);
        var world=mc.level.dimension().location();
        boolean deck=world.equals(FleetCommand.DECK);
        if(++time%40==0 || stage==2 && time%5==0)
            note(world+" "+p.position()+" "+p.getYRot()+" "+p.getXRot()+" "+mc.screen);
        if(BATTLE && stage>0) { battle(mc); return; }
        switch(stage) {
            case 0 -> {
                if(time==36) server(q->{
                    if(!BATTLE) {
                        var port=Starport.get(Galaxy.level(q.server,Coruscant.CITY));
                        port.level.setDayTime(5500);
                        port.request();
                    }
                    FleetCrewTests.commission(q);
                    note("board "+FleetCommand.board(q));
                });
                if(!BATTLE && deck && time%15==0) server(q->ready=Starport.get(Galaxy.level(q.server,Coruscant.CITY)).ready());
                if(deck && (BATTLE || ready) && mc.screen==null) next();
            }
            case 1 -> {
                if(time==2) p.connection.sendCommand("venator helm");
                if(time==9 && mc.screen instanceof FleetScreen helm) helm.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_V,0,0);
                if(time==15) shot("controls");
                if(time==16) press(-50,2);
                if(time==22) {shot("crew");press(0,26);}
                if(time==28) press(0,-22);
                if(time==15 || time%30==0) shot("bridge"+time);
                if(time==330) {
                    server(q->q.teleportTo(q.serverLevel(),-5.5,110,-5.5,180,16));
                    next();
                }
            }
            case 2 -> {
                if(world.equals(Coruscant.CITY)) ashore=true;
                if(time==25 || time>=39 && time<60 || time==95 || time>=152 && time<165) shot("hatch"+time);
                if(time==30) mc.options.keyUp.setDown(true);
                if(time==85) mc.options.keyUp.setDown(false);
                if(time==105) {p.setYRot(90); p.setXRot(-30);}
                if(time==122) {shot("stairs");mc.options.keyUp.setDown(true);}
                if(time>=125 && deck || time>230) {
                    mc.options.keyUp.setDown(false);
                    note("ashore "+ashore+" reboard "+deck+" loading screens "+loadingScreens);
                    next();
                }
            }
            case 3 -> {
                if(time==20) {
                    shot("return");
                    server(q->q.teleportTo(q.serverLevel(),.5,110,4.5,0,45));
                }
                if(time==32) {
                    var helm=FlightDeck.HELM.offset(0,96,0);
                    mc.gameMode.useItemOn(p,net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.phys.BlockHitResult(helm.getCenter(),net.minecraft.core.Direction.UP,helm,false));
                }
                if(time==44) {
                    shot("docked");
                    press(0,-22);
                }
                if(time<14) shot("boarding"+time);
                if(time==160) shot("takeoff");
                if(time==340) {
                    server(q->{
                        note("second approach "+FleetCommand.land(q));
                        var port=Starport.get(Galaxy.level(q.server,Coruscant.CITY));
                        var at=port.origin;
                        q.teleportTo(port.level,at.getX()+105,at.getY()+20,at.getZ()-49,62,-15);
                        q.getAbilities().flying=true;
                        q.onUpdateAbilities();
                    });
                    next();
                }
            }
            case 4 -> {
                mc.options.hideGui=true;
                p.setYRot(62);
                p.setXRot(Math.min(5,-15+Math.max(0,time-80)*.24f));
                if(time%10==0) {
                    shot("ground"+time);
                }
                if(time==312) {note("Done");mc.stop();}
            }
        }
    }
}

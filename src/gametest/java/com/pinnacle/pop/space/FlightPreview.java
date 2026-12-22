package com.pinnacle.pop.space;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Integrated server test. Only takes control in its own fresh survey world. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class FlightPreview {
    private static final boolean ENABLED="1".equals(System.getenv("POP_FLIGHT_TEST"));
    private static final String WORLD="Approach "+System.currentTimeMillis();
    private static int stage, age, wait, screens;
    private static long start;
    @SubscribeEvent public static void screen(ScreenEvent.Opening e) {
        if (stage>=2 && stage<=6 && (e.getNewScreen() instanceof ReceivingLevelScreen || e.getNewScreen() instanceof ProgressScreen)) {
            screens++;
            System.out.println("APPROACH visible "+e.getNewScreen());
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (!ENABLED || e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if (stage==0) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay()!=null) return;
            stage++;
            start=Util.getMillis();
            mc.options.pauseOnLostFocus=false;
            mc.options.renderDistance().set(9);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings(WORLD,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (++age>1700) {System.out.println("APPROACH timeout "+stage); mc.stop(); return;}
        var server=mc.getSingleplayerServer();
        var p=mc.player;
        if(server==null || p==null || mc.level==null || !WORLD.equals(server.getWorldData().getLevelName())) return;
        var id=p.getUUID();
        // The family conversation can arrive before the test pilot has boarded.
        if(mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen
                || mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if(stage==1 && mc.screen==null) {
            if(wait++==0) System.out.println("APPROACH creation ms "+(Util.getMillis()-start)+" in "+mc.level.dimension());
            if(wait<85) return;
            stage++; wait=0;
            server.execute(()->{
                var pilot=server.getPlayerList().getPlayer(id);
                var ship=ModEntities.STARSHIP.get().create(pilot.serverLevel());
                ship.moveTo(pilot.getX(),156,pilot.getZ(),0,0);
                pilot.serverLevel().addFreshEntity(ship);
                pilot.startRiding(ship,true);
                System.out.println("APPROACH plot "+ship.plot(pilot,Coruscant.CITY));
            });
            return;
        }
        var expected=switch(stage) {
            case 2,4 -> Coruscant.CITY;
            case 3 -> Coruscant.ORBIT;
            case 5 -> Bespin.WORLD;
            case 6 -> Galaxy.HOME;
            default -> null;
        };
        if(!mc.level.dimension().location().equals(expected)) return;
        if(++wait==1) start=Util.getMillis();
        if(wait==2 || wait==8 || wait==15 || wait==25 || wait==70)
            Screenshot.grab(mc.gameDirectory,"flight-"+stage+"-"+wait+".png",mc.getMainRenderTarget(),c->{});
        if(wait==70) System.out.println("APPROACH stage "+stage+" mounted "+(p.getVehicle() instanceof Starship)
                +" time "+(Util.getMillis()-start)+" screen "+mc.screen+" at "+p.position());
        if(wait<110 || !(p.getVehicle() instanceof Starship) || mc.screen!=null) return;
        if(stage==6) {
            System.out.println("APPROACH completed with "+screens+" loading screens");
            mc.stop(); stage++; return;
        }
        if(stage>=4) {
            var next=stage==4 ? Bespin.WORLD : Galaxy.HOME;
            stage++; wait=0;
            server.execute(()->{
                var pilot=server.getPlayerList().getPlayer(id);
                var error=((Starship)pilot.getVehicle()).plot(pilot,next);
                if(error!=null) System.out.println("APPROACH jump refused "+error);
            });
            return;
        }
        var dest=stage==2 ? Coruscant.ORBIT : Coruscant.CITY;
        stage++; wait=0;
        server.execute(()->{
            var pilot=server.getPlayerList().getPlayer(id);
            var ship=(Starship)pilot.getVehicle();
            var level=Galaxy.level(server,dest);
            long begin=Util.getMillis();
            ship.travel(level);
            System.out.println("APPROACH transfer "+dest+" ms "+(Util.getMillis()-begin));
        });
    }
}

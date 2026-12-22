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
    private static final boolean ORBITS="1".equals(System.getenv("POP_ORBIT_TEST"));
    private static final boolean ENABLED=ORBITS || "1".equals(System.getenv("POP_FLIGHT_TEST"));
    private static final String WORLD="Approach "+System.currentTimeMillis();
    private static int stage, age, wait, screens;
    private static long start;
    @SubscribeEvent public static void screen(ScreenEvent.Opening e) {
        if (stage>=2 && stage<=(ORBITS?ROUTE.length*2+1:6) && (e.getNewScreen() instanceof ReceivingLevelScreen || e.getNewScreen() instanceof ProgressScreen)) {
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
        if (++age>(ORBITS?5200:1700)) {System.out.println("APPROACH timeout "+stage); mc.stop(); return;}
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
                if(ORBITS) ship.travel(Galaxy.level(server,ROUTE[0].orbit));
                else System.out.println("APPROACH plot "+ship.plot(pilot,Coruscant.CITY));
            });
            return;
        }
        if(ORBITS) {
            flight(mc);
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

    private static final OrbitalTerrain[] ROUTE={OrbitalTerrain.CITY,OrbitalTerrain.DESERT,OrbitalTerrain.LAKES,
            OrbitalTerrain.ICE,OrbitalTerrain.CLOUDS,OrbitalTerrain.HIGHLANDS,OrbitalTerrain.MINES,
            OrbitalTerrain.SEA,OrbitalTerrain.DUNES};
    private static int band;

    private static void flight(Minecraft mc) {
        if(stage>ROUTE.length*2+1) return;
        var planet=ROUTE[(stage-2)/2];
        boolean orbit=stage%2==0;
        var p=mc.player;
        var here=mc.level.dimension().location();
        if(orbit && here.equals(planet.world)) {
            stage++; wait=0; band=0;
            orbit=false;
        }
        if(!here.equals(orbit?planet.orbit:planet.world) || !(p.getVehicle() instanceof Starship ship)) return;
        wait++;
        mc.options.hideGui=true;
        if(orbit) {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            p.setYRot(180);
            p.setXRot((float)Math.min(87,32+(ship.getY()-48)*.54));
            if(wait>70) ship.setDeltaMovement(0,-1.4,0);
            int[] levels={161,143,125,105,86,70,58,51};
            if(wait>=65 && band<levels.length && ship.getY()<=levels[band]) {
                photo(mc,planet+"-orbit-"+band++,ship);
            }
            return;
        }
        if(wait==3 || wait==10 || wait==24 || wait==62 || wait==104 || wait==154 || wait==205)
            photo(mc,planet+"-surface-"+wait,ship);
        boolean port=planet==OrbitalTerrain.CITY || planet==OrbitalTerrain.LAKES || planet==OrbitalTerrain.DUNES;
        if(wait>35 && !port && !ship.onGround() && ship.getY()>65) {
            // Kamino's orbital entry is over water, 64 blocks south of the marked landing circle.
            double north=planet==OrbitalTerrain.SEA ? Math.max(-.9,Math.min(.9,(.5-ship.getZ())*.12)) : 0;
            ship.setDeltaMovement(0,-1.5,north);
        }
        if(wait==78) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if(wait<128 || wait<500 && !ship.onGround() && !ship.verticalCollisionBelow) return;
        photo(mc,planet+"-landing",ship);
        if(stage==ROUTE.length*2+1) {
            System.out.println("APPROACH completed with "+screens+" loading screens");
            mc.stop(); stage++; return;
        }
        var server=mc.getSingleplayerServer();
        var id=p.getUUID();
        var next=ROUTE[(stage-1)/2];
        stage++; wait=0; band=0;
        server.execute(()->{
            var pilot=server.getPlayerList().getPlayer(id);
            ((Starship)pilot.getVehicle()).travel(Galaxy.level(server,next.orbit));
        });
    }

    private static void photo(Minecraft mc,String name,Starship ship) {
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),c->{});
        System.out.println("APPROACH "+name+" "+ship.position()+" pitch "+mc.player.getXRot()+" screen "+mc.screen);
    }
}

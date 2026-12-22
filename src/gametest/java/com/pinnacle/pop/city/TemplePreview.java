package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Set POP_TEMPLE_PREVIEW=1 or POP_TEMPLE_PREVIEW=details with -PinstinctTests runClient. Only visits a fresh disposable world. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class TemplePreview {
    private record View(String name,double x,double y,double z,float yaw,float pitch) {}
    private static final String MODE=System.getenv("POP_TEMPLE_PREVIEW");
    private static final boolean DETAILS="details".equals(MODE);
    private static final View[] VIEWS=DETAILS ? new View[]{
            new View("portrait",-29,85,-1,99,7),
            new View("tree",-14,88,-21,102,-5),
            new View("reading",13,89,-19,-94,6),
            new View("aisle",-25,85,-4,-70,-16),
            new View("threshold",-70,85,0,-90,-10),
            new View("skyline",-161,184,-58,-70,4),
            new View("crown",-119,216,-49,-68,8),
            new View("precinct",-151,238,51,-109,17)
    } : new View[]{
            new View("nave",-39,85,1,-90,-9),
            new View("crystal",-14,85,5,-110,-32),
            new View("archive",14,85,-23,-90,-13),
            new View("stacks",24,85,-15,180,-14),
            new View("council",14,85,23,-90,-8),
            new View("training",-16,85,19,49,-3),
            new View("garden",-15,85,-15,135,-21),
            new View("sanctuary",-8,92,-14,-24,-3),
            new View("gate",-83,91,3,-96,-21),
            new View("temple",-142,182,63,-114,5),
            new View("towers",-101,230,37,-110,12)
    };
    private static final String WORLD="Temple survey "+System.currentTimeMillis();
    private static int elapsed, index, wait;

    @SubscribeEvent public static void tour(TickEvent.ClientTickEvent e) {
        if (!("1".equals(MODE) || DETAILS) || e.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        if (elapsed==0) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay()!=null) return;
            elapsed++;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.getWindow().setWindowed(1280,720);
            mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings(WORLD,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,
                            new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        mc.options.pauseOnLostFocus=false;
        if (++elapsed>5000) { mc.stop(); return; }
        var server=mc.getSingleplayerServer();
        if (server==null || mc.player==null || mc.level==null || mc.screen!=null
                || !WORLD.equals(server.getWorldData().getLevelName())) return;
        mc.options.hideGui=true;
        if (index==VIEWS.length) {
            if (++wait>30) mc.stop();
            return;
        }
        var view=VIEWS[index];
        if (wait==0) {
            if (index==8 || DETAILS && index==5) {
                mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
                mc.options.renderDistance().set(16);
            }
            mc.options.fov().set(DETAILS && index==0 ? 42 : index==9 ? 101 : index==10 ? 95 :
                    DETAILS && index>=5 ? (index==6 ? 76 : 88) : 78);
            wait++;
            var id=mc.player.getUUID();
            server.execute(() -> {
                var visitor=server.getPlayerList().getPlayer(id);
                var city=Galaxy.level(server,Coruscant.CITY);
                if (visitor==null || city==null) return;
                city.setDayTime(view.y>150 ? 10500 : 2500);
                visitor.teleportTo(city,192.5+view.x,view.y,view.z+.5,view.yaw,view.pitch);
                visitor.getAbilities().flying=true;
                visitor.onUpdateAbilities();
                visitor.resetFallDistance();
            });
        } else if (Coruscant.CITY.equals(mc.level.dimension().location())
                && mc.player.distanceToSqr(192.5+view.x,view.y,view.z+.5)<2) {
            wait++;
            if (index==0 && (wait==105 || wait==145 || wait==170))
                Screenshot.grab(mc.gameDirectory,(DETAILS ? "portrait-" : "walk-")+wait+".png",mc.getMainRenderTarget(),c -> {});
            if (wait>=(index>=9 || DETAILS && index==5 ? 420 : index==0 || index==8 || DETAILS && index>=6 ? 210 : 75)) {
                Screenshot.grab(mc.gameDirectory,view.name+".png",mc.getMainRenderTarget(),c -> {});
                System.out.println("Temple survey: "+view.name+" at "+mc.player.position());
                wait=0;
                index++;
            }
        }
    }

    private TemplePreview() {}
}

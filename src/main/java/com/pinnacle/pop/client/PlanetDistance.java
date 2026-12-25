package com.pinnacle.pop.client;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.planet.PlanetProfile;
import com.seibel.distanthorizons.api.DhApi;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.LoggerFactory;

/** Raise only the LOD radius. Vanilla render distance and the DH settings file stay untouched. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class PlanetDistance {
    private static boolean enabled=ModList.get().isLoaded("distanthorizons");
    private static int last;
    private static ResourceLocation world;
    private static int surfaceRadius;
    private static boolean planetary;

    static boolean planet(ResourceLocation id) {
        if (PlanetProfile.find(id)!=null) return true;
        String path=id.getPath();
        return path.endsWith("_orbit") && PlanetProfile.find(id.withPath(path.substring(0,path.length()-6)))!=null;
    }

    // Stable per dimension: changing radius during a flight rebuilds the DH quadtree.
    static int surfaceRadius(ResourceLocation id) {
        var profile = PlanetProfile.find(id);
        if (profile == null || !id.getNamespace().equals("pinnacleofpower")) return 0;
        return switch (profile) {
            case CORUSCANT -> 64; // dense multi-storey geometry
            case BESPIN -> 80;    // includes the opposite docks from the edge of Cloud City
            case KAMINO -> 48;
            case TYTHON, MUSTAFAR -> 0; // compact story sites
            default -> 96;
        };
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!enabled || event.phase!=TickEvent.Phase.END) return;
        var level=Minecraft.getInstance().level;
        var here=level==null ? null : level.dimension().location();
        if (!java.util.Objects.equals(here,world)) {
            world=here;
            planetary=world!=null && planet(world);
            surfaceRadius=planetary ? surfaceRadius(world) : 0;
        }
        int request=planetary ? Config.PLANET_DISTANCE.get() : 0;
        update(request>0 && Config.ADAPTIVE_PLANET_LODS.get() ? Math.min(request,surfaceRadius) : request);
    }

    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event) { macTerrain(true); }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        update(0);
        macTerrain(false);
        world=null;
        planetary=false;
    }

    // In 3.4.1 the Mac backend disables non-terrain objects during the first draw, then
    // tries to bind their missing shader. Skip that pass before it disables all LODs.
    private static void macTerrain(boolean entering) {
        if (!Minecraft.ON_OSX || !ModList.get().isLoaded("distanthorizons")) return;
        try {
            Api.macTerrain(entering);
        } catch (LinkageError | RuntimeException ex) {
            LoggerFactory.getLogger("pinnacleofpower").warn("Could not prepare Distant Horizons on Mac",ex);
        }
    }

    private static void update(int radius) {
        if (!enabled || radius==last) return;
        try {
            if (Api.apply(radius)) last=radius;
        } catch (LinkageError | RuntimeException ex) {
            enabled=false;
            LoggerFactory.getLogger("pinnacleofpower").warn("Could not adjust Distant Horizons distance",ex);
        }
    }

    // Isolate optional symbols so Forge can register the subscriber without DH installed.
    private static final class Api {
        static Integer owned;
        static boolean skipObjects;

        static void macTerrain(boolean entering) {
            if (!"3.4.1".equals(DhApi.getModVersion()) || DhApi.Delayed.configs==null) return;
            var objects=DhApi.Delayed.configs.graphics().genericRendering().renderingEnabled();
            if (entering) {
                if (objects.getApiValue()==null && objects.getValue())
                    skipObjects=objects.setValue(false,"Pinnacle of Power (macOS)");
            } else if (skipObjects) {
                if (Boolean.FALSE.equals(objects.getApiValue())) objects.clearValue();
                skipObjects=false;
            }
        }

        static boolean apply(int radius) {
            if (DhApi.getApiMajorVersion()!=7) return true;
            if (DhApi.Delayed.configs==null) return false;
            var distance=DhApi.Delayed.configs.graphics().chunkRenderDistance();
            Integer override=distance.getApiValue();
            if (override!=null && !override.equals(owned)) {
                owned=null;
                return true;
            }
            if (override==null) owned=null;
            int goal=Math.min(radius,distance.getMaxValue());
            // Replace our override directly between planets. Clearing first briefly resets the
            // radius and can make DH rebuild its tree twice during one transition.
            if (goal<=distance.getTrueValue() || !distance.getCanBeOverrodeByApi()) {
                if (owned!=null && distance.clearValue()) owned=null;
            } else if (!Integer.valueOf(goal).equals(owned) && distance.setValue(goal,"Pinnacle of Power")) {
                owned=goal;
                LoggerFactory.getLogger("pinnacleofpower").debug("Planetary LOD radius on {} set to {} chunks",world,distance.getValue());
            }
            return true;
        }
    }
}

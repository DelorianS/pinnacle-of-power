package com.pinnacle.pop.planet;

import com.google.gson.JsonParser;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public final class WildSkyTests {
    private static final String ROOT="/assets/pinnacleofpower/";

    @GameTest(template="arena",batch="wild_sky")
    public static void clearances(GameTestHelper h) {
        for (double time=0;time<200000;time+=37) {
            for (int herd=0;herd<WildSky.HERDS;herd++) for (int slot=0;slot<WildSky.HERD;slot++) {
                var beast=WildSky.beldon(herd,slot,time);
                // Bell and trailing limbs together reach about 22 blocks at full size.
                h.assertTrue(beast.at().horizontalDistance()-22*beast.scale()>632,"Beldon "+slot+" brushes the piers at "+time);
            }
            for (int slot=0;slot<WildSky.POD;slot++) {
                if (WildSky.podAge(time,slot)<0) continue;
                var p=WildSky.aiwha(time,slot);
                h.assertTrue(p.horizontalDistance()>113+11,"Aiwha "+slot+" clips a tower at "+time);
                h.assertTrue(p.y<WildSky.SEA+50,"Aiwha "+slot+" leaves the storm at "+time);
            }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="wild_sky")
    public static void motion(GameTestHelper h) {
        for (int slot=0;slot<WildSky.POD;slot++) {
            double begin=WildSky.POD_PERIOD*9+260+slot*23;
            h.assertTrue(WildSky.aiwha(begin,slot).y<WildSky.SEA-3 && WildSky.aiwha(begin+WildSky.POD_FLIGHT,slot).y<WildSky.SEA-3,
                    "Aiwhas appear and vanish under water");
            for (double t=begin;t<begin+WildSky.POD_FLIGHT-1;t++)
                h.assertTrue(WildSky.aiwha(t,slot).distanceTo(WildSky.aiwha(t+1,slot))<4,"Aiwha jumps at "+(t-begin));
        }
        for (double s=-60;s<WildSky.ARCH+40;s+=.5) {
            double step=WildSky.arch(s).distanceTo(WildSky.arch(s+.5));
            h.assertTrue(Math.abs(step-.5)<.02,"The spine stretches at "+s+": "+step);
        }
        h.assertTrue(Math.abs(WildSky.arch(0).y)<.5 && Math.abs(WildSky.arch(WildSky.ARCH).y)<.5,"The arch meets the sand at both ends");
        h.assertTrue(WildSky.arch(WildSky.snout(WildSky.BREACH)-WildSky.KRAYT_LENGTH).y<-3,"The tail is buried before the body is hidden");
        h.succeed();
    }

    @GameTest(template="arena",batch="wild_sky")
    public static void timetable(GameTestHelper h) {
        int hunts=0,strikes=0;
        for (int x=-20;x<20;x++) for (int z=-20;z<20;z++) {
            WildSky.Hunt last=null;
            for (long t=0;t<24000;t+=40) {
                var hunt=WildSky.krayt(x,z,t);
                if (hunt==null) { last=null; continue; }
                h.assertTrue(last==null || hunt.equals(last),"A hunt changed course");
                h.assertTrue(WildSky.cell(hunt.x())==x && WildSky.cell(hunt.z())==z,"A hunt left its own dunes");
                if (last==null) hunts++;
                last=hunt;
            }
        }
        double rate=hunts/1600d;
        h.assertTrue(rate>2 && rate<4.2,"Hunts per cell per day: "+rate);
        for (long slot=0;slot<4000;slot++) if (!Double.isNaN(WildSky.impact(slot))) strikes++;
        h.assertTrue(strikes>200 && strikes<1000,"Ring impacts stay an event: "+strikes);
        int quiet=0;
        for (int t=0;t<WildSky.ERUPTION;t++) if (WildSky.eruption(t)==0) quiet++;
        h.assertTrue(quiet>WildSky.ERUPTION/2,"The mountain rests between eruptions");
        h.assertTrue(WildSky.eruption(WildSky.blastStart(77777)+60)>.9f,"Sound and light share one clock");
        h.succeed();
    }

    @GameTest(template="arena",batch="wild_sky")
    public static void resources(GameTestHelper h) throws IOException {
        var sounds=json("sounds.json");
        var lang=json("lang/en_us.json");
        for (var key:List.of("beldon_song","aiwha_call","aiwha_splash","krayt_roar","krayt_burrow","sand_burst","ring_impact","eruption","eruption_rumble")) {
            h.assertTrue(sounds.has(key),"Sound event "+key);
            h.assertTrue(lang.has(sounds.getAsJsonObject(key).get("subtitle").getAsString()),"Subtitle "+key);
            h.assertTrue(WildSkyTests.class.getResource(ROOT+"sounds/wild/"+key+".ogg")!=null,"Recording "+key);
        }
        for (var key:List.of("entity/beldon","entity/beldon_glow","entity/aiwha","entity/krayt","fx/billow","fx/boot_print","fx/paw_print"))
            h.assertTrue(WildSkyTests.class.getResource(ROOT+"textures/"+key+".png")!=null,"Texture "+key);
        h.succeed();
    }

    private static com.google.gson.JsonObject json(String path) throws IOException {
        try (var in=new InputStreamReader(WildSkyTests.class.getResourceAsStream(ROOT+path),StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}

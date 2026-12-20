package com.pinnacle.pop.planet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public final class PlanetProfileTests {
    private static final String ROOT="/assets/pinnacleofpower/";

    @GameTest(template="arena",batch="surface_profiles")
    public static void routes(GameTestHelper h) {
        for (var level:h.getLevel().getServer().getAllLevels()) {
            var id=level.dimension().location();
            if (!id.getNamespace().equals(PinnacleOfPower.MODID)) continue;
            boolean interior=List.of("falcon_deck","venator","eclipse","starlight_vault").contains(id.getPath());
            boolean surface=!interior && !id.getPath().endsWith("_orbit");
            h.assertTrue((PlanetProfile.of(level)!=null)==surface,"Atmosphere for "+id);
        }
        for (var profile:PlanetProfile.values()) {
            h.assertTrue(PlanetProfile.find(profile.id)==profile,"Unambiguous surface "+profile.id);
            h.assertTrue(PlanetProfile.find(profile.id.withSuffix("_orbit"))==null,"No orbit weather "+profile.id);
        }
        h.assertTrue(PlanetProfile.find(ResourceLocation.parse("swplanets:mandalore"))==PlanetProfile.MANDALORE,
                "Expansion and campaign Mandalore share the highlands");
        h.assertTrue(PlanetProfile.find(ResourceLocation.parse("other:mandalore"))==null,"Respect foreign worlds");
        h.assertTrue(PlanetProfile.of(h.getLevel().getServer().overworld())==null,"Keep the overworld unchanged");
        h.succeed();
    }

    @GameTest(template="arena",batch="surface_profiles")
    public static void resources(GameTestHelper h) throws IOException {
        var sounds=json("sounds.json");
        var lang=json("lang/en_us.json");
        for (var profile:PlanetProfile.values()) {
            for (var event:List.of(profile.bed,profile.call)) {
                var id=event.getLocation();
                if (id.getNamespace().equals(PinnacleOfPower.MODID)) sound(h,sounds,lang,id.getPath());
            }
        }
        for (var name:List.of("market","lake_night","trunk_knock","flypast")) sound(h,sounds,lang,name);
        for (var name:List.of("ice_moon","chalk_moon","jade_moon","ember_moon","amber_giant","banded_giant","twin_sun"))
            h.assertTrue(PlanetProfile.class.getResource(ROOT+"textures/environment/"+name+".png")!=null,"Sky sprite "+name);
        h.succeed();
    }

    private static void sound(GameTestHelper h,JsonObject sounds,JsonObject lang,String name) {
        var event=sounds.getAsJsonObject(name);
        h.assertTrue(event!=null && lang.has(event.get("subtitle").getAsString()),"Missing sound or subtitle "+name);
        for (var clip:event.getAsJsonArray("sounds")) {
            var path=clip.isJsonObject()?clip.getAsJsonObject().get("name"):clip;
            var id=ResourceLocation.parse(path.getAsString());
            h.assertTrue(PlanetProfile.class.getResource(ROOT+"sounds/"+id.getPath()+".ogg")!=null,"Missing clip "+id);
        }
    }

    private static JsonObject json(String file) throws IOException {
        try (var in=new InputStreamReader(PlanetProfile.class.getResourceAsStream(ROOT+file),StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}

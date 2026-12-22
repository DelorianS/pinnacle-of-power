package com.pinnacle.pop.client;

import earth.terrarium.adastra.client.dimension.PlanetRenderer;
import earth.terrarium.adastra.client.dimension.SkyRenderable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps Tatooine's suns apart. The planet expansion turns the second sun about the vertical axis, so both discs meet
 * at the zenith. Their backlights are also wide enough to touch, which shader packs turn into one bright blob.
 * Here the second sun trails the first along its path instead, and both backlights are tighter and dimmer.
 */
public final class TwinSuns {
    private record Sky(Vec3 broken, Vec3 apart, float firstGlow, float secondGlow) {}
    private record Result(List<SkyRenderable> source, List<SkyRenderable> sky) {}

    // Trailing angle (z) must exceed the sum of both glow radii: 12.0 degrees on the surface, 23.5 in orbit.
    private static final Map<ResourceLocation,Sky> SKIES = Map.of(
            world("tatooine"), new Sky(new Vec3(0,30,0),new Vec3(0,10,-14),12,9),
            world("tatooine_orbit"), new Sky(new Vec3(50,0,0),new Vec3(0,10,-27),30,12));
    // Dark enough that Complementary's sixth power sun curve leaves a soft edge rather than a second disc.
    private static final int GLOW = 0xFFFFC780;
    private static final Map<ResourceLocation,Result> CACHE = new HashMap<>();

    private static ResourceLocation world(String path) { return ResourceLocation.fromNamespaceAndPath("swplanets",path); }

    public static List<SkyRenderable> part(PlanetRenderer planet, List<SkyRenderable> source) {
        var id = planet.dimension().location();
        var fix = SKIES.get(id);
        if (fix == null) return source;
        var known = CACHE.get(id);
        if (known == null || known.source != source) {
            var sky=apply(fix,source);
            if(id.equals(world("tatooine_orbit"))) {
                // PlanetView supplies the globe. Leave both suns and custom sky objects in place.
                var planetTexture=world("textures/sky/tatooine.png");
                sky=sky.stream().filter(s->!planetTexture.equals(s.texture())).toList();
            }
            CACHE.put(id,known = new Result(source,sky));
        }
        return known.sky;
    }

    private static List<SkyRenderable> apply(Sky fix, List<SkyRenderable> source) {
        // Only the expansion's own layout is changed. A resource pack that moves the suns stays in charge.
        if (source.size() < 2 || !source.get(0).globalRotation().equals(Vec3.ZERO)
                || !source.get(1).globalRotation().equals(fix.broken)) return source;
        var sky = new ArrayList<>(source);
        sky.set(0,sun(source.get(0),Vec3.ZERO,fix.firstGlow));
        sky.set(1,sun(source.get(1),fix.apart,fix.secondGlow));
        return List.copyOf(sky);
    }

    private static SkyRenderable sun(SkyRenderable s, Vec3 rotation, float glow) {
        return new SkyRenderable(s.texture(),s.scale(),rotation,s.localRotation(),s.movementType(),s.blend(),GLOW,glow);
    }

    private TwinSuns() {}
}

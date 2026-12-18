package com.pinnacle.pop.bespin;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

public final class Bespin {
    public static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "bespin");
    public static final ResourceLocation ORBIT = WORLD.withSuffix("_orbit");
    public static final int STREET = 224;
    public static final BlockPos PORT = new BlockPos(0, STREET, 568);
    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, PinnacleOfPower.MODID);

    public static void register(IEventBus bus) {
        GENERATORS.register("bespin", () -> BespinGenerator.CODEC);
        GENERATORS.register(bus);
    }

    public static String district(int x, int y, int z) {
        double r = Math.hypot(x,z);
        if (y < STREET - 10) return "tibanna";
        if (r > 512) return r < 620 && Math.min(Math.abs(x), Math.abs(z)) < 40 ? "port" : "sky";
        if (r >= 488) return "gallery";
        if (r < 57) return "atrium";
        if (y > STREET + 30) return "heights";
        if (Math.abs(x) > Math.abs(z)) return x > 0 ? "archives" : "gardens";
        return z > 0 ? "concourse" : "exchange";
    }

    private Bespin() {}
}

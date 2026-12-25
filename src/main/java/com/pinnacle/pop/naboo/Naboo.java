package com.pinnacle.pop.naboo;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

import java.util.List;

/** Planet Naboo: Theed Royal Palace cliffside, plunging waterfalls, Lake Country and emerald plains. */
public final class Naboo {
    private static final String ID = PinnacleOfPower.MODID;
    public static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath(ID, "naboo");
    public static final ResourceLocation ORBIT = ResourceLocation.fromNamespaceAndPath(ID, "naboo_orbit");
    public static final BlockPos PORT = new BlockPos(0, 124, 96);

    static final int LAKE_Z = 512;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);

    public static boolean inLake(int x, int z) {
        int dz = z - LAKE_Z;
        return Math.abs(x) <= 132 && Math.abs(dz) <= 132 && x*x + dz*dz <= 132*132;
    }

    public static List<BlockPos> lamps() {
        return OtohGunga.LAMPS;
    }

    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);

    public static void register(IEventBus bus) {
        BLOCKS.register("bubble_gate", BubbleGate::new);
        BLOCKS.register(bus);
        GENERATORS.register("naboo", () -> NabooGenerator.CODEC);
        GENERATORS.register(bus);
    }

    public static String districtName(int x, int y, int z) {
        if (y <= NabooColumn.SEA_Y && inLake(x,z)) return "otoh";
        double distPalace = Math.hypot(x, z + 4);
        double distPort = Math.hypot(x, z - 96);
        if (distPort <= 24 && y >= 115) return "plaza";
        if (Math.abs(x)<=125 && z>=88 && z<=179) return "quay";
        if (distPalace <= 56 && y >= 100) return "palace";
        if ((Math.abs(x + 42) <= 12 || Math.abs(x + 16) <= 9 || Math.abs(x - 44) <= 11)
                && z >= 30 && z <= 78) return "falls";
        if (distPalace <= 175 && z <= NabooColumn.cliffZ(x) + 12) return "theed";
        if (y <= 66) return "lakes";
        return "plains";
    }

    private Naboo() {}
}

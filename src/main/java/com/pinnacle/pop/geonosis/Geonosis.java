package com.pinnacle.pop.geonosis;

import com.mojang.serialization.Codec;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Planet Geonosis: rust mesas, hive spires and droid foundries round the Petranaki arena. See GEONOSIS.md. */
public final class Geonosis {
    private static final String ID = PinnacleOfPower.MODID;
    public static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath(ID, "geonosis");
    public static final ResourceLocation ORBIT = ResourceLocation.fromNamespaceAndPath(ID, "geonosis_orbit");
    /** Ships arrive over the landing ground at the mouth of the arena's gorge. */
    public static final BlockPos PORT = new BlockPos(GeonosisColumn.PORT_X, GeonosisColumn.GROUND_Y + 1, GeonosisColumn.PORT_Z);

    private static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, ID);

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    static final RegistryObject<SoundEvent> CRY = sound("acklay_cry");
    static final RegistryObject<SoundEvent> RATTLE = sound("acklay_rattle");
    static final RegistryObject<SoundEvent> STEP = sound("acklay_step");

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ID, name)));
    }

    public static void register(IEventBus bus) {
        GENERATORS.register("geonosis", () -> GeonosisGenerator.CODEC);
        GENERATORS.register(bus);
        AcklayScales.register(bus);
        SOUNDS.register(bus);
    }

    private Geonosis() {}
}

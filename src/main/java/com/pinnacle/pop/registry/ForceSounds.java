package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ForceSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PinnacleOfPower.MODID);

    public static final RegistryObject<SoundEvent> HISS = register("saber_hiss");
    public static final RegistryObject<SoundEvent> START = register("force_start");
    public static final RegistryObject<SoundEvent> LOOP = register("force_loop");
    public static final RegistryObject<SoundEvent> RELEASE = register("force_release");

    public static final RegistryObject<SoundEvent> PUSH = register("force_push"), PULL = register("force_pull"),
            CHOKE = register("force_choke"), CRUSH = register("force_crush"), BREAK = register("force_break"), AEGIS = register("force_aegis"),
            MIRROR = register("force_mirror"), CONTACT = register("saber_contact"),
            LOCK = register("saber_lock"), SUNDER = register("saber_sunder"),
            BIND = register("saber_bind"), REPEL = register("saber_repel");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, name)));
    }

    private ForceSounds() {}
}

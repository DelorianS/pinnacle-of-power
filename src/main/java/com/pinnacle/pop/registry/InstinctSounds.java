package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class InstinctSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PinnacleOfPower.MODID);
    public static final RegistryObject<SoundEvent> AWAKEN = register("awaken");
    public static final RegistryObject<SoundEvent> SLIP = register("slip");
    public static final RegistryObject<SoundEvent> STRIKE = register("strike");
    public static final RegistryObject<SoundEvent> READY = register("ready");
    public static final RegistryObject<SoundEvent> RUSH = register("rush");
    public static final RegistryObject<SoundEvent> NOVA = register("nova");
    public static final RegistryObject<SoundEvent> FADE = register("fade");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, name)));
    }

    private InstinctSounds() {}
}

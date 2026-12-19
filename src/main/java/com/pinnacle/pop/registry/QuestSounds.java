package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Short, mono journal cues from tools/gen_quest_sounds.py. */
public final class QuestSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PinnacleOfPower.MODID);

    public static final RegistryObject<SoundEvent> OPEN = cue("open"), CLOSE = cue("close"),
            SELECT = cue("select"), PAGE = cue("page"), PIN = cue("pin"), UNPIN = cue("unpin"),
            JEDI = cue("jedi"), HUNTER = cue("hunter"), SITH = cue("sith"),
            COMPLETE = cue("complete"), CLAIM = cue("claim"), SERIES = cue("series");

    private static RegistryObject<SoundEvent> cue(String name) {
        return SOUNDS.register("quest_" + name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, "quest_" + name)));
    }

    private QuestSounds() {}
}

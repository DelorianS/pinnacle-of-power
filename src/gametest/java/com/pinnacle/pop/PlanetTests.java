package com.pinnacle.pop;

import com.pinnacle.pop.city.Coruscant;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PlanetTests {
    // The generation ticket is released immediately on completion. Observe
    // the load itself so the assertion survives unloading before the next tick.
    private static boolean loaded;

    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        var pos = event.getChunk().getPos();
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && level.dimension().location().equals(Coruscant.CITY) && pos.x == -6251 && pos.z == 7500) {
            loaded = true;
        }
    }

    @GameTest(template = "arena", batch = "planet", timeoutTicks = 600)
    public static void distantTerrain(GameTestHelper h) {
        var server = h.getLevel().getServer();
        loaded = false;
        var source = server.createCommandSourceStack();
        var commands = server.getCommands();
        String command = "pop seedgen pinnacleofpower:coruscant -100001 120000 ";
        h.assertTrue(commands.performPrefixedCommand(source, command + "4") == 1, "Start");
        h.runAfterDelay(2, () -> {
            h.assertTrue(commands.performPrefixedCommand(source, "pop seedgen cancel") == 1, "Cancel");
            h.assertTrue(commands.performPrefixedCommand(source, command + "0") == 1, "Restart");
            h.succeedWhen(() -> {
                h.assertTrue(loaded, "Distant chunk ready");
                h.assertTrue(commands.performPrefixedCommand(source, "pop seedgen status") == 0, "Job finished");
            });
        });
    }
}

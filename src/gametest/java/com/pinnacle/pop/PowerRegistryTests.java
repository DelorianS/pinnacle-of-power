package com.pinnacle.pop;

import com.pinnacle.pop.power.Powers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PowerRegistryTests {
    @GameTest(template = "arena")
    public static void combinedPowerTree(GameTestHelper h) {
        // Existing worlds store the selection as a numeric index.
        var ids = List.of("gravity_slam", "chain_lightning", "meteor_call", "voxel_swarm",
                "blink_step", "frost_nova", "stasis_field", "vampiric_surge", "silver_instinct",
                "voxel_legion", "force_lightning", "starfall_lance", "event_horizon",
                "force_push", "force_pull", "force_crush", "force_aegis", "force_choke", "force_sling",
                "force_restrain", "force_emerald_lightning", "force_saber_triad", "force_hurl");
        h.assertTrue(Powers.count() >= ids.size(), "Missing integrated powers");
        for (int i = 0; i < ids.size(); i++) {
            h.assertTrue(ids.get(i).equals(Powers.get(i).id), "Saved selection changed for " + ids.get(i));
        }
        var positions = new HashSet<String>();
        for (var power : Powers.all()) {
            h.assertTrue(Powers.byId(power.id) == power, "Duplicate power " + power.id);
            if (power.disciplineKey().equals("sorcery")) {
                int green = power.color >> 8 & 255;
                h.assertTrue(green > (power.color >> 16 & 255) && green > (power.color & 255),
                        "Missing Sorcery tint on " + power.id);
            }
            h.assertTrue(positions.add(power.disciplineKey() + power.tier.name() + power.row), "Overlapping node " + power.id);
            for (String requirement : power.requires) {
                h.assertTrue(Powers.byId(requirement) != null, "Missing prerequisite " + requirement);
                h.assertTrue(Powers.byId(requirement).disciplineKey().equals(power.disciplineKey()), "Cross-discipline requirement");
            }
        }
        h.succeed();
    }
}

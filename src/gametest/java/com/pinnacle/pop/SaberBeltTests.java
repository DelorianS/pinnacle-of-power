package com.pinnacle.pop;

import com.pinnacle.pop.item.SaberBelt;
import com.pinnacle.pop.registry.Sabers.Design;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SaberBeltTests {
    @GameTest(template="arena")
    public static void drawAndStow(GameTestHelper h) {
        var player = h.makeMockPlayer();
        var inv = player.getInventory();
        inv.offhand.set(0, new ItemStack(Design.CINDERWAKE.item.get()));
        h.assertTrue(SaberBelt.of(player).empty(), "Offhand must stay off belt");
        inv.items.set(1, new ItemStack(Design.SOLSTICE.item.get()));
        inv.items.set(15, new ItemStack(Design.VESPER.item.get()));
        var pair = SaberBelt.of(player);
        h.assertTrue(pair.first().design()==Design.SOLSTICE && pair.second().design()==Design.VESPER, "Hotbar priority");
        inv.selected = 1;
        var single = SaberBelt.of(player);
        h.assertTrue(single.first()==null && pair.second().equals(single.second()), "Spare changed sides");
        inv.selected = 0;
        h.assertTrue(pair.equals(SaberBelt.of(player)), "Stowing should restore both");
        for (var belt : new SaberBelt[]{SaberBelt.EMPTY, single, pair}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                belt.write(buf);
                h.assertTrue(belt.equals(SaberBelt.read(buf)) && !buf.isReadable(), "Appearance sync");
            } finally {
                buf.release();
            }
        }
        h.succeed();
    }
}

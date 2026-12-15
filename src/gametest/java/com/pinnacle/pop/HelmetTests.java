package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.client.helmet.HelmetMeshBuilder;
import com.pinnacle.pop.helmet.HelmetDesign;
import com.pinnacle.pop.helmet.HelmetDesign.MatSlot;
import com.pinnacle.pop.helmet.HelmetDesign.Part;
import com.pinnacle.pop.helmet.HelmetDesign.Shape;
import com.pinnacle.pop.helmet.HelmetDesign.ShellDial;
import com.pinnacle.pop.helmet.HelmetPresets;
import com.pinnacle.pop.net.HelmetDesignPacket;
import com.pinnacle.pop.registry.Helmets;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class HelmetTests {
    private static ServerPlayer smith(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 2, 4)));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    @GameTest(template = "arena", batch = "helmet")
    public static void shellClearsSkinCorners(GameTestHelper h) {
        for (var preset : HelmetPresets.Preset.values()) {
            var design = preset.design().with(ShellDial.COVERAGE, 0)
                    .with(ShellDial.SCALE, 85).with(ShellDial.CROWN_HEIGHT, 60)
                    .with(ShellDial.JAW_TAPER, 100).with(ShellDial.CHEEK_INSET, 100);
            var mesh = HelmetMeshBuilder.get(design).solid;
            // Every outer quad must lie entirely beyond a single face of the skin cube.
            int quad = 0;
            for (int ring = 0; ring < 8; ring++) {
                for (int segment = 0; segment < 24; segment++) {
                    boolean clear = false;
                    for (int axis = 0; axis < 3; axis++) {
                        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
                        for (int v = 0; v < 4; v++) {
                            float value = mesh.pos[quad * 12 + v * 3 + axis];
                            low = Math.min(low, value);
                            high = Math.max(high, value);
                        }
                        clear |= low > 4.5f / 16 || high < -4.5f / 16;
                    }
                    h.assertTrue(clear, preset + " intersects head at " + ring + "/" + segment);
                    quad += ring < 2 ? 1 : ring == 7 ? 3 : 2; // skip lining and rim
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "helmet")
    public static void designNbtAndBlueprintRoundTrip(GameTestHelper h) {
        var base = HelmetPresets.Preset.WARLORD.design()
                .with(ShellDial.ROUNDNESS, 92)
                .with(ShellDial.CHEEK_INSET, 78)
                .with(ShellDial.PRIMARY_COLOR, 0x3A1422);

        List<Part> excessive = new ArrayList<>(base.parts());
        for (int i = 0; i < 30; i++) {
            excessive.add(new Part(Shape.HORN_SPIKE, MatSlot.CUSTOM, 0xFF9922, true, true,
                    999, -999, 15, 220, -220, 45, 500, 1, 140, 200, -200));
        }
        var custom = base.withParts(excessive);
        h.assertTrue(custom.parts().size() == HelmetDesign.MAX_PARTS, "Parts list capped at MAX_PARTS");

        Part clamped = custom.parts().get(custom.parts().size() - 1);
        h.assertTrue(clamped.x() == 60 && clamped.y() == -60 && clamped.rx() == 180 && clamped.ry() == -180
                        && clamped.sx() == 300 && clamped.sy() == 10 && clamped.taper() == 100 && clamped.curve() == -100,
                "Part coordinates and scales clamped");

        ItemStack stack = new ItemStack(Helmets.CUSTOM_HELMET.get());
        custom.apply(stack);
        var loaded = HelmetDesign.read(stack);
        h.assertTrue(loaded.equals(custom), "NBT apply/read preserves full shell + parts");

        String plan = custom.toBlueprint();
        var parsed = HelmetDesign.parseBlueprint(plan);
        h.assertTrue(parsed.isPresent() && parsed.get().equals(custom), "Blueprint round trip matches");
        h.assertTrue(HelmetDesign.parseBlueprint("POPH1:broken").isEmpty(), "Rejects malformed blueprint");

        for (HelmetPresets.Preset preset : HelmetPresets.Preset.values()) {
            h.assertTrue(HelmetDesign.parseBlueprint(preset.design().toBlueprint()).isPresent(),
                    "Preset blueprint valid: " + preset.name());
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "helmet")
    public static void helmetPacketAndRecipe(GameTestHelper h) {
        var p = smith(h, "ArmorSmith");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var recipe = h.getLevel().getRecipeManager().byKey(Helmets.CUSTOM_HELMET.getId());
            h.assertTrue(recipe.isPresent()
                            && recipe.get().getResultItem(h.getLevel().registryAccess()).is(Helmets.CUSTOM_HELMET.get()),
                    "Forged Helmet crafting recipe registered");

            var mando = HelmetPresets.Preset.MANDALORIAN.design();
            var worn = new ItemStack(Helmets.CUSTOM_HELMET.get());
            p.setItemSlot(EquipmentSlot.HEAD, worn);
            var headPkt = new HelmetDesignPacket(HelmetDesignPacket.Target.HEAD, p.getInventory().selected, mando);
            HelmetDesignPacket.encode(headPkt, buf);
            var decodedHead = HelmetDesignPacket.decode(buf);
            h.assertTrue(HelmetDesignPacket.applyToPlayer(p, decodedHead), "Applies design to worn helmet");
            h.assertTrue(HelmetDesign.read(p.getItemBySlot(EquipmentSlot.HEAD)).equals(mando), "Worn helmet updated");

            var held = new ItemStack(Helmets.CUSTOM_HELMET.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, held);
            var cyber = HelmetPresets.Preset.CYBER_VISOR.design();
            var handPkt = new HelmetDesignPacket(HelmetDesignPacket.Target.MAIN_HAND, p.getInventory().selected, cyber);
            h.assertTrue(HelmetDesignPacket.applyToPlayer(p, handPkt), "Applies design to mainhand helmet");
            h.assertTrue(HelmetDesign.read(p.getMainHandItem()).equals(cyber), "Mainhand helmet updated");

            // Reject non-helmet item in hand
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_HELMET));
            h.assertTrue(!HelmetDesignPacket.applyToPlayer(p, handPkt), "Rejects non-CustomHelmetItem");
            h.succeed();
        } finally {
            buf.release();
            p.discard();
        }
    }
}

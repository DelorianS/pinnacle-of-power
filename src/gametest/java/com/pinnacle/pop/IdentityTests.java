package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.net.PlayerIdPacket;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.SpaceRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class IdentityTests {
    private static ServerPlayer citizen(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 2, 4)));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    @GameTest(template = "arena", batch = "identity")
    public static void defaultBlankIdentity(GameTestHelper h) {
        var p = citizen(h, "ChainCitizen");
        try {
            var snap = PlayerIdentity.snapshot(p);
            h.assertTrue(snap.species().isEmpty(), "Species starts blank");
            h.assertTrue(snap.affiliation().isEmpty(), "Affiliation starts blank");
            h.assertTrue(snap.rank().isEmpty(), "Rank starts blank");
            h.assertTrue(snap.crimes().isEmpty(), "Crimes start blank");
            h.assertTrue(snap.ships().isEmpty(), "Owned ships start empty");
            h.assertTrue(snap.chainCode().matches("CC-[0-9A-F]{4}-[0-9A-F]{4}"), "Formatted chain code");
            h.assertTrue(snap.dialCode() >= 1 && snap.dialCode() <= 99, "Dial code in 1..99");
            var recipe = h.getLevel().getRecipeManager().byKey(SpaceRegistry.PLAYER_ID.getId());
            h.assertTrue(recipe.isPresent()
                    && recipe.get().getResultItem(h.getLevel().registryAccess()).is(SpaceRegistry.PLAYER_ID.get()),
                    "Player ID recipe registered");
            h.succeed();
        } finally {
            p.discard();
        }
    }

    @GameTest(template = "arena", batch = "identity")
    public static void ownedShipLifecycle(GameTestHelper h) {
        var level = h.getLevel();
        var p = citizen(h, "FleetOwner");
        Starship deployed = null;
        try {
            var stock = new ItemStack(SpaceRegistry.STARSHIP.get());
            var named = new ItemStack(SpaceRegistry.STARSHIP.get()).setHoverName(Component.literal("Ebon Hawk"));
            p.getInventory().add(stock);
            p.getInventory().add(named);

            var stowed = PlayerIdentity.snapshot(p).ships();
            h.assertTrue(stowed.size() == 2
                    && stowed.stream().anyMatch(s -> s.name().equals("Wayfarer") && s.dimensionId().isEmpty())
                    && stowed.stream().anyMatch(s -> s.name().equals("Ebon Hawk") && s.dimensionId().isEmpty()),
                    "Stowed and custom-named ships listed");

            // Place the custom-named ship onto open test air
            BlockPos pad = h.absolutePos(new BlockPos(5, 3, 5));
            p.setItemInHand(InteractionHand.MAIN_HAND, named);
            var hit = new BlockHitResult(Vec3.atCenterOf(pad.below()), Direction.UP, pad.below(), false);
            var placed = SpaceRegistry.STARSHIP.get().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
            h.assertTrue(placed.consumesAction(), "Ship item placed");

            var nearby = level.getEntitiesOfClass(Starship.class, p.getBoundingBox().inflate(12));
            h.assertTrue(nearby.size() == 1, "Spawned one starship entity");
            deployed = nearby.get(0);
            h.assertTrue(p.getUUID().equals(deployed.owner()) && deployed.vesselId() != null, "Placement sets owner & vesselId");

            var afterPlace = PlayerIdentity.snapshot(p).ships();
            h.assertTrue(afterPlace.stream().anyMatch(s -> s.name().equals("Ebon Hawk")
                    && s.dimensionId().equals(level.dimension().location().toString())),
                    "Placed ship recorded in active dimension");

            // Travel between dimensions keeps ownership and updates location
            var targetKey = ResourceKey.create(Registries.DIMENSION, Coruscant.CITY);
            var coruscant = level.getServer().getLevel(targetKey);
            if (coruscant != null) {
                p.startRiding(deployed, true);
                deployed = deployed.travel(coruscant);
                h.assertTrue(deployed != null && p.getUUID().equals(deployed.owner()), "Travel preserves owner");
                var afterTravel = PlayerIdentity.snapshot(p).ships();
                h.assertTrue(afterTravel.stream().anyMatch(s -> s.name().equals("Ebon Hawk")
                        && s.dimensionId().equals(Coruscant.CITY.toString())),
                        "Travel updates ship dimension");
                p.stopRiding();
            }

            // Wreck/discard removes deployed ship entry
            deployed.discard();
            deployed = null;
            var afterWreck = PlayerIdentity.snapshot(p).ships();
            h.assertTrue(afterWreck.stream().noneMatch(s -> s.name().equals("Ebon Hawk") && !s.dimensionId().isEmpty()),
                    "Destroyed ship removed from deployed roster");
            h.succeed();
        } finally {
            if (deployed != null) deployed.discard();
            for (var s : level.getEntitiesOfClass(Starship.class, p.getBoundingBox().inflate(16))) s.discard();
            p.discard();
        }
    }

    @GameTest(template = "arena", batch = "identity")
    public static void identityCloneAndPacket(GameTestHelper h) {
        var p = citizen(h, "ClonedSubject");
        var respawned = citizen(h, "ClonedSubject");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PlayerIdentity.setSpecies(p, "Mirialan");
            PlayerIdentity.setAffiliation(p, "New Republic");
            PlayerIdentity.setRank(p, "Commander");
            PlayerIdentity.addCrime(p, "Unlicensed Hyperspace Jump");
            PlayerIdentity.addCrime(p, "Restricted Sector Entry");

            PlayerIdentity.onClone(new PlayerEvent.Clone(respawned, p, true));
            var snap = PlayerIdentity.snapshot(respawned);
            h.assertTrue(snap.species().equals("Mirialan")
                    && snap.affiliation().equals("New Republic")
                    && snap.rank().equals("Commander")
                    && snap.crimes().size() == 2, "Identity survives clone/death");

            PlayerIdPacket.encode(new PlayerIdPacket(snap), buf);
            var decoded = PlayerIdPacket.decode(buf).snapshot();
            h.assertTrue(decoded.equals(snap), "PlayerIdPacket round trip preserves snapshot");
            h.succeed();
        } finally {
            buf.release();
            p.discard();
            respawned.discard();
        }
    }
}

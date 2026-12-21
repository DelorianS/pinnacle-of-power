package com.pinnacle.pop.net;

import com.pinnacle.pop.space.Galaxy;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Surface observers only need a formation, never owner IDs, coordinates or live combat frames. */
public record OrbitalTraffic(ResourceLocation surface, int patrols, int carriers, int dreadnaughts) {
    public static final int MAX_CARRIERS = 6;

    public static OrbitalTraffic above(Galaxy.World planet, int carriers) {
        return above(planet,carriers,0);
    }

    public static OrbitalTraffic above(Galaxy.World planet, int carriers, int dreadnaughts) {
        if (!Galaxy.publicRoutes(planet)) return new OrbitalTraffic(planet.dimension(),0,0,0);
        int patrols = switch (planet.system().getPath()) {
            case "core_worlds" -> 5;
            case "mid_rim" -> 3;
            default -> 0;
        };
        return new OrbitalTraffic(planet.dimension(), patrols, Mth.clamp(carriers, 0, MAX_CARRIERS),
                Mth.clamp(dreadnaughts, 0, Mth.clamp(carriers, 0, MAX_CARRIERS)));
    }

    /** Use the dimension's solar angle, including fixed-time worlds. */
    public static float visibility(float dayFraction) {
        float t = Mth.clamp((-Mth.cos(dayFraction * Mth.TWO_PI) - .025f) / .42f, 0, 1);
        return t*t*(3-2*t);
    }

    public static void encode(OrbitalTraffic m, FriendlyByteBuf buf) {
        buf.writeResourceLocation(m.surface).writeByte(m.patrols).writeByte(m.carriers).writeByte(m.dreadnaughts);
    }

    public static OrbitalTraffic decode(FriendlyByteBuf buf) {
        return new OrbitalTraffic(buf.readResourceLocation(), Math.min(5, buf.readUnsignedByte()),
                Math.min(MAX_CARRIERS, buf.readUnsignedByte()), Math.min(MAX_CARRIERS, buf.readUnsignedByte()));
    }

    static void handle(OrbitalTraffic m, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.pinnacle.pop.client.NightFleet.receive(m)));
        ctx.setPacketHandled(true);
    }
}

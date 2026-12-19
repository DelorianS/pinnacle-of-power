package com.pinnacle.pop.exile;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

import static com.pinnacle.pop.exile.ExileGenerator.noise;
import static net.minecraft.world.level.block.Blocks.*;

/** A narrow, eroded valley under the gate, opening into folded ridges and dry washes. */
final class MorabandTerrain {
    private static final BlockState SHALE = MorabandBlocks.SHALE.get().defaultBlockState();
    private static final BlockState DUST = MorabandBlocks.DUST.get().defaultBlockState();
    private static final BlockState CINDER = MorabandBlocks.CINDER.get().defaultBlockState();

    private MorabandTerrain() {}

    private static double ramp(double x) {
        x = Mth.clamp(x, 0, 1);
        return x*x*(3-2*x);
    }

    private static double relief(int x, int z) {
        double flute = noise(x, z, 6);
        double chips = noise(x, z, 3);
        double swell = noise(x + 379, z, 19);

        // The walls run into the cliff. Leave the approach open to the south and
        // a lower saddle behind the two summits so their silhouette stays clear.
        int side = Math.abs(x);
        double bank = ramp((side - 19 + 2*flute + swell) / 10);
        double back = ramp((-z - 34 + 2*flute) / 13);
        double rim = Math.max(bank, back*.51) * (1 - ramp((z - 38) / 32));
        double cliff = rim * (35 + 14*swell + 10*flute + 4*chips);
        // Uneven benches where hard layers have eroded more slowly.
        cliff = Math.floor(cliff/5)*3 + cliff*.4;

        // A broken rock fin frames the gate on its western shoulder.
        // The sloping spine and foot extend out into the surrounding mesa.
        double fin = Math.max(0, 1 - Math.abs(x + 31 + .38*(z + 37)) / 11);
        double crest = Math.max(0, 1 - Math.abs(z + 37) / 26.);
        cliff += fin * crest * (31 + 12*flute);

        double distance = Math.hypot(x, z - 6);
        double blend = ramp((distance - 48) / 40);
        if (blend == 0) return cliff;

        // Intersect two warped ridges to break the knife edges into clusters of peaks.
        int u = x + (int) (9*swell), v = z + (int) (12*noise(x, z, 27));
        double range = noise(u - 911, v, 66);
        double spine = 1 - Math.abs(noise(u, v, 34));
        double tooth = 1 - Math.abs(noise(v + 613, u, 17));
        double ridge = Math.max(0, 1.7*spine + .8*tooth - 1.5);
        double jagged = ridge*ridge * (52 + 28*swell);
        double hills = 8 + 20*range + 6*swell + 3*flute + 1.5*chips;
        double peaks = hills + jagged * ramp(range + .78);
        // Continue the track through the mouth of the valley.
        if (z > 38) blend *= ramp((side + z - 49) / 27);
        return Mth.lerp(blend, cliff, peaks);
    }

    static BlockState[] column(BlockState[] out, int x, int z, int floor, BlockState[] gate) {
        int top = Mth.clamp(floor + (int) Math.round(relief(x, z)), gate == null ? 2 : floor, out.length-2);
        int shift = (int) (4*noise(x, z, 36) + noise(x, z, 9));
        out[0] = BEDROCK.defaultBlockState();
        int bed = Math.min(top, floor - 23);
        Arrays.fill(out, 1, bed, CINDER);
        for (int y = bed; y <= top; y++) {
            out[y] = switch (Math.floorMod(y + shift, 23)) {
                case 0, 1, 2, 14 -> CINDER;
                case 3, 4, 9, 15, 16 -> RED_TERRACOTTA.defaultBlockState();
                case 17 -> ORANGE_TERRACOTTA.defaultBlockState();
                default -> SHALE;
            };
        }
        if (top <= floor + 6 + 6*noise(x, z, 12)) out[top] = DUST;
        Arrays.fill(out, top+1, out.length, AIR.defaultBlockState());

        // Only the unburied part of a column replaces the rock. The valley floor
        // and crypt are level, but the outer bays disappear into the canyon rim.
        if (gate != null) {
            int first = top > floor ? top - floor + 1 : 0;
            if (first < gate.length) System.arraycopy(gate, first, out, floor + first, gate.length - first);
        }
        return out;
    }
}

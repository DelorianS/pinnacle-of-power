package com.pinnacle.pop.client;

import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;

/** Camera-space offhand gestures. Never hide an equipped item. */
public final class ForceHand {
    private static final int[] DURATION = {12, 17, 28, 19};
    private static final int[] COLOR = {1, 7, 4, 6};
    private static int move, remaining;

    public static void start(int type) { move = type; remaining = DURATION[type]; }
    public static void clear() { remaining = 0; }
    public static void tick() { if (remaining > 0) remaining--; }

    static void draw(RenderHandEvent event, LocalPlayer player) {
        if (remaining <= 0 || !player.getOffhandItem().isEmpty() || player.isInvisible()) return;
        boolean right = player.getMainArm() == HumanoidArm.LEFT;
        float side = right ? 1 : -1;
        float t = 1 - (remaining - event.getPartialTick()) / DURATION[move];
        float reach = Mth.clamp(Math.min(t * 6, (1-t)*5), 0, 1);
        float sweep = Mth.sin(Mth.PI*t);
        float curl = Mth.clamp((t-.21f)*2.3f, 0, 1);
        float x = .51f - .18f * sweep, y = -.92f + .72f * reach, z = -.74f, open = 1;
        switch (move) {
            case 0 -> z -= .56f * Mth.clamp((t-.16f)*6,0,1) * reach;
            case 1 -> { z -= .56f * (1 - curl); open -= .94f * curl; x += .12f * curl; }
            case 2 -> {
                y += .33f * sweep - .52f * Mth.clamp((t-.7f)*8,0,1);
                open -= .94f * curl;
                z -= .28f * reach;
            }
            case 3 -> {
                x += .27f * Mth.cos(Mth.TWO_PI*t);
                y += .21f * Mth.sin(Mth.TWO_PI*t);
                z -= .39f * reach;
            }
        }
        var grip = new Matrix4f(event.getPoseStack().last().pose()).translate(side*x,y,z)
                .rotateZ(-side * (1.04f + .24f*sweep)).rotateX(-.42f).scale(.84f);
        new SaberGauntlet(event.getMultiBufferSource().getBuffer(SaberRenderer.Layers.SOLID), grip,
                new SaberStyle(COLOR[move], 1, 0, 0), Design.SOLSTICE, right, reach, open);
    }
}

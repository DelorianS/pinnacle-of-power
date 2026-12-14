package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers.Design;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A rigid palm and articulated wrist keep the cuff pointed back toward the player during a cut. */
final class SaberGauntlet {
    private static final int LEATHER = 0x222234, JOINT = 0x101321;
    private final VertexConsumer out;
    private final Matrix4f m;
    private final int plate, trim, light;

    SaberGauntlet(VertexConsumer out, Matrix4f grip, SaberStyle style, Design design, boolean right, float charge) {
        this(out, grip, style, design, right, charge, 0);
    }

    SaberGauntlet(VertexConsumer out, Matrix4f grip, SaberStyle style, Design design, boolean right, float charge, float open) {
        this.out = out;
        light = style.color(design);
        plate = switch (style.finish()) {
            case 1 -> 0x35364C;
            case 2 -> 0xDCE5EC;
            case 3 -> 0x594570;
            default -> design == Design.VESPER ? 0x534865 : 0x42516B;
        };
        trim = switch (style.finish()) {
            case 1 -> 0xFFC871;
            case 2 -> 0x67849B;
            case 3 -> light;
            default -> design == Design.CINDERWAKE ? 0xDA7037 : 0xF4BA66;
        };
        float side = right ? 1 : -1;
        m = new Matrix4f(grip).scale(side, 1, 1);
        box(.015f,-.03f,0, .129f,.108f,.094f, JOINT);
        // Four overlapping knuckle plates, with a thumb closing over the index finger.
        for (int i = 0; i < 4; i++) {
            float y = .05f - i * .054f;
            if (open > 0) {
                Matrix4f palm = new Matrix4f(m);
                m.translate(-.081f, y, .046f).rotateZ((i-1.5f)*.15f*open).rotateY((1-open)*1.25f);
                box(-.041f,0,0,.046f,.023f,.026f, LEATHER);
                box(-.043f,0,.024f,.036f,.023f,.009f, plate);
                m.translate(-.084f,0,0).rotateY(.22f + (1-open)*1.13f);
                box(-.043f,0,0,.042f,.021f,.024f, JOINT);
                box(-.043f,0,.02f,.032f,.021f,.009f, plate);
                box(-.075f,0,.022f,.008f,.019f,.01f, light);
                m.set(palm);
                continue;
            }
            box(-.036f,y,.067f, .093f,.025f,.04f, LEATHER);
            box(-.075f,y,.098f, .049f,.021f,.021f, plate);
            box(-.102f,y,.12f, .012f,.016f,.003f, trim);
        }
        m.rotateZ(.39f);
        box(.038f,.014f,.108f, .085f,.037f,.024f, LEATHER);
        box(.035f,.024f,.131f, .07f,.021f,.007f, plate);
        box(.017f,.023f,.14f, .026f,.005f,.002f, light);
        Vector3f wrist = grip.transformPosition(.085f * side, -.044f, .038f, new Vector3f());
        Vector3f dir = new Vector3f(.84f * side, -1.12f, -.42f).sub(wrist).normalize();
        m.translation(wrist).rotate(new Quaternionf().rotationTo(0, 0, 1, dir.x, dir.y, dir.z));
        box(0,0,.45f, .078f,.079f,.45f, LEATHER);
        box(0,0,.131f, .093f,.094f,.036f, JOINT);
        box(0,0,.115f, .096f,.097f,.008f, trim);
        box(0,0,.145f, .095f,.096f,.005f + .012f * charge, light);
        for (int i = 0; i < 4; i++) {
            float width = .106f + .009f * i;
            float z = .225f + i * .13f;
            box(0,0,z, width,width,.061f, plate);
            box(0,0,z-.046f, width+.002f,width+.002f,.005f, i == 0 ? trim : JOINT);
            box(0,width,z+.006f, .041f,.006f,.042f, JOINT);
            box(0,width+.007f,z+.006f, .022f,.003f,.032f, light);
        }
    }

    private void box(float x, float y, float z, float w, float h, float d, int rgb) {
        float a=x-w, b=x+w, c=y-h, e=y+h, f=z-d, g=z+d;
        int dark = SaberRenderer.shade(rgb, .52f), mid = SaberRenderer.shade(rgb, .78f);
        v(a,c,g,rgb); v(b,c,g,rgb); v(b,e,g,rgb); v(a,e,g,rgb);
        v(a,c,f,dark); v(b,c,f,dark); v(b,e,f,dark); v(a,e,f,dark);
        v(a,c,f,mid); v(a,e,f,mid); v(a,e,g,mid); v(a,c,g,mid);
        v(b,c,f,dark); v(b,e,f,dark); v(b,e,g,dark); v(b,c,g,dark);
        v(a,e,f,rgb); v(b,e,f,rgb); v(b,e,g,rgb); v(a,e,g,rgb);
        v(a,c,f,dark); v(b,c,f,dark); v(b,c,g,dark); v(a,c,g,dark);
    }

    private void v(float x, float y, float z, int rgb) {
        out.vertex(m, x, y, z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).endVertex();
    }
}

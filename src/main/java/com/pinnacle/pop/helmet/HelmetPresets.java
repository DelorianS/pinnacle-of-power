package com.pinnacle.pop.helmet;

import com.pinnacle.pop.helmet.HelmetDesign.MatSlot;
import com.pinnacle.pop.helmet.HelmetDesign.Part;
import com.pinnacle.pop.helmet.HelmetDesign.Shape;
import com.pinnacle.pop.helmet.HelmetDesign.ShellDial;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

import static com.pinnacle.pop.helmet.HelmetDesign.ShellDial.*;

/** Curated non-cubed starter helmets and quick-add 3D sculpting primitives. */
public final class HelmetPresets {
    public enum Preset {
        SITH_MASK(0x9E262A, buildSithMask()),
        MANDALORIAN(0xC2CEDB, buildMandalorian()),
        DARK_LORD(0x46526A, buildDarkLord()),
        VANGUARD(0xFFAE28, buildVanguard()),
        CLONE_TROOPER(0xECF1F7, buildCloneTrooper()),
        CYBER_VISOR(0x2CF3FF, buildCyberVisor()),
        WARLORD(0xE8B243, buildWarlord()),
        BLANK_DOME(0x8899AD, buildBlankDome());

        public final int accent;
        private final HelmetDesign design;

        Preset(int accent, HelmetDesign design) {
            this.accent = accent;
            this.design = design;
        }

        public HelmetDesign design() {
            return design;
        }

        public Component title() {
            return Component.translatable("helmet.pinnacleofpower.preset." + name().toLowerCase(Locale.ROOT));
        }
    }

    public enum QuickPart {
        CHIN_BREATHERS(() -> new Part(Shape.HEX_BOLT, MatSlot.TRIM, 0xC88A52, false, true,
                8, -19, 25, -18, 12, 0, 95, 95, 115, 0, 0)),
        CURVED_HORNS(() -> new Part(Shape.HORN_SPIKE, MatSlot.TRIM, 0xE6B045, false, true,
                18, 22, 12, -22, 18, 28, 115, 165, 115, 85, 68)),
        CENTER_FIN(() -> new Part(Shape.WEDGE_FIN, MatSlot.PRIMARY, 0xDCE3EC, false, false,
                0, 29, -2, 0, 0, 0, 80, 125, 155, 45, 35)),
        RANGEFINDER(() -> new Part(Shape.CYLINDER, MatSlot.SECONDARY, 0x333944, false, false,
                -29, 14, -1, 0, 0, -6, 48, 165, 48, 0, 0)),
        EAR_PODS(() -> new Part(Shape.CYLINDER, MatSlot.SECONDARY, 0x262C36, false, true,
                27, 2, -2, 0, 0, 90, 110, 58, 110, 10, 0)),
        SAMURAI_CREST(() -> new Part(Shape.CRESCENT_ARC, MatSlot.TRIM, 0xF0BB4E, false, false,
                0, 24, 29, -12, 0, 0, 140, 115, 95, 35, 55)),
        MOUTH_GRILLE(() -> new Part(Shape.VENT_GRILLE, MatSlot.SECONDARY, 0x242933, false, false,
                0, -14, 28, 16, 0, 0, 105, 88, 90, 25, 0)),
        GLOW_OPTICS(() -> new Part(Shape.GLOW_OPTIC, MatSlot.VISOR, 0x45ECFF, true, true,
                14, 6, 28, 4, 14, 0, 88, 65, 90, 0, 0)),
        CHEEK_PLATES(() -> new Part(Shape.BEVEL_PLATE, MatSlot.PRIMARY, 0x6A768A, false, true,
                17, -10, 21, 14, 28, -12, 95, 125, 72, 35, 18)),
        CROWN_SPIKE(() -> new Part(Shape.HORN_SPIKE, MatSlot.TRIM, 0xC8D2DE, false, false,
                0, 32, -2, -10, 0, 0, 95, 130, 95, 90, -25));

        private final java.util.function.Supplier<Part> factory;

        QuickPart(java.util.function.Supplier<Part> factory) {
            this.factory = factory;
        }

        public Part create() {
            return factory.get();
        }

        public Component title() {
            return Component.translatable("helmet.pinnacleofpower.quick." + name().toLowerCase(Locale.ROOT));
        }
    }

    private static HelmetDesign shell(EnumMap<ShellDial, Integer> overrides, List<Part> parts) {
        int[] arr = new int[ShellDial.values().length];
        for (ShellDial dial : ShellDial.values()) {
            arr[dial.ordinal()] = overrides.getOrDefault(dial, dial.initial);
        }
        return HelmetDesign.create(arr, parts);
    }

    private static EnumMap<ShellDial, Integer> map(Object... kv) {
        EnumMap<ShellDial, Integer> m = new EnumMap<>(ShellDial.class);
        for (int i = 0; i < kv.length; i += 2) {
            m.put((ShellDial) kv[i], (Integer) kv[i + 1]);
        }
        return m;
    }

    /** Domed black crown + crimson weathered tapered Sith/Revan mask with copper trim and twin chin breathers. */
    private static HelmetDesign buildSithMask() {
        return shell(map(
                ROUNDNESS, 84,
                CROWN_DOME, 92,
                CROWN_HEIGHT, 108,
                CROWN_POINT, 18,
                CROWN_RIDGE, 28,
                FACE_TAPER, 58,
                JAW_TAPER, 74,
                CHIN_POINT, 70,
                FACE_SLANT, 20,
                CHEEK_INSET, 84,
                NOSE_RIDGE, 80,
                BROW_OVERHANG, 48,
                BROW_ANGLE, 38,
                COVERAGE, 1,
                NECK_FLARE, 8,
                NECK_DROP, 32,
                BACK_DROP, 24,
                SCALE, 106,
                VISOR_STYLE, 1,
                VISOR_WIDTH, 76,
                VISOR_HEIGHT, 24,
                VISOR_Y, 6,
                VISOR_RECESS, 62,
                VISOR_GLOW, 10,
                TRIM_STYLE, 1,
                FINISH, 3,
                WEAR, 78,
                PRIMARY_COLOR, 0x8B1D20,
                SECONDARY_COLOR, 0x16171B,
                TRIM_COLOR, 0xC98850,
                VISOR_COLOR, 0x0C0D12
        ), List.of(
                // Domed dark forehead plate crest stepping down onto the crimson brow
                new Part(Shape.BEVEL_PLATE, MatSlot.PRIMARY, 0, false, false,
                        0, 21, 20, -28, 0, 0, 122, 62, 64, 30, 20),
                // Prominent vertical central nose-chin spine rib
                new Part(Shape.WEDGE_FIN, MatSlot.PRIMARY, 0, false, false,
                        0, -6, 26, 174, 0, 0, 44, 158, 72, 24, 8),
                // Tapered copper cheek V-ribs framing the dark hollow cheek insets
                new Part(Shape.WEDGE_FIN, MatSlot.TRIM, 0, false, true,
                        15, -4, 24, 162, 16, -24, 20, 138, 42, 48, 12),
                // Twin circular jaw breather bolts + collars near the pointed chin
                new Part(Shape.CYLINDER, MatSlot.SECONDARY, 0, false, true,
                        7, -21, 23, 72, 12, 0, 62, 34, 62, 0, 0),
                new Part(Shape.HEX_BOLT, MatSlot.TRIM, 0, false, true,
                        7, -21, 25, 72, 12, 0, 52, 46, 52, 0, 0),
                // Sculpted chin centerpiece cap
                new Part(Shape.BEVEL_PLATE, MatSlot.SECONDARY, 0, false, false,
                        0, -24, 22, 30, 0, 0, 46, 56, 48, 42, 10)
        ));
    }

    private static HelmetDesign buildMandalorian() {
        return shell(map(
                ROUNDNESS, 92,
                CROWN_DOME, 90,
                CROWN_HEIGHT, 105,
                FACE_TAPER, 14,
                JAW_TAPER, 22,
                CHIN_POINT, 16,
                FACE_SLANT, 6,
                CHEEK_INSET, 72,
                NOSE_RIDGE, 12,
                BROW_OVERHANG, 24,
                BROW_ANGLE, 18,
                COVERAGE, 0,
                NECK_FLARE, 14,
                NECK_DROP, 26,
                BACK_DROP, 32,
                SCALE, 105,
                VISOR_STYLE, 2,
                VISOR_WIDTH, 76,
                VISOR_HEIGHT, 64,
                VISOR_Y, 2,
                VISOR_RECESS, 58,
                VISOR_GLOW, 15,
                TRIM_STYLE, 2,
                FINISH, 2,
                WEAR, 24,
                PRIMARY_COLOR, 0xB8C2CE,
                SECONDARY_COLOR, 0x3D4652,
                TRIM_COLOR, 0xD2DDE8,
                VISOR_COLOR, 0x0A0E14
        ), List.of(
                // Side ear caps
                new Part(Shape.CYLINDER, MatSlot.SECONDARY, 0, false, true,
                        27, 0, -2, 0, 0, 90, 98, 48, 98, 12, 0),
                // Right-side rangefinder stalk + head + glowing optic lens
                new Part(Shape.CYLINDER, MatSlot.TRIM, 0, false, false,
                        -28, 15, 0, 0, 0, -4, 34, 158, 34, 0, 0),
                new Part(Shape.BEVEL_PLATE, MatSlot.SECONDARY, 0, false, false,
                        -27, 30, 7, 0, 0, 0, 56, 42, 92, 20, 0),
                new Part(Shape.GLOW_OPTIC, MatSlot.VISOR, 0xFF3E3E, true, false,
                        -27, 30, 12, 0, 0, 0, 42, 34, 40, 0, 0)
        ));
    }

    private static HelmetDesign buildDarkLord() {
        return shell(map(
                ROUNDNESS, 82,
                CROWN_DOME, 84,
                CROWN_HEIGHT, 112,
                CROWN_RIDGE, 45,
                FACE_TAPER, 32,
                JAW_TAPER, 16,
                CHIN_POINT, 28,
                FACE_SLANT, 14,
                CHEEK_INSET, 58,
                NOSE_RIDGE, 56,
                BROW_OVERHANG, 76,
                BROW_ANGLE, 55,
                COVERAGE, 0,
                NECK_FLARE, 92,
                NECK_DROP, 72,
                BACK_DROP, 84,
                SCALE, 109,
                VISOR_STYLE, 4,
                VISOR_WIDTH, 70,
                VISOR_HEIGHT, 34,
                VISOR_Y, 6,
                VISOR_RECESS, 52,
                VISOR_GLOW, 18,
                TRIM_STYLE, 0,
                FINISH, 4,
                WEAR, 10,
                PRIMARY_COLOR, 0x17181E,
                SECONDARY_COLOR, 0x262832,
                TRIM_COLOR, 0x7A8294,
                VISOR_COLOR, 0x220B0E
        ), List.of(
                // Central cranial armor crest ridge
                new Part(Shape.WEDGE_FIN, MatSlot.PRIMARY, 0, false, false,
                        0, 30, -3, 0, 0, 0, 54, 72, 165, 35, 25),
                // Triangular mouth respirator grille
                new Part(Shape.VENT_GRILLE, MatSlot.TRIM, 0, false, false,
                        0, -16, 28, 18, 0, 0, 108, 96, 95, 55, 0),
                // Mirrored lower tusk/filter cylinders
                new Part(Shape.CYLINDER, MatSlot.TRIM, 0, false, true,
                        13, -18, 22, 64, 24, 0, 46, 86, 46, 15, 0)
        ));
    }

    private static HelmetDesign buildVanguard() {
        return shell(map(
                ROUNDNESS, 42,
                CROWN_DOME, 52,
                CROWN_HEIGHT, 102,
                CROWN_RIDGE, 35,
                FACE_TAPER, 24,
                JAW_TAPER, 28,
                CHIN_POINT, 24,
                FACE_SLANT, 42,
                CHEEK_INSET, 46,
                NOSE_RIDGE, 20,
                BROW_OVERHANG, 70,
                BROW_ANGLE, 22,
                COVERAGE, 0,
                NECK_FLARE, 18,
                NECK_DROP, 26,
                BACK_DROP, 36,
                SCALE, 107,
                VISOR_STYLE, 3,
                VISOR_WIDTH, 86,
                VISOR_HEIGHT, 54,
                VISOR_Y, 5,
                VISOR_RECESS, 40,
                VISOR_GLOW, 68,
                TRIM_STYLE, 2,
                FINISH, 1,
                WEAR, 32,
                PRIMARY_COLOR, 0x4E5C45,
                SECONDARY_COLOR, 0x2B3136,
                TRIM_COLOR, 0x6F7E68,
                VISOR_COLOR, 0xFFB02E
        ), List.of(
                // Armored sun visor brim
                new Part(Shape.BEVEL_PLATE, MatSlot.PRIMARY, 0, false, false,
                        0, 21, 25, 16, 0, 0, 162, 42, 92, 22, 18),
                // Jaw chin intake
                new Part(Shape.VENT_GRILLE, MatSlot.SECONDARY, 0, false, false,
                        0, -18, 26, 12, 0, 0, 96, 72, 85, 18, 0),
                // Side helmet tactical optics
                new Part(Shape.GLOW_OPTIC, MatSlot.VISOR, 0, true, true,
                        27, 8, 8, 0, 90, 0, 56, 42, 72, 0, 0)
        ));
    }

    private static HelmetDesign buildCloneTrooper() {
        return shell(map(
                ROUNDNESS, 88,
                CROWN_DOME, 86,
                CROWN_HEIGHT, 106,
                FACE_TAPER, 20,
                JAW_TAPER, 26,
                CHIN_POINT, 18,
                FACE_SLANT, 12,
                CHEEK_INSET, 62,
                NOSE_RIDGE, 24,
                BROW_OVERHANG, 32,
                BROW_ANGLE, 28,
                COVERAGE, 0,
                NECK_FLARE, 20,
                NECK_DROP, 28,
                BACK_DROP, 34,
                SCALE, 105,
                VISOR_STYLE, 5,
                VISOR_WIDTH, 78,
                VISOR_HEIGHT, 44,
                VISOR_Y, 4,
                VISOR_RECESS, 48,
                VISOR_GLOW, 10,
                TRIM_STYLE, 4,
                FINISH, 1,
                WEAR, 18,
                PRIMARY_COLOR, 0xEAEEF4,
                SECONDARY_COLOR, 0x232730,
                TRIM_COLOR, 0x2968CC,
                VISOR_COLOR, 0x10131A
        ), List.of(
                // Classic dorsal fin crest
                new Part(Shape.WEDGE_FIN, MatSlot.PRIMARY, 0, false, false,
                        0, 31, -2, 0, 0, 0, 74, 104, 155, 42, 32),
                // Aerator chin pods + mouth vent
                new Part(Shape.CYLINDER, MatSlot.SECONDARY, 0, false, true,
                        12, -20, 23, 72, 22, 0, 48, 62, 48, 12, 0),
                new Part(Shape.VENT_GRILLE, MatSlot.SECONDARY, 0, false, false,
                        0, -15, 27, 14, 0, 0, 88, 64, 78, 30, 0)
        ));
    }

    private static HelmetDesign buildCyberVisor() {
        return shell(map(
                ROUNDNESS, 98,
                CROWN_DOME, 96,
                CROWN_HEIGHT, 104,
                FACE_TAPER, 16,
                JAW_TAPER, 32,
                CHIN_POINT, 24,
                FACE_SLANT, 16,
                CHEEK_INSET, 34,
                NOSE_RIDGE, 6,
                BROW_OVERHANG, 16,
                BROW_ANGLE, -10,
                COVERAGE, 0,
                NECK_FLARE, 12,
                NECK_DROP, 22,
                BACK_DROP, 28,
                SCALE, 104,
                VISOR_STYLE, 3,
                VISOR_WIDTH, 94,
                VISOR_HEIGHT, 66,
                VISOR_Y, 3,
                VISOR_RECESS, 22,
                VISOR_GLOW, 92,
                TRIM_STYLE, 3,
                FINISH, 4,
                WEAR, 0,
                PRIMARY_COLOR, 0x192130,
                SECONDARY_COLOR, 0x111622,
                TRIM_COLOR, 0x3D6288,
                VISOR_COLOR, 0x2AF4FF
        ), List.of(
                new Part(Shape.DOME, MatSlot.SECONDARY, 0, false, true,
                        27, 2, -2, 0, 0, 0, 48, 92, 92, 0, 0),
                new Part(Shape.GLOW_OPTIC, MatSlot.VISOR, 0x2AF4FF, true, true,
                        29, 2, -2, 0, 90, 0, 62, 62, 42, 0, 0)
        ));
    }

    private static HelmetDesign buildWarlord() {
        return shell(map(
                ROUNDNESS, 72,
                CROWN_DOME, 82,
                CROWN_HEIGHT, 108,
                FACE_TAPER, 40,
                JAW_TAPER, 50,
                CHIN_POINT, 38,
                FACE_SLANT, 14,
                CHEEK_INSET, 62,
                NOSE_RIDGE, 58,
                BROW_OVERHANG, 48,
                BROW_ANGLE, 46,
                COVERAGE, 0,
                NECK_FLARE, 88,
                NECK_DROP, 66,
                BACK_DROP, 82,
                SCALE, 108,
                VISOR_STYLE, 6,
                VISOR_WIDTH, 76,
                VISOR_HEIGHT, 32,
                VISOR_Y, 5,
                VISOR_RECESS, 54,
                VISOR_GLOW, 45,
                TRIM_STYLE, 5,
                FINISH, 1,
                WEAR, 42,
                PRIMARY_COLOR, 0x23252C,
                SECONDARY_COLOR, 0x7E1D24,
                TRIM_COLOR, 0xE8B243,
                VISOR_COLOR, 0xFF6428
        ), List.of(
                // Swept horned kuwagata crest
                new Part(Shape.CRESCENT_ARC, MatSlot.TRIM, 0, false, false,
                        0, 25, 29, -14, 0, 0, 152, 118, 95, 42, 65),
                new Part(Shape.HORN_SPIKE, MatSlot.TRIM, 0, false, true,
                        18, 22, 16, -24, 22, 34, 110, 170, 110, 88, 72),
                // Fierce fanged lower jaw guard
                new Part(Shape.BEVEL_PLATE, MatSlot.SECONDARY, 0, false, false,
                        0, -17, 27, 16, 0, 0, 106, 72, 74, 38, 14)
        ));
    }

    private static HelmetDesign buildBlankDome() {
        return shell(map(
                ROUNDNESS, 85,
                CROWN_DOME, 85,
                CROWN_HEIGHT, 104,
                FACE_TAPER, 12,
                JAW_TAPER, 18,
                CHIN_POINT, 10,
                FACE_SLANT, 0,
                CHEEK_INSET, 15,
                NOSE_RIDGE, 0,
                BROW_OVERHANG, 10,
                BROW_ANGLE, 0,
                COVERAGE, 0,
                NECK_FLARE, 10,
                NECK_DROP, 18,
                BACK_DROP, 24,
                SCALE, 104,
                VISOR_STYLE, 1,
                VISOR_WIDTH, 66,
                VISOR_HEIGHT, 30,
                VISOR_Y, 4,
                VISOR_RECESS, 40,
                VISOR_GLOW, 15,
                TRIM_STYLE, 0,
                FINISH, 1,
                WEAR, 10,
                PRIMARY_COLOR, 0x7A8798,
                SECONDARY_COLOR, 0x2A323D,
                TRIM_COLOR, 0xB8C5D6,
                VISOR_COLOR, 0x101722
        ), List.of());
    }

    /** Generates a chaotic yet cohesive sculpted helmet combination. */
    public static HelmetDesign randomize(RandomSource rand) {
        int[] raw = new int[ShellDial.values().length];
        for (ShellDial dial : ShellDial.values()) {
            raw[dial.ordinal()] = dial.initial;
        }
        raw[ROUNDNESS.ordinal()] = 20 + rand.nextInt(80);
        raw[CROWN_DOME.ordinal()] = 30 + rand.nextInt(70);
        raw[CROWN_HEIGHT.ordinal()] = 92 + rand.nextInt(32);
        raw[CROWN_POINT.ordinal()] = rand.nextBoolean() ? rand.nextInt(65) : 0;
        raw[CROWN_RIDGE.ordinal()] = rand.nextInt(75);
        raw[FACE_TAPER.ordinal()] = rand.nextInt(68);
        raw[JAW_TAPER.ordinal()] = rand.nextInt(82);
        raw[CHIN_POINT.ordinal()] = rand.nextInt(78);
        raw[FACE_SLANT.ordinal()] = -20 + rand.nextInt(70);
        raw[CHEEK_INSET.ordinal()] = rand.nextInt(90);
        raw[NOSE_RIDGE.ordinal()] = rand.nextInt(85);
        raw[BROW_OVERHANG.ordinal()] = rand.nextInt(78);
        raw[BROW_ANGLE.ordinal()] = -20 + rand.nextInt(75);
        raw[COVERAGE.ordinal()] = rand.nextInt(4) == 0 ? 1 : 0;
        raw[NECK_FLARE.ordinal()] = rand.nextInt(85);
        raw[NECK_DROP.ordinal()] = 15 + rand.nextInt(60);
        raw[BACK_DROP.ordinal()] = 20 + rand.nextInt(65);
        raw[VISOR_STYLE.ordinal()] = 1 + rand.nextInt(7);
        raw[VISOR_WIDTH.ordinal()] = 52 + rand.nextInt(44);
        raw[VISOR_HEIGHT.ordinal()] = 22 + rand.nextInt(54);
        raw[VISOR_Y.ordinal()] = -4 + rand.nextInt(14);
        raw[VISOR_RECESS.ordinal()] = 25 + rand.nextInt(65);
        raw[VISOR_GLOW.ordinal()] = rand.nextBoolean() ? 45 + rand.nextInt(55) : rand.nextInt(25);
        raw[TRIM_STYLE.ordinal()] = rand.nextInt(6);
        raw[FINISH.ordinal()] = rand.nextInt(5);
        raw[WEAR.ordinal()] = rand.nextInt(80);

        int[] palette = {
                0x8B1D20, 0x20242C, 0xB8C2CE, 0x4E5C45, 0x1E3A5F, 0x6B2D5C, 0xEAEEF4, 0xA85828
        };
        int[] trims = {0xC98850, 0xE8B243, 0xD2DDE8, 0x38D6FF, 0xFF4C3B, 0x8F9AA8};
        int[] visors = {0x0C0F16, 0x2AF4FF, 0xFFB02E, 0xFF2E4C, 0x55FF88};
        raw[PRIMARY_COLOR.ordinal()] = palette[rand.nextInt(palette.length)];
        raw[SECONDARY_COLOR.ordinal()] = 0x14171E + rand.nextInt(0x161616);
        raw[TRIM_COLOR.ordinal()] = trims[rand.nextInt(trims.length)];
        raw[VISOR_COLOR.ordinal()] = raw[VISOR_GLOW.ordinal()] > 30
                ? visors[1 + rand.nextInt(visors.length - 1)] : visors[0];

        QuickPart[] pool = QuickPart.values();
        int count = 2 + rand.nextInt(3);
        List<Part> parts = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            parts.add(pool[rand.nextInt(pool.length)].create());
        }
        return HelmetDesign.create(raw, parts);
    }

    private HelmetPresets() {}
}

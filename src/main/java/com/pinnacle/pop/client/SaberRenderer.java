package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.pinnacle.pop.client.fx.SaberFx;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberTuning.Dial;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The grip origin is the palm. Epic Fight maps local +Y to the tool joint's -Z axis. */
public final class SaberRenderer extends BlockEntityWithoutLevelRenderer {
    private static final int GRAPHITE = 0x252638, STEEL = 0x778298, GOLD = 0xEEAB45, IVORY = 0xF3F3E1;
    private static final Matrix4f SCRATCH_MAT = new Matrix4f();
    private static final Vector3f SCRATCH_VEC = new Vector3f();
    private static final float[] X = new float[9], Z = new float[9];
    private static final float[] SHADE = {.84f, 1, .73f, .54f, .69f, .87f, 1, .61f};
    static {
        for (int i = 0; i <= 8; i++) {
            X[i] = Mth.cos((i + .5f) * Mth.PI / 4);
            Z[i] = Mth.sin((i + .5f) * Mth.PI / 4);
        }
    }

    private static SaberRenderer renderer;

    public static SaberRenderer instance() {
        if (renderer == null) renderer = new SaberRenderer(Minecraft.getInstance());
        return renderer;
    }

    private SaberRenderer(Minecraft mc) {
        super(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext view, PoseStack ps,
                             MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof SaberItem saber)) return;
        if (com.pinnacle.pop.entity.ReturningSaber.away(stack) && (view.firstPerson()
                || view==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || view==ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) return;
        Design design = saber.design;
        SaberStyle style = SaberStyle.read(stack);
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        float time = mc.level == null ? 0 : (mc.level.getGameTime() % 24000) + partial;
        boolean gui = view == ItemDisplayContext.GUI;
        boolean staff = design == Design.VESPER;
        float extension = gui ? (SaberItem.lit(stack) ? 1 : 0) : SaberFx.extension(stack, partial);

        ps.pushPose();
        ps.translate(.5, .5, .5);
        if (gui || view == ItemDisplayContext.FIXED || view == ItemDisplayContext.GROUND) {
            ps.mulPose(Axis.ZP.rotationDegrees(-43));
            ps.mulPose(Axis.YP.rotationDegrees(-22));
            float size = staff ? .40f : design == Design.CINDERWAKE ? .51f : .64f;
            size /= Math.max(1f, style.fine().scale(Dial.LENGTH));
            if (view == ItemDisplayContext.GROUND) size *= .54f;
            ps.scale(size, size, size);
            ps.translate(0, staff ? -.02 : -.63 * style.fine().scale(Dial.LENGTH), 0);
        } else if (view.firstPerson()) {
            // Static item transform for vanilla hands. Body renderers use third-person item transforms.
            ps.mulPose(Axis.XP.rotationDegrees(-30));
            ps.scale(.7f, .7f, .7f);
        } else if (design == Design.CINDERWAKE) {
            ps.mulPose(Axis.YP.rotationDegrees(84));
        }

        if (view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            float reach = com.pinnacle.pop.client.fx.ForceVisuals.alignBlade(ps, stack, partial);
            if (reach > 0) {
                // Keep the grip fixed while the energized blade flares past the crossing.
                float flare = switch (design) {
                    case SOLSTICE, DARKSABER -> (reach - .245f) / 1.30f;
                    case CINDERWAKE -> (reach - .325f) / 1.52f;
                    case VESPER -> (reach - .445f) / 1.13f;
                };
                extension *= Mth.clamp(flare / style.fine().scale(Dial.LENGTH), 1, 1.56f);
            }
        }
        float thickness = gui ? (staff ? 2.35f : 1.85f) : 1;
        float motion = design == Design.DARKSABER && !gui ? SaberFx.motion(stack, partial) : 0;
        renderSaber(ps, buffers, design, style, time, thickness, extension, motion, saber.form==com.pinnacle.pop.item.SaberForm.MERIDIAN, gui ? PREVIEW : light);
        ps.popPose();
    }

    // Inventory and workshop previews retain their authored colors independent of world lighting.
    static final int PREVIEW = -1;

    /** A projected blade in emitter-local space. No held weapon, audio or combat state. */
    public static void projection(PoseStack ps, MultiBufferSource buffers, int hot, int rim, float time, float length) {
        if (length<=0) return;
        new Mesh(ps, buffers.getBuffer(Layers.SOLID), 1, Design.SOLSTICE, SaberStyle.DEFAULT, 0, PREVIEW)
                .blade(0, length, .021f, hot, rim, time, 1, false);
        var halo=new Mesh(ps, buffers.getBuffer(Layers.GLOW), 1, Design.SOLSTICE, SaberStyle.DEFAULT, 0, PREVIEW);
        halo.emissive=true;
        halo.blade(0, length, .021f, hot, rim, time, 1, true);
    }

    static void renderSaber(PoseStack ps, MultiBufferSource buffers, Design design, SaberStyle style, float time,
                            float thickness, float extension, float charge,boolean meridian, int hiltLight) {
        time *= style.fine().scale(Dial.RATE);
        var body = new Mesh(ps, buffers.getBuffer(hiltLight == PREVIEW ? Layers.SOLID : Layers.HILT),
                thickness, design, style, charge, hiltLight);
        switch (design) {
            case SOLSTICE, DARKSABER -> {
                if (design == Design.DARKSABER) body.darkHilt();
                else body.solstice();
                if(meridian) {
                    body.tube(-.445f,-.239f,.062f,.068f,0x12334B);
                    for(int i=0;i<4;i++) body.band(-.42f+i*.038f,.071f,.015f,STEEL);
                    body.band(-.458f,.079f,.034f,GOLD);
                    body.tube(-.49f,-.458f,.035f,.079f,IVORY);
                }
            }
            case CINDERWAKE -> body.cinderwake();
            case VESPER -> body.vesper(time);
        }
        body.hardware(design);
        if (extension > .01f) {
            new Mesh(ps, buffers.getBuffer(Layers.SOLID), thickness, design, style, charge, PREVIEW)
                    .blades(design, time, extension, false);
            new Mesh(ps, buffers.getBuffer(Layers.GLOW), thickness, design, style, charge, PREVIEW).blades(design, time, extension, true);
        }
    }

    private static final class Mesh {
        private final PoseStack ps;
        private final VertexConsumer out;
        private boolean emissive;
        private final int hiltLight;
        private final Vector3f normal;
        private final Vector3f reflection=new Vector3f();
        private final float width;

        private final SaberStyle style;
        private final int hot, rim;
        private final float charge;

        Mesh(PoseStack ps, VertexConsumer out, float width, Design design, SaberStyle style, float charge, int hiltLight) {
            this.hiltLight = hiltLight;
            this.normal = hiltLight == PREVIEW ? null : new Vector3f();
            this.style = style;
            this.hot = style.color(design);
            this.rim = style.edge(design);
            this.charge = charge;
            this.ps = ps;
            this.out = out;
            this.width = width;
        }

        private int bands(int nativeCount) {
            int n = style.fine().get(Dial.BANDS);
            return n == 0 ? nativeCount : n;
        }

        void darkHilt() {
            // Flattened black spine, transverse grip ribs and split emitter cheeks.
            var d = style.fine();
            float base = d.get(Dial.POMMEL) == 0 ? -.262f : -.216f;
            if (style.grip() >= 4) sleeve(base, .105f);
            else {
                ps.pushPose();
                ps.scale(1.15f, 1, .79f);
                band(base, .057f, .12f-base, GRAPHITE);
                int count = bands(10);
                for (int i=0; i<count; i++) {
                    float pitch = (.059f-base)/count;
                    band(base+.006f+i*pitch, .063f, pitch*.43f*d.scale(Dial.RIB), 0x343943);
                }
                band(base, .067f, .018f, STEEL);
                band(base+.019f, .065f, .007f, 0x537186);
                band(.066f, .068f, .039f, 0x454957);
                stud(.086f, .063f, 0, hot);
                ps.popPose();
            }
            band(.101f, .074f, .035f, GRAPHITE);
            if (d.get(Dial.CROWN) >= 6) return;
            ps.pushPose();
            ps.scale(1.27f,1,.74f);
            tube(.132f,.17f,.064f,.078f,STEEL);
            band(.17f,.078f,.074f,GRAPHITE);
            band(.17f,.08f,.009f,0x537186);
            band(.229f,.081f,.012f,STEEL);
            if (d.get(Dial.CROWN) == 0) {
                rails(2,.15f,.261f,.072f,.014f,.041f,0x424957);
                for (int i=0;i<3;i++) band(.187f+.013f*i,.079f,.005f,0x535C68);
            }
            ps.popPose();
        }

        void solstice() {
            // Fluted midnight wrap under split porcelain vanes and brass retaining bands.
            if (style.grip()>=4) sleeve(style.fine().get(Dial.POMMEL)==0 ? -.265f : -.216f,.093f);
            else {
                tube(-.245f, .19f, .060f, .069f, 0x12334B);
                tube(-.27f, -.22f, .042f, .078f, GOLD);
                tube(-.22f, -.176f, .078f, .065f, IVORY);
                for (int i = 0; i < bands(5); i++) band(-.148f + i * .23f / bands(5), .066f, .06f / bands(5) * style.fine().scale(Dial.RIB), 0x537186);
            }
            band(.091f, .076f, .023f, GOLD);
            if (style.fine().get(Dial.CROWN)>=6) band(.111f,.075f,.025f,STEEL);
            else {
                tube(.114f, .184f, .077f, .092f, IVORY);
                tube(.184f, .242f, .08f, .057f, 0x36465C);
                band(.209f, .083f, .012f, hot);
                band(.238f, .058f, .012f, GOLD);
            }
            for (int i = 0; i < 3 && style.fine().get(Dial.CROWN) == 0; i++) {
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(i * 120));
                ps.translate(.076f * width * style.fine().scale(Dial.HILT), .144, 0);
                ps.mulPose(Axis.ZP.rotationDegrees(-10));
                tube(0, .18f, .033f, .01f, IVORY);
                tube(.134f, .165f, .022f, .016f, GOLD);
                ps.popPose();
            }
        }

        void cinderwake() {
            if (style.grip()>=4) sleeve(style.fine().get(Dial.POMMEL)==0 ? -.43f : -.384f,.147f);
            else {
                tube(-.415f, .245f, .062f, .083f, GRAPHITE);
                tube(-.46f, -.39f, .045f, .085f, STEEL);
                band(-.411f, .085f, .019f, 0xE16C35);
                for (int i = 0; i < bands(8); i++) band(-.35f + i * .488f / bands(8), .079f, .248f / bands(8) * style.fine().scale(Dial.RIB), 0x494350);
            }
            band(.145f, .09f, .03f, 0xC86432);
            if (style.fine().get(Dial.CROWN)>=6) band(.17f,.08f,.046f,GRAPHITE);
            else {
                tube(.17f, .264f, .093f, .127f, 0x4C5362);
                tube(.264f, .329f, .125f, .079f, GRAPHITE);
                band(.303f, .10f, .015f, hot);
            }
            for (int sign = -1; sign <= 1; sign += 2) {
                ps.pushPose();
                ps.translate(0, .216, 0);
                ps.mulPose(Axis.ZP.rotationDegrees(78 * sign));
                tube(.066f, .195f, .079f, .054f, 0xA44E31);
                tube(.169f, .235f, .065f, .074f, GRAPHITE);
                band(.217f, .075f, .014f, 0xFFAE45);
                ps.popPose();
            }
        }

        void vesper(float time) {
            if (style.grip()<4) tube(-.39f, .39f, .053f, .053f, 0x271D40);
            for (int side = 0; side < 2; side++) {
                ps.pushPose();
                ps.mulPose(Axis.XP.rotationDegrees(side * 180));
                int color = side == 0 ? hot : rim;
                if(style.grip()>=4) sleeve(0,.211f);
                else for (int i = 0; i < bands(4); i++) band(.03f + i * .20f / bands(4), .063f, .088f / bands(4) * style.fine().scale(Dial.RIB), 0x614879);
                tube(.205f, .275f, .077f, .064f, 0xD8B1FF);
                band(.27f, .068f, .024f, GOLD);
                if (style.fine().get(Dial.CROWN)>=6) band(.29f,.068f,.045f,STEEL);
                else {
                    tube(.298f, .393f, .069f, .10f, 0x483657);
                    band(.372f, .104f, .016f, color);
                    tube(.393f, .451f, .092f, .058f, GOLD);
                }
                // Three detached crystal petals orbit each emitter in opposite directions.
                for (int i = 0; i < 3 && style.fine().get(Dial.CROWN) == 0; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i * 120 + time * 3));
                    ps.translate(.122f * width * style.fine().scale(Dial.HILT), .414f, 0);
                    tube(-.083f, 0, 0, .031f, 0xE9D1FA);
                    tube(0, .104f, .031f, 0, color);
                    ps.popPose();
                }
                ps.popPose();
            }
        }

        // Raised strips have a flattened octagonal section with two bevels along the crown.
        private void rails(int count, float from, float to, float radius, float depth, float breadth, int color) {
            for (int i=0;i<count;i++) {
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(i*360f/count));
                ps.translate(radius*width*style.fine().scale(Dial.HILT),0,0);
                ps.scale(1,1,breadth/depth);
                tube(from,to,depth,depth,color);
                ps.popPose();
            }
        }

        private void stud(float y,float radius,float angle,int face) {
            float scale=width*style.fine().scale(Dial.HILT);
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(angle));
            ps.translate(0,y,radius*scale);
            ps.mulPose(Axis.XP.rotationDegrees(90));
            tube(-.012f*scale,.009f*scale,.022f,.019f,STEEL);
            band(.009f*scale,.014f,.007f*scale,face);
            ps.popPose();
        }

        private void sleeve(float low,float high) {
            int grip=style.grip();
            float end=high-.042f;
            band(low,.061f,high-low,grip==5 ? GRAPHITE : STEEL);
            if (grip==5) {
                int count=bands(9);
                float pitch=(end-low)/count;
                for(int i=0;i<count;i++) {
                    float y=low+pitch*i;
                    float h=pitch*Math.min(.92f,.62f*style.fine().scale(Dial.RIB));
                    tube(y,y+.28f*h,.063f,.077f,GRAPHITE);
                    band(y+.28f*h,.077f,h*.47f,GRAPHITE);
                    tube(y+.75f*h,y+h,.077f,.063f,GRAPHITE);
                }
            } else {
                int count=bands(grip==6 ? 8 : 6);
                float w=Math.min(.076f/count*3,.021f*style.fine().scale(Dial.RIB));
                rails(count,low+.008f,end,.063f,.011f,w,grip==6 ? GOLD : GRAPHITE);
                if (grip==4 || grip==7)
                    rails(count,low+.018f,end-.01f,.073f,.006f,w*.52f,grip==4 ? GRAPHITE : STEEL);
            }
            band(low,.074f,.009f,STEEL);
            band(end,.076f,.009f,grip==6 ? GOLD : STEEL);
            band(end+.009f,.068f,.033f,grip==7 ? GRAPHITE : STEEL);
            stud(end+.025f,.066f,25,grip==6 ? GRAPHITE : hot);
        }

        private void classicCollar(int type,float y) {
            float radius=.086f*style.fine().scale(Dial.COLLAR_SIZE);
            ps.pushPose();
            ps.translate(0,y,0);
            band(-.038f,radius,.065f,type==8 ? GOLD : STEEL);
            band(-.04f,radius+.005f,.008f,GRAPHITE);
            band(.022f,radius+.005f,.008f,GRAPHITE);
            switch(type) {
                case 6 -> {
                    // Projecting clamp and a row of brass contacts.
                    ps.pushPose();
                    ps.translate(0,0,radius*.94f*width*style.fine().scale(Dial.HILT));
                    ps.scale(1,1,.62f);
                    band(-.046f,.042f,.086f,GRAPHITE);
                    for(int i=0;i<6;i++) band(-.04f+i*.013f,.045f,.007f,GOLD);
                    ps.popPose();
                }
                case 7 -> {
                    for(int i=0;i<4;i++) band(-.029f+i*.012f,radius+.01f-i*.003f,.008f,GOLD);
                }
                case 8 -> {
                    band(-.02f,radius+.003f,.03f,GRAPHITE);
                    stud(-.005f,radius,0,hot);
                    stud(-.005f,radius,180,GOLD);
                }
                case 9 -> rails(12,-.03f,.02f,radius*.94f,.009f,.012f,GRAPHITE);
            }
            ps.popPose();
        }

        private void classicEmitter(int type) {
            var d=style.fine();
            float length=d.scale(Dial.FIN_LENGTH);
            float flare=(d.get(Dial.SPLAY)-10)*.00048f;
            int n=d.get(Dial.FINS);
            band(-.116f,.073f,.024f,STEEL);
            band(-.096f,.078f,.012f,GRAPHITE);
            // A recessed inner bore keeps the blade socket at the native attachment point.
            band(-.085f,.046f,.091f,GRAPHITE);
            switch(type) {
                case 6 -> {
                    float top=.062f*length;
                    slope=(.052f+flare)*length/(.08f*width*d.scale(Dial.HILT));
                    tube(-.084f,top,.078f,.079f,STEEL);
                    band(top,.081f,.008f,IVORY);
                    band(top+.008f,.065f,.003f,GRAPHITE);
                    slope=0;
                    stud(-.047f,.078f,0,0xC32720);
                    rails(n,-.08f,-.065f,.077f,.006f,.011f,GRAPHITE);
                }
                case 7 -> {
                    band(-.08f,.05f,.058f,GOLD);
                    band(-.065f,.053f,.01f,GRAPHITE);
                    tube(-.033f,.002f,.048f,.10f+flare,STEEL);
                    band(.002f,.102f+flare,.018f*length,STEEL);
                    band(.002f+.018f*length,.076f,.008f,GRAPHITE);
                    rails(n,-.029f,-.012f,.058f,.009f,.009f,GOLD);
                }
                case 8 -> {
                    tube(-.084f,-.02f,.079f,.064f,GOLD);
                    rails(n,-.08f,-.026f,.069f,.008f,.011f,GRAPHITE);
                    tube(-.02f,.039f*length,.063f,.092f+flare,GOLD);
                    band(.039f*length,.095f+flare,.01f,STEEL);
                    band(.039f*length+.01f,.074f,.006f,GRAPHITE);
                }
                case 9 -> {
                    band(-.082f,.078f,.085f,GRAPHITE);
                    band(-.031f,.082f,.012f,STEEL);
                    band(.003f,.065f,.016f,GOLD);
                    rails(2,-.076f,.082f*length,.073f,.018f,.048f+flare,GRAPHITE);
                    rails(2,-.051f,.07f*length,.09f,.005f,.014f,STEEL);
                    rails(n,-.079f,-.056f,.075f,.009f,.014f,STEEL);
                }
            }
        }

        private void classicCap(int type,boolean staff) {
            band(.024f,.079f,.069f,STEEL);
            band(.032f,.081f,.01f,GRAPHITE);
            switch(type) {
                case 6 -> {
                    band(.093f,.082f,.013f,GRAPHITE);
                    band(.106f,.063f,.015f,STEEL);
                    if (!staff) {
                        // A closed folding bail anchored on both sides of the end plate.
                        rails(2,.116f,.176f,.037f,.009f,.009f,STEEL);
                        ps.pushPose();
                        ps.translate(0,.176f,0);
                        ps.mulPose(Axis.ZP.rotationDegrees(90));
                        float span=.04f*width*style.fine().scale(Dial.HILT);
                        tube(-span,span,.009f,.009f,STEEL);
                        ps.popPose();
                    }
                }
                case 7 -> {
                    rails(8,.047f,.106f,.081f,.018f,.022f,STEEL);
                    band(.093f,.073f,.023f,GRAPHITE);
                    band(.116f,.051f,.012f,GOLD);
                }
                case 8 -> {
                    tube(.06f,.112f,.081f,.058f,GOLD);
                    band(.112f,.06f,.01f,GRAPHITE);
                    tube(.122f,.14f,.055f,.026f,GOLD);
                }
                case 9 -> {
                    band(.045f,.084f,.067f,GRAPHITE);
                    for(int i=0;i<3;i++) band(.05f+i*.021f,.086f,.007f,STEEL);
                    band(.112f,.063f,.008f,STEEL);
                    band(.12f,.045f,.003f,GRAPHITE);
                    band(.123f,.022f,.003f,hot);
                }
            }
            if(staff) band(.092f,.071f,.08f,STEEL);
        }

        // Build in emitter space so Vesper can mirror both sets of fittings.
        void hardware(Design design) {
            float mouth = switch (design) {
                case SOLSTICE, DARKSABER -> .245f;
                case CINDERWAKE -> .325f;
                case VESPER -> .445f;
            };
            var dials = style.fine();
            int crown = dials.get(Dial.CROWN);
            int guard = dials.get(Dial.COLLAR);
            for (int side = 0; side < (design == Design.VESPER ? 2 : 1); side++) {
                ps.pushPose();
                ps.mulPose(Axis.XP.rotationDegrees(side * 180));
                ps.translate(0, mouth, 0);
                if (guard>=6) classicCollar(guard,design==Design.CINDERWAKE ? -.19f : -.139f);
                else if (guard != 0) {
                    float r = .16f * dials.scale(Dial.COLLAR_SIZE);
                    float y = design == Design.CINDERWAKE ? -.19f : -.13f;
                    tube(y, y+.025f, .085f, r, GRAPHITE);
                    band(y+.025f, r, .012f, GOLD);
                    if (guard == 4 || guard == 5) {
                        int teeth=guard==4?2:10;
                        for (int i=0;i<teeth;i++) {
                            ps.pushPose();
                            ps.mulPose(Axis.YP.rotationDegrees(360f*i/teeth));
                            ps.translate(0,y+.019f,0);
                            ps.mulPose(Axis.ZP.rotationDegrees(guard==4?72:58));
                            float span=r*(guard==4?1.82f:1.23f);
                            tube(.045f,span,.036f,.018f,STEEL);
                            band(span-.034f,.022f,.012f,GOLD);
                            tube(span,span+.022f,.019f,.006f,guard==4?hot:GRAPHITE);
                            ps.popPose();
                        }
                    } else if (guard == 2) {
                        tube(y+.037f, y+.105f, r, .09f, STEEL);
                        band(y+.087f, .108f, .009f, hot);
                    } else {
                        tube(y+.037f, y+.05f, r, .086f, STEEL);
                        if (guard == 3) {
                            band(y-.034f, r*.84f, .02f, GRAPHITE);
                            band(y-.03f, r*.85f, .01f, hot);
                        }
                    }
                }
                if (crown>=6) classicEmitter(crown);
                else if (crown != 0) {
                    float scale = width * dials.scale(Dial.HILT);
                    int n = dials.get(Dial.FINS);
                    band(-.066f, .108f, .036f, GRAPHITE);
                    band(-.045f, .11f, .01f, GOLD);
                    for (int i = 0; i < n; i++) {
                        ps.pushPose();
                        ps.mulPose(Axis.YP.rotationDegrees(360f*i/n));
                        ps.translate(.092f*scale, -.05f, 0);
                        ps.mulPose(Axis.ZP.rotationDegrees(-dials.get(Dial.SPLAY)));
                        float h = .185f*dials.scale(Dial.FIN_LENGTH);
                        if (crown == 1) {
                            tube(0, h*.62f, .034f, .025f, STEEL);
                            tube(h*.62f, h, .026f, 0, GOLD);
                            band(h*.5f, .031f, .013f, hot);
                        } else if (crown == 2) {
                            ps.scale(1, 1, 6f/n);
                            tube(0, h, .036f, .03f, GRAPHITE);
                            band(h-.025f, .033f, .012f, hot);
                            band(h, .032f, .01f, GOLD);
                        } else if (crown==4) {
                            tube(0,h*.4f,.032f,.034f,STEEL);
                            for (int sign:new int[]{-1,1}) {
                                ps.pushPose();
                                ps.translate(0,h*.34f,sign*.014f*scale);
                                ps.mulPose(Axis.XP.rotationDegrees(sign*9));
                                tube(0,h*.58f,.019f,.01f,GOLD);
                                tube(h*.58f,h*.66f,.01f,0,STEEL);
                                ps.popPose();
                            }
                        } else if (crown==5) {
                            tube(0,h,.026f,.018f,GRAPHITE);
                            for (int ring=1;ring<=3;ring++)
                                band(h*ring*.22f,.032f,h*.075f,ring==2?hot:STEEL);
                            tube(h*.85f,h,.028f,.023f,GOLD);
                        } else {
                            tube(0, h*.38f, .012f, .039f, rim);
                            tube(h*.38f, h, .039f, 0, hot);
                        }
                        ps.popPose();
                    }
                }
                ps.popPose();
            }
            int cap = dials.get(Dial.POMMEL);
            if (cap == 0) return;
            ps.pushPose();
            // The staff has two emitters and no free end. Fit the ornament to its central coupler.
            boolean staff = design == Design.VESPER;
            ps.translate(0, staff ? .086 : design.oneHanded() ? -.21 : -.38, 0);
            ps.mulPose(Axis.XP.rotationDegrees(180));
            band(0, .088f, .024f, GOLD);
            if (cap>=6) classicCap(cap,staff);
            else if (cap == 4) {
                tube(.024f,.06f,.082f,.115f,STEEL);
                band(.06f,.115f,.055f,GRAPHITE);
                band(.08f,.117f,.012f,GOLD);
                tube(.115f,.154f,.115f,.06f,STEEL);
            } else if (cap == 5) {
                band(.024f,.074f,.112f,GRAPHITE);
                for (int i=0;i<3;i++) {
                    band(.033f+i*.035f,.083f,.016f,hot);
                    band(.049f+i*.035f,.095f,.012f,STEEL);
                }
                tube(.136f,.162f,.09f,.045f,GOLD);
            } else if (cap == 1) {
                tube(.024f, .078f, .08f, .111f, STEEL);
                band(.078f, .112f, .014f, hot);
                tube(.092f, .153f, .111f, .071f, GRAPHITE);
                tube(.153f, .17f, .071f, .028f, GOLD);
            } else if (cap == 2) {
                tube(.024f, .064f, .088f, .115f, GRAPHITE);
                band(.064f, .115f, .012f, GOLD);
                tube(.076f, staff ? .17f : .235f, .115f, staff ? .055f : 0, STEEL);
            } else {
                band(.024f, .079f, .126f, hot);
                for (int i = 0; i < 6; i++) {
                    ps.pushPose();
                    ps.mulPose(Axis.YP.rotationDegrees(i*60));
                    ps.translate(.082f*width*dials.scale(Dial.HILT), 0, 0);
                    band(.02f, .015f, .13f, GRAPHITE);
                    ps.popPose();
                }
                band(.15f, .095f, .026f, GOLD);
            }
            ps.popPose();
        }

        void band(float y, float radius, float length, int color) {
            tube(y, y + length, radius, radius, color);
        }

        void tube(float from, float to, float r0, float r1, int color) {
            boolean luminous=color==hot || color==rim;
            boolean wrap=color==0x12334B || color==0x271D40 || color==GRAPHITE && to-from>.35f;
            int material=luminous?6:wrap?5:0;
            if (!luminous) {
                boolean inlay = switch (color) {
                    case GOLD, 0xE16C35, 0xC86432, 0xA44E31, 0xFFAE45, 0xD8B1FF, 0x537186, 0x614879, 0x494350 -> true;
                    default -> false;
                };
                boolean light = color == IVORY || color == STEEL || color == 0x483657 || color == 0x4C5362;
                if (!wrap) {
                    material=switch(style.finish()) {
                        case 1 -> inlay?1:3;
                        case 2 -> inlay?0:4;
                        case 3 -> inlay?6:3;
                        case 4 -> inlay?3:7;
                        case 5 -> inlay?0:2;
                        case 6 -> inlay?1:2;
                        case 7 -> inlay?7:3;
                        case 8,9,10,11,13,14 -> inlay?7:light?4:3;
                        case 12 -> inlay?7:light?2:3;
                        case 15 -> inlay?0:3;
                        default -> color==GOLD?1:color==IVORY?4:color==GRAPHITE?3:0;
                    };
                    if (inlay && style.fine().get(Dial.ACCENT)>=0) material=7;
                }
                if (inlay && style.fine().get(Dial.ACCENT) >= 0)
                    color = Mth.hsvToRgb(style.fine().get(Dial.ACCENT) / 360f, .72f, 1);
                else color = switch (style.finish()) {
                    case 0 -> color;
                    case 1 -> inlay ? 0xEDBC68 : light ? 0x404059 : 0x191828;
                    case 2 -> inlay ? 0x6282A0 : light ? 0xFFFFFF : 0xD2E6EA;
                    case 4 -> inlay?0x586274:light?0xF3FAFF:0xA6B6C2;
                    case 5 -> inlay?0xCBD6DC:light?0xFFAD77:0x8B4834;
                    case 6 -> inlay?0xFFE18E:light?0xC18A52:0x593F34;
                    case 7 -> inlay?0xD1ECFF:light?0x485774:0x171C29;
                    case 8 -> inlay?0xFFD499:light?0xE13342:0x421623;
                    case 9 -> inlay?0xBCDFFF:light?0x3873F8:0x132446;
                    case 10 -> inlay?0xFFCB79:light?0x35B38A:0x123532;
                    case 11 -> inlay?0xFFD2F0:light?0xAD75EB:0x311C4C;
                    case 12 -> inlay?0xFFEAD7:light?0xFFAF98:0x6F3E42;
                    case 13 -> inlay?0xE1FFFF:light?0x39D5EA:0x164159;
                    case 14 -> inlay?0x37343A:light?0xFFCB38:0x5A361A;
                    case 15 -> inlay?0x858E9C:light?0x323641:0x11131B;
                    default -> inlay ? hot : light ? 0x6A577F : 0x241E30;
                };
            }
            surface=material;
            r0 *= width * style.fine().scale(Dial.HILT);
            r1 *= width * style.fine().scale(Dial.HILT);
            // Each facet of the tapered octagon has a constant outward normal.
            // The midpoint of the two unit radii lies on the flat face, inside the circumcircle.
            float taper = (r0 - r1) / Math.max(1e-6f, to - from);
            for (int i = 0; i < 8; i++) {
                if (normal != null) {
                    float nx = (X[i]+X[i+1])*.5f, nz = (Z[i]+Z[i+1])*.5f;
                    normal.set(nx, (nx*nx + nz*nz)*taper, nz).normalize();
                }
                int face = shade(color, SHADE[i]);
                // A thin moving key light also reads in the workshop and non-PBR packs.
                if (material!=4 && material!=5 && material!=6) {
                    reflection.set((X[i]+X[i+1])*.5f,taper*.85355f,(Z[i]+Z[i+1])*.5f);
                    ps.last().normal().transform(reflection).normalize();
                    float dot=Math.max(0,reflection.dot(-.47f,.32f,.82f));
                    float gloss=dot*dot;
                    gloss*=gloss;
                    gloss*=gloss;
                    gloss*=gloss;
                    face=glint(face,gloss*gloss*(material==7?.72f:material==3?.24f:.44f));
                }
                metal(X[i]*r0,from,Z[i]*r0,face,0,1);
                metal(X[i]*r1,to,Z[i]*r1,face,0,0);
                metal(X[i+1]*r1,to,Z[i+1]*r1,face,1,0);
                metal(X[i+1]*r0,from,Z[i+1]*r0,face,1,1);
            }
            if (normal != null) normal.set(0,-1,0);
            cap(from, r0, shade(color, .62f));
            if (normal != null) normal.set(-slope,1,0).normalize();
            cap(to, r1, color);
        }

        private void cap(float y, float r, int color) {
            if (r == 0) return;
            for (int i = 0; i < 8; i += 2) {
                metal(0,y,0,color,.5f,.5f);
                for (int j=i;j<=i+2;j++)
                    metal(X[j]*r,y,Z[j]*r,color,.5f+X[j]*.5f,.5f+Z[j]*.5f);
            }
        }

        // Eight material strips. Keep face coordinates inside the padding at each edge.
        private int surface;
        private float u,v,slope;
        private void metal(float x,float y,float z,int color,float s,float t) {
            u=.04f+.92f*s;
            v=(surface+.06f+.88f*t)/8;
            if(slope!=0 && y>-.084f) y+=slope*x;
            point(x,y,z,color,255);
        }

        void blades(Design d, float time, float extension, boolean glow) {
            emissive = glow;
            switch (d) {
                case DARKSABER -> darkBlade(time, extension, glow);
                case SOLSTICE -> blade(.245f, 1.30f, .038f, hot, rim, time, extension, glow);
                case CINDERWAKE -> {
                    blade(.325f, 1.52f, .056f, hot, rim, time, extension, glow);
                    for (int sign = -1; sign <= 1; sign += 2) {
                        ps.pushPose();
                        ps.translate(0, .216, 0);
                        ps.mulPose(Axis.ZP.rotationDegrees(78 * sign));
                        blade(.23f, .32f, .032f, style.crystal() == 0 ? style.fine().color(0xFF8531, false) : hot, rim, time, Mth.clamp(extension * 2 - 1, 0, 1), glow);
                        ps.popPose();
                    }
                }
                case VESPER -> {
                    blade(.445f, 1.13f, .037f, hot, style.crystal() == 0 ? style.fine().color(0x773DFF, true) : rim, time, extension, glow);
                    ps.pushPose();
                    ps.mulPose(Axis.XP.rotationDegrees(180));
                    blade(.445f, 1.13f, .037f, rim, style.crystal() == 0 ? style.fine().color(0xBE3DFF, false) : hot, time, extension, glow);
                    ps.popPose();
                }
            }
        }

        // The blade and its bevel share vertices. Both write depth, so the black
        // face survives shader packs that disable bloom or flatten vertex colors.
        private void darkBlade(float time, float extension, boolean glow) {
            var d = style.fine();
            float length = 1.30f * extension * d.scale(Dial.LENGTH);
            float radius = .068f * width * style.widthScale();
            float bevel = Mth.clamp(.14f / d.scale(Dial.CORE_WIDTH), .08f, .28f);
            float tip = Math.min(.21f * Math.max(.22f, d.scale(Dial.TIP)), length*.38f);
            float brightness = d.scale(Dial.GLOW);
            float halo = d.scale(Dial.HALO);
            if (glow && (brightness <= 0 || halo <= 0)) return;
            float surge = Math.max(charge, 4 * extension * Math.max(0, 1 - extension));
            float pulse = 1;
            if (glow) {
                pulse += d.scale(Dial.PULSE) * (.07f*Mth.sin(time*.63f) + .035f*Mth.sin(time*1.57f));
                halo *= pulse * (1 + .55f*surge) * switch (style.get(SaberStyle.Setting.HALO)) {
                    case 1 -> .54f;
                    case 2 -> 1.55f;
                    case 3 -> 1 + .42f*Mth.sin(time*.31f);
                    default -> 1;
                };
            }
            ps.pushPose();
            // One long spine and a curved cutting edge sweeping toward it.
            ps.translate(0,.243,0);
            for (int side=-1; side<=1; side+=2) {
                ps.pushPose();
                ps.scale(1,1,side);
                if (glow && width < 1.8f) {
                    float intensity = brightness * Math.min(1, length/.16f);
                    darkRifts(time, length-tip, radius, intensity, surge);
                    darkFlash(radius, intensity, pulse, surge);
                }
                float left=-.95f, right=.94f, y=0, z=.29f;
                for (int i=0;i<7;i++) {
                    float t=i/6f;
                    float nextY=length-tip+tip*t;
                    float l=-.82f+.14f*t*t;
                    float r=.76f-1.37f*t*t;
                    float depth=.26f-.21f*t*t;
                    float b=Math.min(bevel,(right-left)*.26f), nb=Math.min(bevel,(r-l)*.26f);
                    if (!glow) {
                        int face=i==6 ? hot : 0x05060B;
                        panel(left+b,right-b,y,z,l+nb,r-nb,nextY,depth,radius,face,face,255,255);
                        panel(left,left+b,y,z,l,l+nb,nextY,depth,radius,hot,hot,255,255);
                        panel(right-b,right,y,z,r-nb,r,nextY,depth,radius,hot,hot,255,255);
                        // Close the flanks with a dark central strip between two bright lips.
                        for (int sign=-1;sign<=1;sign+=2) {
                            float a=radius*(sign<0?left:right), c=radius*(sign<0?l:r);
                            float h=radius*z, k=radius*depth;
                            flank(a,y,h,c,nextY,k,.68f,1,hot);
                            flank(a,y,h,c,nextY,k,0,.68f,face);
                        }
                    } else if (side==1) {
                        float w=.94f*halo*(right-left), nw=.94f*halo*(r-l);
                        int inner=(int)(brightness*(166 + 58*surge)), outer=(int)(brightness*55);
                        panel(left-w,left-w*.27f,y,0,l-nw,l-nw*.27f,nextY,0,radius,rim,rim,0,outer);
                        panel(left-w*.27f,left,y,0,l-nw*.27f,l,nextY,0,radius,rim,hot,outer,inner);
                        panel(right,right+w*.27f,y,0,r,r+nw*.27f,nextY,0,radius,hot,rim,inner,outer);
                        panel(right+w*.27f,right+w,y,0,r+nw*.27f,r+nw,nextY,0,radius,rim,rim,outer,0);
                    }
                    left=l; right=r; y=nextY; z=depth;
                }
                ps.popPose();
            }
            if (!glow) {
                float z=.05f*radius;
                point(-.68f*radius,length,-z,hot,255);
                point(-.68f*radius,length,z,hot,255);
                point(-.61f*radius,length,z,hot,255);
                point(-.61f*radius,length,-z,hot,255);
            } else if (width < 1.8f && length > .1f) {
                darkSparks(time, length-tip, radius, brightness, surge);
                if (style.energy() != 0)
                    filaments(0, length-tip, radius*.74f, hot, rim, time, brightness);
            }
            ps.popPose();
        }

        // Short discharges run up alternate bevels. Endpoints track the tapered
        // face exactly, with a small depth bias to prevent flicker under shaders.
        private void darkRifts(float time, float span, float radius, float intensity, float surge) {
            for (int i=0; i<6; i++) {
                float age = Mth.frac(time*(.031f+.003f*i) + i*.381966f);
                float life = Mth.sin(age*Mth.PI);
                if (life < .01f) continue;
                float sign = (i&1)==0 ? -1 : 1;
                float start = .025f + .69f*age;
                float width = (.046f+.022f*surge)*(.65f+.35f*life);
                float edge = sign<0 ? -.95f : .94f, taper = sign<0 ? .13f : -.18f;
                float x=edge+taper*start, y=start*span, z=.307f-.03f*start;
                for (int j=1; j<=7; j++) {
                    float f=j/7f, t=start+f*.274f;
                    float wave=Mth.sin(f*Mth.PI);
                    float noise=Mth.sin(i*23.3f+j*13.91f+time*.54f)
                            + .64f*Mth.sin(j*3.35f-time*.38f+i);
                    float next=edge+taper*t-sign*wave*(.28f+noise*(.20f+.12f*surge));
                    float ny=t*span, nz=.307f-.03f*t;
                    int alpha=(int)(intensity*life*(213+42*surge));
                    panel(x-width,x+width,y,z,next-width,next+width,ny,nz,radius,hot,hot,alpha,alpha);
                    if (j==4) {
                        float fork=x-sign*(.18f+.19f*life);
                        panel(x-width,x+width,y,z,fork-.009f,fork+.009f,ny+span*.035f,nz,
                                radius,rim,hot,alpha*2/3,alpha);
                    }
                    x=next; y=ny; z=nz;
                }
            }
        }

        // Narrow transverse star at the blade throat. Keep each half on its
        // own face so the opaque core masks the far side at oblique angles.
        private void darkFlash(float radius, float intensity, float pulse, float surge) {
            float flare = style.fine().scale(Dial.FLARE);
            if (flare <= 0) return;
            float ray = radius * flare * pulse * (2.25f+1.35f*surge);
            float y=.032f, z=.326f*radius;
            int alpha = (int)(intensity*(228+27*surge));
            // Elliptical falloff and a fine horizontal streak share a bright center.
            for (int i=0; i<8; i+=2) {
                point(0,y,z,hot,alpha);
                for (int j=i; j<=i+2; j++)
                    point(X[j]*ray*.69f,y+Z[j]*.029f*flare,z,rim,0);
            }
            for (int sign=-1; sign<=1; sign+=2) {
                float reach=sign*ray;
                point(0,y-.005f,z+.0005f,hot,alpha);
                point(0,y+.005f,z+.0005f,hot,alpha);
                point(reach,y+.001f,z+.0005f,rim,0);
                point(reach,y-.001f,z+.0005f,rim,0);
            }
        }

        private void darkSparks(float time, float span, float radius, float brightness, float surge) {
            for (int i=0; i<9; i++) {
                float age=Mth.frac(time*(.049f+.006f*(i%4)) + i*.618034f);
                float sign=(i&1)==0 ? 1 : -1;
                float t=(i*7%9)*.077f + age*.35f;
                float x=radius*sign*(1-.14f*t+age*age*(.74f+.27f*(i%3)+surge));
                float y=span*t, w=radius*(.051f+.014f*surge);
                int alpha=(int)(brightness*Mth.sin(age*Mth.PI)*(214+41*surge));
                point(x-w,y,0,hot,alpha);
                point(x,y+w*2,0,hot,alpha);
                point(x+w,y,0,hot,alpha);
                point(x-sign*w*age*6,y-w*8,0,rim,0);
            }
        }

        private void flank(float x,float y,float z,float u,float v,float w,float a,float b,int color) {
            point(x,y,z*a,color,255); point(x,y,z*b,color,255);
            point(u,v,w*b,color,255); point(u,v,w*a,color,255);
        }

        private void panel(float a,float b,float y,float z,float c,float e,float v,float w,
                           float radius,int inner,int outer,int alpha,int endAlpha) {
            point(a*radius,y,z*radius,inner,alpha);
            point(c*radius,v,w*radius,inner,alpha);
            point(e*radius,v,w*radius,outer,endAlpha);
            point(b*radius,y,z*radius,outer,endAlpha);
        }

        // A shared deformation for solid rings, camera-facing bloom and animated filaments.
        // The bow returns to the centerline at the tip, preserving Epic Fight wrist sockets.
        private int steps = 1;
        private float startY, span, bendX, bendZ;

        private float profile(float t) {
            var d = style.fine();
            float widthAt = switch (d.get(Dial.PROFILE)) {
                case 1 -> 1.32f - 1.26f*t*t;
                case 2 -> .72f + 1.22f*Mth.sin(t*Mth.PI);
                case 3 -> 1.36f - .65f*Mth.sin(t*1.8f*Mth.PI);
                case 4 -> 1.15f + .34f*Mth.sin(t*8*Mth.PI);
                case 5 -> .85f + 1.45f*(float)Mth.smoothstep(Mth.clamp((t-.35f)*2.5f, 0, 1));
                default -> 1f;
            };
            float point = d.scale(Dial.POINT);
            if (point == 0 && d.get(Dial.PROFILE) == 2) point = .18f;
            if (point > 0) widthAt *= Math.min(1, (1-t)/point);
            return widthAt * Mth.lerp(t, 1, d.scale(Dial.TAPER));
        }

        private void blade(float base, float length, float radius, int color, int edge, float time,
                           float extension, boolean glow) {
            if (extension <= 0) return;
            float r = radius * width * style.widthScale();
            float end = base + length * extension * style.fine().scale(length < .5f ? Dial.GUARDS : Dial.LENGTH);
            float tip = end + .77f * r * style.fine().scale(Dial.TIP);
            var fine = style.fine();
            boolean sculpt = fine.get(Dial.PROFILE) != 0 || fine.get(Dial.POINT) != 0
                    || fine.get(Dial.TAPER) != 100 || fine.get(Dial.BOW) != 0;
            steps = !sculpt ? 1 : fine.get(Dial.PROFILE) == 4 ? 32 : 16;
            startY = base;
            span = end-base;
            bendX = span * fine.scale(Dial.BOW) * .16f;
            bendZ = 0;
            if (!glow) {
                int core = style.core(color, edge);
                r *= style.fine().scale(Dial.CORE_WIDTH);
                for (int step = 0; step < steps; step++) {
                    float y0 = Mth.lerp((float)step/steps, base, end);
                    float y1 = Mth.lerp((float)(step+1)/steps, base, end);
                    for (int i = 0; i < 8; i++) {
                        point(r*X[i], y0, r*Z[i], core, 255);
                        point(r*X[i], y1, r*Z[i], core, 255);
                        point(r*X[i+1], y1, r*Z[i+1], core, 255);
                        point(r*X[i+1], y0, r*Z[i+1], core, 255);
                    }
                }
                for (int i = 0; i < 8; i++) {
                    point(r*X[i], end, r*Z[i], core, 255);
                    point(.67f*r*X[i], tip, .67f*r*Z[i], core, 255);
                    point(.67f*r*X[i+1], tip, .67f*r*Z[i+1], core, 255);
                    point(r*X[i+1], end, r*Z[i+1], core, 255);
                }
                cap(tip, r*.67f, core);
                return;
            }
            // Orient the falloff along the screen-space normal of the blade, even through spinning attacks.
            ps.pushPose();
            Matrix4f local = SCRATCH_MAT.set(ps.last().pose()).invert();
            Vector3f eye = width > 1 ? local.transformDirection(0, 0, 1, SCRATCH_VEC)
                                     : local.transformPosition(0, 0, 0, SCRATCH_VEC);
            float view = (float) Math.atan2(eye.x, eye.z);
            ps.mulPose(Axis.YP.rotation(view));
            bendZ = bendX * Mth.sin(view);
            bendX *= Mth.cos(view);
            float pulse = 1 + .045f * style.fine().scale(Dial.PULSE) * Mth.sin(time * 1.61f) + .29f * charge;
            float flare = Math.max(0, 1 - extension) * 1.6f + 1 + charge * 2;
            float shell = r * pulse;
            float intensity = style.fine().scale(Dial.GLOW);
            float inner = .82f * fine.scale(Dial.CORE_WIDTH);
            float spread = switch (style.get(SaberStyle.Setting.HALO)) {
                case 1 -> 3.1f;
                case 2 -> 8.8f;
                case 3 -> 6.2f + 2.4f * Mth.sin(time * .31f);
                default -> 5.8f;
            };
            spread = 2.4f + (spread - 2.4f) * style.fine().scale(Dial.HALO);
            for (int sign = -1; sign <= 1; sign += 2) {
                float s = shell * sign;
                strip(base, end, s * inner, s * 1.43f, color, color, (int)(255*intensity), (int)(151*intensity));
                strip(base, end, s * 1.43f, s * 2.4f, color, edge, (int)(151*intensity), (int)(52*intensity));
                strip(base, end, s * 2.4f, s * spread, edge, edge, (int)(52*intensity), 0);
            }
            float angle = (float) Math.atan2(-eye.y, Math.hypot(eye.x, eye.z));
            corona(base, shell * profile(0), color, edge, angle, -1, spread, intensity);
            corona(end, shell * profile(1), color, edge, angle, 1, spread, intensity);
            ps.pushPose();
            ps.translate(0, base + r, 0);
            ps.mulPose(Axis.XP.rotation(angle));
            float ray = r * 5 * flare * style.fine().scale(Dial.FLARE);
            for (int i = 0; i < 4; i++) {
                ps.mulPose(Axis.ZP.rotationDegrees(90));
                point(0, 0, 0, 0xFFFFFF, 255);
                point(-r*.55f, r, 0, color, 130);
                point(0, ray, 0, color, 0);
                point(r*.55f, r, 0, color, 130);
            }
            ps.popPose();
            if (length > .5f && width < 1.8f) {
                if (style.energy() != 0 || charge > .05f)
                    filaments(base, end, r, color, edge, time, 1);
                if (charge > 0 || extension < 1) {
                    float y = Mth.lerp(1 - charge, base, end);
                    corona(y, r * 1.65f, 0xFFFFFF, color, angle, -1, 5.8f, 1);
                    corona(y, r * 1.65f, 0xFFFFFF, color, angle, 1, 5.8f, 1);
                }
            }
            if (length == 1.52f && style.energy() == 0) {
                // Short, irregular filaments peel away from the unstable central beam.
                for (int i = 0; i < 12; i++) {
                    float t = (i * .618f + time * .083f) % 1;
                    float y = Mth.lerp(t, base, end);
                    float side = (i % 2 == 0 ? -1 : 1) * r;
                    float x = side * (2.2f + Mth.sin(time * 2.2f + i) * .82f);
                    point(side, y, 0, 0xFFDB7E, 240);
                    point(x, y + r, 0, color, 185);
                    point(side * 1.22f, y + r * 2, 0, color, 50);
                    point(side, y + r, 0, 0xFFDB7E, 210);
                }
            }
            ps.popPose();
        }

        // Two strands wrap the blade in the local eye frame. Contact briefly overdrives the field.
        private void filaments(float base, float end, float radius, int color, int edge, float time, float intensity) {
            boolean arc = style.energy() == 1 || style.energy() == 0 && charge > .05f;
            boolean shards = style.energy() == 3;
            for (int strand = 0; strand < 2; strand++) {
                float lastX = 0, lastY = base, lastZ = 0;
                for (int i = 0; i <= 48; i++) {
                    float t = i / 48f;
                    float envelope = Mth.sin(t * Mth.PI);
                    float angle = strand * Mth.PI + t * (arc ? 9 : 16) - time * .37f;
                    float size = radius * (1 + envelope * (1.55f + 2 * charge));
                    if (arc) size *= 1 + .39f * Mth.sin(13.7f * i + (int)(time * 1.4f) * 7.4f);
                    float x = Mth.cos(angle) * size, z = Mth.sin(angle) * size;
                    float y = Mth.lerp(t, base, end);
                    if (i > 0 && (!shards || i % 4 == 0)) {
                        float w = radius * (shards ? .47f : .14f);
                        int alpha = (int)(230 * envelope * intensity);
                        point(lastX - w, lastY, lastZ, edge, shards ? 0 : alpha);
                        point(lastX + w, lastY, lastZ, color, alpha);
                        point(x + w, y, z, color, alpha);
                        point(x - w, y, z, 0xFFFFFF, alpha);
                    }
                    lastX = x; lastY = y; lastZ = z;
                }
            }
        }

        void strip(float base, float tip, float inner, float outer, int c1, int c2, int a, int b) {
            for (int i = 0; i < steps; i++) {
                float y0 = Mth.lerp((float)i/steps, base, tip);
                float y1 = Mth.lerp((float)(i+1)/steps, base, tip);
                point(inner, y0, 0, c1, a);
                point(inner, y1, 0, c1, a);
                point(outer, y1, 0, c2, b);
                point(outer, y0, 0, c2, b);
            }
        }

        private void corona(float y, float r, int color, int edge, float angle, int sign, float spread, float intensity) {
            if (r <= 0 || intensity <= 0) return;
            int oldSteps = steps;
            steps = 1; // The radius already includes the blade profile.
            ps.pushPose();
            ps.translate(0, y, 0);
            ps.mulPose(Axis.XP.rotation(angle));
            float x0 = 1, y0 = 0;
            for (int i = 1; i <= 12; i++) {
                float x1 = Mth.cos(i * Mth.PI / 12), y1 = sign * Mth.sin(i * Mth.PI / 12);
                point(0, 0, 0, color, (int)(248*intensity));
                point(x0*r*2.4f, y0*r*2.4f, 0, edge, (int)(52*intensity));
                point(x1*r*2.4f, y1*r*2.4f, 0, edge, (int)(52*intensity));
                point(0, 0, 0, color, (int)(248*intensity));
                point(x0*r*2.4f, y0*r*2.4f, 0, edge, (int)(52*intensity));
                point(x0*r*spread, y0*r*spread, 0, edge, 0);
                point(x1*r*spread, y1*r*spread, 0, edge, 0);
                point(x1*r*2.4f, y1*r*2.4f, 0, edge, (int)(52*intensity));
                x0 = x1;
                y0 = y1;
            }
            steps = oldSteps;
            ps.popPose();
        }

        private void point(float x, float y, float z, int color, int alpha) {
            if (steps > 1 && y >= startY) {
                float t = Mth.clamp((y-startY)/span, 0, 1);
                float radius = profile(t);
                float offset = 4*t*(1-t);
                x = x*radius + offset*bendX;
                z = z*radius + offset*bendZ;
            }
            var vertex = out.vertex(ps.last().pose(), x, y, z)
                    .color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
            if (normal != null) {
                vertex.uv(u,v).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                        .uv2(hiltLight).normal(ps.last().normal(),normal.x,normal.y,normal.z);
            } else if (emissive) vertex.uv(.5f,.5f).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .uv2(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).normal(0,0,1);
            vertex.endVertex();
        }
    }

    private static int glint(int rgb,float strength) {
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
        return (int)Mth.lerp(strength,r,255)<<16 | (int)Mth.lerp(strength,g,255)<<8 | (int)Mth.lerp(strength,b,255);
    }

    static int shade(int rgb, float brightness) {
        return (int)((rgb >> 16 & 255) * brightness) << 16
                | (int)((rgb >> 8 & 255) * brightness) << 8 | (int)((rgb & 255) * brightness);
    }

    static final class Layers extends RenderType {
        private Layers() {
            super("saber", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256,
                    false, false, () -> {}, () -> {});
        }

        static final RenderType HILT = RenderType.entityCutoutNoCull(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/fx/hilt.png"));
        static final RenderType SOLID = create("pop_saber_core", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 131072, false, false, CompositeState.builder()
                        .setShaderState(POSITION_COLOR_SHADER).setCullState(NO_CULL).createCompositeState(false));
        // Complementary flat-shades POSITION_COLOR, turning gradients into opaque wedges.
        // Keep the core depth-tested and let the emissive entity pass interpolate the aura.
        static final RenderType GLOW = RenderType.entityTranslucentEmissive(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("pinnacleofpower","textures/fx/white.png"));
    }
}

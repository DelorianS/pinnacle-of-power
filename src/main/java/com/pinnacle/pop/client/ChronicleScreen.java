package com.pinnacle.pop.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.pinnacle.pop.registry.QuestSounds;
import com.pinnacle.pop.story.StoryWire;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A page of the player's story. The server supplies all dialogue, actions and the single-use page token. */
public final class ChronicleScreen extends DatapadPage {
    private static final int INK = 0xFF0E121E, PAPER = 0xFFF7EEDD, DIM = 0xFFB0B7C6;
    private static final int LINE = 12;
    private final int token, accent;
    private final String scene, chapter, speaker, text, objective;
    private final List<String> choices;
    private final List<Row> rows = new ArrayList<>();
    private List<String> titleLines, lines, task;
    private int left, top, right, bottom, artW, artH, bodyX, bodyY, bodyW, bodyH;
    private int content, scroll, selected = -1, characters;
    private long started;
    private boolean revealed, sent, keyboard;
    private final boolean dock;
    private StoryPanel panel;
    private float titleScale;
    private ResourceLocation image;

    private record Row(List<String> label, int y, int h) {}

    private ChronicleScreen(int token, String scene, String chapter, String speaker,
                            String text, String objective, List<String> choices) {
        super(Component.literal(chapter));
        this.token = token;
        this.scene = scene;
        this.chapter = chapter;
        dock = chapter.startsWith(StoryWire.DOCK_CHANNEL);
        revealed = dock;
        this.speaker = speaker;
        this.text = text;
        this.objective = objective;
        this.choices = List.copyOf(choices);
        accent = switch (scene) {
            case "jedi", "vault" -> 0xFF8BE4FF;
            case "tomb", "sith", "forge", "ignition" -> 0xFFFF906D;
            case "witch" -> 0xFF80FFBC;
            case "smuggler" -> 0xFFF6A6DE;
            case "hunter" -> 0xFF9CF4E2;
            default -> 0xFFFFCE79;
        };
    }

    public static void open(int token, String scene, String chapter, String speaker,
                            String text, String objective, List<String> choices) {
        if (!(Minecraft.getInstance().screen instanceof ChronicleScreen))
            QuestClient.play(switch (scene) {
                case "hunter" -> QuestSounds.HUNTER;
                case "jedi", "master" -> QuestSounds.JEDI;
                case "tomb", "sith" -> QuestSounds.SITH;
                default -> QuestSounds.OPEN;
            }, .42f);
        Minecraft.getInstance().setScreen(new ChronicleScreen(token, scene, chapter, speaker, text, objective, choices));
    }

    @Override public Component getNarrationMessage() {
        StringBuilder s = new StringBuilder(LevelMeter.current().label()).append(". ").append(chapter).append(". ").append(speaker).append(". ")
                .append(text).append(". ").append(objective);
        for (int i = 0; i < choices.size(); i++) s.append(". ").append(i + 1).append(". ").append(choices.get(i));
        return Component.literal(s.toString());
    }

    private List<String> wrap(String s, int w) {
        return font.getSplitter().splitLines(s, Math.max(1, w), Style.EMPTY).stream()
                .map(FormattedText::getString).toList();
    }

    /** Shared with the journal. The owning screen releases each texture when removed. */
    static ResourceLocation illustration(String scene) {
        Panorama art = new Panorama(scene);
        NativeImage pixels = new NativeImage(Panorama.W, Panorama.H, false);
        for (int y = 0; y < Panorama.H; y++) for (int x = 0; x < Panorama.W; x++) {
            int rgb = art.data[y * Panorama.W + x];
            pixels.setPixelRGBA(x, y, 0xFF000000 | (rgb & 255) << 16 | rgb & 0xFF00 | rgb >> 16 & 255);
        }
        return Minecraft.getInstance().getTextureManager().register("chronicle", new DynamicTexture(pixels));
    }

    @Override protected void init() {
        if (image == null) {
            image = illustration(scene);
            started = Util.getMillis();
        }

        panel = StoryPanel.fit(width, height, 620, 292, .78f);
        int w = panel.w(), h = panel.h();
        left = top = 0;
        right = left + w;
        bottom = top + h;
        boolean compact = w < 382;
        artW = compact ? w : Math.min(w - 245, w * 47 / 100);
        artH = compact ? Math.max(44, h - 182) : h;
        bodyX = (compact ? left : left + artW) + 13;
        bodyY = (compact ? top + artH : top) + 9;
        bodyW = right - bodyX - 13;
        bodyH = bottom - bodyY - (compact ? 40 : 23);

        titleScale = compact ? 1f : Math.min(1.5f, artW / 185f);
        titleScale = Math.max(1f, titleScale);
        titleLines = wrap(chapter, (int) ((artW - 24) / titleScale));
        lines = wrap(text, bodyW - 2);
        task = objective.isBlank() ? List.of() : wrap(objective, bodyW - 20);
        characters = lines.stream().mapToInt(String::length).sum();

        int y = 17 + lines.size() * LINE + 4;
        if (!task.isEmpty()) y += task.size() * LINE + 13;
        rows.clear();
        for (String choice : choices) {
            List<String> label = wrap(choice, bodyW - 40);
            int rh = 9 + LINE * label.size();
            rows.add(new Row(label, y, rh));
            y += rh + 3;
        }
        content = y;
        if (content < bodyH) {
            int margin = (bodyH - content) / 2;
            bodyY += margin;
            bodyH -= margin;
        }
        scrollTo(scroll);
    }

    @Override public void removed() {
        if (image != null) minecraft.getTextureManager().release(image);
        image = null;
        super.removed();
    }

    private long age() { return Util.getMillis() - started; }
    private int visible() { return revealed ? characters : (int) Math.min(characters, age() / 19); }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        panel.begin(g, width, height);
        g.fill(left - 3, top - 3, right + 3, bottom + 3, 0xA0060811);
        g.renderOutline(left - 1, top - 1, right - left + 2, bottom - top + 2, 0x558C8D9B);
        g.fillGradient(left, top, right, bottom, 0xFF191E2B, INK);
        panorama(g);
        int hover = keyboard ? -1 : hit(mx, my);
        panel.clip(g, bodyX - 1, bodyY, bodyX + bodyW + 1, bodyY + bodyH);
        int y = bodyY - scroll;
        Component voice = Wayfinder.type(speaker);
        float fit = Math.min(.86f, (float)bodyW / Math.max(1,font.width(voice)));
        g.pose().pushPose();
        g.pose().translate(bodyX,y+1,0);
        g.pose().scale(fit,fit,1);
        g.drawString(font, voice, 0, 0, accent, false);
        g.pose().popPose();
        int mark = bodyX + Math.round(font.width(voice)*fit) + 9;
        if (mark < bodyX + bodyW) g.fill(mark, y + 5, bodyX + bodyW, y + 6, 0x3AFFFFFF);
        y += 17;
        int show = visible();
        for (String line : lines) {
            if (show > 0) {
                int end = Math.min(show, line.length());
                if (end < line.length() && Character.isLowSurrogate(line.charAt(end))) end--;
                g.drawString(font, line.substring(0, end), bodyX, y, PAPER, false);
            }
            show -= line.length();
            y += LINE;
        }
        if (!task.isEmpty()) {
            y += 4;
            g.fill(bodyX, y, bodyX + bodyW, y + task.size() * LINE + 7, 0x4401050D);
            diamond(g, bodyX + 7, y + 9, accent);
            y += 5;
            for (String line : task) {
                g.drawString(font, line, bodyX + 16, y, accent, false);
                y += LINE;
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            y = bodyY + row.y - scroll;
            if (y + row.h <= bodyY || y >= bodyY + bodyH) continue;
            boolean lit = i == (hover < 0 ? selected : hover);
            g.fill(bodyX, y, bodyX + bodyW, y + row.h, lit ? accent : 0xFF252D3C);
            int cy = y + row.h / 2;
            g.drawString(font, String.valueOf(i + 1), bodyX + 6, cy - 4, lit ? INK : accent, false);
            g.fill(bodyX + 17, y + 4, bodyX + 18, y + row.h - 4, lit ? 0x55000000 : 0x33FFFFFF);
            if (lit) diamond(g, bodyX + bodyW - 9, cy, INK);
            y += 6;
            for (String line : row.label) {
                g.drawString(font, line, bodyX + 24, y, lit ? INK : PAPER, false);
                y += LINE;
            }
        }
        g.disableScissor();
        if (content > bodyH) {
            int size = Math.max(10, bodyH * bodyH / content);
            int bar = bodyY + (bodyH - size) * scroll / (content - bodyH);
            g.fill(right - 7, bodyY, right - 5, bodyY + bodyH, 0x22FFFFFF);
            g.fill(right - 7, bar, right - 5, bar + size, accent);
        }
        if (artH < bottom-top) {
            g.drawString(font, LevelMeter.current().label(), bodyX, bottom - 33, accent, false);
            LevelMeter.bar(g, bodyX, bottom - 23, bodyW, accent);
        }
        String hint = visible() < characters ? "Space to reveal"
                : scroll + bodyH < content ? "Scroll for more"
                : choices.isEmpty() ? "" : dock ? "Select an option" : "Select a reply";
        String close = dock ? "Esc  Close" : fromDatapad() ? "Esc  Back to datapad" : "Esc   " + StoryHud.key() + " to return";
        if (font.width(hint) + font.width(close) + 8 > bodyW) close = "Esc";
        g.drawString(font, hint, bodyX, bottom - 14, DIM, false);
        g.drawString(font, close, right - 13 - font.width(close), bottom - 14, DIM, false);
        g.pose().popPose();
        super.render(g, mx, my, partial);
    }

    private static void diamond(GuiGraphics g, int x, int y, int color) {
        for (int i = -3; i <= 3; i++) {
            int w = 3 - Math.abs(i);
            g.fill(x - w, y + i, x + w + 1, y + i + 1, color);
        }
    }

    private void panorama(GuiGraphics g) {
        int end = top + artH;
        int w = Math.min(Panorama.W, Panorama.H * artW / artH);
        int h = Math.min(Panorama.H, Panorama.W * artH / artW);
        int sy = Math.max(0, (Panorama.H - h) / 2 - 16);
        g.blit(image, left, top, artW, artH, (Panorama.W - w) / 2f, sy, w, h, Panorama.W, Panorama.H);
        long t = age();
        for (int i = 0; i < 20; i++) {
            int x = left + 3 + (int) ((t / (72 + i) + i * 137) % (artW - 6));
            int y = end - 2 - (int) ((t / (47 + 3 * i) + i * 71) % (artH - 4));
            int a = (int) (94 + 92 * Math.sin(t * .002 + i * 5.0));
            g.fill(x, y, x + 1, y + 1, a << 24 | accent & 0xFFFFFF);
        }
        int base = end - 11 - (int) Math.ceil(titleLines.size() * LINE * titleScale);
        g.fillGradient(left, Math.max(top, base - 39), left + artW, end, 0x00050917, 0xFA050917);
        g.fill(left + 12, base - 7, left + 34, base - 6, accent);
        g.pose().pushPose();
        g.pose().translate(left + 12, base, 0);
        g.pose().scale(titleScale, titleScale, 1);
        int y = 0;
        for (String line : titleLines) {
            g.drawString(font, line, 0, y, PAPER);
            y += LINE;
        }
        g.pose().popPose();
        if (artH == bottom-top) {
            String label=LevelMeter.current().label();
            int wLabel=Math.min(artW-24,font.width(label));
            g.fillGradient(left,top,left+artW,top+44,0xEA070C16,0x00070C16);
            g.pose().pushPose();
            g.pose().translate(left+12,top+11,0);
            float scale=wLabel/(float)font.width(label);
            g.pose().scale(scale,scale,1);
            g.drawString(font,label,0,0,PAPER,false);
            g.pose().popPose();
            LevelMeter.bar(g,left+12,top+23,wLabel,accent);
        }
        if (t < 440) g.fill(left, top, left + artW, end, ((int) (220 * (440 - t) / 440) << 24) | 0x0C101D);
    }

    private void scrollTo(int y) { scroll = Mth.clamp(y, 0, Math.max(0, content - bodyH)); }

    private int hit(double x, double y) {
        x = panel.x(x);
        y = panel.y(y);
        if (x < bodyX || x >= bodyX + bodyW || y < bodyY || y >= bodyY + bodyH) return -1;
        int local = (int) y + scroll - bodyY;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (local >= r.y && local < r.y + r.h) return i;
        }
        return -1;
    }

    private void focus(int i) {
        keyboard = true;
        if (selected != i) QuestClient.play(QuestSounds.SELECT, .34f);
        selected = i;
        Row r = rows.get(i);
        if (r.y < scroll) scrollTo(r.y);
        else if (r.y + r.h > scroll + bodyH) scrollTo(r.y + r.h - bodyH);
    }

    private void choose(int i) {
        if (sent || i < 0 || i >= choices.size() || age() < 260) return;
        // If only part of a reply fits, show it in full before accepting a decision.
        Row r = rows.get(i);
        if (r.h <= bodyH && (r.y < scroll || r.y + r.h > scroll + bodyH)) {
            focus(i);
            return;
        }
        sent = true;
        QuestClient.play(QuestSounds.PAGE, .42f);
        StoryWire.choose(token, i);
        exitToWorld();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        int i = hit(x, y);
        if (i >= 0) choose(i);
        else revealed = true;
        return true;
    }

    @Override public void mouseMoved(double x, double y) {
        keyboard = false;
    }

    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        scrollTo(scroll - (int) Math.round(delta * 20));
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            if (visible() < characters) revealed = true;
            else scrollTo(scroll + bodyH - LINE);
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_UP) {
            scrollTo(scroll - bodyH + LINE);
            return true;
        }
        if (!rows.isEmpty()) {
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_TAB) {
                int dir = key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_TAB && hasShiftDown() ? -1 : 1;
                focus(Math.floorMod(selected < 0 && dir < 0 ? -1 : selected + dir, rows.size()));
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (visible() < characters) revealed = true;
                else if ((!keyboard || selected < 0) && rows.size() > 1) focus(Math.max(0, selected));
                else choose(Math.max(0, selected));
                return true;
            }
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
                choose(key - GLFW.GLFW_KEY_1);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    /** Small illustrated backplates. Paint once on page entry, then draw a single textured quad per frame. */
    static final class Panorama {
        static final int W = 256, H = 240;
        final int[] data = new int[W * H];
        private final Random random = new Random(4292);

        Panorama(String scene) {
            switch (scene) {
                case "jedi" -> crystal();
                case "master" -> temple();
                case "fleet" -> fleet();
                case "vault", "ignition" -> vault(scene.equals("ignition"));
                case "forge" -> foundry();
                case "smuggler", "hunter" -> port(scene.equals("hunter"));
                case "mandalore" -> oathCourt();
                case "witch" -> grove();
                case "sith", "tomb" -> tomb(scene.equals("sith"));
                default -> homestead(scene.equals("escape"));
            }
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                int i = x + y * W;
                double edge = Math.hypot(x - 128, y - 116);
                data[i] = mix(data[i], 0x040618, Math.max(0, (edge - 78) / 215));
                if (random.nextInt(4) == 0) data[i] = mix(data[i], 0xE7CACC, .038);
            }
        }

        private static int mix(int a, int b, double t) {
            int r = (int) ((a >> 16) * (1-t) + (b >> 16) * t);
            int g = (int) ((a >> 8 & 255) * (1-t) + (b >> 8 & 255) * t);
            int blue = (int) ((a & 255) * (1-t) + (b & 255) * t);
            return r << 16 | g << 8 | blue;
        }

        private void rect(int c, int x, int y, int w, int h) {
            int l = Math.max(0, x), r = Math.min(W, x + w);
            if (l >= r) return;
            for (int i = Math.max(0, y); i < Math.min(H, y + h); i++)
                java.util.Arrays.fill(data, i * W + l, i * W + r, c);
        }

        private void line(int c, int x, int y, int a, int b) {
            int n = Math.max(1, Math.max(Math.abs(x-a), Math.abs(y-b)));
            for (int i = 0; i <= n; i++) rect(c, x + (a-x)*i/n, y + (b-y)*i/n, 1, 1);
        }

        private void oval(int c, int x, int y, int rx, int ry) {
            for (int j = -ry; j <= ry; j++) {
                int dx = (int) (rx * Math.sqrt(1 - j*j / (double) (ry*ry)));
                rect(c, x - dx, y + j, dx*2 + 1, 1);
            }
        }

        private void glow(int c, int x, int y, int r) {
            for (int j = Math.max(0, y-r); j < Math.min(H, y+r); j++) {
                for (int i = Math.max(0, x-r); i < Math.min(W, x+r); i++) {
                    double light = Math.max(0, 1 - Math.hypot(i-x, j-y)/r);
                    data[j*W+i] = mix(data[j*W+i], c, light*light);
                }
            }
        }

        private void sky(int high, int middle, int horizon) {
            for (int y = 0; y < H; y++) {
                int c = y < 88 ? mix(high, middle, y/88.) : mix(middle, horizon, Math.min(1, (y-88)/58.));
                rect(c, 0, y, W, 1);
            }
            for (int i = 0; i < 150; i++) {
                int x = random.nextInt(W), y = random.nextInt(68);
                data[y*W+x] = mix(data[y*W+x], 0xFDFFF7, random.nextFloat()*.85);
            }
            for (int i = 0; i < 42; i++) {
                int y = 28 + random.nextInt(93), x = random.nextInt(W);
                int c = mix(data[y*W+x], i%2 == 0 ? high : horizon, .18);
                oval(c, x, y, 5 + random.nextInt(38), 1 + random.nextInt(2));
            }
        }

        private void vault(boolean dark) {
            int light=dark ? 0xff6748 : 0x66e7ff;
            sky(0x04081c,dark ? 0x65173b : 0x392466,dark ? 0xe66438 : 0x4581a4);
            glow(light,128,92,76);
            for (int r : new int[]{78,60,42,24}) {
                for (int i=0;i<680;i++) {
                    double a=i*Math.PI/340;
                    int x=128+(int)(r*Math.cos(a)),y=92+(int)(r*Math.sin(a));
                    rect(0x111427,x-3,y-3,7,7);
                    rect(0xcc9360,x-1,y-1,3,3);
                }
                for (int i=0;i<12;i++) {
                    double a=i*Math.PI/6;
                    int x=128+(int)(r*Math.cos(a)),y=92+(int)(r*Math.sin(a));
                    rect(0x101327,x-4,y-4,9,9);
                    rect(light,x-2,y-2,5,5);
                    glow(light,x,y,10);
                }
            }
            for (int i=-13;i<=13;i++) rect(0xfff7d6,115+Math.abs(i),92+i,27-2*Math.abs(i),1);
            glow(light,128,92,46);
            rect(0x0a0e20,0,155,W,85);
            for (int y=155;y<H;y++) {
                int w=7+(y-155)*2;
                rect(0x26213a,128-w,y,2*w,1);
                rect(light,127-w,y,3,1);
                rect(light,127+w,y,3,1);
            }
            for (int x:new int[]{16,46,202,232}) {
                int h=Math.abs(x-124)*2/3;
                rect(0x121321,x,156-h,9,h);
                rect(light,x+3,159-h,3,h-13);
            }
            robe(127,172,27,0x090d1c,light);
        }

        private void foundry() {
            sky(0x170e25,0x983337,0xff9741);
            ridge(0x42172a,126,55,16);
            rect(0xfd6729,0,126,W,114);
            for (int x:new int[]{18,68,174,211}) {
                int h=62+random.nextInt(56);
                rect(0x23162a,x,148-h,30,h);
                for (int i=4;i<28;i+=7) rect(0xffb539,x+i,155-h,2,h-15);
                for (int y=148-h;y<144;y+=14) rect(0x371c28,x-3,y,36,4);
                glow(0xff5631,x+15,148-h,32);
            }
            for (int y=119;y<H;y++) rect(0x221829,103-(y-119),y,50+2*(y-119),1);
            robe(128,148,30,0x0c0911,0xff6748);
        }

        /** A jagged horizon receding into the haze. */
        private void ridge(int c, int base, int relief, int stride) {
            int next = 0;
            for (int x = -stride; x < W; x += stride) {
                int prev = next;
                next = random.nextInt(relief);
                for (int i = 0; i < stride; i++) {
                    int y = base - prev - (next-prev)*i/stride + random.nextInt(2);
                    rect(c, x+i, y, 1, H-y);
                }
            }
        }

        private void robe(int x, int y, int height, int c, int rim) {
            int half = Math.max(2, height/8);
            int shoulders = y - height + half*2 - 1;
            oval(c, x, y-height+half, half-1, half);
            for (int i = shoulders; i < y; i++) {
                int w = half + (i-shoulders)*half/(y-shoulders);
                rect(c, x-w, i, w*2+1, 1);
                rect(rim, x-w, i, 1, 1);
            }
            line(rim, x-half+1, y-height+half, x-1, y-height);
            line(mix(c,rim,.25), x, shoulders+half, x-half, y-1);
            line(mix(c,rim,.25), x+1, shoulders+half+1, x+half, y-2);
        }

        private void homestead(boolean escape) {
            sky(0x292455, 0xE77260, 0xFFDB87);
            glow(0xFFF590, 102, 82, 78);
            glow(0xFF813B, 154, 98, 55);
            oval(0xFFFFDB, 102, 82, 17, 17);
            oval(0xFFAB62, 154, 98, 10, 10);
            rect(0xFFD888, 132, 101, 42, 1);
            rect(0xFFEFAD, 75, 93, 34, 1);
            ridge(0xE88F61, 143, 28, 18);
            ridge(0xBB6356, 154, 21, 23);
            ridge(0xF49957, 161, 13, 39);
            for (int x : new int[]{25,47,196,215,242}) {
                int h = 11 + random.nextInt(44);
                rect(0x6F3540, x, 153-h, 2, h);
                rect(0x6F3540, x-2, 164-h, 6, h/3);
                rect(0x6F3540, x-4, 158-h, 10, 2);
                rect(0x6F3540, x-4, 154-h, 1, 4);
                rect(0x6F3540, x+5, 155-h, 1, 3);
            }
            oval(0xFFD587, 79, 152, 26, 17);
            oval(0x953F49, 75, 153, 26, 15);
            rect(0x6F3345, 42, 151, 65, 8);
            rect(0x421F37, 78, 146, 10, 13);
            rect(0xFFCB72, 79, 148, 2, 10);
            for (int i = 0; i < 80; i++)
                rect(i%3 == 0 ? 0xFFC473 : 0xD47450, random.nextInt(W), 160+random.nextInt(31), random.nextInt(16), 1);
            ridge(0x672E40, 194, 15, 45);
            ridge(0x1D1831, 204, 13, 33);
            if (escape) {
                for (int i = 0; i < 34; i++)
                    rect(0xFFD980, 27+random.nextInt(64), 143+random.nextInt(17), random.nextInt(58), 1);
                robe(143, 156, 24, 0x2C1931, 0xFFF7B9);
                oval(0x5C2540, 147, 154, 44, 6);
                rect(0x201D37, 110, 155, 68, 8);
                rect(0xFCAD69, 107, 151, 52, 2);
                glow(0x85F9FF, 109, 156, 12);
                rect(0xFFFCD5, 108, 153, 2, 6);
                line(0xFFE1A0, 143, 136, 151, 136);
                line(0x251532, 139, 140, 107, 138);
                for (int i = 0; i < 3; i++) line(0x792A3B, 118+i*4, 174-i, 168+i*4, 174-i);
            } else {
                robe(145, 193, 45, 0x2C1831, 0xFFAD68);
                robe(160, 193, 49, 0x22172F, 0xFFCB82);
                robe(130, 192, 31, 0x25152F, 0xFFD287);
                robe(101, 191, 61, 0x1A1530, 0xFFCF82);
                line(0x1B182B, 101, 146, 119, 155);
                line(0x1B182B, 101, 148, 119, 156);
                glow(0xFFE491, 119, 150, 12);
                rect(0xFFFBE2, 118, 149, 3, 3);
            }
        }

        private void crystal() {
            sky(0x07142C, 0x237C9C, 0xB2FBF5);
            ridge(0x508DA3, 170, 70, 12);
            ridge(0x2A466C, 182, 51, 11);
            ridge(0x112B46, 191, 31, 14);
            glow(0xA7FCFF, 128, 102, 78);
            for (int i = 0; i < 144; i++) {
                double a = 2 * Math.PI * i / 144;
                rect(0xCAF6FF, 128+(int)(Math.cos(a)*53), 102+(int)(Math.sin(a)*53), 1, 1);
            }
            for (int y = 44; y < 159; y++) {
                int w = Math.min((y-44)/2, (159-y)/4);
                rect(0xEFFFFF, 128-w, y, w, 1);
                rect(0x1873D4, 128, y, w, 1);
                rect(0x58E5FF, 128-w/2, y, w/2+1, 1);
            }
            line(0xFFFFFF, 128, 44, 128, 159);
            glow(0xF3FFFF, 128, 82, 22);
            ridge(0x091529, 200, 12, 22);
            robe(128, 196, 30, 0x0B192F, 0x91F7FF);
        }

        private void skyline(int c, int lit, int baseline, int span) {
            for (int x = -5; x < W;) {
                int w = 4 + random.nextInt(11), y = baseline - random.nextInt(span);
                rect(c, x, y, w, H-y);
                rect(c, x+w/2, y-random.nextInt(18), 1, 18);
                for (int i = y+3; i < H; i += 4)
                    if (random.nextBoolean()) rect(lit, x+1, i, 1+random.nextInt(w-2), 1);
                x += w + random.nextInt(4);
            }
        }

        private void temple() {
            sky(0x243C59, 0xFFA663, 0xFFF6BC);
            glow(0xFFE984, 128, 94, 98);
            oval(0xFFF9D4, 128, 94, 49, 49);
            skyline(0xD57A4E, 0xFFB475, 161, 52);
            skyline(0x874456, 0xFF9665, 181, 52);
            for (int x : new int[]{79, 101, 128, 155, 177}) {
                int y = 46 + Math.abs(128-x);
                rect(0x422642, x-1, y, 3, 118);
                for (int i = y+12; i < 163; i++) {
                    int w = Math.min(6, 2+(i-y)/11);
                    rect(0x422642, x-w, i, w*2+1, 1);
                    rect(0xFFA269, x-w, i, 1, 1);
                }
                rect(0xEE9F72, x-3, y+28, 7, 1);
            }
            for (int y = 139; y < 180; y++) {
                int w = y - 80;
                rect(y%9 == 0 ? 0xC47056 : 0x482A3D, 128-w, y, w*2, 1);
            }
            skyline(0x1B1930, 0xFFAB71, 207, 29);
            robe(128, 201, 46, 0x101528, 0xFFE08F);
        }

        private void fleet() {
            sky(0x060F2C, 0x232046, 0xFC8860);
            glow(0xFF9C52, 193, 105, 72);
            oval(0xFFE2A7, 193, 105, 19, 19);
            for (int x = 0; x < W; x++) {
                int y = 134 + (x - 172) * (x - 172) / 730;
                rect(0xA1F5FF, x, y, 1, 2);
                rect(0x419ADF, x, y+2, 1, 5);
                rect(0x16325F, x, y+7, 1, H-y);
                for (int i = 0; i < 3; i++)
                    rect(0x305783, x, y+7+random.nextInt(21), 1, 2);
            }
            carrier(137, 78, 46);
            carrier(46, 81, 62);
            carrier(62, 125, 120);
        }

        // A low side view across the engine bank, twin towers and tapering flight deck.
        private void carrier(int x, int y, int size) {
            int h = size / 6;
            for (int i = 0; i < size; i++) {
                int edge = y - i / 8, depth = Math.max(1, (size-i)*h/size);
                rect(0x111933, x+i, edge-depth, 1, depth+depth/2+1);
                rect(0x607FA3, x+i, edge-depth, 1, Math.max(1,depth/3));
                rect(0xFFE1AC, x+i, edge-depth, 1, 1);
                if (depth > 3) rect(0xBC3F42, x+i, edge-depth+1, 1, Math.max(1,depth/7));
                if (i%5 < 2 && depth > 2) rect(0x7BD9FF, x+i, edge, 1, 1);
            }
            for (int i = 0; i < 2; i++) {
                int base = x + size/7 + i*h/2;
                rect(0x182440, base, y-h*3/2, h/4, h);
                rect(0x101B33, base-h/7, y-h*3/2, h/2, h/4);
                rect(0xFFCD83, base-h/7, y-h*3/2, h/2, 1);
                int jet = y - i*h/2;
                glow(0x23BCFF, x, jet, h);
                rect(0x71E5FF, x-h, jet, h, 1);
                rect(0xDDFFFF, x-h/2, jet-1, h/2, 2);
            }
        }

        private void oathCourt() {
            sky(0x172337,0x587993,0xFFD08B);
            glow(0xFFDF9E,156,117,84);
            oval(0xFFF1B4,156,117,35,35);
            ridge(0x8B7773,151,39,21);
            ridge(0x43435B,162,33,19);
            ridge(0x1B1E32,177,16,23);
            for (int x : new int[]{26,66,190,230}) {
                int y = x==26 || x==230 ? 48 : 81;
                rect(0x182137,x-7,y,15,155);
                rect(0x10192C,x-10,y,21,5);
                rect(0xA42737,x-4,y+5,9,54);
                rect(0xFFA348,x-4,y+10,9,2);
                rect(0xFFA348,x-1,y+11,3,4);
                glow(0xFF9B40,x,y+65,10);
                rect(0xFFFFCC,x-1,y+64,3,3);
            }
            // Wind catches the mantle behind the mask and the raised spear.
            for (int i=0;i<39;i++)
                line(i%9==0 ? 0x8B2033 : 0xBC3030,126,119+i,56+i,145+i/2);
            robe(129,175,77,0x161826,0xFFAC49);
            oval(0xDA8939,129,104,8,8);
            rect(0xFFCA63,121,105,17,9);
            rect(0x091124,121,105,17,2);
            rect(0x091124,128,105,3,10);
            rect(0xA3FDF9,124,105,11,1);
            rect(0x292B42,114,117,31,7);
            rect(0x8895A5,116,117,26,2);
            line(0x141727,98,132,169,89);
            line(0x141727,98,133,169,90);
            line(0xCBFEF5,165,90,176,85);
            oval(0xD3994C,144,131,8,9);
            oval(0x363650,144,131,6,7);
            glow(0x59F0FF,144,131,5);
        }

        private void port(boolean hunter) {
            int light = hunter ? 0x60EDC9 : 0xFFA2BE;
            sky(0x0A102D, hunter ? 0x328296 : 0xA44286, light);
            glow(light, 132, 95, 67);
            oval(light, 132, 95, 33, 33);
            skyline(hunter ? 0x1C5F74 : 0x723575, light, 161, 51);
            skyline(0x30274F, light, 182, 49);
            skyline(0x151935, 0x4698B2, 211, 48);
            int c = 0x0A142A;
            if (hunter) {
                robe(128, 224, 81, c, light);
                rect(c, 122, 121, 1, 34);
                rect(c, 120, 121, 5, 3);
                line(c, 108, 138, 145, 217);
                for (int i = 0; i < 4; i++) line(c, 108+i, 146, 131+i, 195);
                rect(light, 120, 153, 16, 2);
                rect(light, 127, 155, 2, 6);
                for (int i = -1; i <= 1; i += 2) {
                    rect(c, 132 + i*31, 92, 2, 7);
                    rect(c, 129, 95 + i*31, 7, 2);
                }
                glow(0xFFA259, 155, 166, 26);
                rect(0xFFF2AB, 154, 165, 3, 3);
            } else {
                for (int i = 0; i < 13; i++) line(0x26203F, 85, 94+i, 174, 79+i/3);
                rect(0x29223F, 108, 85, 31, 19);
                rect(0x282548, 126, 83, 12, 4);
                line(light, 135, 90, 160, 85);
                glow(0x53F9FF, 90, 103, 24);
                line(0xC8F7FF, 51, 113, 93, 103);
                line(0xC8F7FF, 62, 106, 89, 99);
                robe(108, 214, 49, c, light);
            }
            for (int x : new int[]{30, 202}) {
                rect(c, x, 63, 26, 177);
                rect(c, x+7, 21, 2, 60);
                rect(c, x+15, 40, 3, 41);
                rect(c, x-4, 71, 33, 7);
                rect(light, x+1, 93, 19, 2);
                for (int i = 0; i < 4; i++) {
                    rect(light, x+5, 111 + i*9, 2, 6);
                    rect(light, x+6, 111 + i*9, 5+i, 1);
                    rect(light, x+9, 114 + i*9, 5-i, 1);
                }
            }
        }

        private void grove() {
            sky(0x260F32, 0xBF3859, 0xFFC580);
            glow(0xFF5856, 126, 86, 88);
            oval(0xFE9173, 126, 86, 41, 41);
            ridge(0x8D284A, 155, 44, 7);
            ridge(0x451639, 169, 46, 7);
            int c = 0x180F2A;
            for (int side : new int[]{-1,1}) {
                for (int y = 25; y < 202; y++) {
                    int x = 128 + side * (int)(68 + Math.sin(.049*y)*8);
                    rect(c, x-y/25, y, 2+y/12, 1);
                    if (y%21 == 0) {
                        int dx = random.nextBoolean() ? 1 : -1;
                        line(c, x, y, x+dx*32, y-35);
                        line(c, x, y+2, x+dx*32, y-35);
                        line(c, x+dx*17, y-18, x+dx*14, y-29);
                    }
                }
            }
            ridge(0x15142D, 205, 25, 18);
            robe(127, 194, 59, c, 0x7DFECC);
            glow(0x00FF91, 128, 109, 62);
            for (int i = 0; i < 260; i++) {
                double a = i*.06;
                int w = i/9+7;
                int x = 128+(int)(w*Math.cos(a)), y = 109+(int)(w*Math.sin(a));
                rect(0x8EFEC3, x, y, 2, 2);
                if (i%3 == 0) rect(0x98FFCA, x+random.nextInt(16)-8, y+random.nextInt(16)-8, 1, 1);
            }
            oval(0xDAFFDB, 128, 109, 7, 7);
            for (int i = 0; i < 5; i++) {
                line(c, 118+i, 152, 100+i/2, 132);
                line(c, 137-i, 152, 155-i/2, 132);
            }
        }

        private void tomb(boolean sith) {
            sky(0x130F25, sith ? 0xDA3036 : 0xA84432, 0xFFB05A);
            int fire = sith ? 0xFF180A : 0xFF7C33;
            glow(fire, 128, 90, 85);
            oval(0xFFB670, 128, 90, 49, 49);
            oval(0x210C20, 128, 90, 47, 47);
            ridge(0x651D2D, 159, 50, 17);
            ridge(0x42142B, 174, 42, 17);
            for (int side : new int[]{-1,1}) {
                for (int y = 32; y < 182; y++) {
                    int w = Math.min(19, (y-32)/6);
                    int x = 128 + side*67 - w;
                    rect(0x261328, x, y, 2*w, 1);
                    rect(0x7A2734, x, y, w, 1);
                }
                for (int y = 92; y < 164; y += 10) rect(fire, 127 + side*67, y, 2, 6);
            }
            robe(128, 158, 96, 0x3E1421, 0xFF6B38);
            oval(0x100B17, 128, 78, 9, 11);
            for (int side : new int[]{-1,1}) {
                glow(fire, 128+side*4, 79, 8);
                line(0xFFE392, 128+side*2, 80, 128+side*6, 78);
                for (int i = 0; i < 12; i++) line(0x270F24, 128+side*(10+i), 98, 128+side*(33+i/2), 135);
            }
            rect(0x1A0F20, 0, 152, W, H-152);
            for (int y = 154; y < H; y += 5) {
                int w = (y-148)*2;
                rect(0x9A3A35, 128-w, y, w*2, 1);
            }
            robe(128, 199, 39, 0x100C1D, fire);
            if (sith) {
                glow(0xED1313, 149, 162, 35);
                line(0xFF3D28, 136, 180, 162, 142);
                line(0xFFE1BA, 137, 180, 163, 142);
            }
        }
    }
}

package com.resurgence.client.styles;

import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.client.styles.StyleCategory.Shape;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Paints the small pictures of the Styles tab out of the textures themselves. Slow: never on the render thread. */
final class StylePreview {
    static final int SIZE = 96;
    /** Points per pixel and direction. */
    private static final int FINE = 2;

    private record Tex(int w, int h, int[] argb) {
        /** Only the first picture of an animation. */
        Tex firstFrame() {
            return h > w && h % w == 0 ? new Tex(w, w, java.util.Arrays.copyOf(argb, w * w)) : this;
        }
    }

    /** A part of a texture (0 to 1) on a parallelogram: corner, then the directions its width and height go to. */
    private record Layer(Tex tex, float u, float v, float uw, float vh, float x, float y, float ax, float ay, float bx, float by,
                         float light, int tint) {}

    private final Styles.Source style;
    /** Where the textures that the style does not have come from. */
    private final Styles.Source fallback;
    private final List<Layer> layers = new ArrayList<>();

    private StylePreview(Styles.Source style, Styles.Source fallback) {
        this.style = style;
        this.fallback = fallback;
    }

    static int[] paint(StyleCategory c, Styles.Source style, Styles.Source fallback) throws IOException {
        StylePreview p = new StylePreview(style, fallback);
        p.build(c);
        return p.render();
    }

    private void build(StyleCategory c) throws IOException {
        Shape shape = c.shape;
        switch (shape) {
            case FLAT -> {
                Tex t = null;
                for (int i = 0; i < c.files.size() && t == null; i++) { // the first one the style really has
                    t = read(style, c.files.get(i)[0]);
                }
                flat((t != null ? t : tex(c.files.getFirst()[0])).firstFrame(), 0f, 0f, 1f, 1f, 0.06f, 0.06f, 0.88f, 0.88f);
            }
            case CUBE -> {
                Tex t = tex(c.files.getFirst()[0]).firstFrame();
                cube(t, t, 0.46f, -1, -1);
            }
            case ANCHOR -> cube(tex("block/respawn_anchor_top.png").firstFrame(), tex("block/respawn_anchor_side4.png").firstFrame(), 0.46f, -1, -1);
            case DEEPSLATE -> cube(tex("block/deepslate_top.png").firstFrame(), tex("block/deepslate.png").firstFrame(), 0.46f, -1, -1);
            case SNOW -> cube(tex("block/snow.png").firstFrame(), tex("block/grass_block_snow.png").firstFrame(), 0.46f, -1, -1);
            case GRASS -> {
                Tex map = tex("colormap/grass.png");
                int green = map.argb[173 * map.h / 256 * map.w + 51 * map.w / 256]; // plains
                cube(tex("block/grass_block_top.png").firstFrame(), tex("block/grass_block_side.png").firstFrame(), 0.46f, green, -1);
                Tex side = tex("block/grass_block_side_overlay.png").firstFrame();
                sides(side, 0f, 0f, 1f, 1f, 0.46f, green, true);
            }
            case CRYSTAL -> {
                Tex t = tex("entity/end_crystal/end_crystal.png");
                box(t, 32, 0.24f);
                box(t, 0, 0.46f);
            }
            case ARMOR -> {
                String[] parts = {"helmet", "chestplate", "leggings", "boots"};
                for (int i = 0; i < 4; i++) {
                    Tex t = read(style, "item/netherite_" + parts[i] + ".png");
                    if (t == null) {
                        t = read(style, "item/diamond_" + parts[i] + ".png");
                    }
                    flat((t != null ? t : tex("item/netherite_" + parts[i] + ".png")).firstFrame(), 0f, 0f, 1f, 1f, 0.02f + i % 2 * 0.49f, 0.02f + i / 2 * 0.49f, 0.47f, 0.47f);
                }
            }
            case SHIELD -> flat(tex("entity/shield_base_nopattern.png"), 1 / 64f, 1 / 64f, 12 / 64f, 22 / 64f, 0.25f, 0.04f, 0.5f, 0.92f);
            case INVENTORY -> flat(tex("gui/container/inventory.png"), 0f, 0f, 176 / 256f, 166 / 256f, 0f, 0.03f, 1f, 0.94f);
            case BUTTON -> flat(tex("gui/sprites/widget/button.png"), 0f, 0f, 0.2f, 1f, 0f, 0.25f, 1f, 0.5f);
            case HOTBAR -> flat(tex("gui/sprites/hud/hotbar.png"), 0f, 0f, 42 / 182f, 1f, 0f, 0.24f, 1f, 0.52f);
        }
    }

    private Tex tex(String name) throws IOException {
        Tex t = read(style, name);
        if (t == null) {
            t = read(fallback, name);
        }
        if (t == null) {
            throw new IOException("No texture " + name);
        }
        return t;
    }

    private static Tex read(Styles.Source from, String name) throws IOException {
        byte[] png = from.read("textures/" + name);
        if (png == null) {
            return null;
        }
        try (NativeImage img = NativeImage.read(png)) {
            return new Tex(img.getWidth(), img.getHeight(), img.getPixels());
        }
    }

    private void flat(Tex t, float u, float v, float uw, float vh, float x, float y, float w, float h) {
        layers.add(new Layer(t, u, v, uw, vh, x, y, w, 0f, 0f, h, 1f, -1));
    }

    /** One of the two cubes of a crystal: x is where its part of the 64 x 32 texture starts. */
    private void box(Tex t, int x, float s) {
        top(t, (x + 8) / 64f, 0f, 8 / 64f, 8 / 32f, s, -1);
        sides(t, x / 64f, 8 / 32f, 8 / 64f, 8 / 32f, s, -1, false);
    }

    private void cube(Tex top, Tex side, float s, int topTint, int sideTint) {
        top(top, 0f, 0f, 1f, 1f, s, topTint);
        sides(side, 0f, 0f, 1f, 1f, s, sideTint, true);
    }

    private static final float LEAN = 0.866f;

    private void top(Tex t, float u, float v, float uw, float vh, float s, int tint) {
        layers.add(new Layer(t, u, v, uw, vh, 0.5f, 0.5f - s, LEAN * s, s / 2f, -LEAN * s, s / 2f, 1f, tint));
    }

    /** The two sides you see. The parts of a crystal lie next to each other in its texture; a block repeats one. */
    private void sides(Tex t, float u, float v, float uw, float vh, float s, int tint, boolean block) {
        layers.add(new Layer(t, u, v, uw, vh, 0.5f - LEAN * s, 0.5f - s / 2f, LEAN * s, s / 2f, 0f, s, block ? 0.8f : 1f, tint));
        layers.add(new Layer(t, block ? u : u + uw, v, uw, vh, 0.5f, 0.5f, LEAN * s, -s / 2f, 0f, s, block ? 0.6f : 0.9f, tint));
    }

    private int[] render() {
        int[] out = new int[SIZE * SIZE];
        float[] c = new float[4];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float a = 0f;
                float r = 0f;
                float g = 0f;
                float b = 0f;
                for (int i = 0; i < FINE * FINE; i++) {
                    c[0] = c[1] = c[2] = c[3] = 0f;
                    for (Layer l : layers) {
                        blend(l, (x + (i % FINE + 0.5f) / FINE) / SIZE, (y + (i / FINE + 0.5f) / FINE) / SIZE, c);
                    }
                    a += c[0];
                    r += c[1];
                    g += c[2];
                    b += c[3];
                }
                if (a > 0f) {
                    out[y * SIZE + x] = Math.round(a / (FINE * FINE) * 255f) << 24
                            | Math.round(r / a * 255f) << 16 | Math.round(g / a * 255f) << 8 | Math.round(b / a * 255f);
                }
            }
        }
        return out;
    }

    /** Puts the point of a layer over what is there. Colors are multiplied with their alpha. */
    private static void blend(Layer l, float x, float y, float[] c) {
        float dx = x - l.x;
        float dy = y - l.y;
        float det = l.ax * l.by - l.ay * l.bx;
        float p = (dx * l.by - dy * l.bx) / det;
        float q = (dy * l.ax - dx * l.ay) / det;
        if (p < 0f || q < 0f || p >= 1f || q >= 1f) {
            return;
        }
        Tex t = l.tex;
        int argb = t.argb[Math.min(t.h - 1, (int) ((l.v + q * l.vh) * t.h)) * t.w + Math.min(t.w - 1, (int) ((l.u + p * l.uw) * t.w))];
        float a = (argb >>> 24) / 255f;
        float rest = 1f - a;
        float light = l.light * a / 255f / 255f;
        c[0] = a + c[0] * rest;
        c[1] = (argb >> 16 & 255) * (l.tint >> 16 & 255) * light + c[1] * rest;
        c[2] = (argb >> 8 & 255) * (l.tint >> 8 & 255) * light + c[2] * rest;
        c[3] = (argb & 255) * (l.tint & 255) * light + c[3] * rest;
    }
}

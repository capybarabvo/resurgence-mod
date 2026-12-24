package com.resurgence.client.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Util;
import org.joml.Matrix3x2f;

import java.util.Arrays;

/** The own background of the main screen: soft waves at both sides and sparks that rise. All of it is one GUI element. */
final class TitleWaves {
    private TitleWaves() {}

    private static final int LINES = 3, STEPS = 40, SPARKS = 26;

    /** Corners {x, y, color} in the order of the game: top left, bottom left, bottom right, top right. */
    private static float[] at = new float[4096];
    private static int[] colors = new int[2048];
    private static int n;

    private static void corner(double x, double y, int color) {
        if (n == colors.length) {
            colors = Arrays.copyOf(colors, n * 2);
            at = Arrays.copyOf(at, n * 4);
        }
        at[n * 2] = (float) x;
        at[n * 2 + 1] = (float) y;
        colors[n++] = color;
    }

    /** From the color of the left side to the one of the right side. */
    private static void quad(double topL, double topR, double y0, double bottomL, double bottomR, double y1, int left, int right) {
        corner(topL, y0, left);
        corner(bottomL, y1, left);
        corner(bottomR, y1, right);
        corner(topR, y0, right);
    }

    private static int color(int rgb, double alpha) {
        return (int) Math.round(255 * alpha) << 24 | rgb & 0xFFFFFF;
    }

    /** How far a line is from its side of the screen, as a part of the width. */
    private static double wave(int line, double y, double time) {
        return 0.045 + 0.075 * line + 0.022 * Math.sin(y * (4.2 + line) + time * 0.22 + line * 2.1) + 0.012 * Math.sin(y * 9 - time * 0.31 + line);
    }

    static void draw(GuiGraphics g, int w, int h, int rgb, boolean sparks) {
        double time = Util.getMillis() / 1000.0;
        n = 0;
        int none = color(rgb, 0);
        for (int side = 0; side < 2; side++) {
            for (int line = 0; line < LINES; line++) {
                int veil = color(rgb, 0.13), bright = color(rgb, 0.55 - 0.13 * line);
                for (int i = 0; i < STEPS; i++) {
                    double t = (double) i / STEPS, b = (double) (i + 1) / STEPS;
                    double x0 = w * wave(line, t + side * 3, time), x1 = w * wave(line, b + side * 3, time);
                    double y0 = h * t, y1 = h * b;
                    if (side == 0) {
                        quad(0, x0, y0, 0, x1, y1, veil, none);
                        quad(x0 - 1, x0, y0, x1 - 1, x1, y1, none, bright);
                        quad(x0, x0 + 1, y0, x1, x1 + 1, y1, bright, none);
                    } else {
                        quad(w - x0, w, y0, w - x1, w, y1, none, veil);
                        quad(w - x0 - 1, w - x0, y0, w - x1 - 1, w - x1, y1, none, bright);
                        quad(w - x0, w - x0 + 1, y0, w - x1, w - x1 + 1, y1, bright, none);
                    }
                }
            }
        }
        for (int i = 0; sparks && i < SPARKS; i++) {
            double seed = i * 0.6180339887 % 1, way = (time * (0.018 + 0.022 * seed) + i * 0.381966) % 1;
            double x = w * ((i * 0.754877 + 0.1) % 1) + 7 * Math.sin(time * 0.5 + i), y = h * (1.03 - 1.06 * way), size = 0.7 + 1.3 * seed;
            int c = color(rgb, 0.6 * Math.sin(Math.PI * way));
            quad(x - size, x + size, y - size, x - size, x + size, y + size, c, c);
        }
        g.guiRenderState.submitGuiElement(new State(Arrays.copyOf(at, n * 2), Arrays.copyOf(colors, n), new Matrix3x2f(g.pose()),
                g.scissorStack.peek(), new ScreenRectangle(0, 0, w, h)));
    }

    private record State(float[] at, int[] colors, Matrix3x2f pose, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            for (int i = 0; i < colors.length; i++) {
                out.addVertexWith2DPose(pose, at[i * 2], at[i * 2 + 1]).setColor(colors[i]);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }
}

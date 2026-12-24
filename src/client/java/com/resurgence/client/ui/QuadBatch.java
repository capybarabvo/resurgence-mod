package com.resurgence.client.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.util.Arrays;

/**
 * Collects the rectangles of one shape and hands them to the game as a single GUI element.
 *
 * GuiGraphics.fill makes one element per rectangle, and the game compares every new element with the ones
 * already submitted to find its layer: the thousands of tiny rectangles of the smooth corners made that
 * quadratic, and the menu took 100 ms per frame. The rectangles, their order and their colors are the same.
 */
public final class QuadBatch implements Raster.Sink {
    private static final float EPS = 1e-3f; // float noise of the 1/scale pose

    private int[] quads = new int[5 * 256]; // {x0, y0, x1, y1, argb}
    private int n;
    private int minX, minY, maxX, maxY;

    @Override
    public void fill(int x0, int y0, int x1, int y1, int argb) {
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        if (n == 0) {
            minX = x0;
            minY = y0;
            maxX = x1;
            maxY = y1;
        } else {
            minX = Math.min(minX, x0);
            minY = Math.min(minY, y0);
            maxX = Math.max(maxX, x1);
            maxY = Math.max(maxY, y1);
        }
        if (n + 5 > quads.length) {
            quads = Arrays.copyOf(quads, quads.length * 2);
        }
        quads[n++] = x0;
        quads[n++] = y0;
        quads[n++] = x1;
        quads[n++] = y1;
        quads[n++] = argb;
    }

    /** Submits the collected rectangles with the current pose and scissor of g, then empties the batch. */
    public void flush(GuiGraphics g) {
        if (n == 0) {
            return;
        }
        int[] copy = Arrays.copyOf(quads, n);
        n = 0;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        ScreenRectangle scissor = g.scissorStack.peek();
        ScreenRectangle bounds = bounds(pose);
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }
        if (bounds != null) { // null = entirely outside the scissor
            g.guiRenderState.submitGuiElement(new State(copy, pose, scissor, bounds));
        }
    }

    /** Every GUI pixel the shape touches. ScreenRectangle.transformMaxBounds can miss the last half pixel. */
    private ScreenRectangle bounds(Matrix3x2f pose) {
        Vector2f a = pose.transformPosition(minX, minY, new Vector2f());
        Vector2f b = pose.transformPosition(maxX, maxY, new Vector2f());
        int x0 = (int) Math.floor(Math.min(a.x, b.x) + EPS);
        int y0 = (int) Math.floor(Math.min(a.y, b.y) + EPS);
        int x1 = (int) Math.ceil(Math.max(a.x, b.x) - EPS);
        int y1 = (int) Math.ceil(Math.max(a.y, b.y) - EPS);
        return new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
    }

    private record State(int[] quads, Matrix3x2f pose, ScreenRectangle scissorArea, ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            for (int i = 0; i < quads.length; i += 5) {
                int x0 = quads[i];
                int y0 = quads[i + 1];
                int x1 = quads[i + 2];
                int y1 = quads[i + 3];
                int c = quads[i + 4];
                out.addVertexWith2DPose(pose, x0, y0).setColor(c);
                out.addVertexWith2DPose(pose, x0, y1).setColor(c);
                out.addVertexWith2DPose(pose, x1, y1).setColor(c);
                out.addVertexWith2DPose(pose, x1, y0).setColor(c);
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

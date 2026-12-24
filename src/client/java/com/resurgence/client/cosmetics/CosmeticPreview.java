package com.resurgence.client.cosmetics;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** A model that turns in a card of the menu. The sides are sorted from back to front: there is no depth in a menu. */
public final class CosmeticPreview {
    private CosmeticPreview() {}

    private record Side(float depth, float[] corners, int color, int texture) {}

    /** @param turn degrees */
    public static void draw(GuiGraphics g, Cosmetics.Loaded look, int x, int y, int w, int h, float turn, float alpha) {
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        ScreenRectangle bounds = new ScreenRectangle(x, y, w, h).transformMaxBounds(pose);
        ScreenRectangle scissor = g.scissorStack.peek();
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }
        if (bounds == null || alpha <= 0.004f) {
            return;
        }
        float[] b = look.model().box;
        float across = (float) Math.hypot(b[3] - b[0], b[5] - b[2]);
        float scale = 0.92f * Math.min(w / Math.max(1f, across), h / Math.max(1f, b[4] - b[1]));
        Matrix4f m = new Matrix4f().translate(x + w / 2f, y + h / 2f, 0).scale(scale, -scale, scale)
                .rotateX(0.18f).rotateY((float) Math.toRadians(turn))
                .translate(-(b[0] + b[3]) / 2, -(b[1] + b[4]) / 2, -(b[2] + b[5]) / 2);
        List<Side> sides = new ArrayList<>();
        Vector3f v = new Vector3f();
        for (CosmeticModel.Quad q : look.model().quads) {
            float facing = m.transformDirection(q.nx(), q.ny(), q.nz(), v).z / scale;
            if (facing <= 0f) {
                continue;
            }
            float up = -v.y / scale;
            float[] p = q.corners();
            float[] out = new float[16];
            float depth = 0f;
            for (int i = 0; i < 4; i++) {
                m.transformPosition(p[i * 5], p[i * 5 + 1], p[i * 5 + 2], v);
                out[i * 4] = v.x;
                out[i * 4 + 1] = v.y;
                out[i * 4 + 2] = p[i * 5 + 3];
                out[i * 4 + 3] = p[i * 5 + 4];
                depth += v.z;
            }
            float light = Math.max(q.glow() / 15f, Math.min(1f, 0.55f + 0.3f * facing + 0.25f * up));
            int l = Math.round(255 * light);
            sides.add(new Side(depth, out, Math.round(255 * Math.min(1f, alpha)) << 24 | l << 16 | l << 8 | l, q.texture()));
        }
        sides.sort((a, c) -> Float.compare(a.depth(), c.depth()));
        for (int t = 0; t < look.textures().size(); t++) {
            int texture = t;
            AbstractTexture picture = Minecraft.getInstance().getTextureManager().getTexture(look.textures().get(t));
            g.guiRenderState.submitGuiElement(new State(sides.stream().filter(s -> s.texture() == texture).toList(), pose,
                    TextureSetup.singleTexture(picture.getTextureView(), picture.getSampler()), scissor, bounds));
        }
    }

    private record State(List<Side> sides, Matrix3x2f pose, TextureSetup textureSetup, ScreenRectangle scissorArea,
                         ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            for (Side s : sides) {
                float[] p = s.corners();
                for (int i = 3; i >= 0; i--) {
                    out.addVertexWith2DPose(pose, p[i * 4], p[i * 4 + 1]).setUv(p[i * 4 + 2], p[i * 4 + 3]).setColor(s.color());
                }
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI_TEXTURED;
        }
    }
}

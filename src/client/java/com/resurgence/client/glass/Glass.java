package com.resurgence.client.glass;

/*
 * Liquid glass after two mods, used with the permission of their authors (both MIT, see THIRD_PARTY_NOTICES.txt):
 * ReGlass by RedxAx (https://github.com/RedxAx/ReGlass) and WalksyLib by Walksy (https://github.com/Walksy/WalksyLib).
 *
 * They draw all the glass in one pass over the whole screen, which looks at every shape for every pixel.
 * Here each shape is one quad among the other GUI elements: it costs only the pixels it covers, and the
 * game itself takes care of the order, the clipping and the animations.
 */

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.util.OptionalInt;

/** Draws glass and prepares the blurred picture of the game that shows through it. Render thread only. */
public final class Glass {
    private Glass() {}

    /** Room for the shadow around a shape, in GUI pixels. */
    private static final float SHADOW = 15f;

    private static final VertexFormat FORMAT = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION)
            .add("Color", VertexFormatElement.COLOR)
            .add("UV0", VertexFormatElement.UV0)
            .add("UV1", VertexFormatElement.UV1)
            .add("UV2", VertexFormatElement.UV2)
            .add("LineWidth", VertexFormatElement.LINE_WIDTH)
            .add("Normal", VertexFormatElement.NORMAL)
            .padding(1)
            .build();

    private static final RenderPipeline FULL = glass("glass", false);
    /** Without the color fringes: a third of the texture reads. */
    private static final RenderPipeline PLAIN = glass("glass_plain", true);
    private static final RenderPipeline DOWN = blur("glass_down");
    private static final RenderPipeline UP = blur("glass_up");

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("resurgence-client", path);
    }

    private static RenderPipeline glass(String name, boolean plain) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id("core/glass"))
                .withFragmentShader(id("core/glass"))
                .withSampler("Sampler0")
                .withSampler("Sampler1")
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withVertexFormat(FORMAT, VertexFormat.Mode.QUADS);
        return (plain ? b.withShaderDefine("PLAIN") : b).build();
    }

    private static RenderPipeline blur(String name) {
        return RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
                .withLocation(id("pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(id("core/" + name))
                .withSampler("InSampler")
                .build();
    }

    // ------------------------------------------------------------------ what is behind

    private static final class Layer {
        final GpuTexture texture;
        final GpuTextureView view;

        Layer(String name, int w, int h) {
            texture = RenderSystem.getDevice().createTexture("Resurgence glass " + name,
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, TextureFormat.RGBA8,
                    Math.max(1, w), Math.max(1, h), 1, 1);
            view = RenderSystem.getDevice().createTextureView(texture);
        }

        void close() {
            view.close();
            texture.close();
        }
    }

    private static final int STEPS = 4;
    /** 1/2, 1/4, 1/8 and 1/16 of the screen on the way down; 1/2 (clear), 1/4 (frosted) and 1/8 on the way up. */
    private static final Layer[] down = new Layer[STEPS];
    private static final Layer[] up = new Layer[STEPS - 1];
    private static TextureSetup setup;
    private static int width;
    private static int height;
    /** Something made of glass is on screen in this frame. */
    private static boolean wanted;
    /** What is behind the glass of this frame is drawn by the GUI itself. */
    private static boolean late;

    private static TextureSetup textures() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (setup == null || width != main.width || height != main.height) {
            width = main.width;
            height = main.height;
            for (int i = 0; i < STEPS; i++) {
                if (down[i] != null) {
                    down[i].close();
                }
                down[i] = new Layer("down " + i, width >> i + 1, height >> i + 1);
                if (i < STEPS - 1) {
                    if (up[i] != null) {
                        up[i].close();
                    }
                    up[i] = new Layer("up " + i, width >> i + 1, height >> i + 1);
                }
            }
            GpuSampler s = sampler();
            setup = TextureSetup.doubleTexture(up[0].view, s, up[1].view, s);
        }
        wanted = true;
        return setup;
    }

    private static GpuSampler sampler() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    /** Before the GUI is drawn: nine small passes, and only in frames that have glass in them. */
    public static void beforeGui() {
        if (!late) {
            capture();
        }
    }

    /** In place of the blur of the game, which nobody asked for in such a frame. */
    public static boolean insteadOfBlur() {
        if (!late) {
            return false;
        }
        late = false;
        capture();
        return true;
    }

    /**
     * For a screen that draws its own background: glass that comes after this call looks at it.
     * Without it the glass would see the last frame, itself included.
     */
    public static void lookAtGui(GuiGraphics g) {
        g.nextStratum();
        try {
            g.blurBeforeThisStratum(); // the only place where the game stops in the middle of its GUI
            late = true;
        } catch (IllegalStateException e) {
            late = false; // another mod had it blurred already
        }
    }

    private static void capture() {
        if (!wanted) {
            return;
        }
        wanted = false;
        GpuTextureView from = Minecraft.getInstance().getMainRenderTarget().getColorTextureView();
        for (Layer l : down) {
            pass(DOWN, from, l.view);
            from = l.view;
        }
        pass(UP, down[3].view, up[2].view);
        pass(UP, up[2].view, up[1].view);
        pass(UP, down[1].view, up[0].view);
    }

    private static void pass(RenderPipeline pipeline, GpuTextureView from, GpuTextureView to) {
        try (RenderPass p = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Resurgence glass", to, OptionalInt.empty())) {
            p.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(p);
            p.bindTexture("InSampler", from, sampler());
            p.draw(0, 3);
        }
    }

    // ------------------------------------------------------------------ one shape

    /**
     * @param r    corner radius, in GUI pixels like the rest
     * @param fade opacity of the whole thing, 0..1
     */
    public static void draw(GuiGraphics g, float x, float y, float w, float h, float r, Material m, float fade) {
        if (fade <= 0.004f || w <= 0 || h <= 0) {
            return;
        }
        Config c = Config.get();
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float unit = (float) Minecraft.getInstance().getWindow().getGuiScale()
                * (float) Math.sqrt(Math.abs(pose.determinant()));
        float margin = m.shadow() > 0f && c.glassQuality > 0 ? SHADOW : 1f;
        ScreenRectangle scissor = g.scissorStack.peek();
        ScreenRectangle bounds = bounds(pose, x - margin, y - margin, x + w + margin, y + h + margin);
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }
        if (bounds == null) {
            return;
        }
        Material use = c.glassQuality > 0 ? m : m.withoutShadow();
        g.guiRenderState.submitGuiElement(new Shape(x, y, w, h, Math.min(r, Math.min(w, h) / 2f), margin, unit, use,
                Math.min(1f, fade), Math.min(1f, m.frost() * c.glassFrost / 100f), Math.min(1f, m.refraction() * c.glassRefraction / 200f),
                c.glassQuality > 1 ? FULL : PLAIN, textures(), pose, scissor, bounds));
    }

    private static ScreenRectangle bounds(Matrix3x2f pose, float x0, float y0, float x1, float y1) {
        Vector2f a = pose.transformPosition(x0, y0, new Vector2f());
        Vector2f b = pose.transformPosition(x1, y1, new Vector2f());
        int left = (int) Math.floor(Math.min(a.x, b.x));
        int top = (int) Math.floor(Math.min(a.y, b.y));
        return new ScreenRectangle(left, top, (int) Math.ceil(Math.max(a.x, b.x)) - left, (int) Math.ceil(Math.max(a.y, b.y)) - top);
    }

    private record Shape(float x, float y, float w, float h, float r, float margin, float unit, Material m, float fade,
                         float frost, float refraction, RenderPipeline pipeline, TextureSetup textureSetup,
                         Matrix3x2f pose, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            vertex(out, -1, -1);
            vertex(out, -1, 1);
            vertex(out, 1, 1);
            vertex(out, 1, -1);
        }

        private void vertex(VertexConsumer out, int sx, int sy) {
            float dx = sx * (w / 2 + margin);
            float dy = sy * (h / 2 + margin);
            out.addVertexWith2DPose(pose, x + w / 2 + dx, y + h / 2 + dy)
                    .setColor(m.tint())
                    .setUv(dx * unit, dy * unit)
                    .setUv1(Math.round(w * unit * 2f), Math.round(h * unit * 2f)) // half of it, times four
                    .setUv2(Math.round(r * unit * 4f), m.packedTone())
                    .setLineWidth((float) Math.floor(unit * 16f) + fade * 0.99f)
                    .setNormal(frost, refraction, m.rim());
        }
    }
}

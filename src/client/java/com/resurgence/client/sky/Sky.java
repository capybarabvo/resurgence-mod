package com.resurgence.client.sky;

/*
 * Where the game is asked for its sky, and how the skies of resource packs lie on top of it, follows
 * Skyboxify (https://modrinth.com/mod/skyboxify),
 * used with the permission of its author. See THIRD_PARTY_NOTICES.txt.
 */

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.resurgence.client.Config;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** The custom sky: decides once per frame what is shown, then draws it at the right moment. Render thread only. */
public final class Sky {
    private Sky() {}

    public static final String[] WHEN = {"Always", "At night", "By day"};
    public static final String[] DETAIL = {"Low", "Balanced", "High"};

    private static Config cfg() {
        return Config.get();
    }

    // ------------------------------------------------------------------ this frame

    private record Shown(SkyLayer.Blend blend, PackSkies.Picture picture, Matrix4f turn, float alpha) {}

    /** True while the level is being drawn (after its fog has been worked out). */
    public static boolean inLevel;

    private static SkyPreset preset;
    private static float presetAlpha;
    private static final List<Shown> shown = new ArrayList<>();
    private static boolean nether;

    private static long lastFrame;
    private static double seconds;
    private static double spin;
    private static double cycle;

    /** Everything that moves goes on from where it is, so changing a speed never makes the sky jump. */
    private static float tick() {
        long now = System.nanoTime();
        float dt = Math.min(0.25f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (Minecraft.getInstance().isPaused()) {
            return 0f;
        }
        Config c = cfg();
        seconds = (seconds + dt * c.skySpeed / 100.0) % 36000.0;
        spin = (spin + dt * c.skySpin / 60.0) % 360.0;
        cycle = (cycle + dt * c.skyCycle / 6000.0) % 1.0;
        return dt;
    }

    /** When the game has gathered what it needs for its own sky. */
    public static void extract(ClientLevel level, float partial, Camera camera, SkyRenderState state) {
        Config c = cfg();
        preset = null;
        shown.clear();
        nether = false;
        String choice = c.skyChoice;
        if (choice.isEmpty()) {
            PackSkies.unload();
            return;
        }
        float dt = tick();
        int world;
        if (state.skybox == DimensionType.Skybox.END) {
            world = 1;
        } else if (state.skybox == DimensionType.Skybox.NONE) {
            if (level.dimension() != Level.NETHER) {
                return;
            }
            world = -1;
        } else {
            world = 0;
        }
        if (!(world == 0 ? c.skyOverworld : world == 1 ? c.skyEnd : c.skyNether)) {
            return;
        }
        float rain = level.getRainLevel(partial);
        SkyPreset p = SkyPreset.byId(choice);
        if (p != null) {
            PackSkies.unload();
            float a = c.skyOpacity / 100f;
            if (world == 0) {
                a *= c.skyRain ? 1f - rain : 1f;
                float day = smooth(-0.22f, 0.12f, (float) Math.cos(state.sunAngle));
                a *= c.skyWhen == 1 ? 1f - day : c.skyWhen == 2 ? day : 1f;
            }
            if (a > 0.002f && !shaderPack()) {
                preset = p;
                presetAlpha = a;
            }
        } else {
            layers(level, partial, camera, state, choice, world, rain, dt);
        }
        if (world == -1 && active()) { // the game has no sky here: ask it for an empty one to draw on
            nether = true;
            state.skybox = DimensionType.Skybox.OVERWORLD;
            state.skyColor = 0;
            state.sunriseAndSunsetColor = 0;
            state.starBrightness = 0f;
            state.rainBrightness = 0f;
            state.shouldRenderDarkDisc = false;
        }
    }

    private static void layers(ClientLevel level, float partial, Camera camera, SkyRenderState state, String choice,
                               int world, float rain, float dt) {
        Config c = cfg();
        String biome = level.getBiome(camera.blockPosition()).unwrapKey().map(k -> k.identifier().toString()).orElse("");
        long time = level.getDayTime();
        float thunder = level.getThunderLevel(partial);
        float turn = world == 0 ? state.sunAngle / (float) (Math.PI * 2) : 0f;
        for (PackSkies.Layer l : PackSkies.layers(choice, world)) {
            SkyLayer r = l.rules();
            float wanted = r.fits(biome, (int) Math.floor(camera.position().y), time) ? 1f : 0f;
            float[] now = l.shown();
            now[0] = now[0] < 0f ? wanted : now[0] + Math.max(-dt / r.transition, Math.min(dt / r.transition, wanted - now[0]));
            float a = now[0] * r.fade((int) Math.floorMod(time, 24000L)) * (world == 0 ? r.weather(rain, thunder) : 1f)
                    * c.skyOpacity / 100f;
            if (a > 0.002f) {
                Matrix4f m = new Matrix4f().rotateY((float) Math.toRadians(-90));
                float angle = (float) Math.toRadians(r.degrees(turn, time) % 360f);
                shown.add(new Shown(r.blend, l.picture(), m.rotate(angle, r.axis[0], r.axis[1], r.axis[2]), a));
            }
        }
    }

    private static float smooth(float from, float to, float v) {
        float t = Math.max(0f, Math.min(1f, (v - from) / (to - from)));
        return t * t * (3f - 2f * t);
    }

    /** True while a sky of ours is on screen. */
    public static boolean active() {
        return preset != null || !shown.isEmpty();
    }

    /** Nothing of the game's own sky could be seen behind it. */
    public static boolean covers() {
        return nether || preset != null && presetAlpha > 0.998f;
    }

    public static boolean hidesSun() {
        return nether || active() && !cfg().skySun;
    }

    public static boolean hidesMoon() {
        return nether || active() && !cfg().skyMoon;
    }

    public static boolean hidesStars() {
        return nether || active() && !cfg().skyStars;
    }

    /** The fog takes the color of the horizon, or the land would end in a pale wall in front of the sky. */
    public static Vector4f fog(Vector4f color, Camera camera) {
        if (preset == null || !cfg().skyFog || camera.getFluidInCamera() != FogType.NONE
                || camera.entity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) {
            return color;
        }
        float[] h = adjust(preset.horizon);
        float a = presetAlpha;
        return new Vector4f(color.x + (h[0] - color.x) * a, color.y + (h[1] - color.y) * a, color.z + (h[2] - color.z) * a, color.w);
    }

    /** The same colors as at the end of sky.fsh. */
    private static float[] adjust(float[] c) {
        double a = hue() * Math.PI * 2;
        float cos = (float) Math.cos(a);
        float sin = (float) Math.sin(a) * 0.57735f;
        float grey = (c[0] + c[1] + c[2]) / 3f * (1f - cos);
        float[] o = {
            c[0] * cos + (c[2] - c[1]) * sin + grey,
            c[1] * cos + (c[0] - c[2]) * sin + grey,
            c[2] * cos + (c[1] - c[0]) * sin + grey};
        float l = o[0] * 0.299f + o[1] * 0.587f + o[2] * 0.114f;
        for (int i = 0; i < 3; i++) {
            o[i] = Math.max(0f, Math.min(1f, (l + (o[i] - l) * cfg().skySaturation / 100f) * cfg().skyBrightness / 100f));
        }
        return o;
    }

    private static float hue() {
        return (float) ((cfg().skyHue / 360.0 + cycle) % 1.0);
    }

    // ------------------------------------------------------------------ shader packs

    private static Object iris;
    private static Method inUse;

    static {
        if (FabricLoader.getInstance().isModLoaded("iris")) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = api.getMethod("getInstance").invoke(null);
                inUse = api.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException | LinkageError e) {
                com.resurgence.ResurgenceClient.LOGGER.warn("Cannot ask Iris whether a shader pack is on", e);
            }
        }
    }

    /** A shader pack of Iris draws a sky of its own, in place of the game's and of ours. */
    public static boolean shaderPack() {
        try {
            return inUse != null && (boolean) inUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ drawing

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("resurgence-client", path);
    }

    private static final Map<Integer, RenderPipeline> PRESETS = new HashMap<>();
    private static final Map<SkyLayer.Blend, RenderPipeline> LAYERS = new HashMap<>();

    private static final VertexFormat PREVIEW_FORMAT = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION)
            .add("Color", VertexFormatElement.COLOR)
            .add("UV0", VertexFormatElement.UV0)
            .add("LineWidth", VertexFormatElement.LINE_WIDTH)
            .build();

    private static RenderPipeline pipeline(SkyPreset p, int detail, boolean preview) {
        return PRESETS.computeIfAbsent(p.ordinal() * 8 + detail * 2 + (preview ? 1 : 0), k -> {
            RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/sky_" + p.id() + "_" + detail + (preview ? "_preview" : "")))
                    .withVertexShader(id("core/sky"))
                    .withFragmentShader(id("core/sky"))
                    .withShaderDefine("PRESET", p.ordinal())
                    .withShaderDefine("DETAIL", detail)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(preview ? PREVIEW_FORMAT : DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS);
            return (preview ? b.withShaderDefine("PREVIEW") : b).build();
        });
    }

    private static RenderPipeline pipeline(SkyLayer.Blend blend) {
        return LAYERS.computeIfAbsent(blend, k -> {
            RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/sky_layer_" + blend.name().toLowerCase(java.util.Locale.ROOT)))
                    .withVertexShader(id("core/sky_texture"))
                    .withFragmentShader(id("core/sky_texture"))
                    .withSampler("Sampler0")
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS);
            BlendFunction f = switch (blend) {
                case ALPHA, REPLACE -> new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE);
                case ADD -> new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE);
                case SUBTRACT -> new BlendFunction(SourceFactor.ONE_MINUS_DST_COLOR, DestFactor.ZERO, SourceFactor.ZERO, DestFactor.ONE);
                case MULTIPLY -> new BlendFunction(SourceFactor.DST_COLOR, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE);
                case DODGE -> new BlendFunction(SourceFactor.ONE, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE);
                case BURN -> new BlendFunction(SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_COLOR, SourceFactor.ZERO, DestFactor.ONE);
                case SCREEN -> new BlendFunction(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR, SourceFactor.ZERO, DestFactor.ONE);
                case OVERLAY -> new BlendFunction(SourceFactor.DST_COLOR, DestFactor.SRC_COLOR, SourceFactor.ZERO, DestFactor.ONE);
            };
            RenderPipeline made = b.withBlend(f).build();
            irisSky(made);
            return made;
        });
    }

    /** With a shader pack the layers of a resource pack go through its shader for textured skies. */
    private static void irisSky(RenderPipeline pipeline) {
        if (iris == null) {
            return;
        }
        try {
            Class<?> program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            Object textured = program.getField("SKY_TEXTURED").get(null);
            iris.getClass().getMethod("assignPipeline", RenderPipeline.class, program).invoke(iris, pipeline, textured);
        } catch (ReflectiveOperationException | RuntimeException e) {
            com.resurgence.ResurgenceClient.LOGGER.warn("Iris does not take the sky layers", e);
        }
    }

    /** Six sides around the camera, with the places OptiFine gives them in the picture (three by two). */
    private static GpuBuffer box;

    private static GpuBuffer box() {
        if (box == null) {
            try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX.getVertexSize())) {
                BufferBuilder b = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                float q = (float) (Math.PI / 2);
                Matrix4f m = new Matrix4f().rotateX(q).rotateZ(-q);
                side(b, m, 4);
                side(b, new Matrix4f(m).rotateX(q), 1);
                side(b, new Matrix4f(m).rotateX(-q), 0);
                side(b, m.rotateZ(q), 5);
                side(b, m.rotateZ(q), 2);
                side(b, m.rotateZ(q), 3);
                try (MeshData mesh = b.buildOrThrow()) {
                    box = RenderSystem.getDevice().createBuffer(() -> "Resurgence sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                }
            }
        }
        return box;
    }

    private static void side(BufferBuilder b, Matrix4fc m, int side) {
        float u = side % 3 / 3f;
        float v = side / 3 / 2f;
        b.addVertex(m, -100f, -100f, -100f).setUv(u, v);
        b.addVertex(m, -100f, -100f, 100f).setUv(u, v + 0.5f);
        b.addVertex(m, 100f, -100f, 100f).setUv(u + 1 / 3f, v + 0.5f);
        b.addVertex(m, 100f, -100f, -100f).setUv(u + 1 / 3f, v);
    }

    /** After the plain sky and the sunrise, before the sun, the moon and the stars. */
    public static void render() {
        Config c = cfg();
        Matrix4f own = new Matrix4f().rotateZ((float) Math.toRadians(c.skyTilt)).rotateY((float) Math.toRadians(c.skyTurn + spin));
        if (preset != null) {
            draw(pipeline(preset, c.skyDetail, false), null, own,
                    new Vector4f(hue(), c.skySaturation / 100f, c.skyBrightness / 100f, presetAlpha),
                    new Vector3f((float) seconds, c.skyShooting ? 1f : 0f, 0f));
        }
        for (Shown s : shown) {
            float a = s.alpha;
            Vector4f color = switch (s.blend) {
                case ALPHA, ADD, REPLACE -> new Vector4f(1f, 1f, 1f, a);
                case MULTIPLY -> new Vector4f(a, a, a, a);
                default -> new Vector4f(a, a, a, 1f);
            };
            draw(pipeline(s.blend), s.picture, new Matrix4f(own).mul(s.turn), color,
                    new Vector3f(hue(), c.skySaturation / 100f, c.skyBrightness / 100f));
        }
    }

    private static void draw(RenderPipeline pipeline, PackSkies.Picture picture, Matrix4f model, Vector4f color, Vector3f more) {
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
                new Matrix4f(RenderSystem.getModelViewMatrix()).mul(model), color, more, new Matrix4f());
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer index = indices.getBuffer(36);
        GpuBuffer vertices = box();
        var texture = picture == null ? null : picture.getTextureView(); // may upload, which a render pass does not allow
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Resurgence sky",
                main.getColorTextureView(), OptionalInt.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            if (texture != null) {
                pass.bindTexture("Sampler0", texture, picture.getSampler());
            }
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(index, indices.type());
            pass.drawIndexed(0, 0, 36, 1);
        }
    }

    // ------------------------------------------------------------------ the little pictures in the menu

    /** A living preview of a sky, with the colors that are set. */
    public static void preview(GuiGraphics g, SkyPreset p, int x, int y, int w, int h, float alpha) {
        ScreenRectangle scissor = g.scissorStack.peek();
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        ScreenRectangle bounds = new ScreenRectangle(x, y, w, h).transformMaxBounds(pose);
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
        }
        if (bounds == null || alpha <= 0.004f) {
            return;
        }
        Config c = cfg();
        int color = Math.round(Math.min(1f, alpha) * 255) << 24 | Math.round(hue() * 255) << 16
                | Math.round(c.skySaturation / 200f * 255) << 8 | Math.round(c.skyBrightness / 200f * 255);
        g.guiRenderState.submitGuiElement(new Preview(pipeline(p, 0, true), x, y, w, h, color,
                (float) (System.nanoTime() / 1_000_000L % 600_000L / 1000.0) * c.skySpeed / 100f, pose, scissor, bounds));
    }

    private record Preview(RenderPipeline pipeline, int x, int y, int w, int h, int color, float time, Matrix3x2f pose,
                           ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer out) {
            vertex(out, -1, -1);
            vertex(out, -1, 1);
            vertex(out, 1, 1);
            vertex(out, 1, -1);
        }

        private void vertex(VertexConsumer out, int sx, int sy) {
            out.addVertexWith2DPose(pose, x + w * (sx + 1) / 2f, y + h * (sy + 1) / 2f)
                    .setColor(color).setUv(sx, sy).setLineWidth(time);
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }
}

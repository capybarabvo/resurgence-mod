package com.resurgence.client.modules;

/* Port of Natural Motion Blur (https://modrinth.com/mod/natural-motion-blur), LGPL-3.0, used with the author's permission. */

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.mixin.PostChainAccessor;
import com.resurgence.client.mixin.PostPassAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Motion blur of the world; the hand and the HUD stay sharp with "Velocity". Two families:
 * velocity (blurs along the movement of the camera, in one frame) and temporal (mixes earlier frames).
 */
public final class MotionBlur {
    private MotionBlur() {}

    /** Index = Config.motionBlurAlgorithm. */
    public static final String[] ALGORITHMS = {"Velocity", "Frame blending", "Hybrid", "Accumulation max", "Accumulation mix"};
    public static final String[] PROFILES = {"Uniform", "Weighted"};
    private static final int VELOCITY = 0;
    private static final int BLENDING = 1;
    private static final int HYBRID = 2;
    private static final int ACCUM_MAX = 3;

    /** Only between the start and the end of the level render of a frame that is blurred. */
    private static GraphicsResourceAllocator allocator;

    // camera of this frame and the one before
    private static final Matrix4f mvInverse = new Matrix4f();
    private static final Matrix4f projInverse = new Matrix4f();
    private static final Matrix4f fromModelView = new Matrix4f();
    private static final Matrix4f fromProjection = new Matrix4f();
    private static final Matrix4f lastModelView = new Matrix4f();
    private static final Matrix4f lastProjection = new Matrix4f();
    private static Vec3 cameraDelta = Vec3.ZERO;
    private static Vec3 lastCamera;
    /** Farther than this in one frame is a teleport, not a movement. */
    private static final double TELEPORT = 64.0;

    private static long lastNano;
    private static float fps;
    private static float smoothFps;
    private static int refreshRate = 60;
    private static long refreshCheckedAt;

    private static float strength() {
        return Config.get().motionBlurStrength / 100f;
    }

    private static boolean active() {
        Config c = Config.get();
        return c.motionBlurEnabled && c.motionBlurStrength > 0;
    }

    private static boolean velocity() {
        int a = Config.get().motionBlurAlgorithm;
        return a == VELOCITY || a == HYBRID;
    }

    // ------------------------------------------------------------------ hooks (LevelRendererMixin, GameRendererMixin)

    public static void beginLevel(GraphicsResourceAllocator resources, Vec3 camera, Matrix4f modelView, Matrix4f projection) {
        allocator = null;
        if (!active()) {
            release();
            return;
        }
        allocator = resources;
        int a = Config.get().motionBlurAlgorithm;
        releaseTemporal(a != BLENDING && a != HYBRID, a < ACCUM_MAX); // what another algorithm left behind
        long now = System.nanoTime();
        float delta = (now - lastNano) * 1.0E-9f;
        lastNano = now;
        fps = delta > 0f && delta < 1f ? 1f / delta : 0f; // 0 = first frame, or after a pause
        if (fps > 0f) {
            smoothFps = smoothFps <= 0f ? fps : smoothFps * 0.85f + fps * 0.15f;
        }
        if (now - refreshCheckedAt > 1_000_000_000L) {
            refreshCheckedAt = now;
            int hz = Minecraft.getInstance().getWindow().getRefreshRate();
            refreshRate = hz > 0 ? hz : 60;
        }

        boolean moved = lastCamera != null && lastCamera.distanceToSqr(camera) < TELEPORT * TELEPORT;
        modelView.invert(mvInverse);
        projection.invert(projInverse);
        fromModelView.set(moved ? lastModelView : modelView);
        fromProjection.set(moved ? lastProjection : projection);
        cameraDelta = moved ? camera.subtract(lastCamera) : Vec3.ZERO;
        lastModelView.set(modelView);
        lastProjection.set(projection);
        lastCamera = camera;
    }

    /** The terrain is drawn, the entities are not: they must not smear along with it. */
    public static void beforeEntities() {
        if (allocator != null && velocity()) {
            runVelocity(onePass() ? "velocity_f5" : "velocity_pre", "PreEntityBlurUniforms");
        }
    }

    public static void afterLevel() {
        if (allocator != null && velocity() && !onePass()) {
            runVelocity("velocity_post", "PostRenderBlurUniforms");
        }
    }

    /** End of GameRenderer.renderLevel: the hand is drawn, the HUD is not. */
    public static void afterHand() {
        if (allocator != null) {
            int a = Config.get().motionBlurAlgorithm;
            if (a == BLENDING || a == HYBRID) {
                blendFrames();
            } else if (a != VELOCITY) {
                accumulate(a == ACCUM_MAX);
            }
            allocator = null;
        }
    }

    /** Third person and riding: your own body or vehicle moves with the camera and would be smeared by the second pass. */
    private static boolean onePass() {
        Minecraft mc = Minecraft.getInstance();
        return !mc.options.getCameraType().isFirstPerson() || (mc.player != null && mc.player.isPassenger());
    }

    // ------------------------------------------------------------------ velocity

    private static void runVelocity(String effect, String uniform) {
        Config c = Config.get();
        float strength;
        int samples = 100;
        if (c.motionBlurAlgorithm == HYBRID) {
            strength = hybridStrength();
            samples = Math.max(100, Math.round(100f * strength));
        } else {
            strength = strength();
            float ratio = c.motionBlurRefreshScaling ? Math.max(1f, fps / refreshRate) : 1f;
            strength *= ratio;
            samples = (int) (100 * ratio);
        }
        float blend = strength;
        int count = samples;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        run(effect, uniform, 304, main, null, b -> b
                .putMat4f(mvInverse).putMat4f(projInverse).putMat4f(fromModelView).putMat4f(fromProjection)
                .putVec3((float) cameraDelta.x, (float) cameraDelta.y, (float) cameraDelta.z)
                .putVec2(main.width, main.height)
                .putFloat(blend).putInt(count).putInt(c.motionBlurProfile).putInt(1));
    }

    /** Fills the gaps between the blended frames: one frame long, or longer when some frames are skipped. */
    private static float hybridStrength() {
        if (fps <= 0f) {
            return strength();
        }
        float fill = Math.min(1f, strength() * Math.max(1f, fps / refreshRate));
        int frames = Math.min(wantedFrames(), history.size() + 1);
        return frames > SAMPLES ? Math.max(fill, (float) Math.ceil((frames - 1) / (SAMPLES - 1f))) : fill;
    }

    // ------------------------------------------------------------------ frame blending

    private static final int SAMPLES = 12; // inputs of the shader
    private static final int MAX_FRAMES = 24;

    private record Frame(RenderTarget target, long end) {}

    /** Newest first. Grows only to the number of frames the exposure needs: at 1080p each one is 8 MB of video memory. */
    private static final List<Frame> history = new ArrayList<>();

    private static int wantedFrames() {
        float ratio = Math.max(1f, smoothFps / refreshRate);
        return Math.max(1, Math.min(MAX_FRAMES, (int) Math.ceil(strength() * ratio - 1.0E-6f)));
    }

    private static void blendFrames() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        long now = System.nanoTime();
        // One more than needed: the frame rate moves up and down, and its end time is the start of the next one.
        RenderTarget target = history.size() > wantedFrames() ? history.removeLast().target() : null;
        history.addFirst(new Frame(copy(main, target), now));

        float rate = smoothFps > 0f ? smoothFps : refreshRate;
        double exposure = strength() / Math.min(rate, refreshRate) * 1.0E9;
        float[] weight = new float[MAX_FRAMES + 2];
        float total = 0f;
        int n = 0;
        for (int i = 0; i < history.size(); i++) {
            double end = now - history.get(i).end(); // both are ages
            double start = i + 1 < history.size() ? now - history.get(i + 1).end() : end + 1.0E9 / rate;
            double overlap = Math.min(start, exposure) - end;
            if (overlap <= 100) {
                break;
            }
            weight[n++] = (float) (overlap * 1.0E-9);
            total += weight[n - 1];
        }
        if (n <= 1) {
            return;
        }
        // More frames than inputs: evenly spread ones stand in for their neighbours.
        int used = Math.min(n, SAMPLES);
        float[] sum = new float[SAMPLES];
        for (int i = 0; i < n; i++) {
            sum[n == used ? i : Math.round((float) i * (used - 1) / (n - 1))] += weight[i];
        }
        int frames = n;
        float inverse = 1f / total;
        run("frame_blending", "FrameBlendParamsUniforms", 64, main, name -> {
            int i = Math.min(Integer.parseInt(name.substring("Sample".length())), used - 1);
            return history.get(frames == used ? i : Math.round((float) i * (frames - 1) / (used - 1))).target();
        }, b -> {
            b.putFloat(inverse).putInt(used);
            for (float w : sum) {
                b.putFloat(w);
            }
            b.putFloat(0f).putFloat(0f);
        });
    }

    // ------------------------------------------------------------------ accumulation

    private static RenderTarget trail;
    private static RenderTarget trailOut;

    private static void accumulate(boolean max) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (trail == null || trail.width != main.width || trail.height != main.height) {
            trail = copy(main, trail);
            return;
        }
        if (trailOut == null || trailOut.width != main.width || trailOut.height != main.height) {
            trailOut = copy(main, trailOut);
        }
        float keep = (float) (1.0 - Math.pow(0.5, strength() * (max ? 7f : 5f) / 3.0));
        boolean ok = run(max ? "accumulation_max" : "accumulation_mix", "AccumulationUniforms", 16, trailOut,
                name -> name.equals("Prev") ? trail : main,
                b -> b.putFloat(keep).putInt(0).putInt(0).putInt(0));
        if (ok) {
            RenderTarget t = trail;
            trail = trailOut;
            trailOut = t;
            copyInto(trail, main);
        }
    }

    // ------------------------------------------------------------------ GPU

    private static final int UBO_USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM;
    private static final int RING = 3; // a buffer is written again only when the GPU is done with it

    /** Writable uniform buffers of one effect: the ones the game makes for a post effect are constant. */
    private static final class Uniforms {
        PostChain owner;
        final GpuBuffer[] ring = new GpuBuffer[RING];
        int next;

        GpuBuffer next(PostChain chain, String label, int size) {
            if (owner != chain) { // resources were reloaded
                close();
                owner = chain;
            }
            next = (next + 1) % RING;
            if (ring[next] == null) {
                ring[next] = RenderSystem.getDevice().createBuffer(() -> "resurgence-client:" + label, UBO_USAGE, (long) size);
            }
            return ring[next];
        }

        boolean owns(GpuBuffer b) {
            for (GpuBuffer mine : ring) {
                if (mine == b) {
                    return true;
                }
            }
            return false;
        }

        void close() {
            for (int i = 0; i < RING; i++) {
                if (ring[i] != null && !ring[i].isClosed()) {
                    ring[i].close();
                }
                ring[i] = null;
            }
        }
    }

    private static final Map<String, Uniforms> UNIFORMS = new HashMap<>();
    private static boolean failed;

    /** Runs a post effect on a target. Inputs, when given, replaces the textures the first pass reads, by name. */
    private static boolean run(String effect, String uniform, int uniformSize, RenderTarget target,
                               Function<String, RenderTarget> inputs, Consumer<Std140Builder> write) {
        PostChain chain = failed ? null : Minecraft.getInstance().getShaderManager()
                .getPostChain(ResurgenceClient.id(effect), LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) {
            return false; // it did not load: the game has logged why
        }
        try {
            PostPassAccessor pass = (PostPassAccessor) ((PostChainAccessor) chain).resurgence$passes().getFirst();
            Uniforms u = UNIFORMS.computeIfAbsent(effect, k -> new Uniforms());
            GpuBuffer ubo = u.next(chain, uniform, uniformSize);
            GpuBuffer old = pass.resurgence$uniforms().put(uniform, ubo);
            if (old != null && !u.owns(old) && !old.isClosed()) {
                old.close();
            }
            try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(ubo, false, true)) {
                write.accept(Std140Builder.intoBuffer(view.data()));
            }
            if (inputs != null) {
                List<PostPass.Input> list = pass.resurgence$inputs();
                for (int i = 0; i < list.size(); i++) {
                    if (!(list.get(i) instanceof TextureInput)) {
                        list.set(i, new TextureInput(list.get(i).samplerName()));
                    }
                    TextureInput in = (TextureInput) list.get(i);
                    in.target = inputs.apply(in.name);
                }
            }
            chain.process(target, allocator);
            return true;
        } catch (RuntimeException e) { // a blur is not worth a crash: off until the game restarts
            failed = true;
            ResurgenceClient.LOGGER.error("Motion blur failed and stays off until the next start", e);
            return false;
        }
    }

    /** A post effect input that reads a texture of ours. */
    private static final class TextureInput implements PostPass.Input {
        final String name;
        RenderTarget target;

        TextureInput(String name) {
            this.name = name;
        }

        @Override
        public void addToPass(FramePass pass, Map<Identifier, ResourceHandle<RenderTarget>> targets) {}

        @Override
        public GpuTextureView texture(Map<Identifier, ResourceHandle<RenderTarget>> targets) {
            return target.getColorTextureView();
        }

        @Override
        public String samplerName() {
            return name;
        }

        @Override
        public boolean bilinear() {
            return false;
        }
    }

    /** Copies the picture into a target of the same size: the given one if it fits, a new one otherwise. */
    private static RenderTarget copy(RenderTarget from, RenderTarget to) {
        if (to != null && (to.width != from.width || to.height != from.height)) {
            to.destroyBuffers();
            to = null;
        }
        if (to == null) {
            to = new TextureTarget("Resurgence motion blur", from.width, from.height, false);
        }
        copyInto(from, to);
        return to;
    }

    private static void copyInto(RenderTarget from, RenderTarget to) {
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                from.getColorTexture(), to.getColorTexture(), 0, 0, 0, 0, 0, to.width, to.height);
    }

    /** Frees the video memory while the module is off. */
    private static void release() {
        lastCamera = null;
        releaseTemporal(true, true);
    }

    private static void releaseTemporal(boolean frames, boolean trails) {
        if (frames) {
            for (Frame f : history) {
                f.target().destroyBuffers();
            }
            history.clear();
        }
        if (trails && trail != null) {
            trail.destroyBuffers();
            trail = null;
        }
        if (trails && trailOut != null) {
            trailOut.destroyBuffers();
            trailOut = null;
        }
    }
}

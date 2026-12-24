package com.resurgence.client.media;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.cosmetics.Capes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A picture, GIF or video as a texture. Loading and unpacking happen on other threads: the render thread only asks for
 * the texture and hands a finished frame to the graphics card. Nothing moves while nobody asks.
 */
public final class MediaTexture {
    private static final ExecutorService UNPACK = Executors.newSingleThreadExecutor(r -> thread(r, "resurgence-media-frames"));

    private static Thread thread(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1); // the lowest gets no turn at all on a busy computer
        return t;
    }

    /** One source being loaded or shown. A new source gets a new one, so an old thread can not disturb it. */
    private static final class Load {
        volatile boolean cancelled;
        volatile MediaClip clip;
        volatile String error;
        volatile boolean capeLike;
        volatile boolean wings;
        volatile boolean skin;
        volatile boolean slim;
    }

    private record Unpacked(Load load, int index, NativeImage image) {}

    private final Identifier id;
    private final boolean large;
    private boolean cape;
    private boolean skin;
    private String source = "";
    private Load load;
    private boolean registered;
    private int shown = -1;
    private int asked = -1;
    private long started;
    private final AtomicReference<Unpacked> unpacked = new AtomicReference<>();

    public MediaTexture(String name) {
        this(name, false);
    }

    /** Large: sharp enough for the whole screen. */
    public MediaTexture(String name, boolean large) {
        this.large = large;
        this.id = Identifier.fromNamespaceAndPath("resurgence-client", "media/" + name);
    }

    /** One that finds out whether the picture is laid out like a cape of the game. */
    public static MediaTexture forCape(String name) {
        MediaTexture t = new MediaTexture(name);
        t.cape = true;
        return t;
    }

    /** One for a player: the size has to be right, and what the game draws solid is made solid. */
    public static MediaTexture forSkin(String name) {
        MediaTexture t = new MediaTexture(name);
        t.skin = true;
        return t;
    }

    /** Render thread. Loads this source if it is not the one that is loaded already; empty: lets go of everything. */
    public void open(String wanted) {
        if (wanted.equals(source)) {
            return;
        }
        if (load != null) {
            load.cancelled = true;
            load = null;
        }
        if (registered) {
            Minecraft.getInstance().getTextureManager().release(id);
            registered = false;
        }
        put(null);
        shown = asked = -1;
        source = wanted;
        if (!wanted.isEmpty()) {
            Load l = new Load();
            load = l;
            thread(() -> load(wanted, large, l), "resurgence-media-load").start();
        }
    }

    private static void load(String source, boolean large, Load l) {
        try {
            Path file = MediaSource.open(source, FabricLoader.getInstance().getGameDir().resolve("resurgence-cache"), () -> l.cancelled);
            if (!l.cancelled) {
                MediaDecoder.decode(file, large, () -> l.cancelled, clip -> l.clip = clip);
            }
        } catch (MediaDecoder.Unsupported e) {
            l.error = e.getMessage();
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            ResurgenceClient.LOGGER.warn("Could not load a picture", e);
            l.error = MediaSource.isLink(source) && l.clip == null ? "Could not download this link" : "Could not read this file";
        }
    }

    /** Render thread. The texture with the frame for this moment, or null while there is none. */
    public Identifier texture() {
        Load l = load;
        MediaClip clip = l == null ? null : l.clip;
        if (clip == null) {
            return null;
        }
        Unpacked u = unpacked.getAndSet(null);
        if (u != null) {
            if (u.load != l) {
                u.image.close();
                asked = -1;
            } else {
                show(u);
            }
        }
        if (asked < 0 || asked == shown) {
            if (shown < 0) {
                started = System.nanoTime();
            }
            int index = clip.indexAt((System.nanoTime() - started) / 1_000_000L);
            if (index != shown) {
                asked = index;
                UNPACK.execute(() -> unpack(l, clip, index));
            }
        }
        return registered ? id : null;
    }

    private void unpack(Load l, MediaClip clip, int index) {
        if (l.cancelled) {
            return;
        }
        try {
            int[] argb = clip.pixels(index);
            if (cape && index == 0) {
                int w = clip.width;
                boolean shape = w == clip.height * 2 && w % 64 == 0;
                // Nothing is painted below the outer side; a photo would have something there.
                l.capeLike = shape && clip.count() < 2 && argb[w * (clip.height - 1)] >>> 24 == 0;
                l.wings = shape && Capes.wings((x, y) -> argb[y * w + x], w);
            }
            int[] shown = argb;
            if (skin && clip.width == clip.height && clip.width % 64 == 0) {
                int w = clip.width;
                int one = w / 64;
                l.slim = argb[20 * one * w + 54 * one] >>> 24 == 0; // where the arm of the wide ones is
                shown = solid(argb.clone(), w);
                l.skin = true;
            }
            NativeImage image = new NativeImage(clip.width, clip.height, false);
            for (int y = 0, i = 0; y < clip.height; y++) {
                for (int x = 0; x < clip.width; x++) {
                    image.setPixel(x, y, shown[i++]);
                }
            }
            put(new Unpacked(l, index, image));
        } catch (IOException e) {
            l.error = "Could not read this file";
        }
    }

    /** The first layer of a skin has no holes, as in the game: head, legs, body and arms. */
    static int[] solid(int[] argb, int w) {
        int one = w / 64;
        for (int y = 0; y < w; y++) {
            for (int x = 0; x < w; x++) {
                int u = x / one;
                int v = y / one;
                if (v < 16 && u < 32 || v >= 16 && v < 32 || v >= 48 && u >= 16 && u < 48) {
                    argb[y * w + x] |= 0xFF000000;
                }
            }
        }
        return argb;
    }

    private void put(Unpacked u) {
        Unpacked old = unpacked.getAndSet(u);
        if (old != null) {
            old.image.close();
        }
    }

    private void show(Unpacked u) {
        if (registered && Minecraft.getInstance().getTextureManager().getTexture(id) instanceof Smooth texture) {
            texture.setPixels(u.image);
            texture.upload();
        } else {
            Minecraft.getInstance().getTextureManager().register(id, new Smooth(id, u.image, skin || cape && u.image.getWidth() <= 128));
            registered = true;
        }
        shown = u.index;
    }

    public int width() {
        MediaClip c = load == null ? null : load.clip;
        return c == null ? 1 : c.width;
    }

    public int height() {
        MediaClip c = load == null ? null : load.clip;
        return c == null ? 1 : c.height;
    }

    /** A texture for a cape, 64 x 32 or a multiple, and not just any picture. */
    public boolean looksLikeCape() {
        return load != null && load.capeLike;
    }

    /** With an elytra on it. */
    public boolean wings() {
        return load != null && load.wings;
    }

    /** Known once there is a texture. */
    public boolean isSkin() {
        return load != null && load.skin;
    }

    public boolean slim() {
        return load != null && load.slim;
    }

    public boolean failed() {
        return load != null && load.error != null && load.clip == null;
    }

    /** One line for the menu. */
    public String status() {
        Load l = load;
        if (l == null) {
            return "Nothing chosen";
        }
        if (l.error != null) {
            return l.error;
        }
        String name = MediaSource.name(source);
        MediaClip clip = l.clip;
        if (clip == null) {
            return "Loading " + name;
        }
        if (!clip.complete()) {
            return "Loading " + name + ": " + clip.duration() / 1000 + " s ready";
        }
        return clip.count() < 2 ? name : name + " (" + Math.max(1, Math.round(clip.duration() / 1000f)) + " s)";
    }

    /** Drawn larger or smaller than it is without hard pixels. */
    private static final class Smooth extends DynamicTexture {
        /** @param pixels small ones are painted dot by dot: they stay sharp */
        Smooth(Identifier id, NativeImage image, boolean pixels) {
            super(id::toString, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(pixels ? FilterMode.NEAREST : FilterMode.LINEAR);
        }
    }
}

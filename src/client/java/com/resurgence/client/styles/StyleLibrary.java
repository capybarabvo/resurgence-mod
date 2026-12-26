package com.resurgence.client.styles;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.styles.Styles.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What the Styles tab shows: the packs of the player that have something for a category, and a preview of every style.
 * All of it is found and painted on another thread; the menu shows what is ready. One per open menu.
 */
public final class StyleLibrary {
    /** Width and height of a preview in pixels. */
    public static final int SIZE = StylePreview.SIZE;
    /** New previews per frame, so that a long list does not stutter. */
    private static final int UPLOADS = 4;
    private static final ExecutorService PAINT = thread("resurgence-style-previews");
    /** Apart from the previews: looking through large packs takes its time. */
    private static final ExecutorService SEARCH = thread("resurgence-style-packs");

    private static ExecutorService thread(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1); // the lowest gets no turn at all on a busy computer
            return t;
        });
    }

    private record Painted(String key, int[] argb) {}

    private final Map<String, Identifier> previews = new HashMap<>(); // null while it is being painted
    private final Map<StyleCategory, List<Style>> packs = new HashMap<>();
    private final ConcurrentLinkedQueue<Painted> painted = new ConcurrentLinkedQueue<>();
    private List<StyleCategory> items;
    private boolean looking;
    private volatile boolean closed;
    private int version;

    /** Goes up when a list got longer. Render thread, like everything public here. */
    public int version() {
        return version;
    }

    /** The packs with textures for this category; null while they are being looked through. */
    public List<Style> packs(StyleCategory c) {
        if (!packs.containsKey(c)) {
            packs.put(c, null);
            List<Pack> all = Minecraft.getInstance().getResourcePackRepository().getAvailablePacks().stream()
                    .filter(p -> p.getPackSource() == PackSource.DEFAULT).toList(); // not the ones of the game and of mods
            SEARCH.execute(() -> search(c, all));
        }
        return packs.get(c);
    }

    /** The other items that one of your packs changes, or that have a style; null while they are being looked for. */
    public List<StyleCategory> items() {
        if (!looking) {
            looking = true;
            List<Pack> all = Minecraft.getInstance().getResourcePackRepository().getAvailablePacks().stream()
                    .filter(p -> p.getPackSource() == PackSource.DEFAULT).toList();
            Set<String> chosen = Set.copyOf(Config.get().styles.keySet());
            SEARCH.execute(() -> {
                Set<StyleCategory> found = new HashSet<>();
                StyleCategory.items().stream().filter(c -> chosen.contains(c.id())).forEach(found::add);
                for (Pack pack : all) {
                    if (closed) {
                        return;
                    }
                    try (PackResources open = pack.open()) {
                        StyleCategory.items().stream().filter(c -> !found.contains(c) && Styles.hasFiles(c, open)).forEach(found::add);
                    } catch (RuntimeException e) {
                        ResurgenceClient.LOGGER.warn("Could not look into the resource pack {}", pack.getId(), e);
                    }
                }
                List<StyleCategory> sorted = found.stream().sorted(Comparator.comparing((StyleCategory c) -> c.label)).toList();
                Minecraft.getInstance().execute(() -> {
                    items = sorted;
                    version++;
                });
            });
        }
        return items;
    }

    /** There may be another pack now. */
    public void lookAgain() {
        packs.values().removeIf(java.util.Objects::nonNull);
        looking = false;
        version++;
    }

    private void search(StyleCategory c, List<Pack> all) {
        List<Style> found = new ArrayList<>();
        for (Pack pack : all) {
            if (closed) {
                return;
            }
            try (PackResources open = pack.open()) {
                if (Styles.hasFiles(c, open)) {
                    found.add(new Style(Styles.packStyle(pack), Styles.packName(pack.getId()), "Your resource pack"));
                }
            } catch (RuntimeException e) {
                ResurgenceClient.LOGGER.warn("Could not look into the resource pack {}", pack.getId(), e);
            }
        }
        found.sort(Comparator.comparing(Style::name, String.CASE_INSENSITIVE_ORDER));
        Minecraft.getInstance().execute(() -> {
            packs.put(c, found);
            version++;
        });
    }

    /** The preview of a style, or null while it is being painted. */
    public Identifier preview(StyleCategory c, String style) {
        String key = key(c, style);
        if (!previews.containsKey(key)) {
            previews.put(key, null);
            PAINT.execute(() -> {
                if (!closed) {
                    try (Styles.Source source = Styles.source(c, style)) {
                        painted.add(new Painted(key, StylePreview.paint(c, source, StyleLibrary::below)));
                    } catch (IOException | RuntimeException e) {
                        ResurgenceClient.LOGGER.warn("No preview of {} for {}", style, c.label, e);
                    }
                }
            });
        }
        return previews.get(key);
    }

    private static String key(StyleCategory c, String style) {
        return c.id() + "/" + style;
    }

    /** What the resource packs of the player have under this name, without the styles on top. */
    private static byte[] below(String path) throws IOException {
        List<Resource> stack = Minecraft.getInstance().getResourceManager().getResourceStack(Identifier.withDefaultNamespace(path));
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (!stack.get(i).sourcePackId().equals(StylePack.ID)) {
                try (InputStream in = stack.get(i).open()) {
                    return in.readAllBytes();
                }
            }
        }
        return null;
    }

    /** Once per frame: hands a few finished previews to the graphics card. */
    public void frame() {
        for (int i = 0; i < UPLOADS; i++) {
            Painted p = painted.poll();
            if (p == null) {
                return;
            }
            NativeImage img = new NativeImage(StylePreview.SIZE, StylePreview.SIZE, false);
            for (int k = 0; k < p.argb.length; k++) {
                img.setPixel(k % StylePreview.SIZE, k / StylePreview.SIZE, p.argb[k]);
            }
            Identifier id = Identifier.fromNamespaceAndPath("resurgence-client",
                    "style_preview/" + Integer.toHexString(System.identityHashCode(this)) + "/" + previews.size() + "_" + Integer.toHexString(p.key.hashCode()));
            Minecraft.getInstance().getTextureManager().register(id, new Smooth(id, img));
            previews.put(p.key, id);
        }
    }

    public void close() {
        closed = true;
        previews.values().removeIf(id -> {
            if (id != null) {
                Minecraft.getInstance().getTextureManager().release(id);
            }
            return true;
        });
        painted.clear();
    }

    private static final class Smooth extends DynamicTexture {
        Smooth(Identifier id, NativeImage image) {
            super(id::toString, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}

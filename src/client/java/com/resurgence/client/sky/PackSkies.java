package com.resurgence.client.sky;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.styles.Styles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Skies out of resource packs: the ones in use, or any other in the folder. Files are read on a thread of their own. */
public final class PackSkies {
    private PackSkies() {}

    /** The skies of whatever packs are in use. */
    public static final String ACTIVE = "packs";
    /** Followed by the id of a pack, which does not have to be in use. */
    public static final String PACK = "pack:";

    /** A pack that has a sky. picture is null when it could not be drawn. */
    public record Found(String choice, String name, Identifier picture) {}

    record Layer(SkyLayer rules, Picture picture, float[] shown) {}

    private static final ExecutorService READER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Resurgence skies");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private static final Pattern FILE = Pattern.compile("(?:optifine|mcpatcher)/sky/world(-?\\d+)/sky(\\d+)\\.properties");

    // ------------------------------------------------------------------ the chosen one

    private static String loaded = "";
    private static Map<Integer, List<Layer>> worlds = Map.of();
    private static boolean loading;
    private static volatile boolean stale;

    /** After a resource reload. Any thread. */
    public static void invalidate() {
        stale = true;
    }

    /** The layers for a dimension (0, 1 = End, -1 = Nether); empty while they load. Render thread. */
    static List<Layer> layers(String choice, int world) {
        if (stale) {
            stale = false;
            loaded = "";
            found = null;
        }
        if (!choice.equals(loaded) && !loading) {
            loading = true;
            loaded = choice;
            release();
            Minecraft mc = Minecraft.getInstance();
            List<PackResources> active = active(choice);
            Pack pack = choice.startsWith(PACK) ? mc.getResourcePackRepository().getPack(choice.substring(PACK.length())) : null;
            READER.execute(() -> {
                Map<Integer, List<Layer>> read = new HashMap<>();
                try {
                    if (pack != null) {
                        try (PackResources open = pack.open()) {
                            read(open, read);
                        }
                    }
                    for (PackResources p : active) {
                        read(p, read); // a dimension that already has a sky keeps it: the pack on top wins
                    }
                } catch (RuntimeException e) {
                    ResurgenceClient.LOGGER.warn("Could not read the sky {}", choice, e);
                }
                mc.execute(() -> {
                    loading = false;
                    worlds = read;
                    if (!choice.equals(loaded)) {
                        release();
                    }
                });
            });
        }
        return worlds.getOrDefault(world, List.of());
    }

    static boolean loading() {
        return loading;
    }

    /** Forgets the pictures of the last sky when none is chosen any more. */
    static void unload() {
        if (!loaded.isEmpty() && !loading) {
            loaded = "";
            release();
        }
    }

    private static void release() {
        worlds.values().forEach(l -> l.forEach(layer -> layer.picture().close()));
        worlds = Map.of();
    }

    /** The packs in use, from the top of the list down. */
    private static List<PackResources> active(String choice) {
        if (!choice.equals(ACTIVE)) {
            return List.of();
        }
        List<PackResources> l = new ArrayList<>(Minecraft.getInstance().getResourceManager().listPacks().toList());
        Collections.reverse(l);
        return l;
    }

    // ------------------------------------------------------------------ files

    /** Dimension, then number of the sky -> its rules file. */
    private static Map<Integer, Map<Integer, Identifier>> files(PackResources pack) {
        Map<Integer, Map<Integer, Identifier>> all = new HashMap<>();
        for (String root : List.of("optifine/sky", "mcpatcher/sky")) {
            Map<Integer, Map<Integer, Identifier>> here = new HashMap<>();
            pack.listResources(PackType.CLIENT_RESOURCES, "minecraft", root, (id, in) -> {
                Matcher m = FILE.matcher(id.getPath());
                if (m.matches() && m.group(1).length() < 6 && m.group(2).length() < 6) {
                    here.computeIfAbsent(Integer.parseInt(m.group(1)), k -> new TreeMap<>()).put(Integer.parseInt(m.group(2)), id);
                }
            });
            here.forEach(all::putIfAbsent);
        }
        return all;
    }

    private static SkyLayer rules(PackResources pack, Identifier file) throws IOException {
        Properties p = new Properties();
        try (InputStream in = pack.getResource(PackType.CLIENT_RESOURCES, file).get()) {
            p.load(in);
        } catch (IllegalArgumentException e) {
            throw new IOException("Malformed: " + file, e);
        }
        return new SkyLayer(file.getPath(), p);
    }

    private static NativeImage image(PackResources pack, SkyLayer rules) throws IOException {
        Identifier id = Identifier.tryBuild("minecraft", rules.source);
        IoSupplier<InputStream> file = id == null ? null : pack.getResource(PackType.CLIENT_RESOURCES, id);
        if (file == null) {
            throw new IOException("No picture at " + rules.source);
        }
        try (InputStream in = file.get()) {
            return NativeImage.read(in);
        }
    }

    private static void read(PackResources pack, Map<Integer, List<Layer>> into) {
        files(pack).forEach((world, files) -> {
            if (into.containsKey(world)) {
                return;
            }
            List<Layer> layers = new ArrayList<>();
            for (Identifier file : files.values()) {
                try {
                    SkyLayer rules = rules(pack, file);
                    layers.add(new Layer(rules, new Picture(rules.source, image(pack, rules)), new float[] {-1f}));
                } catch (IOException | RuntimeException e) {
                    ResurgenceClient.LOGGER.warn("Sky layer {} of {} is left out: {}", file, pack.packId(), e.toString());
                }
            }
            if (!layers.isEmpty()) {
                into.put(world, layers);
            }
        });
    }

    // ------------------------------------------------------------------ the list in the menu

    private static List<Found> found;
    private static boolean searching;
    private static int version;

    /** Goes up when the list changed. Render thread. */
    public static int version() {
        return version;
    }

    /** All packs with a sky, or null while they are being looked through. The first is the one in use, if any has one. */
    public static List<Found> found() {
        if (found == null && !searching) {
            searching = true;
            Minecraft mc = Minecraft.getInstance();
            List<PackResources> active = active(ACTIVE);
            List<Pack> all = mc.getResourcePackRepository().getAvailablePacks().stream()
                    .filter(p -> p.getPackSource() == PackSource.DEFAULT).toList();
            READER.execute(() -> {
                record Seen(String choice, String name, NativeImage picture) {}
                List<Seen> seen = new ArrayList<>();
                for (Pack pack : all) {
                    try (PackResources open = pack.open()) {
                        if (!files(open).isEmpty()) {
                            seen.add(new Seen(PACK + pack.getId(), Styles.packName(pack.getId()), thumbnail(open)));
                        }
                    } catch (RuntimeException e) {
                        ResurgenceClient.LOGGER.warn("Could not look into the resource pack {}", pack.getId(), e);
                    }
                }
                seen.sort(Comparator.comparing(s -> s.name().toLowerCase(Locale.ROOT)));
                for (PackResources p : active) {
                    try {
                        if (!files(p).isEmpty()) {
                            seen.add(0, new Seen(ACTIVE, "Packs in use", thumbnail(p)));
                            break;
                        }
                    } catch (RuntimeException e) {
                        ResurgenceClient.LOGGER.warn("Could not look into the pack {}", p.packId(), e);
                    }
                }
                mc.execute(() -> {
                    List<Found> l = new ArrayList<>();
                    for (Seen s : seen) {
                        Identifier id = null;
                        if (s.picture() != null) {
                            id = Identifier.fromNamespaceAndPath("resurgence-client", "sky_preview/" + version + "_" + l.size());
                            mc.getTextureManager().register(id, new Picture(id.getPath(), s.picture()));
                        }
                        l.add(new Found(s.choice(), s.name(), id));
                    }
                    searching = false;
                    found = l;
                    version++;
                });
            });
        }
        return found;
    }

    /** Looks at the folder again the next time the list is shown: packs may have come or gone. */
    public static void forgetFound() {
        if (found != null) {
            found.forEach(f -> {
                if (f.picture() != null) {
                    Minecraft.getInstance().getTextureManager().release(f.picture());
                }
            });
            found = null;
        }
    }

    static final int THUMB_W = 160;
    static final int THUMB_H = 80;

    /** One side of the brightest-looking layer, small. */
    private static NativeImage thumbnail(PackResources pack) {
        Map<Integer, Map<Integer, Identifier>> files = files(pack);
        Map<Integer, Identifier> world = files.getOrDefault(0, files.values().iterator().next());
        NativeImage best = null;
        long light = -1;
        int tries = 0;
        for (Identifier file : world.values()) {
            if (tries++ == 4) {
                break; // these pictures are big
            }
            try (NativeImage img = image(pack, rules(pack, file))) {
                NativeImage small = new NativeImage(THUMB_W, THUMB_H, false);
                int side = img.getWidth() / 3;
                int half = img.getHeight() / 2;
                long sum = 0;
                for (int y = 0; y < THUMB_H; y++) {
                    for (int x = 0; x < THUMB_W; x++) {
                        int c = img.getPixel(side * 2 + x * side / THUMB_W, half + half / 5 + y * half / 2 / THUMB_H);
                        int a = c >>> 24;
                        int r = (c >> 16 & 255) * a / 255;
                        int g = (c >> 8 & 255) * a / 255;
                        int b = (c & 255) * a / 255;
                        sum += r + g + b;
                        small.setPixel(x, y, 0xFF000000 | r << 16 | g << 8 | b);
                    }
                }
                if (sum > light) {
                    if (best != null) {
                        best.close();
                    }
                    best = small;
                    light = sum;
                } else {
                    small.close();
                }
            } catch (IOException | RuntimeException e) {
                ResurgenceClient.LOGGER.debug("No preview from {}", file, e);
            }
        }
        return best;
    }

    /** A smooth picture that goes to the graphics card the first time it is drawn and leaves the memory then. */
    static final class Picture extends AbstractTexture {
        private final String name;
        private NativeImage image;

        Picture(String name, NativeImage image) {
            this.name = name;
            this.image = image;
        }

        private void upload() {
            if (image == null) {
                return;
            }
            texture = RenderSystem.getDevice().createTexture("Resurgence " + name,
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, image.getWidth(), image.getHeight(), 1, 1);
            textureView = RenderSystem.getDevice().createTextureView(texture);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image);
            image.close();
            image = null;
        }

        @Override
        public com.mojang.blaze3d.textures.GpuTextureView getTextureView() {
            upload();
            return super.getTextureView();
        }

        @Override
        public void close() {
            if (image != null) {
                image.close();
                image = null;
            }
            super.close();
        }
    }
}

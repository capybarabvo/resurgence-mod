package com.resurgence.client.styles;

/*
 * The styles in resurgence-styles/ are from Bauloo Styles by bauloo, used with the author's permission. The colors and
 * the idea of mixing textures out of your own packs are from Awerial's Pack Editor by Awerial, MIT License.
 */

import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.IoSupplier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntUnaryOperator;

/** What was chosen in the Styles tab, and the files behind it. */
public final class Styles {
    private Styles() {}

    /** The id is what the config file keeps: bauloo:crystal_aqua, color:frost, color:#rrggbb, pack:file/name.zip, or nothing for no style. */
    public record Style(String id, String name, String from) {}

    public static final Style NONE = new Style("", "Default", "Your packs");

    private static final String BUNDLED = "bauloo:";
    static final String COLOR = "color:";
    static final String PACK = "pack:";
    private static final String ROOT = "/resurgence-styles/";
    private static final String TEXTURES = "textures/";

    private static final Map<String, String> NAMES = new LinkedHashMap<>();
    private static final Map<String, List<String>> FILES = new HashMap<>();

    static {
        try (InputStream in = Styles.class.getResourceAsStream(ROOT + "index.txt")) {
            if (in == null) {
                throw new IOException("index.txt is missing from the mod");
            }
            List<String> files = null;
            for (String line : new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList()) {
                if (line.startsWith("=")) {
                    int bar = line.indexOf('|');
                    files = new ArrayList<>();
                    NAMES.put(line.substring(1, bar), line.substring(bar + 1));
                    FILES.put(line.substring(1, bar), files);
                } else if (files != null && !line.isBlank()) {
                    files.add(line);
                }
            }
        } catch (IOException e) {
            ResurgenceClient.LOGGER.error("The styles that come with the mod are unavailable", e);
        }
    }

    // ------------------------------------------------------------------ the choice

    /** What the game was loaded with last. */
    private static volatile Map<String, String> applied = Map.of();

    public static String chosen(StyleCategory c) {
        return Config.get().styles.getOrDefault(c.id(), "");
    }

    public static void choose(StyleCategory c, String style) {
        if (style.isEmpty()) {
            Config.get().styles.remove(c.id());
        } else {
            Config.get().styles.put(c.id(), style);
        }
        Config.save();
    }

    /** Something was chosen that the game does not show yet. */
    public static boolean pending() {
        return !applied.equals(wanted());
    }

    /** Also what is no style but in the textures all the same. */
    private static Map<String, String> wanted() {
        Map<String, String> m = new TreeMap<>(Config.get().styles);
        if (Config.get().textureStillFire) {
            m.put(STILL_FIRE, "");
        }
        if (Config.get().textureStillPearls) {
            m.put(STILL_PEARLS, "");
        }
        return m;
    }

    private static final String STILL_FIRE = "!fire";
    private static final String STILL_PEARLS = "!pearl";

    /** Render thread. Loads the textures again if something was chosen, like the screen for resource packs does. */
    public static void apply() {
        if (pending() && Minecraft.getInstance().getOverlay() == null) {
            Minecraft.getInstance().reloadResourcePacks();
        }
    }

    /** Render thread, at the start of every resource reload: all chosen styles as one pack for the top of the list, or null. */
    public static PackResources pack(List<PackResources> below) {
        Map<String, String> now = wanted();
        Map<String, byte[]> files = new HashMap<>();
        now.forEach((id, style) -> {
            StyleCategory c = StyleCategory.byId(id);
            if (c != null) {
                try {
                    files.putAll(files(c, style));
                } catch (IOException | RuntimeException e) {
                    ResurgenceClient.LOGGER.warn("Could not load the style {} for {}", style, c.label, e);
                }
            }
        });
        if (now.containsKey(STILL_FIRE)) {
            still(StyleCategory.FIRE, files, below);
        }
        if (now.containsKey(STILL_PEARLS)) {
            still(StyleCategory.PEARL, files, below);
        }
        applied = now;
        StylePack pack = new StylePack(files);
        StylePack.current = pack;
        return files.isEmpty() ? null : pack;
    }

    /** Only the first picture of an animation, without the file that makes it move. */
    private static void still(StyleCategory c, Map<String, byte[]> files, List<PackResources> below) {
        for (String[] names : c.files) {
            String path = TEXTURES + names[0];
            try {
                byte[] png = files.get(path);
                for (int i = below.size() - 1; png == null && i >= 0; i--) {
                    png = read(below.get(i), path);
                }
                BufferedImage img = png == null ? null : image(png);
                if (img != null && img.getHeight() > img.getWidth()) {
                    files.put(path, png(img.getSubimage(0, 0, img.getWidth(), img.getWidth())));
                    files.remove(path + ".mcmeta");
                }
            } catch (IOException | RuntimeException e) {
                ResurgenceClient.LOGGER.warn("Could not stop the animation of {}", path, e);
            }
        }
    }

    // ------------------------------------------------------------------ the list

    /** The styles that come with the mod. */
    public static List<Style> bundled(StyleCategory c) {
        List<Style> l = new ArrayList<>();
        NAMES.forEach((id, name) -> {
            if (id.startsWith(c.id() + "_")) {
                l.add(new Style(BUNDLED + id, name, "Bauloo Styles"));
            }
        });
        return l;
    }

    public static List<Style> colors(StyleCategory c) {
        if (!c.colors) {
            return List.of();
        }
        List<Style> l = new ArrayList<>();
        StyleColors.ALL.forEach((id, color) -> l.add(new Style(COLOR + id, color.name(), "Awerial")));
        return l;
    }

    static String packStyle(Pack pack) {
        return PACK + pack.getId();
    }

    /** The name of a chosen style, also when its pack is gone. */
    public static String name(String style) {
        if (style.startsWith(BUNDLED)) {
            return NAMES.getOrDefault(style.substring(BUNDLED.length()), "Missing style");
        }
        if (style.startsWith(COLOR)) {
            StyleColors.Color c = StyleColors.get(style.substring(COLOR.length()));
            return c == null ? "Missing style" : c.name();
        }
        if (style.startsWith(PACK)) {
            return packName(style.substring(PACK.length()));
        }
        return NONE.name();
    }

    public static String packName(String id) {
        String s = id.substring(id.indexOf('/') + 1).replaceAll("\u00A7.", "");
        return s.endsWith(".zip") ? s.substring(0, s.length() - 4).strip() : s.strip();
    }

    // ------------------------------------------------------------------ the files

    /** Single files of a style, by their name below assets/minecraft/. */
    interface Source extends AutoCloseable {
        /** Null if there is none. */
        byte[] read(String path) throws IOException;

        @Override
        default void close() {}
    }

    /** For previews, which need one to four files and not thirty. */
    static Source source(StyleCategory c, String style) {
        if (style.startsWith(BUNDLED)) {
            String id = style.substring(BUNDLED.length());
            List<String> files = FILES.getOrDefault(id, List.of());
            return path -> files.contains(path) ? bundledFile(id, path) : null;
        }
        if (style.startsWith(COLOR)) {
            StyleColors.Color color = StyleColors.get(style.substring(COLOR.length()));
            PackResources vanilla = Minecraft.getInstance().getVanillaPackResources();
            return path -> {
                byte[] png = color == null || names(c, path) == null ? null : read(vanilla, path);
                return png == null ? null : recolor(png, color.change());
            };
        }
        Pack pack = style.startsWith(PACK)
                ? Minecraft.getInstance().getResourcePackRepository().getPack(style.substring(PACK.length())) : null;
        return pack == null ? path -> null : packSource(c, pack.open());
    }

    static Source packSource(StyleCategory c, PackResources pack) {
        return new Source() {
            @Override
            public byte[] read(String path) throws IOException {
                String[] names = names(c, path);
                byte[] png = null;
                for (int i = 0; names != null && png == null && i < names.length; i++) {
                    png = Styles.read(pack, TEXTURES + names[i]);
                }
                return png;
            }

            @Override
            public void close() {
                pack.close();
            }
        };
    }

    /** Whether this pack is worth showing for the category. */
    static boolean hasFiles(StyleCategory c, PackResources pack) {
        for (String[] names : c.files) {
            for (String name : names) {
                if (!name.endsWith("/") && pack.getResource(PackType.CLIENT_RESOURCES, Identifier.withDefaultNamespace(TEXTURES + name)) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The older names of a file, the current one first; null if it is not part of the category. */
    private static String[] names(StyleCategory c, String path) {
        for (String[] names : c.files) {
            if (path.equals(TEXTURES + names[0])) {
                return names;
            }
        }
        return null;
    }

    /** All files of a style: name below assets/minecraft/ -> content. */
    static Map<String, byte[]> files(StyleCategory c, String style) throws IOException {
        if (style.startsWith(BUNDLED)) {
            return bundledFiles(style.substring(BUNDLED.length()));
        }
        if (style.startsWith(COLOR)) {
            StyleColors.Color color = StyleColors.get(style.substring(COLOR.length()));
            return color == null ? Map.of() : recolored(c, color.change());
        }
        if (style.startsWith(PACK)) {
            Pack pack = Minecraft.getInstance().getResourcePackRepository().getPack(style.substring(PACK.length()));
            if (pack == null) {
                ResurgenceClient.LOGGER.warn("The resource pack of the style {} is gone", style);
                return Map.of();
            }
            try (PackResources open = pack.open()) {
                return packFiles(c, open);
            }
        }
        return Map.of();
    }

    private static Map<String, byte[]> bundledFiles(String id) throws IOException {
        Map<String, byte[]> out = new HashMap<>();
        for (String file : FILES.getOrDefault(id, List.of())) {
            out.put(file, bundledFile(id, file));
        }
        return out;
    }

    private static byte[] bundledFile(String id, String file) throws IOException {
        try (InputStream in = Styles.class.getResourceAsStream(ROOT + id + "/" + file)) {
            if (in == null) {
                throw new IOException("Missing from the mod: " + id + "/" + file);
            }
            return in.readAllBytes();
        }
    }

    private static Map<String, byte[]> recolored(StyleCategory c, IntUnaryOperator change) throws IOException {
        Map<String, byte[]> out = new HashMap<>();
        PackResources vanilla = Minecraft.getInstance().getVanillaPackResources();
        for (String[] names : c.files) {
            String name = TEXTURES + names[0];
            byte[] png = read(vanilla, name);
            if (png == null) {
                continue;
            }
            out.put(name, recolor(png, change));
            byte[] meta = read(vanilla, name + ".mcmeta");
            if (meta != null) {
                out.put(name + ".mcmeta", meta);
            }
        }
        return out;
    }

    static byte[] recolor(byte[] png, IntUnaryOperator change) throws IOException {
        BufferedImage img = image(png);
        int[] p = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
        for (int i = 0; i < p.length; i++) {
            p[i] = change.applyAsInt(p[i]);
        }
        img.setRGB(0, 0, img.getWidth(), img.getHeight(), p, 0, img.getWidth());
        return png(img);
    }

    static BufferedImage image(byte[] png) throws IOException {
        try (NativeImage img = NativeImage.read(png)) { // ImageIO would brighten gray pictures
            BufferedImage out = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
            out.setRGB(0, 0, img.getWidth(), img.getHeight(), img.getPixels(), 0, img.getWidth());
            return out;
        }
    }

    static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bytes);
        return bytes.toByteArray();
    }

    /** What this pack has for the category, under today's names. Empty: nothing. */
    static Map<String, byte[]> packFiles(StyleCategory c, PackResources pack) throws IOException {
        Map<String, byte[]> out = new HashMap<>();
        for (String[] names : c.files) {
            if (names[0].endsWith("/")) {
                Map<String, IoSupplier<InputStream>> found = new HashMap<>();
                String folder = names[0].substring(0, names[0].length() - 1);
                pack.listResources(PackType.CLIENT_RESOURCES, "minecraft", TEXTURES + folder, (id, in) -> found.put(id.getPath(), in));
                for (Map.Entry<String, IoSupplier<InputStream>> e : found.entrySet()) {
                    try (InputStream in = e.getValue().get()) {
                        out.put(e.getKey(), in.readAllBytes());
                    }
                }
                continue;
            }
            for (String name : names) {
                byte[] png = read(pack, TEXTURES + name);
                if (png != null) {
                    out.put(TEXTURES + names[0], png);
                    byte[] meta = read(pack, TEXTURES + name + ".mcmeta");
                    if (meta != null) {
                        out.put(TEXTURES + names[0] + ".mcmeta", meta);
                    }
                    break;
                }
            }
            if (c == StyleCategory.INVENTORY && out.isEmpty()) {
                return out; // only packs that change the inventory itself
            }
        }
        return out;
    }

    static byte[] read(PackResources pack, String path) throws IOException {
        IoSupplier<InputStream> file = pack.getResource(PackType.CLIENT_RESOURCES, Identifier.withDefaultNamespace(path));
        if (file == null) {
            return null;
        }
        try (InputStream in = file.get()) {
            return in.readAllBytes();
        }
    }

    /** Every style that comes with the mod and its files, for the tests. */
    static Map<String, List<String>> index() {
        return Collections.unmodifiableMap(FILES);
    }
}

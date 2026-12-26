package com.resurgence.client.styles;

/*
 * The format of the codes, the ready-made setups and the website for shared looks are from Awerial's Pack Editor by
 * Awerial, MIT License. See THIRD_PARTY_NOTICES.txt.
 */

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.modules.TournamentMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Takes over the textures and options of somebody else from a code of Awerial's Pack Editor. A code is made by a
 * stranger, and so is what the website has for it: nothing of it is used that is not known or was not checked.
 * What a code brings along becomes a resource pack in the folder of the player, where every other pack is.
 */
public final class AwerialCodes {
    private AwerialCodes() {}

    /** The setups that come with Awerial's Pack Editor. */
    public static final Map<String, String> READY_MADE = new LinkedHashMap<>();

    static {
        READY_MADE.put("Awerial's Setup", "APE-ApMA_xEFAolX_CAEikKUIQIiASP_JAAlAA");
        READY_MADE.put("Clean Crystal PvP", "APE-AkcFASECIgEj_yQgJSA");
        READY_MADE.put("Neon", "APE-AocA6f8BCQIJAwkECQYJBwkICRsJCwkNCQ8JEAkRCRIJEwkVCRcJGAkZCRoJIAgj_yQgJSA");
        READY_MADE.put("Frost", "APE-Aoc7p_8BAgICAwIEAgYCBwIIAhsCCwINAg8CEAIRAhICEwIVAhcCGAIZAhoCIAIiASP_JP8l_w");
    }

    private static final String SITE = "https://awerial.awerial.workers.dev/api/";
    private static final int MOST_LETTERS = 20_000;
    /** The website takes 8 MB of textures; they are a third longer in its answer. */
    private static final int MOST_BYTES = 16 << 20;
    private static final int MOST_PIXELS = 1 << 24;

    // ------------------------------------------------------------------ what a code says

    /**
     * @param picks    category there -> style:frost, recolour:rrggbb, size:small, preset:3 (a crosshair), pack:name, hash:1a2b (a pack)
     * @param shield   color of the shield, or -1
     * @param disabled color of a shield that is disabled, or -1
     */
    record Setup(Map<String, String> picks, Set<String> toggles, int shield, int disabled, int crosshairSize, int cobweb) {}

    /** Where a category stands in the short codes. */
    private static final List<String> CATEGORIES = List.of("", "end_crystal", "respawn_anchor", "glowstone", "totem", "totem_size", "obsidian",
            "ender_pearl", "golden_apple", "fire", "shield", "netherite_sword", "netherite_pickaxe", "netherite_axe", "netherite_shovel",
            "netherite_helmet", "netherite_chestplate", "netherite_leggings", "netherite_boots", "diamond_sword", "diamond_pickaxe",
            "diamond_axe", "diamond_shovel", "diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots", "crosshair",
            "netherite_spear", "diamond_spear", "mace", "glint", "sky", "crosshair_size", "more_toggles", "disabled_shield_r",
            "disabled_shield_g", "disabled_shield_b", "cobweb", "cobweb_opacity");
    /** The first seven are the first bits of a short code, the others are its "more_toggles". */
    private static final List<String> TOGGLES = List.of("smaller_gaps", "small_shield", "low_fire", "invert_crosshair", "legacy_glint",
            "still_pearls", "no_explosion_particles", "smaller_pearls", "no_glint", "still_fire", "side_shield", "no_animations");
    private static final List<String> SIZES = List.of("", "size:small", "size:very_small");

    /** @throws IllegalArgumentException with what to tell the player */
    static Setup decode(String code) {
        if (code.length() > MOST_LETTERS) {
            throw new IllegalArgumentException("That is too long for a code");
        }
        try {
            if (code.startsWith("APE1:")) {
                return fromJson(Base64.getUrlDecoder().decode(code.substring(5)));
            }
            if (code.startsWith("APE-")) {
                return fromBytes(ByteBuffer.wrap(Base64.getUrlDecoder().decode(code.substring(4))));
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("That code is broken: copy all of it");
        }
        throw new IllegalArgumentException("That is no code of Awerial's Pack Editor: it begins with APE");
    }

    private static Setup fromBytes(ByteBuffer in) {
        if (in.get() != 2) {
            throw new IllegalArgumentException("another version");
        }
        Map<String, String> picks = new TreeMap<>();
        Set<String> toggles = new HashSet<>();
        int[] color = {-1, -1, -1};
        int size = 0;
        int cobweb = 100;
        int bits = in.get() & 255;
        toggles(toggles, bits, 0, 7);
        int shield = (bits & 128) == 0 ? -1 : (in.get() & 255) << 16 | (in.get() & 255) << 8 | in.get() & 255;
        while (in.hasRemaining()) {
            int head = in.get() & 255;
            String what = (head & 127) < CATEGORIES.size() ? CATEGORIES.get(head & 127) : "";
            if (head > 127) {
                picks.put(what, String.format(Locale.ROOT, "hash:%04x", in.getShort() & 0xFFFF));
                continue;
            }
            int n = in.get() & 255;
            switch (what) {
                case "crosshair_size" -> size = Math.min(4, n);
                case "more_toggles" -> toggles(toggles, n, 7, TOGGLES.size());
                case "disabled_shield_r" -> color[0] = n;
                case "disabled_shield_g" -> color[1] = n;
                case "disabled_shield_b" -> color[2] = n;
                case "cobweb_opacity" -> cobweb = Math.min(100, n);
                case "totem_size" -> picks.put(what, n < SIZES.size() ? SIZES.get(n) : "");
                default -> picks.put(what, n >= 128 ? String.format(Locale.ROOT, "recolour:%02x%02x%02x", (n >> 5 & 3) * 255 / 3, (n >> 2 & 7) * 255 / 7, (n & 3) * 255 / 3)
                        : n >= 64 ? "preset:" + (n & 63)
                        : n >= 1 && n <= StyleColors.ALL.size() ? "style:" + new ArrayList<>(StyleColors.ALL.keySet()).get(n - 1) : "");
            }
        }
        picks.remove("");
        picks.values().removeIf(String::isEmpty);
        return new Setup(picks, toggles, shield, color[0] < 0 || color[1] < 0 || color[2] < 0 ? -1 : color[0] << 16 | color[1] << 8 | color[2], size, cobweb);
    }

    private static void toggles(Set<String> on, int bits, int from, int to) {
        for (int i = from; i < to; i++) {
            if ((bits >> i - from & 1) != 0) {
                on.add(TOGGLES.get(i));
            }
        }
    }

    private static Setup fromJson(byte[] zipped) throws IOException {
        JsonObject o;
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(zipped))) {
            o = JsonParser.parseString(new String(in.readNBytes(MOST_LETTERS * 4), StandardCharsets.UTF_8)).getAsJsonObject();
        }
        Map<String, String> picks = new TreeMap<>();
        Set<String> toggles = new HashSet<>();
        if (o.has("selections")) {
            o.getAsJsonObject("selections").entrySet().forEach(e -> picks.put(e.getKey(), e.getValue().getAsString()));
            picks.values().removeIf("vanilla"::equals);
        }
        if (o.has("toggles")) {
            o.getAsJsonObject("toggles").entrySet().stream().filter(e -> e.getValue().getAsBoolean()).forEach(e -> toggles.add(e.getKey()));
        }
        return new Setup(picks, toggles, number(o, "shield_color", -1, 0xFFFFFF), number(o, "disabled_shield_color", -1, 0xFFFFFF),
                Math.max(0, number(o, "crosshair_size", 0, 4)), Math.max(0, number(o, "cobweb_opacity", 100, 100)));
    }

    private static int number(JsonObject o, String name, int otherwise, int most) {
        return o.has(name) ? Math.max(-1, Math.min(most, o.get(name).getAsInt())) : otherwise;
    }

    // ------------------------------------------------------------------ its textures

    /** What is one and the same category here. */
    private static final Map<String, List<StyleCategory>> SAME = Map.ofEntries(
            Map.entry("end_crystal", List.of(StyleCategory.CRYSTAL)), Map.entry("respawn_anchor", List.of(StyleCategory.ANCHOR)),
            Map.entry("glowstone", List.of(StyleCategory.GLOWSTONE)), Map.entry("cobweb", List.of(StyleCategory.COBWEB)),
            Map.entry("totem", List.of(StyleCategory.TOTEM)), Map.entry("obsidian", List.of(StyleCategory.OBSIDIAN)),
            Map.entry("ender_pearl", List.of(StyleCategory.PEARL)), Map.entry("golden_apple", List.of(StyleCategory.GAPPLE)),
            Map.entry("fire", List.of(StyleCategory.FIRE)), Map.entry("glint", List.of(StyleCategory.GLINT)),
            Map.entry("shield", List.of(StyleCategory.SHIELD)), Map.entry("mace", List.of(StyleCategory.MACE)),
            Map.entry("crosshair", List.of(StyleCategory.CROSSHAIR)), Map.entry("hearts", List.of(StyleCategory.HEARTS)),
            Map.entry("hunger", List.of(StyleCategory.HUNGER)),
            Map.entry("gui", List.of(StyleCategory.INVENTORY, StyleCategory.HOTBAR, StyleCategory.BUTTONS)));

    /** A texture below textures/, or only a part of it: left, top, width and height in the 64 x 32 of worn armor. */
    record Target(String file, int[] part) {}

    /** The textures of a category there. Tools and armor are single things there, and one category here. */
    static List<Target> targets(String category) {
        List<Target> l = new ArrayList<>();
        if (SAME.containsKey(category)) {
            SAME.get(category).forEach(c -> c.files.stream().filter(f -> !f[0].endsWith("/")).forEach(f -> l.add(new Target(f[0], null))));
        } else if (category.matches("(netherite|diamond)_(sword|pickaxe|axe|shovel|spear|helmet|chestplate|leggings|boots)")) {
            int bar = category.indexOf('_');
            String worn = "entity/equipment/humanoid/" + category.substring(0, bar) + ".png";
            l.add(new Target("item/" + category + ".png", null));
            switch (category.substring(bar + 1)) {
                case "spear" -> l.add(new Target("item/" + category + "_in_hand.png", null));
                case "helmet" -> l.add(new Target(worn, new int[] {0, 0, 64, 16}));
                case "chestplate" -> l.add(new Target(worn, new int[] {16, 16, 40, 16}));
                case "boots" -> l.add(new Target(worn, new int[] {0, 16, 16, 16}));
                case "leggings" -> l.add(new Target(worn.replace("humanoid", "humanoid_leggings"), null));
                default -> { }
            }
        }
        return l;
    }

    /** What becomes of a code: styles for the categories here, the files of a new pack, and what is not possible. */
    private static final class Look {
        final Map<String, String> styles = new TreeMap<>();
        final Map<String, byte[]> files = new TreeMap<>();
        final Set<String> without = new LinkedHashSet<>();
        String trouble = "";

        void add(Target t, byte[] png, byte[] meta) throws IOException {
            String path = "textures/" + t.file();
            if (t.part() == null) {
                files.put(path, png);
                if (meta != null) {
                    files.put(path + ".mcmeta", meta);
                }
                return;
            }
            byte[] before = files.containsKey(path) ? files.get(path) : Styles.read(Minecraft.getInstance().getVanillaPackResources(), path);
            files.put(path, before == null ? png : Styles.png(patched(Styles.image(before), Styles.image(png), t.part())));
        }
    }

    /** One part of worn armor out of another picture. The larger of the two sizes counts. */
    static BufferedImage patched(BufferedImage below, BufferedImage from, int[] part) {
        int w = Math.max(below.getWidth(), from.getWidth());
        BufferedImage out = new BufferedImage(w, w / 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics(); // enlarges without smoothing
        g.setComposite(AlphaComposite.Src);
        g.drawImage(below, 0, 0, w, w / 2, null);
        g.setClip(part[0] * w / 64, part[1] * w / 64, part[2] * w / 64, part[3] * w / 64);
        g.drawImage(from, 0, 0, w, w / 2, null);
        g.dispose();
        return out;
    }

    /** A picture from outside, if it is one and not a trap: a small file can say that it is gigantic. */
    static byte[] checked(byte[] png) throws IOException {
        if (png.length < 33 || ByteBuffer.wrap(png).getLong() != 0x89504E470D0A1A0AL) {
            throw new IOException("Not a PNG");
        }
        long w = ByteBuffer.wrap(png).getInt(16);
        long h = ByteBuffer.wrap(png).getInt(20);
        if (w < 1 || h < 1 || w > MOST_PIXELS || h > MOST_PIXELS || w * h > MOST_PIXELS) {
            throw new IOException("A picture of " + w + " x " + h);
        }
        return Styles.png(Styles.image(png)); // only the pixels are kept
    }

    /** The name of a pack without everything that differs from one computer to the next. */
    static String key(String pack) {
        String s = pack.replaceAll("[\u00a7\u00f5].", "").toLowerCase(Locale.ROOT).trim();
        StringBuilder out = new StringBuilder();
        (s.endsWith(".zip") ? s.substring(0, s.length() - 4) : s).codePoints().filter(Character::isLetterOrDigit).forEach(out::appendCodePoint);
        return out.toString();
    }

    private static boolean named(String pick, Pack pack) {
        String key = key(pack.getId().substring(pack.getId().indexOf('/') + 1));
        if (pick.startsWith("pack:")) {
            return key.equals(key(pick.substring(5)));
        }
        CRC32 crc = new CRC32();
        crc.update(key.getBytes(StandardCharsets.UTF_8));
        return pick.equals(String.format(Locale.ROOT, "hash:%04x", crc.getValue() & 0xFFFF));
    }

    /** Not on the render thread: this may load from the website. */
    private static Look look(Setup s, String id, List<Pack> packs) throws IOException {
        Look look = new Look();
        Set<String> done = Set.of();
        if (!id.isEmpty()) {
            try {
                done = shared(look, JsonParser.parseString(new String(get("looks/" + id), StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (IOException | RuntimeException e) { // the options and colors are still worth it
                ResurgenceClient.LOGGER.warn("Could not load the shared look {}", id, e);
                look.trouble = "Their textures could not be loaded. ";
            }
        }
        for (Map.Entry<String, String> e : s.picks().entrySet()) {
            String category = e.getKey();
            if (!done.contains(category) && !category.equals("totem_size") && !pick(look, category, e.getValue(), packs)) {
                look.without.add(category.replace('_', ' '));
            }
        }
        if (s.shield() >= 0) {
            tintShield(look, s.shield());
        }
        if (s.toggles().contains("legacy_glint")) {
            look.without.add("legacy glint");
        }
        if (s.cobweb() < 100) {
            look.without.add("see-through cobwebs");
        }
        return look;
    }

    private static boolean pick(Look look, String category, String pick, List<Pack> packs) throws IOException {
        List<StyleCategory> same = SAME.get(category);
        if (pick.startsWith("preset:") && category.equals("crosshair") && pick.matches("preset:\\d{1,4}")) {
            try {
                look.add(new Target("gui/sprites/hud/crosshair.png", null), checked(get("crosshairs/img/" + pick.substring(7))), null);
                return true;
            } catch (IOException e) {
                ResurgenceClient.LOGGER.warn("Could not load the crosshair {}", pick, e);
                return false;
            }
        }
        String color = pick.startsWith("style:") ? pick.substring(6) : pick.startsWith("recolour:") ? "#" + pick.substring(9) : "";
        if (StyleColors.get(color) != null) {
            if (same != null) {
                same.forEach(c -> look.styles.put(c.id(), Styles.COLOR + color));
                return true;
            }
            PackResources vanilla = Minecraft.getInstance().getVanillaPackResources();
            boolean any = false;
            for (Target t : targets(category)) {
                byte[] png = Styles.read(vanilla, "textures/" + t.file());
                if (png != null) {
                    look.add(t, Styles.recolor(png, StyleColors.get(color).change()), null);
                    any = true;
                }
            }
            return any;
        }
        if (!pick.startsWith("pack:") && !pick.startsWith("hash:")) {
            return false;
        }
        boolean any = false;
        for (Pack pack : packs) {
            if (any || !named(pick, pack)) {
                continue;
            }
            try (PackResources open = pack.open()) {
                if (same != null) {
                    for (StyleCategory c : same) {
                        if (Styles.hasFiles(c, open)) {
                            look.styles.put(c.id(), Styles.packStyle(pack));
                            any = true;
                        }
                    }
                    continue;
                }
                for (Target t : targets(category)) {
                    for (String name : olderNames(t.file())) {
                        byte[] png = Styles.read(open, "textures/" + name);
                        if (png != null) {
                            look.add(t, png, t.part() == null ? Styles.read(open, "textures/" + name + ".mcmeta") : null);
                            any = true;
                            break;
                        }
                    }
                }
            }
        }
        return any;
    }

    private static String[] olderNames(String file) {
        for (StyleCategory c : StyleCategory.values()) {
            for (String[] names : c.files) {
                if (names[0].equals(file)) {
                    return names;
                }
            }
        }
        return new String[] {file};
    }

    /** What the website has: groups of categories with their files. Returns the categories that are done with. */
    private static Set<String> shared(Look look, JsonObject answer) throws IOException {
        Set<String> done = new HashSet<>();
        for (JsonElement e : answer.getAsJsonArray("groups")) {
            JsonArray categories = e.getAsJsonObject().getAsJsonArray("categories");
            JsonObject files = e.getAsJsonObject().getAsJsonObject("files");
            for (JsonElement c : categories) {
                String category = c.getAsString();
                if (category.equals("ape_extras")) {
                    drawnItems(look, files);
                    continue;
                }
                for (Target t : targets(category)) {
                    String path = "assets/minecraft/textures/" + t.file();
                    if (files.has(path)) {
                        look.add(t, checked(content(files, path)), t.part() == null ? meta(files, path + ".mcmeta") : null);
                        done.add(category);
                    }
                }
            }
        }
        return done;
    }

    /** Items that were painted by hand. Painted blocks and effects have no place here. */
    private static void drawnItems(Look look, JsonObject files) throws IOException {
        String folder = "assets/minecraft/textures/ape/items/";
        JsonObject frames = new JsonObject();
        String about = "assets/minecraft/models/ape/meta.json";
        if (files.has(about)) {
            JsonObject o = JsonParser.parseString(new String(content(files, about), StandardCharsets.UTF_8)).getAsJsonObject();
            frames = o.has("frames") ? o.getAsJsonObject("frames") : frames;
        }
        for (String path : files.keySet()) {
            if (path.startsWith("assets/minecraft/textures/ape/blocks/")) {
                look.without.add("painted blocks");
            }
            if (!path.matches(folder + "[a-z0-9_]+\\.png")) {
                continue;
            }
            String item = path.substring(folder.length(), path.length() - 4);
            byte[] meta = !frames.has("items/" + item) ? null
                    : ("{\"animation\":{\"frametime\":" + Math.max(1, Math.min(200, frames.get("items/" + item).getAsInt())) + "}}").getBytes(StandardCharsets.UTF_8);
            look.add(new Target("item/" + item + ".png", null), checked(content(files, path)), meta);
        }
    }

    private static byte[] content(JsonObject files, String path) {
        return Base64.getDecoder().decode(files.get(path).getAsString());
    }

    private static byte[] meta(JsonObject files, String path) {
        return files.has(path) ? JsonParser.parseString(new String(content(files, path), StandardCharsets.UTF_8)).getAsJsonObject()
                .toString().getBytes(StandardCharsets.UTF_8) : null;
    }

    /** Only the brightness of the shield is kept. */
    private static void tintShield(Look look, int color) throws IOException {
        String style = look.styles.remove(StyleCategory.SHIELD.id());
        Map<String, byte[]> chosen = style == null ? Map.of() : Styles.files(StyleCategory.SHIELD, style);
        for (Target t : targets("shield")) {
            String path = "textures/" + t.file();
            byte[] png = look.files.getOrDefault(path, chosen.get(path));
            png = png != null ? png : Styles.read(Minecraft.getInstance().getVanillaPackResources(), path);
            if (png != null) {
                look.files.put(path, Styles.png(tinted(Styles.image(png), color)));
            }
        }
    }

    static BufferedImage tinted(BufferedImage img, int color) {
        int[] p = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
        float most = 1f;
        for (int c : p) {
            most = c >>> 24 == 0 ? most : Math.max(most, light(c));
        }
        for (int i = 0; i < p.length; i++) {
            float k = light(p[i]) / most;
            p[i] = p[i] & 0xFF000000 | Math.min(255, Math.round((color >> 16 & 255) * k)) << 16
                    | Math.min(255, Math.round((color >> 8 & 255) * k)) << 8 | Math.min(255, Math.round((color & 255) * k));
        }
        img.setRGB(0, 0, img.getWidth(), img.getHeight(), p, 0, img.getWidth());
        return img;
    }

    private static float light(int c) {
        return (c >> 16 & 255) * 0.299f + (c >> 8 & 255) * 0.587f + (c & 255) * 0.114f;
    }

    private static byte[] get(String what) throws IOException {
        try (HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build()) {
            HttpResponse<InputStream> r = http.send(HttpRequest.newBuilder(URI.create(site + what)).timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = r.body()) {
                if (r.statusCode() != 200) {
                    throw new IOException("The website answered " + r.statusCode());
                }
                byte[] all = in.readNBytes(MOST_BYTES + 1);
                if (all.length > MOST_BYTES) {
                    throw new IOException("Too much");
                }
                return all;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    // ------------------------------------------------------------------ taking it over

    /** Another one in the tests. */
    private static String site = SITE;
    private static String status = "";
    private static boolean busy;
    private static int version;

    /** One line for the menu. */
    public static String status() {
        return status.isEmpty() ? "Copy the code of somebody, then press Paste" : status;
    }

    /** Goes up when a code was taken over: there may be another pack. */
    public static int version() {
        return version;
    }

    /** Render thread. The textures follow when they are there. */
    public static void use(String text) {
        if (busy) {
            return;
        }
        String code = text.length() > MOST_LETTERS ? text : text.replaceAll("\\s+", "");
        int wave = code.indexOf('~');
        String id = wave < 0 ? "" : code.substring(wave + 1);
        Setup s;
        try {
            s = decode(wave < 0 ? code : code.substring(0, wave));
            if (!id.matches("([a-z0-9]{6,16})?")) {
                throw new IllegalArgumentException("That code is broken: copy all of it");
            }
        } catch (IllegalArgumentException e) {
            status = e.getMessage();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        List<Pack> packs = mc.getResourcePackRepository().getAvailablePacks().stream().filter(p -> p.getPackSource() == PackSource.DEFAULT).toList();
        CRC32 crc = new CRC32();
        crc.update(code.getBytes(StandardCharsets.UTF_8));
        String name = "Shared look " + (id.isEmpty() ? Long.toHexString(crc.getValue()) : id) + ".zip";
        busy = true;
        status = id.isEmpty() ? "Just a moment..." : "Loading their textures...";
        CompletableFuture.supplyAsync(() -> {
            try {
                Look look = look(s, id, packs);
                if (!look.files.isEmpty()) {
                    write(mc.getResourcePackDirectory().resolve(name), look.files);
                }
                return look;
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, task -> Thread.ofPlatform().daemon().name("resurgence-shared-look").start(task)).orTimeout(90, TimeUnit.SECONDS).whenComplete((look, e) -> mc.execute(() -> {
            busy = false;
            if (e != null) {
                ResurgenceClient.LOGGER.warn("Could not take over a code", e);
                status = "That did not work. Nothing was changed.";
            } else {
                take(s, look, "file/" + name);
            }
        }));
    }

    private static void write(Path zip, Map<String, byte[]> files) throws IOException {
        Files.createDirectories(zip.getParent());
        Path part = zip.resolveSibling(zip.getFileName() + ".tmp");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(part))) {
            out.putNextEntry(new ZipEntry("pack.mcmeta"));
            out.write("{\"pack\":{\"pack_format\":75,\"min_format\":75,\"max_format\":75,\"description\":\"From a code of Awerial's Pack Editor\"}}".getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> e : files.entrySet()) {
                out.putNextEntry(new ZipEntry("assets/minecraft/" + e.getKey()));
                out.write(e.getValue());
            }
        }
        Files.move(part, zip, StandardCopyOption.REPLACE_EXISTING);
    }

    /** What a code changes, and "Go back" brings back. */
    private static final Set<String> OTHERS = Set.of("styles", "lowFireEnabled", "sideShieldEnabled", "crosshairEnabled",
            "shieldStatusEnabled", "shieldStatusReady", "shieldStatusDisabled", "shieldStatusDisabledColor");

    private static boolean covers(String field) {
        return field.startsWith("texture") || OTHERS.contains(field);
    }

    private static void take(Setup s, Look look, String pack) {
        Minecraft mc = Minecraft.getInstance();
        mc.getResourcePackRepository().reload();
        if (!look.files.isEmpty() && mc.getResourcePackRepository().getPack(pack) == null) {
            status = "That did not work. Nothing was changed.";
            return;
        }
        Map<String, String> styles = new HashMap<>(look.styles);
        List<StyleCategory> all = new ArrayList<>(StyleCategory.values());
        all.addAll(StyleCategory.items());
        for (StyleCategory c : all) {
            if (c.files.stream().anyMatch(f -> look.files.containsKey("textures/" + f[0]))) {
                styles.put(c.id(), Styles.PACK + pack);
            }
        }
        Config c = Config.get();
        TournamentMode.lift(); // paused is not switched off
        c.stylesBefore = Config.part(AwerialCodes::covers);
        c.styles.clear();
        c.styles.putAll(styles);
        Set<String> on = s.toggles();
        c.textureTotemSize = Math.max(0, SIZES.indexOf(s.picks().getOrDefault("totem_size", "")));
        c.textureSmallGapples = on.contains("smaller_gaps");
        c.textureSmallPearls = on.contains("smaller_pearls");
        c.textureSmallShield = on.contains("small_shield");
        c.textureStillPearls = on.contains("still_pearls");
        c.textureStillFire = on.contains("still_fire");
        c.textureNoGlint = on.contains("no_glint");
        c.textureNoExplosions = on.contains("no_explosion_particles");
        c.textureCrosshairInvert = on.contains("invert_crosshair");
        c.textureCrosshairSize = s.crosshairSize();
        c.lowFireEnabled = on.contains("low_fire");
        c.sideShieldEnabled = on.contains("side_shield");
        if (styles.containsKey(StyleCategory.CROSSHAIR.id()) || s.crosshairSize() > 0) {
            c.crosshairEnabled = false; // it would hide this one
        }
        if (s.disabled() >= 0) {
            c.shieldStatusReady &= c.shieldStatusEnabled;
            c.shieldStatusEnabled = true;
            c.shieldStatusDisabled = true;
            c.shieldStatusDisabledColor = Colors.of(s.disabled());
        }
        TournamentMode.tick();
        Config.save();
        version++;
        status = look.trouble + "Done: " + styles.size() + " styles and the options.";
        if (!look.without.isEmpty()) { // too long for a line of the menu
            SystemToast.add(mc.getToastManager(), SystemToast.SystemToastId.PACK_LOAD_FAILURE, Component.literal("Not taken from the code"),
                    Component.literal(String.join(", ", look.without)));
        }
        Styles.apply();
    }

    public static boolean canGoBack() {
        return Config.get().stylesBefore != null && !busy;
    }

    /** Everything as it was before the last code. */
    public static void goBack() {
        if (!canGoBack()) {
            return;
        }
        TournamentMode.lift();
        Config.apply(Config.get().stylesBefore, AwerialCodes::covers);
        Config.get().stylesBefore = null;
        TournamentMode.tick();
        Config.save();
        status = "";
        Styles.apply();
    }
}

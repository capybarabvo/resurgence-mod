package com.resurgence.client.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Capes that players have on other services. Nobody is asked until a service is switched on: a question tells it the name
 * or the id of the player, and the address of this computer. Every player is asked for once.
 * The idea, and where the services answer, are from Cape Provider by litetex (https://github.com/litetex-oss/mcm-cape-provider),
 * LGPL-2.1-or-later; the code is our own.
 */
public final class CapeServices {
    private CapeServices() {}

    /** @param address with $name, $id and $idNoHyphen; it answers with a picture, or with JSON that names one */
    public enum Service {
        MINECRAFT_CAPES("minecraftcapes", "MinecraftCapes", "https://api.minecraftcapes.net/profile/$idNoHyphen", "Free capes from minecraftcapes.net, animated ones too"),
        OPTIFINE("optifine", "OptiFine", "http://s.optifine.net/capes/$name.png", "For those who donated. Without encryption: it offers none"),
        LABYMOD("labymod", "LabyMod", "https://items.laby.net/00e8db8c-79b2-4158-88a7-7c2aa17121b3/textures/$id.png", "Cloaks from laby.net"),
        COSMETICA("cosmetica", "Cosmetica", "https://api.cloaks.gg/users/$id/cape", "Cloaks from cosmetica.cc"),
        SKINMC("skinmc", "SkinMC", "https://skinmc.net/api/v1/skinmcCape/$id", "Capes from skinmc.net"),
        OWN("own", "Your own address", "", "The address below");

        public final String id;
        public final String label;
        private final String address;
        public final String about;

        Service(String id, String label, String address, String about) {
            this.id = id;
            this.label = label;
            this.address = address;
            this.about = about;
        }

        static Service byId(String id) {
            for (Service s : values()) {
                if (s.id.equals(id)) {
                    return s;
                }
            }
            return null;
        }
    }

    public static final String[] PLACES = {"Off", "First", "Second", "Third", "Fourth", "Fifth", "Sixth"};

    /** A cape on the graphics card. More than one frame: ten in a second. */
    public record Look(List<Identifier> frames, boolean wings, boolean glint) {
        Identifier now() {
            return frames.get((int) (System.currentTimeMillis() / 100 % frames.size()));
        }
    }

    private static final int MAX_BYTES = 6 << 20;
    private static final long MAX_PIXELS = 16_000_000L;
    private static final int MAX_FRAMES = 128;
    /** The hash of the picture LabyMod answers with for everybody without a cloak. */
    private static final int LABYMOD_NONE = -913957301;
    private static final long AGAIN_MS = 5 * 60_000L;
    private static final long PAUSE_MS = 200;

    private enum State { ASKING, NONE, FAILED, FOUND }

    private static final class Answer {
        State state = State.ASKING;
        Look look;
        long at = System.currentTimeMillis();
    }

    private record Loaded(List<NativeImage> frames, boolean wings, boolean glint) {}

    /** Render thread only. */
    private static final Map<String, Answer> answers = new HashMap<>();
    private static int textures;
    private static ExecutorService workers;
    private static HttpClient http;

    // ------------------------------------------------------------------ which ones, in which order

    public static int place(Service s) {
        return Config.get().capeServices.indexOf(s.id) + 1;
    }

    /** 0 switches it off; further than the last one is the last one. */
    public static void place(Service s, int place) {
        List<String> l = Config.get().capeServices;
        l.remove(s.id);
        if (place > 0) {
            l.add(Math.min(place - 1, l.size()), s.id);
        }
    }

    public static boolean any() {
        return !Config.get().capeServices.isEmpty();
    }

    // ------------------------------------------------------------------ the answers

    static Look find(Player p) {
        Config c = Config.get();
        if (c.capeServices.isEmpty() || StreamerMode.hideSkins() || c.capeServicesWho == 1 && p != Minecraft.getInstance().player) {
            return null;
        }
        String name = p.getGameProfile().name();
        UUID id = p.getUUID();
        if (id.version() == 2 || !name.matches("\\w{1,16}")) { // a figure of the server
            return null;
        }
        for (String key : c.capeServices) {
            Service s = Service.byId(key);
            if (s == null || s != Service.OWN && s != Service.OPTIFINE && id.version() != 4) { // no account, so nobody knows this id
                continue;
            }
            String link = fill(s == Service.OWN ? c.capeAddress : s.address, name, id);
            if (link.isEmpty()) {
                continue;
            }
            Answer a = answers.get(link);
            if (a == null || a.state == State.FAILED && System.currentTimeMillis() - a.at > AGAIN_MS) {
                if (answers.size() > 600) {
                    forget();
                }
                a = new Answer();
                answers.put(link, a);
                ask(s, link, a);
            }
            if (a.state == State.ASKING) {
                return null;
            }
            if (a.state == State.FOUND) {
                return a.look;
            }
        }
        return null;
    }

    static String fill(String address, String name, UUID id) {
        return address.replace("$name", name).replace("$idNoHyphen", id.toString().replace("-", "")).replace("$id", id.toString());
    }

    /** Asks everybody again. */
    public static void forget() {
        answers.values().forEach(a -> {
            if (a.look != null) {
                a.look.frames.forEach(Minecraft.getInstance().getTextureManager()::release);
            }
        });
        answers.clear();
    }

    /** For the menu. */
    public static String status() {
        if (!any()) {
            return "None is switched on: nobody is asked";
        }
        int found = 0;
        int waiting = 0;
        int failed = 0;
        for (Answer a : answers.values()) {
            found += a.state == State.FOUND ? 1 : 0;
            waiting += a.state == State.ASKING ? 1 : 0;
            failed += a.state == State.FAILED ? 1 : 0;
        }
        return found + " found" + (waiting > 0 ? ", " + waiting + " on the way" : "") + (failed > 0 ? ", " + failed + " without an answer" : "");
    }

    private static void ask(Service s, String link, Answer a) {
        if (workers == null) {
            workers = Executors.newFixedThreadPool(3, r -> {
                Thread t = new Thread(r, "resurgence-capes");
                t.setDaemon(true);
                return t;
            });
            http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build();
        }
        workers.execute(() -> {
            Loaded loaded = null;
            State state = State.NONE;
            try {
                loaded = load(s, link);
                Thread.sleep(PAUSE_MS);
            } catch (IOException | RuntimeException e) {
                state = State.FAILED;
                ResurgenceClient.LOGGER.debug("No answer from {}", s.label, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                state = State.FAILED;
            }
            Loaded l = loaded;
            State end = l != null ? State.FOUND : state;
            Minecraft.getInstance().execute(() -> finish(link, a, l, end));
        });
    }

    private static void finish(String link, Answer a, Loaded l, State state) {
        if (answers.get(link) != a) { // forgotten in the meantime
            if (l != null) {
                l.frames.forEach(NativeImage::close);
            }
            return;
        }
        if (l != null) {
            List<Identifier> ids = new ArrayList<>();
            for (NativeImage image : l.frames) {
                Identifier id = ResurgenceClient.id("cape/service_" + textures++);
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
                ids.add(id);
            }
            a.look = new Look(ids, l.wings, l.glint);
        }
        a.state = state;
        a.at = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ on another thread

    /** Null: this player has none. */
    private static Loaded load(Service s, String link) throws IOException, InterruptedException {
        byte[] data = get(link);
        if (data == null || s == Service.LABYMOD && Arrays.hashCode(data) == LABYMOD_NONE) {
            return null;
        }
        boolean glint = false;
        if (data.length > 0 && data[0] == '{') {
            JsonObject o = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
            glint = flag(o, "capeGlint");
            String picture = pictureIn(o);
            data = picture == null ? null : get(picture);
        }
        if (data == null) {
            return null;
        }
        checkPng(data);
        try (NativeImage image = NativeImage.read(data)) {
            List<NativeImage> frames = frames(image);
            return new Loaded(frames, wings(frames.getFirst()), glint);
        }
    }

    /** Where the picture is, as MinecraftCapes and Cosmetica say it; null: there is none. */
    static String pictureIn(JsonObject o) {
        if (o.get("cloak") instanceof JsonObject cloak) {
            return text(cloak, "texture");
        }
        String moving = flag(o, "animatedCape") ? text(o, "animated_cape_url") : null;
        return moving != null ? moving : text(o, "cape_url");
    }

    private static boolean flag(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsBoolean();
    }

    private static String text(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || !e.isJsonPrimitive() || e.getAsString().isBlank() ? null : e.getAsString();
    }

    private static byte[] get(String link) throws IOException, InterruptedException {
        URI uri = URI.create(link); // IllegalArgumentException: handled like no answer
        if (!"https".equals(uri.getScheme()) && !"http".equals(uri.getScheme())) {
            throw new IOException("Not a web address");
        }
        HttpResponse<InputStream> r = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
                .header("User-Agent", "Mozilla/5.0").header("Accept", "image/png,application/json").build(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = r.body()) {
            if (r.statusCode() == 404 || r.statusCode() == 204 || r.statusCode() == 410) {
                return null;
            }
            if (r.statusCode() != 200) {
                throw new IOException("Error " + r.statusCode());
            }
            byte[] data = in.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) {
                throw new IOException("Too large");
            }
            return data;
        }
    }

    /** The size is in the head of the file: a small file can claim to be a huge picture. */
    static void checkPng(byte[] data) throws IOException {
        if (data.length < 33 || data[0] != (byte) 0x89 || data[1] != 'P' || data[2] != 'N' || data[3] != 'G') {
            throw new IOException("Not a PNG");
        }
        ByteBuffer b = ByteBuffer.wrap(data);
        long w = b.getInt(16);
        long h = b.getInt(20);
        if (w < 1 || h < 1 || w > 4096 || h > 1 << 16 || w * h > MAX_PIXELS) {
            throw new IOException("Too large");
        }
    }

    /**
     * Older capes are only as large as what is painted on them (22 x 17, 46 x 22): they get the room that is missing. A picture
     * that is as high as it is wide or higher has several frames below each other.
     */
    static List<NativeImage> frames(NativeImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int one = h >= w && w >= 2 ? w / 2 : h;
        int count = Math.max(1, Math.min(MAX_FRAMES, h / one));
        int to = 64;
        while (to < w || to / 2 < one) {
            to *= 2;
        }
        List<NativeImage> l = new ArrayList<>();
        for (int f = 0; f < count; f++) {
            NativeImage frame = new NativeImage(to, to / 2, true);
            for (int y = 0; y < one; y++) {
                for (int x = 0; x < w; x++) {
                    frame.setPixel(x, y, image.getPixel(x, y + f * one));
                }
            }
            l.add(frame);
        }
        return l;
    }

    /** Whether there is something painted where the elytra is. */
    private static boolean wings(NativeImage image) {
        return Capes.wings(image::getPixel, image.getWidth());
    }
}

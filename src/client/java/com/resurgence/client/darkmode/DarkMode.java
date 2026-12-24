package com.resurgence.client.darkmode;

/*
 * Textures from Default Dark Mode by nebulr (https://modrinth.com/resourcepack/default-dark-mode),
 * CC BY-NC-SA 4.0, used with the author's permission.
 */

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.glass.GameGlass;
import com.resurgence.client.styles.StylePack;
import net.minecraft.resources.Identifier;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Dark mode without resource reloads. The dark textures are ordinary assets of this mod, under names of
 * their own, so they sit next to the normal ones: while the module is on, a request for a normal texture
 * or GUI sprite is answered with its dark copy. Turning it on or off only changes a setting.
 *
 * <p>The game loads and caches a dark texture the first time it is drawn; dark sprites are stitched into
 * the atlases together with the others. Nothing is processed per frame: one map lookup per request.</p>
 */
public final class DarkMode {
    private DarkMode() {}

    /** Text colour of vanilla screen titles and labels, unreadable on a dark background. */
    private static final int LABEL_RGB = 0x404040;
    /** The colour the resource pack's text shader turns it into. */
    private static final int DARK_LABEL_RGB = 0xAAAAAA;

    private static final Map<Identifier, Identifier> TEXTURES;
    private static final Map<Identifier, Identifier> SPRITES;

    static {
        Map<Identifier, Identifier> textures = new HashMap<>();
        Map<Identifier, Identifier> sprites = new HashMap<>();
        try (InputStream in = DarkMode.class.getResourceAsStream("/assets/resurgence-client/darkmode/index.txt")) {
            if (in == null) {
                throw new IOException("index.txt is missing from the mod");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] p = line.split(" ");
                if (p.length != 3) {
                    continue;
                }
                Identifier normal = Identifier.fromNamespaceAndPath(p[1], p[2]);
                switch (p[0]) {
                    case "T" -> textures.put(normal, own("textures/darkmode/" + p[1] + "/"
                            + p[2].substring("textures/".length())));
                    case "S" -> sprites.put(normal, own("darkmode_sprites/" + p[1] + "/" + p[2]));
                    default -> { }
                }
            }
        } catch (Exception e) {
            ResurgenceClient.LOGGER.error("Dark Mode is unavailable: could not read its texture list", e);
        }
        TEXTURES = Collections.unmodifiableMap(textures);
        SPRITES = Collections.unmodifiableMap(sprites);
    }

    private static Identifier own(String path) {
        return Identifier.fromNamespaceAndPath("resurgence-client", path);
    }

    public static boolean enabled() {
        return Config.get().darkModeEnabled;
    }

    /** The texture to use in place of this one: its dark copy while the module is on. */
    public static Identifier texture(Identifier normal) {
        if (!enabled()) {
            return normal;
        }
        Identifier dark = TEXTURES.get(normal);
        return dark != null && !StylePack.hasTexture(normal) ? dark : normal;
    }

    /** The dark sprite for this one, or null if the module is off or there is none. */
    public static Identifier sprite(Identifier normal) {
        return (enabled() || GameGlass.wantsDarkSprite(normal)) && !StylePack.hasSprite(normal) ? SPRITES.get(normal) : null;
    }

    /** Recolours the dark grey of labels and leaves every other colour (and the alpha) alone. */
    public static int textColor(int argb) {
        if (GameGlass.onGlass()) {
            return GameGlass.label(argb);
        }
        return enabled() && (argb & 0xFFFFFF) == LABEL_RGB ? (argb & 0xFF000000) | DARK_LABEL_RGB : argb;
    }

    /** Every swappable texture, normal -> dark. */
    public static Map<Identifier, Identifier> textures() {
        return TEXTURES;
    }

    /** Every swappable atlas sprite, normal -> dark. */
    public static Map<Identifier, Identifier> sprites() {
        return SPRITES;
    }
}

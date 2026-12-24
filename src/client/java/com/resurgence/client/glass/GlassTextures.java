package com.resurgence.client.glass;

import com.mojang.blaze3d.platform.NativeImage;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.styles.StylePack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Container backgrounds without their grey plate, to be drawn on top of a pane of glass: slots become
 * see-through, arrows and other drawings stay. They are made from the textures in use the first time a
 * container opens, so those of mods and most resource packs work too. A pack with a look of its own (no
 * vanilla grey in it) is left alone.
 */
public final class GlassTextures {
    private GlassTextures() {}

    private static final Map<Identifier, Optional<Identifier>> LIGHT = new HashMap<>();
    private static final Map<Identifier, Optional<Identifier>> DARK = new HashMap<>();
    private static volatile boolean stale;

    /** After a resource reload. Any thread. */
    public static void invalidate() {
        stale = true;
    }

    static boolean isContainer(Identifier id) {
        String p = id.getPath();
        return p.startsWith("textures/gui/container/") || p.equals("textures/gui/recipe_book.png");
    }

    /** The version for glass, or null if this texture has to stay as it is. */
    static Identifier get(Identifier normal, boolean light) {
        if (stale) {
            stale = false;
            for (Map<Identifier, Optional<Identifier>> m : java.util.List.of(LIGHT, DARK)) {
                m.values().forEach(o -> o.ifPresent(id -> Minecraft.getInstance().getTextureManager().release(id)));
                m.clear();
            }
        }
        if (StylePack.hasTexture(normal)) {
            return null; // chosen in Styles
        }
        return (light ? LIGHT : DARK).computeIfAbsent(normal, id -> Optional.ofNullable(make(id, light))).orElse(null);
    }

    private static Identifier make(Identifier normal, boolean light) {
        Optional<Resource> file = Minecraft.getInstance().getResourceManager().getResource(normal);
        if (file.isEmpty()) {
            return null;
        }
        try (InputStream in = file.get().open(); NativeImage img = NativeImage.read(in)) {
            int w = img.getWidth();
            int h = img.getHeight();
            int[] out = clear(img.getPixels(), w, h, light);
            if (out == null) {
                return null;
            }
            NativeImage made = new NativeImage(w, h, false);
            for (int i = 0; i < out.length; i++) {
                made.setPixel(i % w, i / w, out[i]);
            }
            Identifier id = Identifier.fromNamespaceAndPath("resurgence-client", "glass_gui/" + (light ? "light/" : "dark/")
                    + normal.getNamespace() + "/" + normal.getPath());
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, made));
            return id;
        } catch (IOException | RuntimeException e) {
            ResurgenceClient.LOGGER.warn("No glass version of {}", normal, e);
            return null;
        }
    }

    /** The plate, and the two greys and the white of a slot, in every vanilla container. */
    private static final int PLATE = 0xFFC6C6C6;
    private static final int SLOT = 0xFF8B8B8B;
    private static final int SLOT_SHADE = 0xFF373737;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int PLATE_SHADE = 0xFF555555;
    private static final int BLACK = 0xFF000000;

    /** @return the same picture without the plate, or null if there is no vanilla plate in it */
    static int[] clear(int[] argb, int w, int h, boolean light) {
        int solid = 0;
        int plate = 0;
        for (int c : argb) {
            solid += c >>> 24 == 255 ? 1 : 0;
            plate += c == PLATE ? 1 : 0;
        }
        if (plate == 0 || plate < solid * 0.15f) {
            return null;
        }
        // The border and the bevel of the plate: greys at most three pixels away from the outside.
        int reach = Math.max(1, Math.round(3f * w / 256f));
        int[] away = new int[argb.length];
        Arrays.fill(away, reach + 1);
        for (int step = 0; step < reach; step++) {
            int[] next = away.clone();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (away[i] <= reach) {
                        continue;
                    }
                    if (argb[i] >>> 24 == 0) {
                        next[i] = 0;
                    } else if (outside(argb, away, step, x - 1, y, w, h) || outside(argb, away, step, x + 1, y, w, h)
                            || outside(argb, away, step, x, y - 1, w, h) || outside(argb, away, step, x, y + 1, w, h)) {
                        next[i] = step + 1;
                    }
                }
            }
            away = next;
        }
        int[] out = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            int c = argb[i];
            boolean grey = (c >> 16 & 255) == (c >> 8 & 255) && (c >> 8 & 255) == (c & 255);
            if (grey && away[i] <= reach) {
                continue;
            }
            out[i] = switch (c) {
                case PLATE -> 0;
                case SLOT -> light ? 0x3A1C2033 : 0x1CFFFFFF;
                case SLOT_SHADE -> light ? 0x4A1C2033 : 0x60000000;
                case WHITE -> light ? 0x90FFFFFF : 0x30FFFFFF;
                case PLATE_SHADE -> light ? 0x401C2033 : 0x40000000;
                case BLACK -> light ? 0x66000000 : 0x70000000;
                default -> c;
            };
        }
        return out;
    }

    private static boolean outside(int[] argb, int[] away, int step, int x, int y, int w, int h) {
        if (x < 0 || y < 0 || x >= w || y >= h) {
            return step == 0;
        }
        int i = y * w + x;
        return step == 0 ? argb[i] >>> 24 == 0 : away[i] == step;
    }
}

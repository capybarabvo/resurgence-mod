package com.resurgence.client.glass;

import com.resurgence.client.Config;
import com.resurgence.client.styles.StylePack;
import com.resurgence.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;

/**
 * The glass themes outside of the client menu, after ReGlass (https://github.com/RedxAx/ReGlass, MIT): hotbar,
 * buttons, sliders, tooltips and containers. The game asks for its GUI pictures by name; for the ones known
 * here a piece of glass is drawn instead. Textures chosen in Styles always win.
 */
public final class GameGlass {
    private GameGlass() {}

    private static final String TABS = "container/creative_inventory/tab_";

    private static Theme theme() {
        return Theme.byId(Config.get().theme);
    }

    public static boolean containers() {
        return Config.get().glassContainers && theme().glass();
    }

    /** Dark Mode's sprites (scroll bars, arrows, trade buttons) also belong on a dark glass container. */
    public static boolean wantsDarkSprite(Identifier id) {
        return containers() && !theme().light() && inContainer()
                && (id.getPath().startsWith("container/") || id.getPath().startsWith("recipe_book/"));
    }

    // ------------------------------------------------------------------ sprites

    /** @return true if glass was drawn in place of this sprite */
    public static boolean sprite(GuiGraphics g, Identifier id, int x, int y, int w, int h, int color) {
        Theme t = theme();
        if (!t.glass() || !id.getNamespace().equals("minecraft") || StylePack.hasSprite(id)) {
            return false;
        }
        Config c = Config.get();
        Material m = t.glassLook().world();
        float fade = (color >>> 24) / 255f;
        String path = id.getPath();
        if (path.startsWith("widget/")) {
            return c.glassButtons && widget(g, t, m, path.substring(7), x, y, w, h, fade);
        }
        if (path.startsWith("hud/hotbar")) {
            return c.glassHotbar && hotbar(g, m, path.substring(4), x, y, w, h, fade);
        }
        switch (path) {
            case "tooltip/background" -> {
                if (c.glassTooltips) {
                    // what is behind a tooltip is mostly items, which the glass cannot see: more color, less glass
                    Glass.draw(g, x + 7, y + 7, w - 14, h - 14, 6, m.withTint(0xA8101218), fade);
                }
                return c.glassTooltips;
            }
            case "tooltip/frame" -> {
                return c.glassTooltips;
            }
            default -> { }
        }
        if (path.startsWith(TABS) && c.glassContainers) {
            boolean top = path.startsWith("top", TABS.length());
            boolean selected = !path.contains("unselected");
            Material tab = selected ? t.glassLook().control() : t.glassLook().panel();
            Glass.draw(g, x + 1, y + (top ? 1 : 5), w - 2, h - 6, 6, tab, fade);
            return true;
        }
        return false;
    }

    private static boolean widget(GuiGraphics g, Theme t, Material m, String name, int x, int y, int w, int h, float fade) {
        boolean lit = name.endsWith("_highlighted");
        float r = Math.min(10f, Math.min(w, h) / 2f);
        switch (name) {
            case "button", "slider", "slider_highlighted" -> Glass.draw(g, x, y, w, h, r, m, fade);
            case "button_highlighted" -> Glass.draw(g, x, y, w, h, r, m.withTint(0x38FFFFFF).withRim(1f), fade);
            case "button_disabled" -> Glass.draw(g, x, y, w, h, r, m.withTint(0x80101218).withRim(0.3f), fade);
            case "slider_handle", "slider_handle_highlighted" ->
                    Glass.draw(g, x, y + 1, w, h - 2, w / 2f, m.withTint(lit ? 0xC0FFFFFF : 0x80FFFFFF).withRim(1f), fade);
            case "text_field", "text_field_highlighted" ->
                    Glass.draw(g, x, y, w, h, Math.min(6f, h / 2f), m.withTint(0x66080A10).withRim(lit ? 1f : 0.5f), fade);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static float selectorX;
    private static int selectorTarget;
    private static long selectorTime;

    private static boolean hotbar(GuiGraphics g, Material m, String name, int x, int y, int w, int h, float fade) {
        switch (name) {
            case "hotbar" -> Glass.draw(g, x, y, w, h, 9, m, fade);
            case "hotbar_selection" ->
                    Glass.draw(g, slide(x) + 1, y + 1, w - 2, h - 1, 9, m.withTint(0x4CFFFFFF).withRim(1f).withoutShadow(), fade);
            case "hotbar_offhand_left" -> Glass.draw(g, x, y + 1, 22, 22, 9, m, fade);
            case "hotbar_offhand_right" -> Glass.draw(g, x + 7, y + 1, 22, 22, 9, m, fade);
            default -> {
                return false; // the attack indicator
            }
        }
        return true;
    }

    /** The selector glides to the new slot. */
    private static float slide(int target) {
        long now = System.nanoTime();
        float dt = (now - selectorTime) / 1e9f;
        selectorTime = now;
        if (dt > 0.3f || Math.abs(target - selectorTarget) > 182) {
            selectorX = target; // was not on screen, or the window changed
        }
        selectorTarget = target;
        selectorX += (target - selectorX) * (1f - (float) Math.exp(-dt / 0.055f));
        return Math.abs(target - selectorX) < 0.05f ? target : selectorX;
    }

    // ------------------------------------------------------------------ containers

    private static boolean pending;
    private static boolean onGlass;
    private static int left;
    private static int top;
    private static int width;
    private static int height;

    /** A container is about to draw its background; the glass goes under the first texture it uses. */
    public static void openContainer(int x, int y, int w, int h) {
        onGlass = false;
        pending = containers();
        left = x;
        top = y;
        width = w;
        height = h;
    }

    private static boolean inContainer() {
        return Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>;
    }

    /** The world behind a container is not darkened: it would be all one sees through the glass. */
    public static boolean keepWorldBright() {
        return containers() && inContainer();
    }

    /** @return the texture to draw: the same one, or its version for glass */
    public static Identifier texture(GuiGraphics g, Identifier id, int x0, int x1, int y0, int y1) {
        if (!GlassTextures.isContainer(id) || !containers() || !inContainer()) {
            return id;
        }
        Theme t = theme();
        Identifier clear = GlassTextures.get(id, t.light());
        if (clear == null) {
            return id;
        }
        if (id.getPath().endsWith("/recipe_book.png")) {
            Glass.draw(g, x0, y0, x1 - x0, y1 - y0, 8, t.glassLook().panel(), 1f);
        } else if (pending) {
            pending = false;
            onGlass = true;
            Glass.draw(g, left, top, width, height, 8, t.glassLook().panel(), 1f);
        }
        return clear;
    }

    /** Titles of containers are dark grey: fine on bright glass, invisible on dark glass. */
    public static int label(int argb) {
        return (argb & 0xFFFFFF) == 0x404040 && !theme().light() ? argb & 0xFF000000 | 0xE4E4E4 : argb;
    }

    /** True while the labels being drawn are on a container made of glass. */
    public static boolean onGlass() {
        return onGlass && containers() && inContainer();
    }
}

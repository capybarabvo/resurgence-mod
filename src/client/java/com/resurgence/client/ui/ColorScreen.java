package com.resurgence.client.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.glass.Glass;
import com.resurgence.client.hud.CrosshairShape;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.awt.Color;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Picks a color: a field with every shade, red, green and blue, a palette, your own colors, or one that changes all the time. */
public final class ColorScreen extends Screen {
    private static final int W = 308;
    private static final int H = 232;
    private static final int PAD = 14;

    private static final int FIELD_W = 120;
    private static final int FIELD_H = 84;
    private static final int HUE_W = 10;
    private static final int SIDE = PAD + FIELD_W + 6 + HUE_W + 12;
    private static final int BAR_W = W - PAD - SIDE - 12 - 24;

    private static final int COLUMNS = 14;
    private static final int PITCH_X = 20;
    private static final int PITCH_Y = 13;
    private static final int TILE_W = 18;
    private static final int TILE_H = 11;
    private static final int[] PALETTE = palette();
    /** One row, after the button that adds one. */
    public static final int MOST_SAVED = COLUMNS - 1;

    private static final int BUTTON_W = 66;
    private static final int BUTTON_H = 16;
    private static final String[] BUTTONS = {"Default", "Cancel", "Done"};
    private static final int MAX_SECONDS = 20;

    private enum Held { NOTHING, FIELD, HUE, RED, GREEN, BLUE, SPEED }

    private final Screen parent;
    private final String heading;
    private final IntConsumer set;
    private final int normal;
    private final boolean canChange;
    /** As it was when the screen was opened, for "Cancel". */
    private final int old;
    private final int oldSeconds;

    private int value;
    private int rgb;
    /** Where the marks are: a gray or black has no hue of its own. */
    private float hue, saturation, brightness;
    private EditBox hex;
    private boolean writingHex;
    private Held held = Held.NOTHING;
    private int x, y;
    private static final QuadBatch BATCH = new QuadBatch();

    /** @param canChange whether the rainbow can be chosen too */
    public ColorScreen(Screen parent, String heading, IntSupplier get, IntConsumer set, int normal, boolean canChange) {
        super(Component.literal(heading));
        this.parent = parent;
        this.heading = heading;
        this.set = set;
        this.normal = normal;
        this.canChange = canChange;
        this.old = get.getAsInt();
        this.oldSeconds = Config.get().rainbowSeconds;
        this.value = old;
        show(Colors.argb(old));
    }

    /** The ready-made ones and some grays, then every hue in four shades. */
    private static int[] palette() {
        int[] p = new int[COLUMNS * 5];
        int[] grays = {0xFFE5E5E5, 0xFFB3B3B3, 0xFF808080, 0xFF4D4D4D, 0xFF262626};
        System.arraycopy(CrosshairShape.COLORS, 0, p, 0, CrosshairShape.COLORS.length);
        System.arraycopy(grays, 0, p, CrosshairShape.COLORS.length, grays.length);
        float[][] shades = {{0.4f, 1f}, {0.85f, 1f}, {0.9f, 0.7f}, {0.9f, 0.4f}};
        for (int row = 0; row < shades.length; row++) {
            for (int i = 0; i < COLUMNS; i++) {
                p[(row + 1) * COLUMNS + i] = Color.HSBtoRGB(i / (float) COLUMNS, shades[row][0], shades[row][1]);
            }
        }
        return p;
    }

    @Override
    protected void init() {
        x = (width - W) / 2;
        y = Math.max(0, (height - H) / 2);
        hex = new EditBox(font, x + SIDE + 5, y + 32, 64, 10, Component.literal("Color as text"));
        hex.setBordered(false);
        hex.setMaxLength(13);
        Theme t = Theme.now();
        hex.setTextColor(t.text() | 0xFF000000);
        hex.setTextShadow(!t.glass() && !t.light());
        hex.setResponder(this::typed);
        addRenderableOnly((g, mx, my, pt) -> draw(g, mx, my));
        addRenderableWidget(hex);
        writeHex();
    }

    // ------------------------------------------------------------------ the color

    private boolean rainbow() {
        return value == Colors.RAINBOW;
    }

    /** Moves the marks; the setting stays. */
    private void show(int argb) {
        rgb = argb & 0xFFFFFF;
        float[] f = Color.RGBtoHSB(rgb >> 16, rgb >> 8 & 255, rgb & 255, null);
        if (f[1] > 0 && f[2] > 0) {
            hue = f[0];
        }
        if (f[2] > 0) {
            saturation = f[1];
        }
        brightness = f[2];
    }

    /** The settings change at once, so that what is behind the menu shows it. */
    private void choose(int stored) {
        value = stored;
        set.accept(stored);
    }

    private void pick(int argb) {
        show(argb);
        choose(Colors.of(rgb));
        writeHex();
    }

    private void writeHex() {
        if (hex != null) {
            writingHex = true;
            hex.setValue(Colors.hex(rgb));
            writingHex = false;
        }
    }

    private void typed(String s) {
        int c = writingHex ? Colors.NONE : Colors.parse(s);
        if (c != Colors.NONE) {
            show(c);
            choose(Colors.of(rgb));
        }
    }

    private void reset(int stored) {
        show(Colors.argb(stored));
        choose(stored);
        writeHex();
    }

    private void toggleRainbow() {
        choose(rainbow() ? Colors.of(rgb) : Colors.RAINBOW);
    }

    private void press(int button) {
        if (button == 0) {
            reset(normal);
            return;
        }
        if (button == 1) {
            Config.get().rainbowSeconds = oldSeconds;
            if (value != old) {
                choose(old);
            }
        }
        onClose();
    }

    private static List<Integer> saved() {
        return Config.get().savedColors;
    }

    // ------------------------------------------------------------------ places

    private int tileX(int i) {
        return x + PAD + i % COLUMNS * PITCH_X + 1;
    }

    private int tileY(int i) {
        return y + 120 + i / COLUMNS * PITCH_Y;
    }

    private int savedY() {
        return y + 190;
    }

    private int sliderY(int i) {
        return y + 48 + i * 15;
    }

    private int barX() {
        return x + SIDE + 12;
    }

    private int rainbowY() {
        return y + 95;
    }

    private int buttonX(int i) {
        return i == 0 ? x + PAD : x + W - PAD - (3 - i) * BUTTON_W - (2 - i) * 6;
    }

    private int buttonY() {
        return y + H - 24;
    }

    /** The tile of the palette under the mouse, or -1. */
    private int paletteAt(double mx, double my) {
        for (int i = 0; i < PALETTE.length; i++) {
            if (in(mx, my, tileX(i) - 1, tileY(i) - 1, PITCH_X, PITCH_Y)) {
                return i;
            }
        }
        return -1;
    }

    /** 0 = add this one, then the saved ones; or -1. */
    private int savedAt(double mx, double my) {
        for (int i = 0; i <= Math.min(saved().size(), MOST_SAVED); i++) {
            if (in(mx, my, tileX(i) - 1, savedY() - 1, PITCH_X, PITCH_Y)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** For the test: the middle of a slider at 0 to 1 (0 to 2 = red, green, blue, 3 = speed). */
    public int[] sliderAt(int i, double at) {
        return new int[]{barX() + (int) Math.round(at * (BAR_W - 1)), i == 3 ? rainbowY() + 6 : sliderY(i) + 6};
    }

    /** For the test: a tile of the palette, a button (100 and up), a saved color (200 and up) or the rainbow switch (300). */
    public int[] spotAt(int i) {
        return i >= 300 ? new int[]{x + SIDE + 5, rainbowY() + 6} : i >= 200 ? new int[]{tileX(i - 200) + 9, savedY() + 5}
                : i >= 100 ? new int[]{buttonX(i - 100) + 20, buttonY() + 8} : new int[]{tileX(i) + 9, tileY(i) + 5};
    }

    /** For the test: a point of the field with all shades. */
    public int[] fieldAt(double saturation, double brightness) {
        return new int[]{x + PAD + (int) Math.round(saturation * (FIELD_W - 1)), y + 28 + (int) Math.round((1 - brightness) * (FIELD_H - 1))};
    }

    // ------------------------------------------------------------------ mouse and keys

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        double mx = e.x();
        double my = e.y();
        if (super.mouseClicked(e, twice)) {
            return true; // the text field
        }
        setFocused(null);
        int own = savedAt(mx, my);
        if (e.button() == 1 && own > 0) {
            saved().remove(own - 1);
            return true;
        }
        if (e.button() != 0) {
            return false;
        }
        held = Held.NOTHING;
        if (in(mx, my, x + PAD, y + 28, FIELD_W + 3, FIELD_H)) {
            held = Held.FIELD;
        } else if (in(mx, my, x + PAD + FIELD_W + 3, y + 28, HUE_W + 6, FIELD_H)) {
            held = Held.HUE;
        } else if (in(mx, my, barX() - 4, rainbowY(), BAR_W + 8, 14) && rainbow()) {
            held = Held.SPEED;
        }
        for (int i = 0; i < 3; i++) {
            if (in(mx, my, barX() - 4, sliderY(i), BAR_W + 8, 14)) {
                held = Held.values()[Held.RED.ordinal() + i];
            }
        }
        if (held != Held.NOTHING) {
            slide(mx, my);
            return true;
        }
        if (canChange && in(mx, my, x + SIDE, rainbowY(), W - PAD - SIDE, 14)) {
            toggleRainbow();
            return true;
        }
        if (overOld(mx, my)) {
            reset(old);
            return true;
        }
        int tile = paletteAt(mx, my);
        if (tile >= 0) {
            pick(PALETTE[tile]);
            return true;
        }
        if (own == 0) {
            add();
            return true;
        }
        if (own > 0) {
            pick(saved().get(own - 1));
            return true;
        }
        for (int i = 0; i < BUTTONS.length; i++) {
            if (in(mx, my, buttonX(i), buttonY(), BUTTON_W, BUTTON_H)) {
                press(i);
                return true;
            }
        }
        return false;
    }

    /** The newest is the first; the oldest makes room. */
    private void add() {
        Integer c = rgb | 0xFF000000;
        saved().remove(c);
        saved().addFirst(c);
        while (saved().size() > MOST_SAVED) {
            saved().removeLast();
        }
    }

    private boolean overOld(double mx, double my) {
        return in(mx, my, x + SIDE + 74, y + 28, (W - PAD - SIDE - 74) / 2, 16);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (held == Held.NOTHING) {
            return super.mouseDragged(e, dx, dy);
        }
        slide(e.x(), e.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        held = Held.NOTHING;
        return super.mouseReleased(e);
    }

    private static float part(double at, int size) {
        return (float) Math.max(0, Math.min(1, at / (size - 1)));
    }

    private void slide(double mx, double my) {
        float down = part(my - y - 28, FIELD_H);
        float along = part(mx - barX(), BAR_W);
        switch (held) {
            case FIELD, HUE -> {
                if (held == Held.HUE) {
                    hue = Math.min(0.9999f, down);
                } else {
                    saturation = part(mx - x - PAD, FIELD_W);
                    brightness = 1f - down;
                }
                rgb = Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
                choose(Colors.of(rgb));
                writeHex();
            }
            case SPEED -> Config.get().rainbowSeconds = MAX_SECONDS - Math.round(along * (MAX_SECONDS - 1)); // to the right = faster
            default -> channel(held.ordinal() - Held.RED.ordinal(), Math.round(along * 255));
        }
    }

    /** @param i 0 = red, 1 = green, 2 = blue */
    private void channel(int i, int v) {
        int shift = 16 - 8 * i;
        pick(rgb & ~(255 << shift) | Math.max(0, Math.min(255, v)) << shift);
    }

    /** One step at a time with the wheel. */
    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        for (int i = 0; i < 3; i++) {
            if (sy != 0 && in(mx, my, x + SIDE, sliderY(i), W - PAD - SIDE, 14)) {
                channel(i, (rgb >> 16 - 8 * i & 255) + (sy > 0 ? 1 : -1));
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == GLFW.GLFW_KEY_ENTER || e.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (hex.isFocused()) {
                setFocused(null);
                writeHex();
            } else {
                onClose();
            }
            return true;
        }
        return super.keyPressed(e);
    }

    // ------------------------------------------------------------------ the picture

    private void draw(GuiGraphics g, int mx, int my) {
        Theme t = Theme.now();
        if (t.glass()) {
            Glass.draw(g, x, y, W, H, 14, t.glassLook().panel(), 1f);
        } else {
            Draw.roundRect(g, x, y, W, H, 14, t.panelBg() | 0xE0000000);
            Draw.roundOutline(g, x, y, W, H, 14, t.panelBorder());
        }
        Component title = Component.literal(SmallCaps.display(heading)).withStyle(ChatFormatting.BOLD);
        Draw.string(g, font, title, x + PAD, y + 11, t.text());
        String tip = Draw.fit(font, SmallCaps.display(tip(mx, my)), W - 2 * PAD - Draw.width(font, title) - 10);
        Draw.string(g, font, tip, x + W - PAD - Draw.width(font, tip), y + 11, t.muted());

        drawField(g);
        drawSide(g, t);
        drawTiles(g, t, mx, my);
        for (int i = 0; i < BUTTONS.length; i++) {
            Draw.roundRect(g, buttonX(i), buttonY(), BUTTON_W, BUTTON_H, BUTTON_H / 2, i == 2 ? t.accent() : t.pill());
            if (in(mx, my, buttonX(i), buttonY(), BUTTON_W, BUTTON_H)) {
                Draw.roundRect(g, buttonX(i), buttonY(), BUTTON_W, BUTTON_H, BUTTON_H / 2, t.veil(0x20));
                g.requestCursor(CursorTypes.POINTING_HAND);
            }
            String s = SmallCaps.display(BUTTONS[i]);
            Draw.string(g, font, s, buttonX(i) + (BUTTON_W - Draw.width(font, s)) / 2, buttonY() + 4, i == 2 ? t.accentText() : t.text());
        }
    }

    private String tip(int mx, int my) {
        int tile = paletteAt(mx, my);
        if (tile >= 0) {
            return Colors.name(Colors.of(PALETTE[tile]));
        }
        int own = savedAt(mx, my);
        if (own >= 0) {
            return own == 0 ? "Keep this color" : "Right click: remove";
        }
        if (overOld(mx, my)) {
            return "Before";
        }
        return in(mx, my, x + SIDE, y + 28, 70, 16) ? "#RRGGBB or 255, 0, 128" : Colors.name(value);
    }

    private void drawField(GuiGraphics g) {
        int left = x + PAD;
        int top = y + 28;
        for (int i = 0; i < FIELD_W; i++) { // straight down to black, so the graphics card can do the steps
            g.fillGradient(left + i, top, left + i + 1, top + FIELD_H, Color.HSBtoRGB(hue, i / (FIELD_W - 1f), 1f), 0xFF000000);
        }
        int hueX = left + FIELD_W + 6;
        for (int k = 0; k < FIELD_H; k++) {
            BATCH.fill(hueX, top + k, hueX + HUE_W, top + k + 1, Color.HSBtoRGB(k / (FIELD_H - 1f), 1f, 1f));
        }
        if (!rainbow()) {
            CrosshairScreen.ring(BATCH, left + Math.round(saturation * (FIELD_W - 1)) - 2, top + Math.round((1f - brightness) * (FIELD_H - 1)) - 2, 5, 5);
            CrosshairScreen.ring(BATCH, hueX - 1, top + Math.round(hue * (FIELD_H - 1)) - 1, HUE_W + 2, 3);
        }
        BATCH.flush(g);
    }

    private void drawSide(GuiGraphics g, Theme t) {
        int left = x + SIDE;
        Draw.roundRect(g, left, y + 28, 70, 16, 5, t.field());
        int px = left + 74;
        int half = (W - PAD - SIDE - 74) / 2;
        Draw.roundRect(g, px, y + 28, half * 2, 16, 5, Colors.argb(value));
        Draw.fill(g, px + half - 1, y + 28, px + half, y + 44, t.divider());
        g.enableScissor(px, y + 28, px + half - 1, y + 44);
        Draw.roundRect(g, px, y + 28, half * 2, 16, 5, Colors.argb(old));
        g.disableScissor();

        int[] full = {0xFFFF4D4D, 0xFF4ADE80, 0xFF3B82F6};
        for (int i = 0; i < 3; i++) {
            int v = rgb >> 16 - 8 * i & 255;
            slider(g, t, sliderY(i), "RGB".substring(i, i + 1), v / 255f, full[i], Integer.toString(v), !rainbow());
        }
        if (!canChange) {
            return;
        }
        int ry = rainbowY();
        if (rainbow()) {
            slider(g, t, ry, "", (MAX_SECONDS - Config.get().rainbowSeconds) / (MAX_SECONDS - 1f), Colors.argb(value), Config.get().rainbowSeconds + "s", true);
        } else {
            Draw.string(g, font, SmallCaps.display("Rainbow (changes by itself)"), barX() + 2, ry + 3, t.text());
        }
        Draw.roundRect(g, left, ry + 2, 9, 9, 3, rainbow() ? t.accent() : t.field());
        Draw.roundOutline(g, left, ry + 2, 9, 9, 3, rainbow() ? t.accent() : t.muted());
    }

    private void slider(GuiGraphics g, Theme t, int sy, String name, float at, int color, String number, boolean on) {
        int left = barX();
        Draw.string(g, font, name, x + SIDE, sy + 3, on ? t.text() : t.muted());
        Draw.roundRect(g, left, sy + 5, BAR_W, 4, 2, t.toggleOff());
        int to = Math.round(at * (BAR_W - 1));
        if (on && to > 2) {
            Draw.roundRect(g, left, sy + 5, to, 4, 2, color);
        }
        Draw.roundRect(g, left + to - 3, sy + 3, 8, 8, 4, 0xFF000000 | (on ? 0xFFFFFF : 0x9A9A9A));
        Draw.string(g, font, number, x + W - PAD - Draw.width(font, number), sy + 3, on ? t.text() : t.muted());
    }

    private void drawTiles(GuiGraphics g, Theme t, int mx, int my) {
        int over = paletteAt(mx, my);
        int chosen = rainbow() ? 0 : rgb | 0xFF000000;
        for (int i = 0; i < PALETTE.length; i++) {
            tile(tileX(i), tileY(i), PALETTE[i], chosen == PALETTE[i], i == over, t);
        }
        int own = savedAt(mx, my);
        for (int i = 0; i < saved().size(); i++) {
            int c = saved().get(i);
            tile(tileX(i + 1), savedY(), c, chosen == c, own == i + 1, t);
        }
        BATCH.flush(g);
        Draw.roundRect(g, tileX(0), savedY(), TILE_W, TILE_H, 3, own == 0 ? t.accent() : t.pill());
        g.pose().pushMatrix();
        g.pose().translate(tileX(0) + 5.5f, savedY() + 2);
        g.pose().scale(7 / 11f, 7 / 11f);
        Draw.icon(g, 0, 0, own == 0 ? t.accentText() : t.text(), Draw.PLUS);
        g.pose().popMatrix();
        if (saved().isEmpty()) {
            Draw.string(g, font, SmallCaps.display("Your own colors"), tileX(1) + 2, savedY() + 2, t.muted());
        }
        if (over >= 0 || own >= 0) {
            g.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    private static void tile(int x, int y, int c, boolean chosen, boolean over, Theme t) {
        if (chosen || over) {
            int ring = chosen ? t.accent() | 0xFF000000 : t.text() | 0xFF000000;
            BATCH.fill(x - 1, y, x + TILE_W + 1, y + TILE_H, ring);
            BATCH.fill(x, y - 1, x + TILE_W, y + TILE_H + 1, ring);
        }
        BATCH.fill(x + 1, y, x + TILE_W - 1, y + TILE_H, c);
        BATCH.fill(x, y + 1, x + TILE_W, y + TILE_H - 1, c);
    }

    // ------------------------------------------------------------------ leaving

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package com.resurgence.client.ui;

import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.glass.Glass;
import com.resurgence.client.hud.CrosshairArt;
import com.resurgence.client.hud.CrosshairCanvas;
import com.resurgence.client.hud.CrosshairHud;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Draws a crosshair pixel by pixel: 32 x 32, with undo, mirrors, saved drawings and codes to share. */
public final class CrosshairScreen extends Screen {
    private static final int N = CrosshairArt.SIZE;
    private static final int PAD = 12;
    private static final int HEAD = 22;
    private static final int SIDE = 194;
    private static final int LEAST = HEAD + 150 + PAD;
    private static final int MOST = 300;

    private static final int PICK_H = 56;
    private static final int SV_W = 96;
    private static final int BAR_W = 10;
    private static final int TILE = 26;
    private static final int BUTTON_H = 16;

    private enum Tool { PENCIL, ERASER, FILL, PICKER }

    /** Something to click on the right, found again for every click. */
    private record Spot(int x, int y, int w, int h, String name, Runnable run) {
        boolean has(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    private final Screen parent;
    private final CrosshairCanvas canvas;

    private Tool tool = Tool.PENCIL;
    private float hue, saturation, brightness = 1f;
    private int opacity = 255;
    private EditBox hex;
    private boolean writingHex;

    private static final String[] BUTTONS = {"Copy", "Paste", "Clear", "Use it"};

    /** What the mouse holds since it was pressed: 1 = the board, 2 = saturation, 3 = hue, 4 = opacity. */
    private int held;
    private boolean erasing;
    private int scroll;
    private int armed = -1;
    private String status = "";
    private long statusUntil;

    private int x, y, w, h;
    private int boardX, boardY;
    /** One pixel of the drawing in real pixels, and the whole board in GUI pixels. */
    private int cell;
    private int board;
    private int sideX, sideY, presetsY, presetsH, buttonsY;
    private final List<Spot> spots = new ArrayList<>();
    private static final QuadBatch BATCH = new QuadBatch();

    public CrosshairScreen(Screen parent) {
        super(Component.literal("Crosshair editor"));
        this.parent = parent;
        this.canvas = new CrosshairCanvas(CrosshairArt.decode(Config.get().crosshairDrawing));
    }

    @Override
    protected void init() {
        float s = Draw.guiScale();
        int room = Math.min(MOST, Math.min(height - 12 - HEAD - PAD, width - 12 - 3 * PAD - SIDE));
        cell = Math.max(1, (int) (room * s / N));
        board = (int) Math.ceil(cell * N / s);
        h = Math.min(height - 4, Math.max(LEAST, HEAD + board + PAD));
        w = board + 3 * PAD + SIDE;
        x = (width - w) / 2;
        y = (height - h) / 2;
        boardX = x + PAD;
        boardY = y + HEAD;
        sideX = boardX + board + PAD;
        sideY = boardY;
        buttonsY = y + h - PAD - BUTTON_H;
        presetsY = sideY + 24 + PICK_H + 6 + 16 + 6;
        presetsH = Math.max(TILE, buttonsY - 6 - presetsY);

        hex = new EditBox(font, sideX + 5, sideY + 24 + PICK_H + 10, 56, 10, Component.literal("Color as text"));
        hex.setBordered(false);
        hex.setMaxLength(9);
        Theme t = Theme.byId(Config.get().theme);
        hex.setTextColor(t.text() | 0xFF000000);
        hex.setTextShadow(!t.glass() && !t.light());
        hex.setResponder(this::typed);
        addRenderableOnly((g, mx, my, pt) -> draw(g, mx, my));
        addRenderableWidget(hex);
        showHex();
        place();
    }

    // ------------------------------------------------------------------ color

    private int color() {
        return opacity << 24 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
    }

    private void setColor(int argb) {
        float[] f = Color.RGBtoHSB(argb >> 16 & 255, argb >> 8 & 255, argb & 255, null);
        if (f[1] > 0 && f[2] > 0) {
            hue = f[0]; // a gray has none: the slider stays where it is
        }
        saturation = f[1];
        brightness = f[2];
        opacity = Math.max(1, argb >>> 24);
        showHex();
    }

    private void showHex() {
        if (hex == null) {
            return;
        }
        writingHex = true;
        int c = color();
        hex.setValue(opacity == 255 ? String.format(Locale.ROOT, "#%06X", c & 0xFFFFFF) : String.format(Locale.ROOT, "#%08X", c));
        writingHex = false;
    }

    /** #RRGGBB or #AARRGGBB, with or without the #. */
    private void typed(String s) {
        if (writingHex) {
            return;
        }
        String d = s.startsWith("#") ? s.substring(1) : s;
        if (!d.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) {
            return;
        }
        int c = (int) Long.parseLong(d, 16);
        float[] f = Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        hue = f[0];
        saturation = f[1];
        brightness = f[2];
        opacity = d.length() == 8 ? Math.max(1, c >>> 24) : 255;
    }

    // ------------------------------------------------------------------ what can be clicked

    private void place() {
        spots.clear();
        int tx = sideX;
        spots.add(new Spot(tx, sideY, 20, 18, "Pencil (B)", () -> tool = Tool.PENCIL));
        spots.add(new Spot(tx + 22, sideY, 20, 18, "Eraser (E), or the right mouse button", () -> tool = Tool.ERASER));
        spots.add(new Spot(tx + 44, sideY, 20, 18, "Fill (F)", () -> tool = Tool.FILL));
        spots.add(new Spot(tx + 66, sideY, 20, 18, "Pick a color (I)", () -> tool = Tool.PICKER));
        spots.add(new Spot(tx + 94, sideY, 20, 18, "Mirror left and right (H)", () -> canvas.mirrorX = !canvas.mirrorX));
        spots.add(new Spot(tx + 116, sideY, 20, 18, "Mirror up and down (V)", () -> canvas.mirrorY = !canvas.mirrorY));
        spots.add(new Spot(tx + 144, sideY, 20, 18, "Undo (Ctrl Z)", canvas::undo));
        spots.add(new Spot(tx + 166, sideY, 20, 18, "Redo (Ctrl Y)", canvas::redo));

        for (int i = 0; i < CrosshairShape.COLORS.length; i++) {
            int c = CrosshairShape.COLORS[i];
            spots.add(new Spot(swatchX(i), sideY + 24 + PICK_H + 8, 12, 12, CrosshairShape.COLOR_NAMES[i], () -> setColor(c)));
        }
        spots.add(new Spot(swatchX(CrosshairShape.COLORS.length), sideY + 24 + PICK_H + 8, 12, 12, "Palette, RGB and your own colors", this::moreColors));
        String[] tips = {"Copy the code of the drawing", "Draw what the copied code says", "Empty the board", "Save, and use it as the crosshair"};
        Runnable[] runs = {this::copy, this::paste, canvas::clear, this::use};
        for (int i = 0; i < BUTTONS.length; i++) {
            spots.add(new Spot(sideX + i * 49, buttonsY, 46, BUTTON_H, tips[i], runs[i]));
        }
    }

    /** The big color picker; how transparent it is stays as it was. */
    private void moreColors() {
        int alpha = opacity;
        minecraft.setScreen(new ColorScreen(this, "Color to draw with", () -> Colors.of(color()), v -> {
            setColor(Colors.argb(v));
            opacity = alpha;
        }, 0, false));
    }

    private int swatchX(int i) {
        return sideX + 66 + i * 13;
    }

    private void copy() {
        minecraft.keyboardHandler.setClipboard(CrosshairArt.encode(canvas.art()));
        say("Code copied");
    }

    private void paste() {
        int[] art = CrosshairArt.decode(minecraft.keyboardHandler.getClipboard());
        if (art == null) {
            say("There is no crosshair code in the clipboard");
        } else {
            canvas.set(art);
            say("Pasted");
        }
    }

    private void use() {
        Config.get().crosshairStyle = CrosshairShape.DRAWING;
        Config.get().crosshairEnabled = true;
        onClose();
    }

    private void say(String s) {
        status = s;
        statusUntil = System.currentTimeMillis() + 2500;
    }

    // ------------------------------------------------------------------ saved drawings

    private static List<CrosshairArt.Preset> own() {
        return Config.get().crosshairPresets;
    }

    private int perRow() {
        return (SIDE + 2) / (TILE + 2);
    }

    /** 0 saves the drawing, then come the saved ones, then the ready-made ones. */
    private int tiles() {
        return 1 + own().size() + CrosshairArt.READY_MADE.length;
    }

    private CrosshairArt.Preset preset(int tile) {
        int i = tile - 1;
        return i < own().size() ? own().get(i) : CrosshairArt.READY_MADE[i - own().size()];
    }

    private int tileX(int i) {
        return sideX + i % perRow() * (TILE + 2);
    }

    private int tileY(int i) {
        return presetsY + i / perRow() * (TILE + 2) - scroll;
    }

    private int longestScroll() {
        return Math.max(0, (tiles() + perRow() - 1) / perRow() * (TILE + 2) - 2 - presetsH);
    }

    private int tileAt(double mx, double my) {
        if (mx < sideX || my < presetsY || my >= presetsY + presetsH) {
            return -1;
        }
        for (int i = 0; i < tiles(); i++) {
            if (mx >= tileX(i) && mx < tileX(i) + TILE && my >= tileY(i) && my < tileY(i) + TILE) {
                return i;
            }
        }
        return -1;
    }

    private boolean onCross(int tile, double mx, double my) {
        return tile > 0 && tile <= own().size() && mx >= tileX(tile) + TILE - 10 && my < tileY(tile) + 10;
    }

    private void clickTile(int i, double mx, double my) {
        if (i == 0) {
            String code = CrosshairArt.encode(canvas.art());
            minecraft.setScreen(new TextScreen(this, "Save the crosshair", "A name for it", "My crosshair " + (own().size() + 1), 24, name -> {
                own().add(new CrosshairArt.Preset(name.isEmpty() ? "Crosshair" : name, code));
                say("Saved");
            }));
        } else if (onCross(i, mx, my)) {
            if (armed != i) {
                armed = i;
                return;
            }
            own().remove(i - 1);
            Config.save();
            scroll = Math.min(scroll, longestScroll());
        } else {
            int[] art = CrosshairArt.decode(preset(i).code());
            if (art == null) {
                say("This one cannot be read any more");
            } else {
                canvas.set(art);
            }
        }
        armed = -1;
    }

    private static final Map<String, int[]> THUMBS = new HashMap<>();

    private static int[] thumb(String code) {
        return THUMBS.computeIfAbsent(code, c -> {
            int[] art = CrosshairArt.decode(c);
            return art == null ? new int[0] : CrosshairArt.rects(art);
        });
    }

    // ------------------------------------------------------------------ mouse and keys

    private int boardPixel(double at, int start) {
        return (int) Math.floor((at * Draw.guiScale() - Math.round(start * Draw.guiScale())) / cell);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        double mx = e.x(), my = e.y();
        if (super.mouseClicked(e, twice)) {
            return true; // the text field
        }
        setFocused(null);
        int px = boardPixel(mx, boardX), py = boardPixel(my, boardY);
        if (CrosshairCanvas.inside(px, py)) {
            if (e.button() == 2 || e.button() == 0 && tool == Tool.PICKER) {
                int c = canvas.at(px, py);
                if (c != 0) {
                    setColor(c);
                    tool = tool == Tool.PICKER ? Tool.PENCIL : tool;
                }
            } else if (e.button() == 0 && tool == Tool.FILL) {
                canvas.fill(px, py, color());
            } else if (e.button() < 2) {
                erasing = e.button() == 1 || tool == Tool.ERASER;
                canvas.begin(px, py, erasing ? 0 : color());
                held = 1;
            }
            return true;
        }
        if (e.button() != 0) {
            return false;
        }
        int py0 = sideY + 24;
        if (my >= py0 && my < py0 + PICK_H && mx >= sideX && mx < sideX + SV_W + 2 * (BAR_W + 4)) {
            held = mx < sideX + SV_W + 2 ? 2 : mx < sideX + SV_W + BAR_W + 6 ? 3 : 4;
            slide(mx, my);
            return true;
        }
        for (Spot s : spots) {
            if (s.has(mx, my)) {
                s.run().run();
                return true;
            }
        }
        int tile = tileAt(mx, my);
        if (tile >= 0) {
            clickTile(tile, mx, my);
            return true;
        }
        armed = -1;
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (held == 1) {
            canvas.to(boardPixel(e.x(), boardX), boardPixel(e.y(), boardY), erasing ? 0 : color());
            return true;
        }
        if (held > 1) {
            slide(e.x(), e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        canvas.end();
        held = 0;
        return super.mouseReleased(e);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= sideX && my >= presetsY) {
            scroll = (int) Math.max(0, Math.min(longestScroll(), scroll - sy * (TILE + 2)));
            armed = -1;
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void slide(double mx, double my) {
        float down = (float) Math.max(0, Math.min(1, (my - sideY - 24) / (PICK_H - 1)));
        if (held == 2) {
            saturation = (float) Math.max(0, Math.min(1, (mx - sideX) / (SV_W - 1)));
            brightness = 1f - down;
        } else if (held == 3) {
            hue = Math.min(0.9999f, down);
        } else {
            opacity = Math.max(1, Math.round((1f - down) * 255));
        }
        showHex();
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (hex.isFocused()) {
            if (e.key() == GLFW.GLFW_KEY_ENTER || e.key() == GLFW.GLFW_KEY_KP_ENTER) {
                setFocused(null);
                showHex();
                return true;
            }
            return super.keyPressed(e);
        }
        if (e.hasControlDown()) {
            switch (e.key()) {
                case GLFW.GLFW_KEY_Z -> {
                    if (e.hasShiftDown()) {
                        canvas.redo();
                    } else {
                        canvas.undo();
                    }
                }
                case GLFW.GLFW_KEY_Y -> canvas.redo();
                case GLFW.GLFW_KEY_C -> copy();
                case GLFW.GLFW_KEY_V -> paste();
                default -> {
                    return super.keyPressed(e);
                }
            }
            return true;
        }
        switch (e.key()) {
            case GLFW.GLFW_KEY_B -> tool = Tool.PENCIL;
            case GLFW.GLFW_KEY_E -> tool = Tool.ERASER;
            case GLFW.GLFW_KEY_F -> tool = Tool.FILL;
            case GLFW.GLFW_KEY_I -> tool = Tool.PICKER;
            case GLFW.GLFW_KEY_H -> canvas.mirrorX = !canvas.mirrorX;
            case GLFW.GLFW_KEY_V -> canvas.mirrorY = !canvas.mirrorY;
            default -> {
                return super.keyPressed(e);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ the picture

    private void draw(GuiGraphics g, int mx, int my) {
        Theme t = Theme.byId(Config.get().theme);
        if (t.glass()) {
            Glass.draw(g, x, y, w, h, 14, t.glassLook().panel(), 1f);
        } else {
            Draw.roundRect(g, x, y, w, h, 14, t.panelBg() | 0xE0000000);
            Draw.roundOutline(g, x, y, w, h, 14, t.panelBorder());
        }
        Component title = Component.literal(SmallCaps.display("Crosshair editor")).withStyle(ChatFormatting.BOLD);
        Draw.string(g, font, title, boardX, y + 8, t.text());
        String tip = tip(mx, my);
        int tipX = boardX + Draw.width(font, title) + 10;
        String shown = Draw.fit(font, SmallCaps.display(tip), x + w - PAD - tipX);
        Draw.string(g, font, shown, x + w - PAD - Draw.width(font, shown), y + 8, t.muted());

        drawBoard(g, t, mx, my);
        drawTools(g, t, mx, my);
        drawPicker(g, t);
        drawPresets(g, t, mx, my);
        for (int i = 0; i < 4; i++) {
            Spot s = spots.get(spots.size() - 4 + i);
            Draw.roundRect(g, s.x(), s.y(), s.w(), s.h(), BUTTON_H / 2, i == 3 ? t.accent() : t.pill());
            if (s.has(mx, my)) {
                Draw.roundRect(g, s.x(), s.y(), s.w(), s.h(), BUTTON_H / 2, t.veil(0x20));
            }
            String label = SmallCaps.display(BUTTONS[i]);
            Draw.string(g, font, label, s.x() + (s.w() - Draw.width(font, label)) / 2, s.y() + 4, i == 3 ? t.accentText() : t.text());
        }
    }

    private String tip(int mx, int my) {
        if (System.currentTimeMillis() < statusUntil) {
            return status;
        }
        for (Spot s : spots) {
            if (s.has(mx, my)) {
                return s.name();
            }
        }
        int tile = tileAt(mx, my);
        if (tile >= 0) {
            return tile == 0 ? "Save this drawing" : onCross(tile, mx, my) ? armed == tile ? "Click again to delete it" : "Delete " + preset(tile).name() : preset(tile).name();
        }
        int px = boardPixel(mx, boardX), py = boardPixel(my, boardY);
        return CrosshairCanvas.inside(px, py) ? px + 1 + ", " + (py + 1) : "32 x 32";
    }

    private void drawBoard(GuiGraphics g, Theme t, int mx, int my) {
        float s = Draw.guiScale();
        int x0 = Math.round(boardX * s), y0 = Math.round(boardY * s), end = cell * N;
        g.pose().pushMatrix();
        g.pose().scale(1f / s, 1f / s);
        BATCH.fill(x0, y0, x0 + end, y0 + end, 0xFF24262C);
        for (int py = 0; py < N; py++) {
            for (int px = py & 1; px < N; px += 2) {
                BATCH.fill(x0 + px * cell, y0 + py * cell, x0 + (px + 1) * cell, y0 + (py + 1) * cell, 0xFF2D3037);
            }
        }
        for (int py = 0; py < N; py++) {
            for (int px = 0; px < N; ) {
                int c = canvas.at(px, py), from = px;
                while (px < N && canvas.at(px, py) == c) {
                    px++;
                }
                if (c != 0) {
                    BATCH.fill(x0 + from * cell, y0 + py * cell, x0 + px * cell, y0 + (py + 1) * cell, c);
                }
            }
        }
        if (cell > 3) {
            for (int i = 1; i < N; i++) {
                int line = i == N / 2 ? 0x90FFFFFF : i % 8 == 0 ? 0x40FFFFFF : 0x14FFFFFF; // the two bright ones cross in the middle of the screen
                BATCH.fill(x0 + i * cell, y0, x0 + i * cell + 1, y0 + end, line);
                BATCH.fill(x0, y0 + i * cell, x0 + end, y0 + i * cell + 1, line);
            }
        }
        int px = boardPixel(mx, boardX), py = boardPixel(my, boardY);
        if (CrosshairCanvas.inside(px, py)) {
            for (int m = 0; m < 4; m++) {
                if ((m & 1) != 0 && !canvas.mirrorX || (m & 2) != 0 && !canvas.mirrorY) {
                    continue;
                }
                int hx = x0 + ((m & 1) != 0 ? N - 1 - px : px) * cell, hy = y0 + ((m & 2) != 0 ? N - 1 - py : py) * cell;
                int c = m == 0 ? 0xFFFFFFFF : 0x90FFFFFF;
                BATCH.fill(hx, hy, hx + cell, hy + 1, c);
                BATCH.fill(hx, hy + cell - 1, hx + cell, hy + cell, c);
                BATCH.fill(hx, hy, hx + 1, hy + cell, c);
                BATCH.fill(hx + cell - 1, hy, hx + cell, hy + cell, c);
            }
        }
        BATCH.flush(g);
        g.pose().popMatrix();
    }

    private void drawTools(GuiGraphics g, Theme t, int mx, int my) {
        Draw.Icon[] icons = {Draw.PENCIL, Draw.ERASER, Draw.BUCKET, Draw.DROPPER, Draw.MIRROR_X, Draw.MIRROR_Y, Draw.UNDO, Draw.REDO};
        for (int i = 0; i < icons.length; i++) {
            Spot s = spots.get(i);
            boolean on = i < 4 ? tool.ordinal() == i : i == 4 ? canvas.mirrorX : i == 5 && canvas.mirrorY;
            boolean usable = i < 6 || (i == 6 ? canvas.canUndo() : canvas.canRedo());
            Draw.roundRect(g, s.x(), s.y(), s.w(), s.h(), 6, on ? t.accent() : t.pill());
            if (usable && s.has(mx, my)) {
                Draw.roundRect(g, s.x(), s.y(), s.w(), s.h(), 6, t.veil(0x20));
            }
            Draw.icon(g, s.x() + 4.5f, s.y() + 3.5f, on ? t.accentText() : usable ? t.text() : t.muted() & 0xFFFFFF | 0x40000000, icons[i]);
        }
    }

    private void drawPicker(GuiGraphics g, Theme t) {
        int top = sideY + 24;
        int hueX = sideX + SV_W + 4, alphaX = hueX + BAR_W + 4;
        for (int i = 0; i < SV_W; i++) {
            for (int k = 0; k < PICK_H; k += 2) {
                BATCH.fill(sideX + i, top + k, sideX + i + 1, top + k + 2, Color.HSBtoRGB(hue, i / (SV_W - 1f), 1f - k / (PICK_H - 2f)));
            }
        }
        int rgb = color() & 0xFFFFFF;
        for (int k = 0; k < PICK_H; k++) {
            BATCH.fill(hueX, top + k, hueX + BAR_W, top + k + 1, Color.HSBtoRGB(k / (PICK_H - 1f), 1f, 1f));
        }
        checker(alphaX, top, BAR_W, PICK_H);
        for (int k = 0; k < PICK_H; k++) {
            BATCH.fill(alphaX, top + k, alphaX + BAR_W, top + k + 1, Math.round((1f - k / (PICK_H - 1f)) * 255) << 24 | rgb);
        }
        int sx = sideX + Math.round(saturation * (SV_W - 1)), sy = top + Math.round((1f - brightness) * (PICK_H - 1));
        ring(BATCH, sx - 2, sy - 2, 5, 5);
        ring(BATCH, hueX - 1, top + Math.round(hue * (PICK_H - 1)) - 1, BAR_W + 2, 3);
        ring(BATCH, alphaX - 1, top + Math.round((1f - opacity / 255f) * (PICK_H - 1)) - 1, BAR_W + 2, 3);

        for (int i = 0; i < CrosshairShape.COLORS.length; i++) {
            BATCH.fill(swatchX(i), top + PICK_H + 8, swatchX(i) + 12, top + PICK_H + 20, 0x60FFFFFF);
            BATCH.fill(swatchX(i) + 1, top + PICK_H + 9, swatchX(i) + 11, top + PICK_H + 19, CrosshairShape.COLORS[i]);
        }
        BATCH.flush(g);
        int more = swatchX(CrosshairShape.COLORS.length);
        Draw.roundRect(g, more, top + PICK_H + 8, 12, 12, 3, t.pill());
        g.pose().pushMatrix();
        g.pose().translate(more + 2.5f, top + PICK_H + 10.5f);
        g.pose().scale(7 / 11f, 7 / 11f);
        Draw.icon(g, 0, 0, t.text(), Draw.PLUS);
        g.pose().popMatrix();
        Draw.roundRect(g, sideX, top + PICK_H + 6, 62, 16, 5, t.field());

        // At its real size, on something bright and something dark.
        int px = alphaX + BAR_W + 6, pw = sideX + SIDE - px;
        g.enableScissor(px, top, px + pw, top + PICK_H);
        g.fill(px, top, px + pw, top + PICK_H / 2, 0xFF9DB8DA);
        g.fill(px, top + PICK_H / 2, px + pw, top + PICK_H, 0xFF2B3A22);
        float s = Draw.guiScale();
        CrosshairHud.drawArt(g, CrosshairArt.rects(canvas.art()), Math.round((px + pw / 2f) * s), Math.round((top + PICK_H / 2f) * s), s,
                Config.get().crosshairPixel, Config.get().crosshairOpacity, 0);
        g.disableScissor();
    }

    static void ring(QuadBatch batch, int x, int y, int w, int h) {
        for (int k = 0; k < 2; k++) {
            int c = k == 0 ? 0xFF000000 : 0xFFFFFFFF;
            int o = 1 - k;
            batch.fill(x - o, y - o, x + w + o, y + 1 - o, c);
            batch.fill(x - o, y + h - 1 + o, x + w + o, y + h + o, c);
            batch.fill(x - o, y - o, x + 1 - o, y + h + o, c);
            batch.fill(x + w - 1 + o, y - o, x + w + o, y + h + o, c);
        }
    }

    private static void checker(int x, int y, int w, int h) {
        BATCH.fill(x, y, x + w, y + h, 0xFF8A8A8A);
        for (int j = 0; j < h; j += 5) {
            for (int i = j / 5 % 2 * 5; i < w; i += 10) {
                BATCH.fill(x + i, y + j, Math.min(x + w, x + i + 5), Math.min(y + h, y + j + 5), 0xFFC8C8C8);
            }
        }
    }

    private void drawPresets(GuiGraphics g, Theme t, int mx, int my) {
        float s = Draw.guiScale();
        int over = tileAt(mx, my);
        g.enableScissor(sideX, presetsY, sideX + SIDE, presetsY + presetsH);
        for (int i = 0; i < tiles(); i++) {
            int tx = tileX(i), ty = tileY(i);
            if (ty + TILE <= presetsY || ty >= presetsY + presetsH) {
                continue;
            }
            Draw.roundRect(g, tx, ty, TILE, TILE, 5, i == 0 ? t.pill() : 0xA0101216);
            if (i == over) {
                Draw.roundRect(g, tx, ty, TILE, TILE, 5, i == 0 ? t.veil(0x20) : 0x20FFFFFF);
            }
            if (i == 0) {
                Draw.icon(g, tx + (TILE - 11) / 2f, ty + (TILE - 11) / 2f, t.text(), Draw.PLUS);
                continue;
            }
            int pixel = Math.max(1, (int) ((TILE - 2) * s / N));
            CrosshairHud.drawArt(g, thumb(preset(i).code()), Math.round((tx + TILE / 2f) * s), Math.round((ty + TILE / 2f) * s), s, pixel, 100, 0);
            if (i == over && i <= own().size()) {
                Draw.roundRect(g, tx + TILE - 10, ty, 10, 10, 5, armed == i ? 0xFFE5484D : 0xC0000000);
                g.pose().pushMatrix();
                g.pose().translate(tx + TILE - 8, ty + 2);
                g.pose().scale(6 / 11f, 6 / 11f);
                Draw.icon(g, 0, 0, 0xFFFFFFFF, Draw.CROSS);
                g.pose().popMatrix();
            }
        }
        g.disableScissor();
    }

    // ------------------------------------------------------------------ leaving

    /** The drawing is kept however the screen is left, but only "Use it" makes it the crosshair. */
    @Override
    public void removed() {
        canvas.end();
        Config.get().crosshairDrawing = CrosshairArt.encode(canvas.art());
        Config.save();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package com.resurgence.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.resurgence.client.Config;
import com.resurgence.client.glass.Glass;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.ui.HudSnap.Box;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Moves the HUD modules, changes their shape with the corners, and lines them up: with magnets while
 * dragging, or with the buttons of the panel. Esc goes back to the menu.
 */
public class HudEditScreen extends Screen {
    private static final int HANDLE = 6;
    private static final int HANDLE_AREA = 10;
    private static final int BUTTON = 18;
    private static final int PANEL_PAD = 8;
    private static final int GROUP_GAP = 7;
    private static final int LINE = 11;
    private static final int LIMIT = 0xFFFFB020;
    private static final int UNDO_STEPS = 100;
    /** Key presses and wheel steps this close to each other are undone together. */
    private static final long ONE_STEP_MS = 700;

    private enum Drag { NONE, MOVE, RESIZE, SELECT, PANEL }

    /** One button of the panel. active = null: not a switch. */
    private record Button(Draw.Icon icon, String tip, BooleanSupplier usable, BooleanSupplier active, Runnable action) {}

    private final List<List<List<Button>>> rows = new ArrayList<>();

    private final Set<Hud.Module> selected = EnumSet.noneOf(Hud.Module.class);
    private Drag drag = Drag.NONE;
    private Hud.Module resizing;
    /** Where the mouse was pressed, and how everything was then. */
    private double pressX, pressY;
    private final Map<Hud.Module, Box> start = new EnumMap<>(Hud.Module.class);
    private int startScale;
    private int[] startShape;
    /** Which of the four corners the mouse has; the opposite one stays where it is. */
    private boolean rightCorner, topCorner;
    /** Which sides cannot follow the mouse: the shape would be too strange. */
    private boolean[] held = new boolean[2];
    private boolean keeping, freely;
    private double lastX, lastY;
    /** The next key pressed is the one that keeps the shape. */
    private boolean choosingKey;
    private int mouseX, mouseY;
    private List<HudSnap.Guide> guides = List.of();

    /** x, y (as stored), size, and width, height, percent of a shape of its own. */
    private final Deque<int[][]> undo = new ArrayDeque<>();
    private final Deque<int[][]> redo = new ArrayDeque<>();
    private int[][] before;
    private long lastSmallStep;

    /** The panel can be moved out of the way; it stays there until the game is closed. */
    private static int panelDx, panelDy;
    private static boolean panelHidden;
    private int grabDx, grabDy;

    public HudEditScreen() {
        super(Component.literal("Edit HUD"));
        Config c = Config.get();
        BooleanSupplier any = () -> !selected.isEmpty();
        rows.add(List.of(
                List.of(align(Draw.ALIGN_LEFT, "left", true, 0), align(Draw.ALIGN_CENTER, "center", true, 1), align(Draw.ALIGN_RIGHT, "right", true, 2)),
                List.of(align(Draw.ALIGN_TOP, "top", false, 0), align(Draw.ALIGN_MIDDLE, "middle", false, 1), align(Draw.ALIGN_BOTTOM, "bottom", false, 2)),
                List.of(new Button(Draw.SPREAD_X, "Same space between them, left to right", () -> selected.size() > 2, null, () -> spread(true)),
                        new Button(Draw.SPREAD_Y, "Same space between them, top to bottom", () -> selected.size() > 2, null, () -> spread(false)))));
        rows.add(List.of(
                List.of(new Button(Draw.SCREEN_X, "Center on the screen, left to right", any, null, () -> centerOnScreen(true)),
                        new Button(Draw.SCREEN_Y, "Center on the screen, top to bottom", any, null, () -> centerOnScreen(false)),
                        new Button(Draw.SCALE, "Normal shape and size", any, null, () -> step(() -> selected.forEach(this::normal)))),
                List.of(new Button(Draw.MAGNET, "Snap to the middle, edges and modules", null, () -> c.hudSnap, () -> c.hudSnap ^= true),
                        new Button(Draw.GRID, "Snap to a grid", null, () -> c.hudGrid, () -> c.hudGrid ^= true)),
                List.of(new Button(Draw.UNDO, "Undo (Ctrl+Z)", () -> !undo.isEmpty(), null, () -> restore(undo, redo)),
                        new Button(Draw.REDO, "Redo (Ctrl+Y)", () -> !redo.isEmpty(), null, () -> restore(redo, undo)),
                        new Button(Draw.ERASER, "Reset all positions and sizes", null, null, () -> step(() -> {
                            Config.resetPositions();
                            for (Hud.Module m : Hud.Module.values()) {
                                Hud.storeShape(m, null);
                                Hud.setScale(m, 100);
                            }
                        })))));
    }

    private Button align(Draw.Icon icon, String where, boolean across, int to) {
        return new Button(icon, "Align " + where, () -> !selected.isEmpty(), null, () -> step(() -> {
            List<Hud.Module> list = List.copyOf(selected);
            place(list, HudSnap.align(at(list, across), sizes(list, across), across ? this.width : this.height, to), across);
        }));
    }

    // ------------------------------------------------------------------ modules

    private static Box box(Hud.Module m) {
        int[] size = Hud.size(m);
        return new Box(Hud.getX(m), Hud.getY(m), size[0], size[1]);
    }

    /** Switched on, and with something to show (the Armor HUD is empty outside of a world). The selected ones are on top. */
    private List<Hud.Module> shown() {
        List<Hud.Module> list = new ArrayList<>();
        for (Hud.Module m : Hud.Module.values()) {
            if (Hud.isEnabled(m) && Hud.size(m)[0] > 0) {
                list.add(m);
            }
        }
        list.sort(Comparator.comparing(selected::contains));
        return list;
    }

    /** Never off the screen. */
    private void moveTo(Hud.Module m, int x, int y) {
        int[] size = Hud.size(m);
        Hud.setPos(m, Math.max(0, Math.min(x, this.width - size[0])), Math.max(0, Math.min(y, this.height - size[1])));
    }

    private Box around(Iterable<Hud.Module> modules) {
        Box all = null;
        for (Hud.Module m : modules) {
            all = all == null ? box(m) : all.with(box(m));
        }
        return all;
    }

    private static int[] at(List<Hud.Module> list, boolean across) {
        return list.stream().mapToInt(m -> across ? Hud.getX(m) : Hud.getY(m)).toArray();
    }

    private static int[] sizes(List<Hud.Module> list, boolean across) {
        return list.stream().mapToInt(m -> Hud.size(m)[across ? 0 : 1]).toArray();
    }

    private void place(List<Hud.Module> list, int[] to, boolean across) {
        for (int i = 0; i < to.length; i++) {
            Hud.Module m = list.get(i);
            moveTo(m, across ? to[i] : Hud.getX(m), across ? Hud.getY(m) : to[i]);
        }
    }

    private void spread(boolean across) {
        step(() -> {
            List<Hud.Module> list = List.copyOf(selected);
            place(list, HudSnap.spread(at(list, across), sizes(list, across)), across);
        });
    }

    /** The selection as one block: the modules stay where they are to each other. */
    private void centerOnScreen(boolean across) {
        step(() -> {
            Box b = around(selected);
            int by = across ? (this.width - b.w()) / 2 - b.x() : (this.height - b.h()) / 2 - b.y();
            for (Hud.Module m : selected) {
                moveTo(m, Hud.getX(m) + (across ? by : 0), Hud.getY(m) + (across ? 0 : by));
            }
        });
    }

    /** Another size without the mouse: a module at an edge or in the middle stays there. */
    private void scaleTo(Hud.Module m, int percent) {
        Box old = box(m);
        Hud.setScale(m, Math.min(percent, biggest(m)));
        keepPlace(m, old);
    }

    private void normal(Hud.Module m) {
        Box old = box(m);
        Hud.storeShape(m, null);
        Hud.setScale(m, 100);
        keepPlace(m, old);
    }

    private void keepPlace(Hud.Module m, Box old) {
        int[] size = Hud.size(m);
        moveTo(m, moved(old.x(), old.w(), size[0], this.width), moved(old.y(), old.h(), size[1], this.height));
    }

    private static int moved(int at, int size, int newSize, int screen) {
        return size >= screen ? 0 : Math.round(at * (screen - newSize) / (float) (screen - size));
    }

    /** The biggest size that fits the screen. */
    private int biggest(Hud.Module m) {
        int[] size = Hud.size(m);
        double fits = Math.min(this.width / (double) size[0], this.height / (double) size[1]);
        return (int) Math.max(Hud.MIN_SCALE, Math.min(Hud.MAX_SCALE, Math.floor(Hud.scale(m) * fits)));
    }

    // ------------------------------------------------------------------ undo

    private static int[][] state() {
        Hud.Module[] all = Hud.Module.values();
        int[][] s = new int[all.length][];
        for (Hud.Module m : all) {
            int[] at = Hud.stored(m);
            int[] shape = Hud.storedShape(m);
            s[m.ordinal()] = shape == null ? new int[]{at[0], at[1], Hud.scale(m)} : new int[]{at[0], at[1], Hud.scale(m), shape[0], shape[1], shape[2]};
        }
        return s;
    }

    private void begin() {
        before = state();
    }

    /** @return whether something changed */
    private boolean end() {
        boolean changed = before != null && !java.util.Arrays.deepEquals(before, state());
        if (changed) {
            undo.push(before);
            redo.clear();
            if (undo.size() > UNDO_STEPS) {
                undo.removeLast();
            }
            Config.save();
        }
        before = null;
        return changed;
    }

    private boolean step(Runnable change) {
        begin();
        change.run();
        lastSmallStep = 0;
        return end();
    }

    /** Arrow keys and the wheel: many of them in a row are one step. */
    private void smallStep(Runnable change) {
        long now = System.currentTimeMillis();
        if (now - lastSmallStep < ONE_STEP_MS) {
            change.run();
            lastSmallStep = now;
        } else if (step(change)) {
            lastSmallStep = now;
        }
    }

    private void restore(Deque<int[][]> from, Deque<int[][]> to) {
        if (from.isEmpty()) {
            return;
        }
        to.push(state());
        int[][] s = from.pop();
        for (Hud.Module m : Hud.Module.values()) {
            int[] v = s[m.ordinal()];
            Hud.store(m, v[0], v[1]);
            Hud.storeShape(m, v.length > 3 ? new int[]{v[3], v[4], v[5]} : null);
            if (v.length == 3) {
                Hud.setScale(m, v[2]);
            }
        }
        lastSmallStep = 0;
        Config.save();
    }

    // ------------------------------------------------------------------ drawing

    /** No blur in a world: you see where the hotbar, the hearts and the chat are. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (Minecraft.getInstance().level == null) {
            super.renderBackground(g, mouseX, mouseY, partialTick);
        } else {
            g.fill(0, 0, this.width, this.height, 0x59000000);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (drag == Drag.RESIZE && (keeping != keepShape() || freely != minecraft.hasAltDown())) {
            resize(lastX, lastY); // the key works at once, not with the next move of the mouse
        }
        Theme t = Theme.now();
        int accent = t.accent();

        if (Config.get().hudGrid) {
            drawGrid(g);
        }
        List<Hud.Module> shown = shown();
        selected.retainAll(shown);
        boolean free = drag == Drag.NONE && !overPanel(mouseX, mouseY);
        Hud.Module corner = drag == Drag.RESIZE ? resizing : free ? pickHandle(mouseX, mouseY) : null;
        Hud.Module over = free && corner == null ? pick(mouseX, mouseY) : null;
        for (Hud.Module m : shown) {
            Box b = box(m);
            Hud.drawPreview(g, m, b.x(), b.y());
            boolean lit = selected.contains(m) || m == corner;
            boolean stopped = drag == Drag.RESIZE && m == resizing && (held[0] || held[1]);
            Draw.roundOutline(g, b.x() - 2, b.y() - 2, b.w() + 4, b.h() + 4, 4, stopped ? LIMIT : lit ? accent : m == over ? 0xFFFFFFFF : 0x60FFFFFF);
        }
        g.nextStratum(); // above the items
        for (HudSnap.Guide line : guides) {
            if (line.vertical()) {
                g.fill(line.at(), line.from(), line.at() + 1, line.to(), 0xFFFF4FA3);
            } else {
                g.fill(line.from(), line.at(), line.to(), line.at() + 1, 0xFFFF4FA3);
            }
        }
        for (Hud.Module m : shown) {
            if (m == over || m == corner || drag == Drag.NONE && selected.contains(m)) {
                Box b = box(m);
                for (int i = 0; i < 4; i++) {
                    boolean right = (i & 1) != 0;
                    boolean top = (i & 2) != 0;
                    drawHandle(g, b, right, top, m == corner && right == rightCorner && top == topCorner, selected.contains(m), accent);
                }
            }
        }

        if (drag == Drag.SELECT) {
            Box r = marquee();
            g.fill(r.x(), r.y(), r.right(), r.bottom(), accent & 0xFFFFFF | 0x30000000);
            Draw.roundOutline(g, r.x(), r.y(), Math.max(1, r.w()), Math.max(1, r.h()), 0, accent);
        } else if (drag == Drag.RESIZE) {
            label(g, resizing, sizeText(resizing) + (held[0] || held[1] ? "   Limit" : keeping ? "   Shape kept" : ""));
        } else if (drag == Drag.MOVE && !selected.isEmpty()) {
            Box b = around(selected);
            label(g, selected.iterator().next(), (selected.size() == 1 ? Hud.name(selected.iterator().next()) : selected.size() + " modules")
                    + "  X " + b.x() + "  Y " + b.y());
        } else if (over != null) {
            label(g, over, sizeText(over));
        }
        if (!panelHidden && (drag == Drag.NONE || drag == Drag.PANEL)) {
            drawPanel(g, t, shown.isEmpty());
        }
        if (corner != null || drag == Drag.MOVE || over != null) {
            g.requestCursor(CursorTypes.RESIZE_ALL);
        }
    }

    private void drawHandle(GuiGraphics g, Box b, boolean right, boolean top, boolean lit, boolean chosen, int accent) {
        int s = lit ? HANDLE + 2 : HANDLE;
        int x = handleX(b, right) - s / 2;
        int y = handleY(b, top) - s / 2;
        Draw.roundRect(g, x, y, s, s, 2, lit || chosen ? accent : 0xFFFFFFFF);
        Draw.roundOutline(g, x, y, s, s, 2, lit ? 0xFFFFFFFF : 0xB0000000);
    }

    /** What a tag says about the size. */
    private static String sizeText(Hud.Module m) {
        return Hud.name(m) + "  " + (Hud.storedShape(m) == null ? Hud.scale(m) + "%" : Hud.size(m)[0] + " \u00d7 " + Hud.size(m)[1]);
    }

    private void drawGrid(GuiGraphics g) {
        for (int x = this.width / 2 % HudSnap.GRID; x < this.width; x += HudSnap.GRID) {
            g.fill(x, 0, x + 1, this.height, x == this.width / 2 ? 0x50FFFFFF : 0x18FFFFFF);
        }
        for (int y = this.height / 2 % HudSnap.GRID; y < this.height; y += HudSnap.GRID) {
            g.fill(0, y, this.width, y + 1, y == this.height / 2 ? 0x50FFFFFF : 0x18FFFFFF);
        }
    }

    /** A small tag under the module, or above it at the bottom of the screen. */
    private void label(GuiGraphics g, Hud.Module m, String s) {
        Box b = selected.contains(m) && drag == Drag.MOVE ? around(selected) : box(m);
        int w = Draw.width(this.font, s) + 10;
        int x = Math.max(2, Math.min(b.x() + (b.w() - w) / 2, this.width - w - 2));
        int y = b.bottom() + 7;
        if (y + 14 > this.height) {
            y = Math.max(2, b.y() - 20);
        }
        Draw.roundRect(g, x, y, w, 14, 4, 0xE015171D);
        Draw.string(g, this.font, s, x + 5, y + 3, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ panel

    private static int rowWidth(List<List<Button>> row) {
        return row.stream().mapToInt(l -> l.size() * BUTTON).sum() + (row.size() - 1) * GROUP_GAP;
    }

    private String[] help(boolean empty) {
        if (empty) {
            return new String[]{"No modules enabled", "Turn one on in the menu"};
        }
        return selected.isEmpty()
                ? new String[]{"Drag to move, pull a corner to change the shape", "Hold " + keyName() + " to keep the shape"}
                : new String[]{selected.size() == 1 ? Hud.name(selected.iterator().next()) + " selected" : selected.size() + " modules selected",
                        "Shift: more   Alt: no snapping   Tab: hide"};
    }

    /** As wide as the longest help text, so it does not change its size. */
    private int panelW() {
        int w = Math.max(rowWidth(rows.get(0)), rowWidth(rows.get(1)));
        for (String s : new String[]{"Drag to move, pull a corner to change the shape", "Shift: more   Alt: no snapping   Tab: hide",
                "Same space between them, top to bottom"}) {
            w = Math.max(w, Draw.width(this.font, SmallCaps.display(s)));
        }
        return Math.min(w + PANEL_PAD * 2, this.width);
    }

    private static int panelH() {
        return PANEL_PAD * 2 + BUTTON * 2 + 4 + 18 + LINE * 2 + 2;
    }

    private static final String KEY_TEXT = "Key to keep the shape";

    private String keyName() {
        return InputConstants.Type.KEYSYM.getOrCreate(Config.get().hudKeepKey).getDisplayName().getString();
    }

    private String keyText() {
        return choosingKey ? "Press a key" : keyName();
    }

    /** The key in the panel: a click, then the new one. */
    private Box keyPill() {
        Box p = panel();
        int text = Draw.width(this.font, SmallCaps.display(KEY_TEXT)) + 6;
        int w = Draw.width(this.font, SmallCaps.display(keyText())) + 14;
        return new Box(p.x() + (p.w() - text - w) / 2 + text, p.y() + PANEL_PAD + BUTTON * 2 + 8, w, 14);
    }

    /** The middle of it, for the test. */
    public int[] keyAt() {
        Box b = keyPill();
        return new int[]{b.x() + b.w() / 2, b.y() + 7};
    }

    private boolean overKey(double mx, double my) {
        Box b = keyPill();
        return mx >= b.x() && mx < b.right() && my >= b.y() && my < b.bottom();
    }

    /** Held down now. For Shift, Ctrl and Alt the one on the other side does it too. */
    private boolean keepShape() {
        int key = Config.get().hudKeepKey;
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> minecraft.hasShiftDown();
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> minecraft.hasControlDown();
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> minecraft.hasAltDown();
            default -> InputConstants.isKeyDown(minecraft.getWindow(), key);
        };
    }

    private Box panel() {
        int w = panelW();
        int h = panelH();
        Box wanted = new Box(Math.max(0, Math.min((this.width - w) / 2 + panelDx, this.width - w)),
                Math.max(0, Math.min(this.height - h - 52 + panelDy, this.height - h)), w, h);
        if (drag != Drag.NONE && drag != Drag.PANEL && panelNow != null && panelNow.w() == w && panelNow.h() == h) {
            return panelNow; // it does not jump around while something is dragged
        }
        return panelNow = drag == Drag.PANEL ? wanted : aside(wanted);
    }

    private Box panelNow;

    /** Out of the way of the one module that is chosen: its corners have to be free. */
    private Box aside(Box p) {
        if (selected.size() != 1) {
            return p;
        }
        Box m = box(selected.iterator().next());
        if (!covers(p, m)) {
            return p;
        }
        int[][] places = {{p.x(), this.height - p.h()}, {p.x(), 0}, {m.right() + 6, p.y()}, {m.x() - 6 - p.w(), p.y()},
                {this.width - p.w(), this.height - p.h()}, {0, this.height - p.h()}, {this.width - p.w(), 0}, {0, 0}};
        for (int[] at : places) {
            Box b = new Box(at[0], at[1], p.w(), p.h());
            if (at[0] >= 0 && at[1] >= 0 && b.right() <= this.width && b.bottom() <= this.height && !covers(b, m)) {
                return b;
            }
        }
        return p;
    }

    private static boolean covers(Box a, Box b) {
        return a.x() < b.right() + 5 && b.x() - 5 < a.right() && a.y() < b.bottom() + 5 && b.y() - 5 < a.bottom();
    }

    private boolean overPanel(double mx, double my) {
        Box p = panel();
        return !panelHidden && mx >= p.x() && mx < p.right() && my >= p.y() && my < p.bottom();
    }

    private interface Visitor {
        boolean at(Button b, int x, int y);
    }

    /** Goes through the buttons until one answers true. */
    private void buttons(Visitor v) {
        Box p = panel();
        int y = p.y() + PANEL_PAD;
        for (List<List<Button>> row : rows) {
            int x = p.x() + (p.w() - rowWidth(row)) / 2;
            for (List<Button> group : row) {
                for (Button b : group) {
                    if (v.at(b, x, y)) {
                        return;
                    }
                    x += BUTTON;
                }
                x += GROUP_GAP;
            }
            y += BUTTON + 4;
        }
    }

    /** The middle of a button, for the test. */
    public int[] buttonAt(int row, int number) {
        int[] at = new int[3];
        buttons((b, x, y) -> {
            if (rows.get(row).stream().anyMatch(l -> l.contains(b)) && at[2]++ == number) {
                at[0] = x + BUTTON / 2;
                at[1] = y + BUTTON / 2;
                return true;
            }
            return false;
        });
        return at;
    }

    private void drawPanel(GuiGraphics g, Theme t, boolean empty) {
        Box p = panel();
        g.nextStratum();
        if (t.glass()) {
            Glass.draw(g, p.x(), p.y(), p.w(), p.h(), 9, t.glassLook().panel(), 1f);
        } else {
            Draw.roundRect(g, p.x(), p.y(), p.w(), p.h(), 9, t.panelBg() | 0xE0000000);
            Draw.roundOutline(g, p.x(), p.y(), p.w(), p.h(), 9, t.panelBorder());
        }
        String[] help = help(empty);
        buttons((b, x, y) -> {
            boolean usable = b.usable == null || b.usable.getAsBoolean();
            boolean on = b.active != null && b.active.getAsBoolean();
            boolean hover = Draw.in(mouseX, mouseY, x, y, BUTTON, BUTTON);
            if (on) {
                Draw.roundRect(g, x + 1, y + 1, BUTTON - 2, BUTTON - 2, 4, t.accent());
            }
            if (hover) {
                if (usable) {
                    Draw.roundRect(g, x + 1, y + 1, BUTTON - 2, BUTTON - 2, 4, t.veil(0x24));
                    g.requestCursor(CursorTypes.POINTING_HAND);
                }
                help[0] = b.tip;
                help[1] = b.active != null ? on ? "On" : "Off" : usable ? "" : b.icon == Draw.UNDO || b.icon == Draw.REDO ? "Nothing to do" :
                        b.icon == Draw.SPREAD_X || b.icon == Draw.SPREAD_Y ? "Select three modules or more" : "Select a module first";
            }
            int color = on ? t.accentText() : t.text();
            Draw.icon(g, x + 3.5f, y + 3.5f, usable ? color : color & 0xFFFFFF | 0x50000000, b.icon);
            return false;
        });
        Box key = keyPill();
        String name = SmallCaps.display(KEY_TEXT);
        Draw.string(g, this.font, name, key.x() - 6 - Draw.width(this.font, name), key.y() + 3, t.muted());
        Draw.roundRect(g, key.x(), key.y(), key.w(), key.h(), 5, choosingKey ? t.accent() : t.pill());
        if (overKey(mouseX, mouseY)) {
            Draw.roundRect(g, key.x(), key.y(), key.w(), key.h(), 5, t.veil(0x24));
            g.requestCursor(CursorTypes.POINTING_HAND);
            help[0] = "Held while you pull a corner,";
            help[1] = "only the size changes";
        }
        Draw.string(g, this.font, SmallCaps.display(keyText()), key.x() + 7, key.y() + 3, choosingKey ? t.accentText() : t.text());
        int y = p.bottom() - PANEL_PAD - LINE * 2 + 2;
        for (int i = 0; i < 2; i++) {
            String s = SmallCaps.display(help[i]);
            Draw.string(g, this.font, s, p.x() + (p.w() - Draw.width(this.font, s)) / 2, y + i * LINE, i == 0 ? t.text() : t.muted());
        }
    }

    // ------------------------------------------------------------------ mouse

    /** Top-most enabled module under the mouse (last in the list is drawn on top). */
    private Hud.Module pick(double mx, double my) {
        for (Hud.Module m : shown().reversed()) {
            Box b = box(m);
            if (mx >= b.x() - 2 && mx < b.right() + 2 && my >= b.y() - 2 && my < b.bottom() + 2) {
                return m;
            }
        }
        return null;
    }

    /** The corners; moved in a little where the box touches the edge of the screen. */
    private int handleX(Box b, boolean right) {
        return right ? Math.min(this.width - HANDLE / 2 - 1, b.right() + 1) : Math.max(HANDLE / 2 + 1, b.x() - 1);
    }

    private int handleY(Box b, boolean top) {
        return top ? Math.max(HANDLE / 2 + 1, b.y() - 1) : Math.min(this.height - HANDLE / 2 - 1, b.bottom() + 1);
    }

    /** The closest corner: those of two modules can be next to each other. */
    private Hud.Module pickHandle(double mx, double my) {
        Hud.Module best = null;
        double closest = Double.MAX_VALUE;
        for (Hud.Module m : shown().reversed()) { // of two at the same place the one on top
            Box b = box(m);
            for (int i = 0; i < 4; i++) {
                boolean right = (i & 1) != 0;
                boolean top = (i & 2) != 0;
                double dx = Math.abs(mx - handleX(b, right));
                double dy = Math.abs(my - handleY(b, top));
                if (dx <= HANDLE_AREA / 2f && dy <= HANDLE_AREA / 2f && dx + dy < closest) {
                    closest = dx + dy;
                    best = m;
                    rightCorner = right;
                    topCorner = top;
                }
            }
        }
        return best;
    }

    private Box marquee() {
        int x = (int) Math.min(pressX, mouseX);
        int y = (int) Math.min(pressY, mouseY);
        return new Box(x, y, (int) Math.max(pressX, mouseX) - x, (int) Math.max(pressY, mouseY) - y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0 || drag != Drag.NONE) {
            return super.mouseClicked(event, doubleClick);
        }
        double mx = event.x();
        double my = event.y();
        pressX = mx;
        pressY = my;
        mouseX = (int) mx;
        mouseY = (int) my;
        if (overPanel(mx, my) && overKey(mx, my)) {
            choosingKey ^= true;
            return true;
        }
        choosingKey = false;
        if (overPanel(mx, my)) {
            boolean[] hit = {false};
            buttons((b, x, y) -> {
                if (!Draw.in((int) mx, (int) my, x, y, BUTTON, BUTTON)) {
                    return false;
                }
                hit[0] = true;
                if (b.usable == null || b.usable.getAsBoolean()) {
                    b.action.run();
                }
                return true;
            });
            if (!hit[0]) {
                drag = Drag.PANEL;
                Box p = panel();
                grabDx = panelDx + p.x() - ((this.width - p.w()) / 2 + panelDx); // from where it is drawn
                grabDy = panelDy + p.y() - (this.height - p.h() - 52 + panelDy);
            }
            return true;
        }
        Hud.Module corner = pickHandle(mx, my);
        if (corner != null) {
            select(corner, false);
            boolean again = corner == resizing; // the game only looks at the time between two clicks
            resizing = corner;
            if (doubleClick && again) {
                step(() -> normal(corner));
                return true;
            }
            drag = Drag.RESIZE;
            held = new boolean[2];
            lastX = lastY = 0;
            keeping = keepShape();
            startScale = Hud.scale(corner);
            startShape = Hud.storedShape(corner);
            start.clear();
            start.put(corner, box(corner));
            begin();
            return true;
        }
        Hud.Module m = pick(mx, my);
        if (m == null) {
            if (!minecraft.hasShiftDown()) {
                selected.clear();
            }
            drag = Drag.SELECT;
            return true;
        }
        if (minecraft.hasShiftDown() && selected.remove(m)) {
            return true;
        }
        select(m, minecraft.hasShiftDown());
        drag = Drag.MOVE;
        start.clear();
        selected.forEach(s -> start.put(s, box(s)));
        begin();
        return true;
    }

    /** One of a selection keeps the others, so that they can be dragged together. */
    private void select(Hud.Module m, boolean more) {
        if (!more && !selected.contains(m)) {
            selected.clear();
        }
        selected.add(m);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() != 0 || drag == Drag.NONE) {
            return super.mouseDragged(event, dragX, dragY);
        }
        follow(event);
        return true;
    }

    private void follow(MouseButtonEvent event) {
        mouseX = (int) event.x();
        mouseY = (int) event.y();
        double dx = event.x() - pressX;
        double dy = event.y() - pressY;
        switch (drag) {
            case MOVE -> move((int) Math.round(dx), (int) Math.round(dy), !minecraft.hasAltDown());
            case RESIZE -> resize(dx, dy);
            case PANEL -> {
                panelDx = grabDx + (int) dx;
                panelDy = grabDy + (int) dy;
            }
            default -> { }
        }
    }

    private void move(int dx, int dy, boolean snap) {
        Box block = start.values().stream().reduce(Box::with).orElseThrow();
        // The block stays on the screen as a whole, so its modules keep their places to each other.
        Box moving = new Box(Math.max(0, Math.min(block.x() + dx, this.width - block.w())),
                Math.max(0, Math.min(block.y() + dy, this.height - block.h())), block.w(), block.h());
        HudSnap.Result to = new HudSnap.Result(moving.x(), moving.y(), List.of());
        Config c = Config.get();
        if (snap && (dx != 0 || dy != 0)) {
            to = HudSnap.snap(moving, others(), this.width, this.height, c.hudSnap, c.hudGrid);
        }
        guides = to.guides();
        for (Map.Entry<Hud.Module, Box> e : start.entrySet()) {
            moveTo(e.getKey(), e.getValue().x() + to.x() - block.x(), e.getValue().y() + to.y() - block.y());
        }
    }

    /** What the dragged modules can be lined up with. */
    private List<Box> others() {
        List<Box> others = new ArrayList<>();
        for (Hud.Module m : shown()) {
            if (!start.containsKey(m)) {
                others.add(box(m));
            }
        }
        others.add(new Box(this.width / 2 - 91, this.height - 22, 182, 22)); // the hotbar
        return others;
    }

    /** Width and height follow the mouse, each on its own; with the key held only the size changes. The opposite corner stays. */
    private void resize(double dx, double dy) {
        lastX = dx;
        lastY = dy;
        double out = rightCorner ? dx : -dx;
        double down = topCorner ? -dy : dy;
        keeping = keepShape();
        freely = minecraft.hasAltDown();
        held = new boolean[2];
        Box b = start.get(resizing);
        Hud.storeShape(resizing, startShape); // everything is measured from the start
        Hud.setScale(resizing, startScale);
        guides = List.of();
        if (keeping) {
            Hud.setScale(resizing, Math.min(HudSnap.resize(startScale, b.w(), b.h(), out, down), biggest(resizing)));
        } else if (out != 0 || down != 0) {
            Config c = Config.get();
            boolean free = freely;
            int side = (int) Math.round(rightCorner ? b.right() + out : b.x() - out);
            int end = (int) Math.round(topCorner ? b.y() - down : b.bottom() + down);
            HudSnap.Side x = new HudSnap.Side(side, -1, null);
            HudSnap.Side y = new HudSnap.Side(end, -1, null);
            if (!free) {
                List<Box> others = others();
                x = HudSnap.side(side, others, this.width, c.hudSnap, c.hudGrid);
                y = HudSnap.side(end, others.stream().map(Box::turned).toList(), this.height, c.hudSnap, c.hudGrid);
            }
            int w = rightCorner ? Math.min(x.pos(), this.width) - b.x() : b.right() - Math.max(0, x.pos());
            int h = topCorner ? b.bottom() - Math.max(0, y.pos()) : Math.min(y.pos(), this.height) - b.y();
            held = Hud.reshape(resizing, w, h, !free && c.hudSnap);
            guides = sideGuides(x, y, w, h, b);
        }
        int[] size = Hud.size(resizing);
        moveTo(resizing, rightCorner ? b.x() : b.right() - size[0], topCorner ? b.bottom() - size[1] : b.y());
    }

    /** Only for sides that really are on the line: a box has a smallest size. */
    private List<HudSnap.Guide> sideGuides(HudSnap.Side x, HudSnap.Side y, int w, int h, Box b) {
        List<HudSnap.Guide> list = new ArrayList<>(2);
        int[] size = Hud.size(resizing);
        int top = topCorner ? b.bottom() - size[1] : b.y();
        if (x.at() >= 0 && size[0] == w) {
            list.add(new HudSnap.Guide(true, x.at(), x.box() == null ? 0 : Math.min(top, x.box().y()),
                    x.box() == null ? this.height : Math.max(top + size[1], x.box().bottom())));
        }
        if (y.at() >= 0 && size[1] == h) {
            Box o = y.box() == null ? null : y.box().turned();
            int left = rightCorner ? b.x() : b.right() - size[0];
            list.add(new HudSnap.Guide(false, y.at(), o == null ? 0 : Math.min(left, o.x()), o == null ? this.width : Math.max(left + size[0], o.right())));
        }
        return list;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != 0 || drag == Drag.NONE) {
            return super.mouseReleased(event);
        }
        follow(event);
        if (drag == Drag.SELECT) {
            Box r = marquee();
            for (Hud.Module m : shown()) {
                Box b = box(m);
                if (r.w() + r.h() > 3 && r.x() < b.right() && b.x() < r.right() && r.y() < b.bottom() && b.y() < r.bottom()) {
                    selected.add(m);
                }
            }
        }
        stop();
        return true;
    }

    private void stop() {
        drag = Drag.NONE;
        guides = List.of();
        if (end()) {
            resizing = null; // after a change the next click is not the second one of a double click
        }
        lastSmallStep = 0;
    }

    /** The wheel over a module changes its size. */
    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        Hud.Module m = drag == Drag.NONE && !overPanel(mx, my) ? pick(mx, my) : null;
        if (m == null || scrollY == 0) {
            return super.mouseScrolled(mx, my, scrollX, scrollY);
        }
        smallStep(() -> scaleTo(m, Hud.scale(m) + (scrollY > 0 ? 5 : -5)));
        return true;
    }

    // ------------------------------------------------------------------ keys

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (choosingKey) {
            choosingKey = false;
            if (event.key() != GLFW.GLFW_KEY_ESCAPE && event.key() >= GLFW.GLFW_KEY_SPACE) {
                Config.get().hudKeepKey = event.key();
                Config.save();
            }
            return true;
        }
        if (event.key() == Config.get().hudKeepKey) {
            return true;
        }
        if (drag != Drag.NONE) {
            return true; // first let go of the mouse
        }
        int far = minecraft.hasShiftDown() ? 10 : 1;
        switch (event.key()) {
            case GLFW.GLFW_KEY_LEFT -> nudge(-far, 0);
            case GLFW.GLFW_KEY_RIGHT -> nudge(far, 0);
            case GLFW.GLFW_KEY_UP -> nudge(0, -far);
            case GLFW.GLFW_KEY_DOWN -> nudge(0, far);
            case GLFW.GLFW_KEY_TAB -> panelHidden = !panelHidden;
            case GLFW.GLFW_KEY_A -> {
                if (minecraft.hasControlDown()) {
                    selected.addAll(shown());
                }
            }
            case GLFW.GLFW_KEY_Z -> {
                if (minecraft.hasControlDown()) {
                    restore(minecraft.hasShiftDown() ? redo : undo, minecraft.hasShiftDown() ? undo : redo);
                }
            }
            case GLFW.GLFW_KEY_Y -> {
                if (minecraft.hasControlDown()) {
                    restore(redo, undo);
                }
            }
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    /** The whole selection, and only as far as all of it can go. */
    private void nudge(int dx, int dy) {
        if (selected.isEmpty()) {
            return;
        }
        smallStep(() -> {
            Box b = around(selected);
            int x = Math.max(-b.x(), Math.min(dx, this.width - b.right()));
            int y = Math.max(-b.y(), Math.min(dy, this.height - b.bottom()));
            for (Hud.Module m : List.copyOf(selected)) {
                moveTo(m, Hud.getX(m) + x, Hud.getY(m) + y);
            }
        });
    }

    // ------------------------------------------------------------------ screen behavior

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(new MenuScreen());
    }

    @Override
    public void removed() {
        end();
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

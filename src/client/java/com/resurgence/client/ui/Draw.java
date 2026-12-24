package com.resurgence.client.ui;

import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/*
 * Smooth rendering: every shape is drawn in PHYSICAL screen pixels with anti-aliased edges instead of
 * GUI-scale pixels, so nothing looks blocky at GUI scale 2, 3 or 4. The glass look (soft shadow, lit rim
 * that follows a top-left light, fresnel glow) is a Java-side take on the ReGlass shader:
 * https://github.com/RedxAx/ReGlass  -  MIT License, Copyright (c) 2025 ReStudio By RedxAx.
 * See THIRD_PARTY_NOTICES.txt.
 */

/** Shared drawing helpers (smooth rounded shapes, vector icons) with a global fade used by the open animation. */
public final class Draw {
    private Draw() {}

    /** 0..1 multiplier applied to every color drawn through this class. Reset to 1 after use. */
    public static float alpha = 1f;

    /** When true, text is not drawn (used for the faint trailing copies of the open animation). */
    public static boolean skipText = false;

    public static int a(int argb) {
        if (alpha >= 1f) {
            return argb;
        }
        int al = Math.round((argb >>> 24) * Math.max(0f, alpha));
        return (al << 24) | (argb & 0x00FFFFFF);
    }

    /**
     * An icon is a shape in an 11x11 box (continuous coordinates, y down). It is rasterized with
     * supersampling at the real screen resolution, so it is smooth at every GUI scale.
     */
    public interface Icon {
        boolean at(double x, double y);
    }

    private static double seg(double px, double py, double ax, double ay, double bx, double by) {
        double vx = bx - ax;
        double vy = by - ay;
        double wx = px - ax;
        double wy = py - ay;
        double t = Math.max(0, Math.min(1, (wx * vx + wy * vy) / (vx * vx + vy * vy)));
        double dx = wx - t * vx;
        double dy = wy - t * vy;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Inside test of a rounded rectangle with corner radius r. */
    private static boolean rr(double px, double py, double x0, double y0, double x1, double y1, double r) {
        double qx = Math.abs(px - (x0 + x1) / 2) - ((x1 - x0) / 2 - r);
        double qy = Math.abs(py - (y0 + y1) / 2) - ((y1 - y0) / 2 - r);
        double ox = Math.max(qx, 0);
        double oy = Math.max(qy, 0);
        return Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - r <= 0;
    }

    public static final Icon BARS = (x, y) ->
            rr(x, y, 1, 6, 3, 10, 1) || rr(x, y, 4, 3, 6, 10, 1) || rr(x, y, 7, 1, 9, 10, 1);

    public static final Icon MOUSE = (x, y) -> {
        boolean outer = rr(x, y, 2, 0, 9, 11, 3.5);
        boolean inner = rr(x, y, 3, 1, 8, 10, 2.5);
        boolean divider = (y >= 4 && y < 5) || (x >= 5 && x < 6 && y < 5);
        return outer && (!inner || divider);
    };

    public static final Icon HALF_CIRCLE = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        return (d >= 3.9 && d <= 5.4) || (d < 3.9 && x >= 5.5);
    };

    public static final Icon MOON = (x, y) ->
            Math.hypot(x - 5.5, y - 5.5) <= 5.2 && Math.hypot(x - 8.3, y - 3.4) > 4.4;

    public static final Icon WINDOW = (x, y) -> {
        boolean outer = rr(x, y, 0, 1, 11, 10, 1.8);
        boolean inner = rr(x, y, 1, 2, 10, 9, 0.8);
        return outer && (!inner || (y >= 3 && y < 4));
    };

    public static final Icon SEARCH = (x, y) -> {
        double d = Math.hypot(x - 4.5, y - 4.5);
        return (d >= 2.9 && d <= 4.6) || seg(x, y, 7.6, 7.6, 10.0, 10.0) <= 0.85;
    };

    public static final Icon GEAR = (x, y) -> {
        double dx = x - 5.5;
        double dy = y - 5.5;
        double d = Math.hypot(dx, dy);
        if (d >= 2.3 && d <= 3.9) {
            return true;
        }
        for (int k = 0; k < 8; k++) {
            double ang = k * Math.PI / 4;
            double c = Math.cos(ang);
            double sn = Math.sin(ang);
            double u = dx * c + dy * sn;
            double v = -dx * sn + dy * c;
            boolean cardinal = (k % 2) == 0;
            if (u >= 3.4 && u <= (cardinal ? 5.4 : 5.0) && Math.abs(v) <= (cardinal ? 1.3 : 1.0)) {
                return true;
            }
        }
        return false;
    };

    public static final Icon ARROW_LEFT = (x, y) ->
            seg(x, y, 1.5, 5.5, 9.8, 5.5) <= 0.95
                    || seg(x, y, 1.5, 5.5, 5.3, 1.7) <= 0.95
                    || seg(x, y, 1.5, 5.5, 5.3, 9.3) <= 0.95;

    public static final Icon ARROW_DOWN = (x, y) -> seg(x, y, 2.8, 4.2, 5.5, 6.9) <= 0.7 || seg(x, y, 8.2, 4.2, 5.5, 6.9) <= 0.7;
    public static final Icon MOVE = (x, y) ->
            seg(x, y, 5.5, 0.9, 5.5, 10.1) <= 0.8 || seg(x, y, 0.9, 5.5, 10.1, 5.5) <= 0.8
                    || seg(x, y, 5.5, 0.9, 3.7, 2.7) <= 0.8 || seg(x, y, 5.5, 0.9, 7.3, 2.7) <= 0.8
                    || seg(x, y, 5.5, 10.1, 3.7, 8.3) <= 0.8 || seg(x, y, 5.5, 10.1, 7.3, 8.3) <= 0.8
                    || seg(x, y, 0.9, 5.5, 2.7, 3.7) <= 0.8 || seg(x, y, 0.9, 5.5, 2.7, 7.3) <= 0.8
                    || seg(x, y, 10.1, 5.5, 8.3, 3.7) <= 0.8 || seg(x, y, 10.1, 5.5, 8.3, 7.3) <= 0.8;

    public static final Icon CROSSHAIR = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        return (d >= 3.0 && d <= 4.2)
                || seg(x, y, 5.5, 0.4, 5.5, 3.0) <= 0.7 || seg(x, y, 5.5, 8.0, 5.5, 10.6) <= 0.7
                || seg(x, y, 0.4, 5.5, 3.0, 5.5) <= 0.7 || seg(x, y, 8.0, 5.5, 10.6, 5.5) <= 0.7;
    };

    public static final Icon NOTE = (x, y) -> {
        double dx = (x - 3.8) / 2.6;
        double dy = (y - 8.2) / 2.0;
        return dx * dx + dy * dy <= 1.0
                || seg(x, y, 6.3, 8.0, 6.3, 1.2) <= 0.7
                || seg(x, y, 6.3, 1.4, 9.8, 3.4) <= 0.75;
    };

    public static final Icon PAUSE = (x, y) -> rr(x, y, 2.5, 1.5, 4.6, 9.5, 0.8) || rr(x, y, 6.4, 1.5, 8.5, 9.5, 0.8);

    public static final Icon SUN = (x, y) -> {
        double dx = x - 5.5, dy = y - 5.5;
        return dx * dx + dy * dy <= 5.3
                || seg(x, y, 5.5, 0.6, 5.5, 1.8) <= 0.6 || seg(x, y, 5.5, 9.2, 5.5, 10.4) <= 0.6
                || seg(x, y, 0.6, 5.5, 1.8, 5.5) <= 0.6 || seg(x, y, 9.2, 5.5, 10.4, 5.5) <= 0.6
                || seg(x, y, 2.0, 2.0, 2.8, 2.8) <= 0.6 || seg(x, y, 8.2, 8.2, 9.0, 9.0) <= 0.6
                || seg(x, y, 2.0, 9.0, 2.8, 8.2) <= 0.6 || seg(x, y, 8.2, 2.8, 9.0, 2.0) <= 0.6;
    };

    public static final Icon PLAY = (x, y) -> x >= 3.0 && x <= 9.0 && Math.abs(y - 5.5) <= (9.0 - x) * 0.67;

    public static final Icon NEXT = (x, y) -> (x >= 2.0 && x <= 7.5 && Math.abs(y - 5.5) <= (7.5 - x) * 0.65)
            || rr(x, y, 7.6, 1.9, 9.2, 9.1, 0.6);

    public static final Icon PREVIOUS = (x, y) -> (x >= 3.5 && x <= 9.0 && Math.abs(y - 5.5) <= (x - 3.5) * 0.65)
            || rr(x, y, 1.8, 1.9, 3.4, 9.1, 0.6);
    public static final Icon MINUS = (x, y) -> seg(x, y, 3.5, 5.5, 7.5, 5.5) <= 1.0;

    public static final Icon PLUS = (x, y) ->
            seg(x, y, 3.5, 5.5, 7.5, 5.5) <= 1.0 || seg(x, y, 5.5, 3.5, 5.5, 7.5) <= 1.0;

    public static final Icon GRID = (x, y) -> {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (rr(x, y, 0.5 + i * 3.5, 0.5 + j * 3.5, 3.5 + i * 3.5, 3.5 + j * 3.5, 0.8)) {
                    return true;
                }
            }
        }
        return false;
    };

    public static final Icon FLASK = (x, y) ->
            seg(x, y, 3.6, 1.0, 7.4, 1.0) <= 0.7
                    || seg(x, y, 4.4, 1.0, 4.4, 4.2) <= 0.6 || seg(x, y, 6.6, 1.0, 6.6, 4.2) <= 0.6
                    || seg(x, y, 4.4, 4.2, 2.0, 9.6) <= 0.7 || seg(x, y, 6.6, 4.2, 9.0, 9.6) <= 0.7
                    || seg(x, y, 2.0, 9.6, 9.0, 9.6) <= 0.7
                    || (y >= 7.0 && y <= 9.6 && Math.abs(x - 5.5) <= (y - 4.2) * 0.44);

    public static final Icon SHIELD = (x, y) -> {
        boolean outer = y >= 0.6 && y <= 10.6 && Math.abs(x - 5.5) <= (y <= 5.0 ? 4.5 : 4.5 * (10.6 - y) / 5.6);
        boolean inner = y >= 1.8 && y <= 9.0 && Math.abs(x - 5.5) <= (y <= 5.0 ? 3.3 : 3.3 * (9.0 - y) / 4.0);
        return outer && (!inner || x >= 5.5);
    };

    public static final Icon CROSS = (x, y) -> seg(x, y, 2.2, 2.2, 8.8, 8.8) <= 0.8 || seg(x, y, 8.8, 2.2, 2.2, 8.8) <= 0.8;

    public static final Icon GLOBE = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        double oval = Math.hypot((x - 5.5) * 2.1, y - 5.5);
        return d <= 5.1 && (d >= 4.1 || Math.abs(y - 5.5) <= 0.45 || oval >= 3.9 && oval <= 5.1);
    };

    public static final Icon PERSON = (x, y) -> Math.hypot(x - 5.5, y - 3.0) <= 2.3
            || y >= 6.1 && y <= 10.6 && Math.hypot((x - 5.5) / 4.6, (y - 10.6) / 4.5) <= 1.0;

    /** A sword that points up to the right. */
    public static final Icon SWORD = (x, y) -> seg(x, y, 4.0, 7.0, 9.7, 1.3) <= 0.95 || seg(x, y, 1.9, 5.7, 5.3, 9.1) <= 0.75
            || seg(x, y, 3.4, 7.6, 1.2, 9.8) <= 0.7;

    /** A camera with its light on. */
    public static final Icon CAMERA = (x, y) -> rr(x, y, 0.4, 2.4, 7.6, 8.8, 1.4) && Math.hypot(x - 2.4, y - 4.3) > 0.8
            || x >= 8.0 && x <= 10.7 && Math.abs(y - 5.6) <= 0.9 + (x - 8.0) * 0.75;

    public static final Icon TROPHY = (x, y) -> y >= 0.8 && y <= 6.6 && Math.abs(x - 5.5) <= (y < 3.4 ? 2.9 : 2.9 * Math.sqrt(Math.max(0, 1 - Math.pow((y - 3.4) / 3.4, 2))))
            || Math.abs(Math.hypot((x - 5.5) / 1.25, y - 2.9) - 3.2) <= 0.42 && y >= 1.4 && y <= 5.0 || rr(x, y, 4.9, 6.0, 6.1, 9.0, 0.2) || rr(x, y, 3.0, 8.8, 8.0, 10.3, 0.5);

    public static final Icon PENCIL = (x, y) -> seg(x, y, 3.2, 7.8, 8.6, 2.4) <= 1.35 || x + 11 - y <= 3.6 && x >= 0.9 && y <= 10.1 && x + 11 - y >= 1.6 && Math.abs(x - 11 + y) <= 1.7;

    /** A rubber on its corner, with the line it leaves. */
    public static final Icon ERASER = (x, y) -> {
        double a = (x - 5.8 + y - 4.6) * 0.707, b = (y - 4.6 - x + 5.8) * 0.707;
        boolean body = Math.abs(b) <= 4.2 && Math.abs(a) <= 2.4;
        return body && !(Math.abs(a) <= 1.4 && b >= -3.2 && b <= 0.6) || seg(x, y, 2.6, 10.0, 9.6, 10.0) <= 0.5;
    };

    /** A tilted bucket and a drop. */
    public static final Icon BUCKET = (x, y) -> {
        double d = Math.abs(x - 4.7) + Math.abs(y - 5.2);
        return d <= 4.5 && (d >= 3.3 || y >= 5.0) || seg(x, y, 2.6, 0.9, 5.6, 3.9) <= 0.5
                || Math.hypot(x - 9.5, y - 8.6) <= 1.2 || Math.abs(x - 9.5) <= (y - 5.6) * 0.5 && y <= 8.6;
    };

    public static final Icon DROPPER = (x, y) -> seg(x, y, 1.6, 9.4, 6.4, 4.6) <= 0.95 && !(seg(x, y, 3.0, 8.0, 5.6, 5.4) <= 0.3)
            || seg(x, y, 5.0, 3.4, 7.6, 6.0) <= 0.7 || seg(x, y, 7.4, 3.6, 8.9, 2.1) <= 1.5;

    /** Two halves that look at each other. */
    public static final Icon MIRROR_X = (x, y) -> Math.abs(x - 5.5) <= 0.4 && y >= 0.6 && y <= 10.4
            || Math.abs(x - 5.5) >= 1.6 && Math.abs(x - 5.5) <= 5.0 && y <= 8.8 && y >= 8.8 - (Math.abs(x - 5.5) < 1.6 ? 0 : (5.0 - Math.abs(x - 5.5)) * 2.0);

    public static final Icon MIRROR_Y = (x, y) -> MIRROR_X.at(y, x);

    /** An arrow that turns back. */
    public static final Icon UNDO = (x, y) -> seg(x, y, 1.4, 4.0, 6.6, 4.0) <= 0.65 || seg(x, y, 1.4, 4.0, 3.8, 1.6) <= 0.65 || seg(x, y, 1.4, 4.0, 3.8, 6.4) <= 0.65
            || x >= 6.6 && Math.abs(Math.hypot(x - 6.6, y - 6.7) - 2.7) <= 0.65 || seg(x, y, 3.6, 9.4, 6.6, 9.4) <= 0.65;

    /** A lens with a dot, for recordings. */
    public static final Icon REPLAY = (x, y) -> Math.abs(Math.hypot(x - 5.5, y - 5.5) - 4.2) <= 0.65 || Math.hypot(x - 5.5, y - 5.5) <= 2.1;

    public static final Icon REDO = (x, y) -> UNDO.at(11 - x, y);

    /** Shield on its side. */
    public static final Icon SIDE_SHIELD = (x, y) -> SHIELD.at(y, 11 - x);

    /** Shield outline with a check mark. */
    public static final Icon SHIELD_CHECK = (x, y) -> {
        boolean outer = y >= 0.4 && y <= 10.8 && Math.abs(x - 5.5) <= (y <= 5.0 ? 4.7 : 4.7 * (10.8 - y) / 5.8);
        boolean inner = y >= 1.5 && y <= 9.3 && Math.abs(x - 5.5) <= (y <= 5.0 ? 3.7 : 3.7 * (9.3 - y) / 4.3);
        return outer && !inner || seg(x, y, 3.6, 5.0, 5.0, 6.5) <= 0.6 || seg(x, y, 5.0, 6.5, 7.6, 3.5) <= 0.6;
    };

    /** Picture: a frame with a sun and a mountain. */
    public static final Icon PICTURE = (x, y) -> {
        boolean outer = x >= 0.6 && x <= 10.4 && y >= 1.4 && y <= 9.6;
        boolean inner = x >= 1.6 && x <= 9.4 && y >= 2.4 && y <= 8.6;
        return outer && !inner || Math.hypot(x - 3.6, y - 4.2) <= 0.95 || inner && y >= 5.0 + Math.abs(x - 7.0) * 1.15;
    };

    /** Painter's palette. */
    public static final Icon PALETTE = (x, y) -> Math.hypot((x - 5.5) / 5.0, (y - 5.5) / 4.5) <= 1.0
            && Math.hypot(x - 7.6, y - 7.4) > 1.25 && Math.hypot(x - 2.9, y - 5.9) > 0.75
            && Math.hypot(x - 4.4, y - 3.6) > 0.75 && Math.hypot(x - 7.1, y - 3.9) > 0.75;

    /** Ruler. */
    public static final Icon RULER = (x, y) -> seg(x, y, 1.2, 5.5, 9.8, 5.5) <= 0.6
            || seg(x, y, 0.9, 3.0, 0.9, 8.0) <= 0.6 || seg(x, y, 10.1, 3.0, 10.1, 8.0) <= 0.6
            || seg(x, y, 4.0, 4.2, 4.0, 5.5) <= 0.5 || seg(x, y, 7.0, 4.2, 7.0, 5.5) <= 0.5;

    public static final Icon LIST = (x, y) -> rr(x, y, 0.8, 0.8, 10.2, 3.0, 0.8)
            || seg(x, y, 1.6, 5.0, 6.6, 5.0) <= 0.6 || seg(x, y, 9.0, 5.0, 9.6, 5.0) <= 0.6
            || seg(x, y, 1.6, 7.4, 5.6, 7.4) <= 0.6 || seg(x, y, 9.0, 7.4, 9.6, 7.4) <= 0.6
            || seg(x, y, 1.6, 9.8, 6.2, 9.8) <= 0.6 || seg(x, y, 9.0, 9.8, 9.6, 9.8) <= 0.6;

    /** A ball with lines of speed behind it. */
    public static final Icon SPEED = (x, y) -> Math.hypot(x - 7.6, y - 5.5) <= 3.0
            || seg(x, y, 1.6, 3.2, 4.2, 3.2) <= 0.6 || seg(x, y, 0.7, 5.5, 3.4, 5.5) <= 0.6
            || seg(x, y, 1.6, 7.8, 4.2, 7.8) <= 0.6;

    /** Closed eye. */
    public static final Icon NO_EYE = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 1.0);
        return (y >= 3.6 && d >= 5.0 && d <= 6.2)
                || seg(x, y, 5.5, 7.4, 5.5, 9.2) <= 0.55 || seg(x, y, 2.9, 6.6, 2.0, 8.2) <= 0.55
                || seg(x, y, 8.1, 6.6, 9.0, 8.2) <= 0.55;
    };

    public static final Icon CLOUD = (x, y) -> Math.hypot(x - 3.4, y - 5.2) <= 2.2 || Math.hypot(x - 6.6, y - 4.0) <= 2.9
            || rr(x, y, 0.8, 4.6, 10.4, 7.6, 1.5) || seg(x, y, 2.4, 9.6, 8.6, 9.6) <= 0.55;

    public static final Icon FLAME = (x, y) -> {
        boolean outer = Math.hypot(x - 5.5, y - 7.0) <= 3.7
                || (y >= 0.4 && y <= 6.0 && Math.abs(x - 5.5 - (6.0 - y) * 0.12) <= (y - 0.4) * 0.6);
        return outer && Math.hypot(x - 5.5, y - 8.4) > 1.6;
    };

    /** Small square growing into a bigger one. */
    public static final Icon SCALE = (x, y) -> (rr(x, y, 0.6, 0.6, 10.4, 10.4, 1.4) && !rr(x, y, 1.7, 1.7, 9.3, 9.3, 0.6))
            || rr(x, y, 2.8, 5.0, 6.0, 8.2, 0.6)
            || seg(x, y, 6.4, 4.6, 7.8, 3.2) <= 0.5;

    public static final Icon LAYERS = (x, y) -> Math.abs(x - 5.5) / 4.9 + Math.abs(y - 3.4) / 2.7 <= 1.0
            || seg(x, y, 0.9, 5.9, 5.5, 8.2) <= 0.55 || seg(x, y, 5.5, 8.2, 10.1, 5.9) <= 0.55
            || seg(x, y, 0.9, 8.0, 5.5, 10.3) <= 0.55 || seg(x, y, 5.5, 10.3, 10.1, 8.0) <= 0.55;

    /** Folded map. */
    public static final Icon MAP = (x, y) -> {
        double top = 1.4 + 1.2 * Math.abs(((x - 0.6) / 3.3) % 2.0 - 1.0);
        boolean in = x >= 0.6 && x <= 10.5 && y >= top && y <= top + 7.0;
        boolean fold = Math.abs(x - 3.9) <= 0.35 || Math.abs(x - 7.2) <= 0.35;
        return in && !fold;
    };

    public static final Icon TRIDENT = (x, y) -> seg(x, y, 1.0, 10.0, 7.2, 3.8) <= 0.65
            || seg(x, y, 4.6, 2.2, 8.8, 6.4) <= 0.6
            || seg(x, y, 4.6, 2.2, 6.6, 0.8) <= 0.6 || seg(x, y, 7.2, 3.8, 10.0, 1.0) <= 0.6
            || seg(x, y, 8.8, 6.4, 10.2, 4.4) <= 0.6;

    /** Two arrows, one each way. */
    public static final Icon SWITCH = (x, y) -> seg(x, y, 1.4, 3.4, 9.4, 3.4) <= 0.6
            || seg(x, y, 9.4, 3.4, 7.2, 1.2) <= 0.6 || seg(x, y, 1.6, 7.6, 9.6, 7.6) <= 0.6
            || seg(x, y, 1.6, 7.6, 3.8, 9.8) <= 0.6;

    /** Little figure with its arms out. */
    public static final Icon TOTEM = (x, y) -> (rr(x, y, 2.8, 0.4, 8.2, 5.0, 1.0)
            && Math.hypot(x - 4.4, y - 2.7) > 0.7 && Math.hypot(x - 6.6, y - 2.7) > 0.7)
            || rr(x, y, 0.6, 5.5, 10.4, 7.5, 0.8) || rr(x, y, 3.6, 7.0, 7.4, 10.7, 0.9);

    /** Two crossed swords. */
    public static final Icon SWORDS = (x, y) -> seg(x, y, 1.0, 1.0, 8.2, 8.2) <= 0.7 || seg(x, y, 10.0, 1.0, 2.8, 8.2) <= 0.7
            || seg(x, y, 6.2, 9.4, 9.4, 6.2) <= 0.55 || seg(x, y, 4.8, 9.4, 1.6, 6.2) <= 0.55
            || seg(x, y, 8.2, 8.2, 10.0, 10.0) <= 0.7 || seg(x, y, 2.8, 8.2, 1.0, 10.0) <= 0.7;

    /** Map pin. */
    public static final Icon PIN = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 4.2);
        boolean tip = y >= 5.0 && y <= 10.8 && Math.abs(x - 5.5) <= (10.8 - y) * 0.62;
        return (d <= 3.8 || tip) && d > 1.5;
    };

    /** Speech bubble with two lines of text. */
    public static final Icon CHAT = (x, y) -> (rr(x, y, 0.5, 0.8, 10.5, 8.2, 1.8)
            && seg(x, y, 2.9, 3.4, 8.1, 3.4) > 0.55 && seg(x, y, 2.9, 5.7, 6.4, 5.7) > 0.55)
            || (x >= 2.4 && y >= 8.0 && y <= 10.7 && x - 2.4 <= 10.7 - y);

    /** The four movement keys. */
    public static final Icon KEYS = (x, y) -> rr(x, y, 3.9, 1.4, 7.1, 4.8, 0.7) || rr(x, y, 0.2, 5.6, 3.4, 9.0, 0.7)
            || rr(x, y, 3.9, 5.6, 7.1, 9.0, 0.7) || rr(x, y, 7.6, 5.6, 10.8, 9.0, 0.7);

    /** Radio waves. */
    public static final Icon SIGNAL = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 9.2);
        boolean up = 9.2 - y >= Math.abs(x - 5.5) * 0.85;
        return d <= 1.2 || (up && ((d >= 3.1 && d <= 4.4) || (d >= 6.3 && d <= 7.6)));
    };

    public static final Icon COMPASS = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        double along = (x - y) * 0.7071;
        double across = Math.abs(x + y - 11) * 0.7071;
        return (d >= 4.3 && d <= 5.4) || (across <= (3.4 - Math.abs(along)) * 0.42 && d > 0.6);
    };

    public static final Icon GAUGE = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 6.6);
        return (d >= 4.0 && d <= 5.2 && y <= 8.8) || d <= 1.1 || seg(x, y, 5.5, 6.6, 7.9, 3.9) <= 0.55;
    };

    public static final Icon CLOCK = (x, y) -> {
        double d = Math.hypot(x - 5.5, y - 5.5);
        return (d >= 4.2 && d <= 5.4) || seg(x, y, 5.5, 2.8, 5.5, 5.5) <= 0.6 || seg(x, y, 5.5, 5.5, 7.5, 6.6) <= 0.6;
    };

    public static final Icon HOURGLASS = (x, y) -> seg(x, y, 2.0, 0.9, 9.0, 0.9) <= 0.7 || seg(x, y, 2.0, 10.1, 9.0, 10.1) <= 0.7
            || (y >= 1.0 && y <= 10.0 && Math.abs(x - 5.5) <= 0.5 + Math.abs(y - 5.5) * 0.6
                    && !(y >= 2.0 && y <= 3.6 && Math.abs(x - 5.5) <= Math.abs(y - 5.5) * 0.6 - 0.6));

    /** Wireframe cube. */
    public static final Icon ALIGN_LEFT = (x, y) -> seg(x, y, 1.0, 0.9, 1.0, 10.1) <= 0.6
            || rr(x, y, 2.7, 2.0, 10.0, 4.8, 0.7) || rr(x, y, 2.7, 6.2, 7.0, 9.0, 0.7);

    public static final Icon ALIGN_CENTER = (x, y) -> seg(x, y, 5.5, 0.9, 5.5, 10.1) <= 0.6
            || rr(x, y, 1.0, 2.0, 10.0, 4.8, 0.7) || rr(x, y, 3.0, 6.2, 8.0, 9.0, 0.7);

    public static final Icon ALIGN_RIGHT = (x, y) -> ALIGN_LEFT.at(11 - x, y);
    public static final Icon ALIGN_TOP = (x, y) -> ALIGN_LEFT.at(y, x);
    public static final Icon ALIGN_MIDDLE = (x, y) -> ALIGN_CENTER.at(y, x);
    public static final Icon ALIGN_BOTTOM = (x, y) -> ALIGN_LEFT.at(11 - y, x);

    public static final Icon SPREAD_X = (x, y) -> seg(x, y, 1.0, 1.0, 1.0, 10.0) <= 0.6 || seg(x, y, 10.0, 1.0, 10.0, 10.0) <= 0.6
            || rr(x, y, 3.9, 2.4, 7.1, 8.6, 0.8);

    public static final Icon SPREAD_Y = (x, y) -> SPREAD_X.at(y, x);

    /** A screen with a line through the middle. */
    public static final Icon SCREEN_X = (x, y) -> (rr(x, y, 0.4, 1.6, 10.6, 9.4, 1.4) && !rr(x, y, 1.5, 2.7, 9.5, 8.3, 0.6))
            || seg(x, y, 5.5, 2.0, 5.5, 9.0) <= 0.7;

    public static final Icon SCREEN_Y = (x, y) -> (rr(x, y, 0.4, 1.6, 10.6, 9.4, 1.4) && !rr(x, y, 1.5, 2.7, 9.5, 8.3, 0.6))
            || seg(x, y, 1.0, 5.5, 10.0, 5.5) <= 0.7;

    public static final Icon MAGNET = (x, y) -> y >= 5.4 ? Math.abs(Math.hypot(x - 5.5, y - 5.4) - 3.4) <= 1.25
            : Math.abs(Math.abs(x - 5.5) - 3.4) <= 1.25 && y >= 0.9 && !(y > 2.7 && y < 3.5);

    public static final Icon CUBE = (x, y) -> seg(x, y, 5.5, 0.7, 9.8, 3.0) <= 0.55 || seg(x, y, 9.8, 3.0, 9.8, 8.0) <= 0.55
            || seg(x, y, 9.8, 8.0, 5.5, 10.3) <= 0.55 || seg(x, y, 5.5, 10.3, 1.2, 8.0) <= 0.55
            || seg(x, y, 1.2, 8.0, 1.2, 3.0) <= 0.55 || seg(x, y, 1.2, 3.0, 5.5, 0.7) <= 0.55
            || seg(x, y, 1.2, 3.0, 5.5, 5.3) <= 0.55 || seg(x, y, 9.8, 3.0, 5.5, 5.3) <= 0.55
            || seg(x, y, 5.5, 5.3, 5.5, 10.3) <= 0.55;

    // ------------------------------------------------------------------ faded primitives

    public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, a(color));
    }

    public static void gradient(GuiGraphics g, int x1, int y1, int x2, int y2, int from, int to) {
        g.fillGradient(x1, y1, x2, y2, a(from), a(to));
    }

    // ------------------------------------------------------------------ text caches
    // The menu draws and measures the same labels every frame. Building a styled Component for each one
    // (copy + style) 60+ times per second was pure garbage, so styled text and widths are cached.

    private static final Map<String, Component> STYLED = new HashMap<>();
    private static final Map<String, Integer> WIDTHS = new HashMap<>();
    private static final Map<String, String> FITS = new HashMap<>();
    private static boolean cachedSmooth;
    private static Font cachedFont;

    private static void syncCaches(Font font) {
        boolean smooth = UiFont.enabled();
        if (smooth != cachedSmooth || font != cachedFont) {
            clearTextCache();
            cachedSmooth = smooth;
            cachedFont = font;
        }
    }

    /** Forget cached text and widths (menu opened, resources reloaded, font setting changed). */
    public static void clearTextCache() {
        STYLED.clear();
        WIDTHS.clear();
        FITS.clear();
    }

    private static Component styled(String s) {
        Component c = STYLED.get(s);
        if (c == null) {
            if (STYLED.size() > 2048) {
                STYLED.clear();
            }
            c = UiFont.apply(Component.literal(s));
            STYLED.put(s, c);
        }
        return c;
    }

    public static void string(GuiGraphics g, Font font, String s, int x, int y, int color) {
        if (skipText) {
            return;
        }
        int c = a(color);
        if ((c >>> 24) < 4) {
            return; // Minecraft treats very low alpha as opaque, so skip instead
        }
        syncCaches(font);
        g.drawString(font, styled(s), x, y, c, false);
    }

    /**
     * Shortens a string with "..." so it is at most maxW wide (as really drawn). The text of a long label
     * used to run out of its card or over the toggle next to it.
     */
    public static String fit(Font font, String s, int maxW) {
        if (maxW <= 0) {
            return "";
        }
        if (width(font, s) <= maxW) {
            return s;
        }
        String key = maxW + "\u0000" + s;
        String hit = FITS.get(key);
        if (hit != null) {
            return hit;
        }
        int lo = 0;
        int hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            String t = s.substring(0, mid).stripTrailing() + "...";
            if (font.width(UiFont.apply(Component.literal(t))) <= maxW) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        String out = lo == 0 ? "" : s.substring(0, lo).stripTrailing() + "...";
        if (FITS.size() > 512) {
            FITS.clear();
        }
        FITS.put(key, out);
        return out;
    }

    public static void string(GuiGraphics g, Font font, Component s, int x, int y, int color) {
        if (skipText) {
            return;
        }
        int c = a(color);
        if ((c >>> 24) < 4) {
            return; // Minecraft treats very low alpha as opaque, so skip instead
        }
        g.drawString(font, UiFont.apply(s), x, y, c, false);
    }

    /** Width of a menu string as it is really drawn (smooth font or vanilla font). */
    public static int width(Font font, String s) {
        syncCaches(font);
        Integer w = WIDTHS.get(s);
        if (w == null) {
            if (WIDTHS.size() > 4096) {
                WIDTHS.clear();
            }
            w = font.width(styled(s));
            WIDTHS.put(s, w);
        }
        return w;
    }

    public static int width(Font font, Component c) {
        return font.width(UiFont.apply(c));
    }

    public static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ smooth shapes

    /** Thickness of the default outline, in GUI pixels (thin on purpose, like the ReGlass rim). */
    private static final float OUTLINE = 0.75f;

    /** The rectangles of the shape being drawn: end() submits them as one element. */
    private static final QuadBatch SINK = new QuadBatch();

    /** Light from the top left, like RIM_LIGHT_VEC of ReGlass, plus a weaker glare on the opposite side. */
    private static final Raster.Light RIM = (nx, ny) -> {
        float d = -0.7071f * nx - 0.7071f * ny;
        float spec = d > 0 ? d * d : 0;
        float opp = d < 0 ? d * d : 0;
        return 0.28f + 0.72f * spec + 0.30f * opp;
    };

    /** Liquid Glass quality from the config: 0 low, 1 balanced, 2 high. */
    public static int quality() {
        return Math.max(0, Math.min(2, Config.get().glassQuality));
    }

    /** Rings of at least 2 physical pixels do not need an anti-aliased inner edge (outside the high quality). */
    private static int ringMode(float t) {
        return (quality() < 2 && t >= 2f) ? Raster.HARD_INNER : 0;
    }

    /** Real pixels per GUI pixel (used to draw things in physical pixels). */
    public static float guiScale() {
        return scale();
    }

    private static float scale() {
        return Math.max(1f, (float) Minecraft.getInstance().getWindow().getGuiScale());
    }

    private static void begin(GuiGraphics g, float s) {
        g.pose().pushMatrix();
        g.pose().scale(1f / s, 1f / s);
    }

    private static void end(GuiGraphics g) {
        SINK.flush(g);
        g.pose().popMatrix();
    }

    private static int px(float v, float s) {
        return Math.round(v * s);
    }

    // ------------------------------------------------------------------ square themes

    /** For the small picture of a theme, which has the corners of that one and not of the theme in use. */
    static Theme pictured;

    private static Theme look() {
        return pictured != null ? pictured : Theme.now();
    }

    /** The lit upper left and the dark lower right edge that everything in the game has. */
    private static void bevel(int x, int y, int w, int h, Theme t) {
        int lit = a(t.light() ? 0xB0FFFFFF : 0x26FFFFFF), dark = a(t.light() ? 0x50000000 : 0x60000000);
        SINK.fill(x, y, x + w - 1, y + 1, lit);
        SINK.fill(x, y + 1, x + 1, y + h - 1, lit);
        SINK.fill(x + 1, y + h - 1, x + w, y + h, dark);
        SINK.fill(x + w - 1, y + 1, x + w, y + h - 1, dark);
    }

    private static void square(GuiGraphics g, int x, int y, int w, int h, int r, int color, Theme t) {
        SINK.fill(x, y, x + w, y + h, a(color));
        // Round on the other themes = a button, a switch or its knob. What lies over them (a veil) is not solid.
        if (r * 2 >= h - 1 && h >= 10 && color >>> 24 == 255) {
            bevel(x, y, w, h, t);
        }
        SINK.flush(g);
    }

    private static void squareOutline(GuiGraphics g, int x, int y, int w, int h, int color, int thick, Theme t) {
        int c = a(color);
        SINK.fill(x, y, x + w, y + thick, c);
        SINK.fill(x, y + h - thick, x + w, y + h, c);
        SINK.fill(x, y + thick, x + thick, y + h - thick, c);
        SINK.fill(x + w - thick, y + thick, x + w, y + h - thick, c);
        if (h >= 14 && color >>> 24 == 255) {
            bevel(x + thick, y + thick, w - 2 * thick, h - 2 * thick, t);
        }
        SINK.flush(g);
    }

    /** Filled rounded rectangle with smooth corners; without any on the square themes. */
    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if ((a(color) >>> 24) == 0) {
            return;
        }
        Theme look = look();
        if (look.square()) {
            square(g, x, y, w, h, r, color, look);
            return;
        }
        color = a(color);
        float s = scale();
        begin(g, s);
        Raster.fillRound(SINK, px(x, s), px(y, s), px(w, s), px(h, s), px(r, s), color);
        end(g);
    }

    /** Thin smooth outline (works with translucent colors). */
    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        roundOutline(g, x, y, w, h, r, color, OUTLINE);
    }

    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color, float thickness) {
        if ((a(color) >>> 24) == 0) {
            return;
        }
        Theme look = look();
        if (look.square()) {
            squareOutline(g, x, y, w, h, color, Math.max(1, Math.round(thickness)), look);
            return;
        }
        color = a(color);
        float s = scale();
        float t = Math.max(1f, thickness * s);
        begin(g, s);
        Raster.ring(SINK, px(x, s), px(y, s), px(w, s), px(h, s), px(r, s), t, color, null, ringMode(t));
        end(g);
    }

    // ------------------------------------------------------------------ icons

    private static final Map<Icon, Map<Integer, int[]>> ICONS = new IdentityHashMap<>();

    /** Runs {row0, row1, x0, x1, alpha} of an icon at the given integer pixel scale (computed once). */
    private static int[] runsOf(Icon icon, int is) {
        Map<Integer, int[]> byScale = ICONS.computeIfAbsent(icon, k -> new HashMap<>());
        int[] cached = byScale.get(is);
        if (cached != null) {
            return cached;
        }
        final int ss = 6;
        int size = 11 * is;
        int[] out = new int[256];
        int n = 0;
        for (int py = 0; py < size; py++) {
            int start = 0;
            int cur = 0;
            for (int pxl = 0; pxl <= size; pxl++) {
                int al = 0;
                if (pxl < size) {
                    int hit = 0;
                    for (int j = 0; j < ss; j++) {
                        for (int i = 0; i < ss; i++) {
                            if (icon.at((pxl + (i + 0.5) / ss) / is, (py + (j + 0.5) / ss) / is)) {
                                hit++;
                            }
                        }
                    }
                    // Edge coverage is snapped to 6 levels: the eye can't tell, and equal neighbours merge into fewer fills.
                    al = Math.round(hit * 5f / (ss * ss)) * 51;
                }
                if (al != cur) {
                    if (cur > 0) {
                        if (n + 4 > out.length) {
                            out = Arrays.copyOf(out, out.length * 2);
                        }
                        out[n++] = py;
                        out[n++] = start;
                        out[n++] = pxl;
                        out[n++] = cur;
                    }
                    start = pxl;
                    cur = al;
                }
            }
        }
        int[] runs = Raster.mergeRows(Arrays.copyOf(out, n)); // {row0, row1, x0, x1, alpha}
        byScale.put(is, runs);
        return runs;
    }

    /** Draws an 11x11 icon whose top left corner is at (x, y) in GUI pixels. */
    public static void icon(GuiGraphics g, float x, float y, int color, Icon icon) {
        color = a(color);
        if ((color >>> 24) == 0) {
            return;
        }
        float s = scale();
        int is = Math.max(1, Math.round(s));
        int[] runs = runsOf(icon, is);
        int ox = px(x, s);
        int oy = px(y, s);
        begin(g, s);
        for (int i = 0; i < runs.length; i += 5) {
            int c = runs[i + 4] == 255 ? color : Raster.scaleAlpha(color, runs[i + 4] / 255f);
            if ((c >>> 24) != 0) {
                SINK.fill(ox + runs[i + 2], oy + runs[i], ox + runs[i + 3], oy + runs[i + 1], c);
            }
        }
        end(g);
    }
}

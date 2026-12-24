package com.resurgence.client.hud;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/** The drawing board of the crosshair editor: tools, mirrors, undo and redo. No game classes. */
public final class CrosshairCanvas {
    private static final int N = CrosshairArt.SIZE;
    private static final int STEPS = 200;

    private int[] art;
    private final Deque<int[]> past = new ArrayDeque<>();
    private final Deque<int[]> future = new ArrayDeque<>();
    /** The drawing before the stroke that is being made. */
    private int[] before;
    private int lastX, lastY;

    /** Whatever is drawn left of the middle is also drawn right of it, and the other way round. */
    public boolean mirrorX;
    public boolean mirrorY;

    public CrosshairCanvas(int[] art) {
        this.art = art == null ? new int[CrosshairArt.PIXELS] : art.clone();
    }

    public int[] art() {
        return art.clone();
    }

    public int at(int x, int y) {
        return art[y * N + x];
    }

    public static boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < N && y < N;
    }

    // ------------------------------------------------------------------ strokes

    /** Starts a line at a pixel. All of it, until {@link #end}, is one step for undo. */
    public void begin(int x, int y, int color) {
        end();
        before = art.clone();
        lastX = x;
        lastY = y;
        dot(x, y, color);
    }

    /** Goes on to a pixel: a fast mouse leaves no gaps. Points outside the board are allowed. */
    public void to(int x, int y, int color) {
        if (before == null) {
            return;
        }
        int steps = Math.max(Math.abs(x - lastX), Math.abs(y - lastY));
        for (int i = 1; i <= steps; i++) {
            dot(lastX + Math.round((x - lastX) * i / (float) steps), lastY + Math.round((y - lastY) * i / (float) steps), color);
        }
        lastX = x;
        lastY = y;
    }

    public void end() {
        if (before != null) {
            remember(before);
            before = null;
        }
    }

    private void dot(int x, int y, int color) {
        if (!inside(x, y)) {
            return;
        }
        int c = color >>> 24 == 0 ? 0 : color;
        art[y * N + x] = c;
        if (mirrorX) {
            art[y * N + N - 1 - x] = c;
        }
        if (mirrorY) {
            art[(N - 1 - y) * N + x] = c;
        }
        if (mirrorX && mirrorY) {
            art[(N - 1 - y) * N + N - 1 - x] = c;
        }
    }

    // ------------------------------------------------------------------ whole areas

    /** Fills the area of one color around a pixel, and its mirror images. */
    public void fill(int x, int y, int color) {
        end();
        int[] old = art.clone();
        int c = color >>> 24 == 0 ? 0 : color;
        for (int m = 0; m < 4; m++) {
            if ((m & 1) != 0 && !mirrorX || (m & 2) != 0 && !mirrorY) {
                continue;
            }
            flood((m & 1) != 0 ? N - 1 - x : x, (m & 2) != 0 ? N - 1 - y : y, c);
        }
        remember(old);
    }

    private void flood(int x, int y, int c) {
        int from = art[y * N + x];
        if (from == c) {
            return;
        }
        int[] todo = new int[CrosshairArt.PIXELS];
        int n = 0;
        todo[n++] = y * N + x;
        art[y * N + x] = c;
        while (n > 0) {
            int i = todo[--n];
            int px = i % N;
            for (int d = 0; d < 4; d++) {
                int j = d == 0 ? i - N : d == 1 ? i + N : d == 2 ? i - 1 : i + 1;
                if (j < 0 || j >= CrosshairArt.PIXELS || d == 2 && px == 0 || d == 3 && px == N - 1 || art[j] != from) {
                    continue;
                }
                art[j] = c; // marked when it is found, so every pixel is in the list once at most
                todo[n++] = j;
            }
        }
    }

    /** Another drawing in place of this one; can be undone. */
    public void set(int[] other) {
        end();
        int[] old = art;
        art = other.clone();
        remember(old);
    }

    public void clear() {
        set(new int[CrosshairArt.PIXELS]);
    }

    // ------------------------------------------------------------------ undo

    private void remember(int[] old) {
        if (Arrays.equals(old, art)) {
            return;
        }
        past.push(old);
        if (past.size() > STEPS) {
            past.removeLast();
        }
        future.clear();
    }

    public boolean canUndo() {
        return !past.isEmpty();
    }

    public boolean canRedo() {
        return !future.isEmpty();
    }

    public void undo() {
        end();
        if (canUndo()) {
            future.push(art);
            art = past.pop();
        }
    }

    public void redo() {
        end();
        if (canRedo()) {
            past.push(art);
            art = future.pop();
        }
    }
}

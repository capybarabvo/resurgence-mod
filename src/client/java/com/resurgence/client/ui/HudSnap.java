package com.resurgence.client.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** The arithmetic of the Edit HUD screen: where a box jumps to, and lining up several of them. No game code. */
final class HudSnap {
    private HudSnap() {}

    /** How close a box has to come, in GUI pixels. */
    static final int REACH = 4;
    /** Space between two boxes, and to the edge of the screen: the ones of the default layout. */
    static final int GAP = 5;
    static final int MARGIN = 8;
    static final int GRID = 10;

    record Box(int x, int y, int w, int h) {
        int right() {
            return x + w;
        }

        int bottom() {
            return y + h;
        }

        /** With x and y swapped, so that one piece of code does both directions. */
        Box turned() {
            return new Box(y, x, h, w);
        }

        Box with(Box o) {
            int left = Math.min(x, o.x);
            int top = Math.min(y, o.y);
            return new Box(left, top, Math.max(right(), o.right()) - left, Math.max(bottom(), o.bottom()) - top);
        }
    }

    /** A line that shows what the box is lined up with. */
    record Guide(boolean vertical, int at, int from, int to) {}

    record Result(int x, int y, List<Guide> guides) {}

    /** The best place found so far in one direction; box = null: a line of the screen, at < 0: no line. */
    private static final class Best {
        int distance = REACH + 1;
        int to;
        int at = -1;
        Box box;

        void offer(Box moving, int screen, int candidate, int line, Box box) {
            int d = Math.abs(candidate - moving.x);
            if (d < distance && candidate >= 0 && candidate + moving.w <= screen) {
                distance = d;
                to = candidate;
                at = line;
                this.box = box;
            }
        }
    }

    static Result snap(Box moving, List<Box> others, int screenW, int screenH, boolean magnet, boolean grid) {
        Best across = find(moving, others, screenW, magnet, grid);
        Best down = find(moving.turned(), others.stream().map(Box::turned).toList(), screenH, magnet, grid);
        Box at = new Box(across.to, down.to, moving.w, moving.h);
        List<Guide> guides = new ArrayList<>(2);
        if (across.at >= 0) {
            guides.add(new Guide(true, across.at, across.box == null ? 0 : Math.min(at.y, across.box.y),
                    across.box == null ? screenH : Math.max(at.bottom(), across.box.bottom())));
        }
        if (down.at >= 0) {
            Box b = down.box == null ? null : down.box.turned();
            guides.add(new Guide(false, down.at, b == null ? 0 : Math.min(at.x, b.x), b == null ? screenW : Math.max(at.right(), b.right())));
        }
        return new Result(at.x, at.y, guides);
    }

    private static Best find(Box m, List<Box> others, int screen, boolean magnet, boolean grid) {
        Best best = new Best();
        best.to = m.x;
        if (magnet) {
            // At the same distance the first one wins.
            best.offer(m, screen, (screen - m.w) / 2, screen / 2, null);
            best.offer(m, screen, MARGIN, MARGIN, null);
            best.offer(m, screen, screen - m.w - MARGIN, screen - MARGIN, null);
            best.offer(m, screen, 0, 0, null);
            best.offer(m, screen, screen - m.w, screen - 1, null);
            for (Box b : others) {
                best.offer(m, screen, b.x, b.x, b);
                best.offer(m, screen, b.right() - m.w, b.right(), b);
                best.offer(m, screen, b.x + (b.w - m.w) / 2, b.x + b.w / 2, b);
                if (m.y < b.bottom() && b.y < m.bottom()) { // next to it
                    best.offer(m, screen, b.right() + GAP, b.right() + GAP, b);
                    best.offer(m, screen, b.x - GAP - m.w, b.x - GAP, b);
                    best.offer(m, screen, b.right(), b.right(), b);
                    best.offer(m, screen, b.x - m.w, b.x, b);
                }
            }
        }
        if (grid && best.distance > REACH) {
            int first = screen / 2 % GRID; // a line of the grid goes through the middle
            int to = first + Math.round((m.x - first) / (float) GRID) * GRID;
            best.to = Math.max(0, Math.min(to, screen - m.w));
        }
        return best;
    }

    /** Where one side of a box goes while its shape is changed. at < 0: nothing close, or only the grid. */
    record Side(int pos, int at, Box box) {}

    static Side side(int pos, List<Box> others, int screen, boolean magnet, boolean grid) {
        Best best = new Best();
        best.to = pos;
        Box moving = new Box(pos, 0, 0, 0);
        if (magnet) {
            for (int line : new int[]{screen / 2, MARGIN, screen - MARGIN, 0, screen}) {
                best.offer(moving, screen, line, Math.min(line, screen - 1), null);
            }
            for (Box b : others) {
                best.offer(moving, screen, b.x, b.x, b);
                best.offer(moving, screen, b.right(), b.right(), b);
            }
        }
        if (grid && best.distance > REACH) {
            int first = screen / 2 % GRID;
            best.to = first + Math.round((pos - first) / (float) GRID) * GRID;
        }
        return new Side(best.to, best.at, best.box);
    }

    /** @param where 0 = left or top, 1 = middle, 2 = right or bottom: of the screen for one box, of each other for several */
    static int[] align(int[] at, int[] size, int screen, int where) {
        int from = MARGIN;
        int to = screen - MARGIN;
        if (at.length > 1) {
            from = IntStream.of(at).min().orElse(0);
            to = IntStream.range(0, at.length).map(i -> at[i] + size[i]).max().orElse(0);
        } else if (where == 1) {
            from = 0;
            to = screen;
        }
        int[] out = new int[at.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = where == 0 ? from : where == 2 ? to - size[i] : from + (to - from - size[i]) / 2;
        }
        return out;
    }

    /** The same space between all of them; the first and the last stay, unless there is no room for a gap. */
    static int[] spread(int[] at, int[] size) {
        List<Integer> order = IntStream.range(0, at.length).boxed().sorted(Comparator.comparingInt(i -> at[i] * 2 + size[i])).toList();
        int first = order.getFirst();
        int last = order.getLast();
        int gaps = at.length - 1;
        float space = at[last] + size[last] - at[first] - IntStream.of(size).sum();
        space = Math.max(GAP, space / Math.max(1, gaps));
        int[] out = new int[at.length];
        float next = at[first];
        for (int i : order) {
            out[i] = Math.round(next);
            next += size[i] + space;
        }
        return out;
    }

    /**
     * The new size in percent while a corner is dragged with Shift: along the diagonal of the box the corner stays
     * under the mouse, and pulling only down or only to the side works too.
     */
    static int resize(int percent, int w, int h, double out, double down) {
        double to = percent * (1 + (out + down) / Math.max(1, w + h));
        return Math.abs(to - 100) <= 3 ? 100 : (int) Math.round(to);
    }
}

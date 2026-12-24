package com.resurgence.client.hud;

/**
 * Equal tiles in rows and columns that fill a box of any shape. Positions are in the module's own pixels; scale brings
 * them to the screen. No game code.
 *
 * @param tile   which of the possible tiles is used
 * @param count  how many tiles there is room for
 * @param w      size of the whole box, in the module's pixels
 * @param pitchX from one tile to the next
 */
record HudGrid(int tile, int cols, int count, float scale, float w, float h, float pitchX, float pitchY,
               int tileW, int tileH, Space space) {

    /** Around all tiles, and between two of them. */
    record Space(int padX, int padY, int gapX, int gapY) {}

    /** The normal shape: as big as its tiles. */
    static HudGrid fixed(int count, int cols, int[][] tiles, int tile, Space s, float scale) {
        int rows = (count + cols - 1) / cols;
        return of(count, cols, tiles, tile, s, scale, wide(cols, tiles[tile][0], s.padX, s.gapX), wide(rows, tiles[tile][1], s.padY, s.gapY));
    }

    /** The arrangement that shows the tiles as big as possible in a box of w x h pixels of the screen. */
    static HudGrid best(int count, int[][] tiles, Space s, float w, float h) {
        HudGrid best = null;
        float bestScore = -1;
        for (int t = 0; t < tiles.length; t++) {
            for (int cols = 1; cols <= count; cols++) {
                int rows = (count + cols - 1) / cols;
                float scale = Math.min(w / wide(cols, tiles[t][0], s.padX, s.gapX), h / wide(rows, tiles[t][1], s.padY, s.gapY));
                float score = scale * (cols * rows == count ? 1.05f : 1f); // rather without holes
                if (score > bestScore) {
                    bestScore = score;
                    best = of(count, cols, tiles, t, s, scale, w / scale, h / scale);
                }
            }
        }
        return best;
    }

    private static HudGrid of(int count, int cols, int[][] tiles, int t, Space s, float scale, float w, float h) {
        int rows = (count + cols - 1) / cols;
        return new HudGrid(t, cols, count, scale, w, h, (w - 2 * s.padX + s.gapX) / cols, (h - 2 * s.padY + s.gapY) / rows,
                tiles[t][0], tiles[t][1], s);
    }

    private static int wide(int n, int tile, int pad, int gap) {
        return 2 * pad + n * tile + (n - 1) * gap;
    }

    float cellW() {
        return pitchX - space.gapX;
    }

    float cellH() {
        return pitchY - space.gapY;
    }

    /** Left side of the cell of a tile. */
    float cellX(int i) {
        return space.padX + i % cols * pitchX;
    }

    float cellY(int i) {
        return space.padY + i / cols * pitchY;
    }

    /** Left side of a tile in the middle of its cell. */
    float x(int i) {
        return cellX(i) + (cellW() - tileW) / 2;
    }

    float y(int i) {
        return cellY(i) + (cellH() - tileH) / 2;
    }

    /** Width on the screen when only n tiles are there: the box ends after the last one. */
    int width(int n) {
        return Math.round((n >= cols ? w : 2 * space.padX + n * pitchX - space.gapX) * scale);
    }

    int height(int n) {
        int rows = (n + cols - 1) / cols;
        return Math.round((n > count - cols && rows * cols >= count ? h : 2 * space.padY + rows * pitchY - space.gapY) * scale);
    }
}

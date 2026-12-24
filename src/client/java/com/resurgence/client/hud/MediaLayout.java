package com.resurgence.client.hud;

import com.resurgence.client.Config;

/**
 * Where everything is on the media card, in its own pixels; scale brings them to the screen. Used for drawing and for the
 * mouse, so what is drawn and what can be clicked always match.
 */
record MediaLayout(float scale, int iconX, int iconY, int textX, int textY, int textW, boolean centered,
                   int barX, int barY, int barW, int buttonsX, int buttonY) {
    static final int BUTTON = 14;
    private static final int BUTTON_GAP = 6;
    private static final int BUTTONS_W = BUTTON * 3 + BUTTON_GAP * 2;
    private static final int PAD = 6;

    /** Smallest size of each arrangement. */
    private static final int CARD_W = 104;
    private static final int STRIP_W = 190;
    private static final int TOWER_W = 66;

    int buttonX(int i) {
        return buttonsX + i * (BUTTON + BUTTON_GAP);
    }

    /** Of the card in its normal shape. */
    static int height(Config c) {
        return c.mediaProgress ? 52 : 46;
    }

    private static int stripH(Config c) {
        return c.mediaProgress ? 37 : 32;
    }

    private static int towerH(Config c) {
        return c.mediaProgress ? 80 : 74;
    }

    /** As it is on the screen now. */
    static MediaLayout now() {
        Config c = Config.get();
        int[] own = Hud.shape(Hud.Module.MEDIA);
        return own == null ? card(c, Hud.scale(Hud.Module.MEDIA) / 100f, c.mediaWidth, height(c)) : of(c, own[0], own[1]);
    }

    /** For a box of any shape: a card, one line when it is long and low, or everything under each other when it is narrow. */
    static MediaLayout of(Config c, float w, float h) {
        float card = Math.min(w / CARD_W, h / height(c));
        float strip = Math.min(w / STRIP_W, h / stripH(c));
        float tower = Math.min(w / TOWER_W, h / towerH(c));
        if (card * 1.2f >= Math.max(strip, tower)) { // the usual look, if the others are not clearly bigger
            return card(c, card, Math.round(w / card), Math.round(h / card));
        }
        return strip > tower ? strip(c, strip, Math.round(w / strip), Math.round(h / strip))
                : tower(c, tower, Math.round(w / tower), Math.round(h / tower));
    }

    private static MediaLayout card(Config c, float scale, int w, int h) {
        int y = (h - height(c)) / 2;
        return new MediaLayout(scale, PAD, y + PAD, 32, y + 7, w - 32 - PAD, false,
                PAD, y + 30, w - PAD * 2, (w - BUTTONS_W) / 2, y + (c.mediaProgress ? 35 : 29));
    }

    private static MediaLayout strip(Config c, float scale, int w, int h) {
        int y = (h - stripH(c)) / 2;
        int buttons = w - PAD - BUTTONS_W;
        return new MediaLayout(scale, PAD, y + PAD, 32, y + 7, buttons - 32 - PAD, false,
                PAD, y + 30, w - PAD * 2, buttons, y + 9);
    }

    private static MediaLayout tower(Config c, float scale, int w, int h) {
        // What is left over goes between the pieces, so a very high box is filled too.
        int room = h - towerH(c);
        int part = room / 4;
        int y = PAD + part / 2;
        int text = y + 24 + part;
        int bar = text + 23 + part;
        return new MediaLayout(scale, (w - 20) / 2, y, 4, text, w - 8, true,
                PAD, bar, w - PAD * 2, (w - BUTTONS_W) / 2, bar + (c.mediaProgress ? 6 + part : 0));
    }
}

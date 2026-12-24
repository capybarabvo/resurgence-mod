package com.resurgence.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** Lines of "label value" in a box of any shape: under each other, side by side, or the value under its label. */
final class HudText {
    private HudText() {}

    /** One line of a box. The sample is the widest usual value, so the box does not change size all the time. */
    record Line(String label, String value, String sample, int color) {
        Line(String label, String value, String sample) {
            this(label, value, sample, Hud.WHITE);
        }
    }

    private static final HudGrid.Space SPACE = new HudGrid.Space(6, 4, 8, 2);
    private static final int GAP = 4;
    private static final int LINE = 10;

    static HudGrid grid(List<Line> lines, float w, float h) {
        Font font = Minecraft.getInstance().font;
        int label = 0;
        int value = 0;
        for (Line l : lines) {
            label = Math.max(label, font.width(l.label()));
            value = Math.max(value, Math.max(font.width(l.value()), font.width(l.sample())));
        }
        return HudGrid.best(lines.size(), new int[][]{{label + GAP + value, font.lineHeight}, {Math.max(label, value), LINE + font.lineHeight}},
                SPACE, w, h);
    }

    static void draw(GuiGraphics g, int x, int y, int[] shape, List<Line> lines, boolean background) {
        if (background) {
            HudKit.box(g, x, y, shape[0], shape[1], 3, Hud.BG);
        }
        Font font = Minecraft.getInstance().font;
        HudGrid grid = grid(lines, shape[0], shape[1]);
        HudKit.push(g, x, y, grid.scale());
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            float cx = grid.cellX(i);
            float cy = grid.y(i);
            if (grid.tile() == 0 && grid.cols() > 1) { // side by side: every value right after its own label
                text(g, font, l.label(), grid.x(i), cy, Hud.LABEL);
                text(g, font, l.value(), grid.x(i) + font.width(l.label()) + GAP, cy, l.color());
            } else if (grid.tile() == 0) {
                text(g, font, l.label(), cx, cy, Hud.LABEL);
                text(g, font, l.value(), cx + grid.cellW() - font.width(l.value()), cy, l.color());
            } else {
                text(g, font, l.label(), cx + (grid.cellW() - font.width(l.label())) / 2, cy, Hud.LABEL);
                text(g, font, l.value(), cx + (grid.cellW() - font.width(l.value())) / 2, cy + LINE, l.color());
            }
        }
        HudKit.pop(g);
    }

    static void text(GuiGraphics g, Font font, String s, float x, float y, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        g.drawString(font, s, 0, 0, color, true);
        pose.popMatrix();
    }
}

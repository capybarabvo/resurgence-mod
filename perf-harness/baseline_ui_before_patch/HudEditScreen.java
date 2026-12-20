package com.resurgence.client.ui;

import com.resurgence.client.Config;
import com.resurgence.client.hud.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Lets you drag the HUD modules around the screen. Esc goes back to the menu. */
public class HudEditScreen extends Screen {
    private static final int ACCENT = 0xFF0091FF;
    private static final int RESET_H = 18;
    private static final String RESET_LABEL = "Reset positions";

    private Hud.Module dragging = null;
    private int grabX, grabY;

    public HudEditScreen() {
        super(Component.literal("Edit HUD"));
    }

    // reset button geometry
    private int resetW() {
        return Draw.width(this.font, SmallCaps.display(RESET_LABEL)) + 24;
    }

    private int resetX() {
        return (this.width - resetW()) / 2;
    }

    private int resetY() {
        return this.height - 36;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        boolean any = false;
        for (Hud.Module m : Hud.Module.values()) {
            if (!Hud.isEnabled(m)) {
                continue;
            }
            any = true;
            int x = Hud.getX(m);
            int y = Hud.getY(m);
            int[] size = Hud.size(m);
            Hud.drawPreview(g, m, x, y);

            boolean active = m == dragging;
            boolean hover = dragging == null && Draw.in(mouseX, mouseY, x - 2, y - 2, size[0] + 4, size[1] + 4);
            int outline = active ? ACCENT : (hover ? 0xFFFFFFFF : 0x80FFFFFF);
            Draw.roundOutline(g, x - 2, y - 2, size[0] + 4, size[1] + 4, 4, outline);

            if (active) {
                String pos = "X " + x + "   Y " + y;
                int ty = y + size[1] + 6;
                if (ty + 10 > this.height) {
                    ty = y - 14;
                }
                int tx = Math.max(0, Math.min(x, this.width - Draw.width(this.font, pos) - 2));
                Draw.string(g, this.font, pos, tx, ty, 0xFFFFFFFF);
            }
        }

        // hints
        centered(g, SmallCaps.display("Drag the modules to move them"), 14, 0xFFFFFFFF);
        centered(g, SmallCaps.display(any ? "Esc to go back" : "No modules enabled - turn one on in the menu"), 28, 0xFF9AA4B2);

        // reset pill
        int rx = resetX();
        int ry = resetY();
        int rw = resetW();
        Draw.roundRect(g, rx, ry, rw, RESET_H, RESET_H / 2, 0xB015171D);
        if (Draw.in(mouseX, mouseY, rx, ry, rw, RESET_H)) {
            Draw.roundRect(g, rx, ry, rw, RESET_H, RESET_H / 2, 0x28FFFFFF);
        }
        Draw.roundOutline(g, rx, ry, rw, RESET_H, RESET_H / 2, 0x50FFFFFF);
        String label = SmallCaps.display(RESET_LABEL);
        Draw.string(g, this.font, label, rx + (rw - Draw.width(this.font, label)) / 2, ry + 5, 0xFFFFFFFF);
    }

    private void centered(GuiGraphics g, String s, int y, int color) {
        Draw.string(g, this.font, s, (this.width - Draw.width(this.font, s)) / 2, y, color);
    }

    // ------------------------------------------------------------------ dragging

    /** Top-most enabled module under the mouse (last in the list is drawn on top). */
    private Hud.Module pick(int mx, int my) {
        Hud.Module[] all = Hud.Module.values();
        for (int i = all.length - 1; i >= 0; i--) {
            Hud.Module m = all[i];
            if (!Hud.isEnabled(m)) {
                continue;
            }
            int[] size = Hud.size(m);
            if (Draw.in(mx, my, Hud.getX(m) - 2, Hud.getY(m) - 2, size[0] + 4, size[1] + 4)) {
                return m;
            }
        }
        return null;
    }

    private void moveTo(Hud.Module m, int mx, int my) {
        int[] size = Hud.size(m);
        int nx = Math.max(0, Math.min(this.width - size[0], mx - grabX));
        int ny = Math.max(0, Math.min(this.height - size[1], my - grabY));
        Hud.setPos(m, nx, ny);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int mx = (int) event.x();
            int my = (int) event.y();
            if (Draw.in(mx, my, resetX(), resetY(), resetW(), RESET_H)) {
                Config.resetPositions();
                return true;
            }
            Hud.Module m = pick(mx, my);
            if (m != null) {
                dragging = m;
                grabX = mx - Hud.getX(m);
                grabY = my - Hud.getY(m);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging != null && event.button() == 0) {
            moveTo(dragging, (int) event.x(), (int) event.y());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null && event.button() == 0) {
            moveTo(dragging, (int) event.x(), (int) event.y());
            dragging = null;
            Config.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    // ------------------------------------------------------------------ screen behavior

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(new MenuScreen());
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

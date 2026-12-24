package com.resurgence.client.ui;

import com.resurgence.client.Config;
import com.resurgence.client.glass.Glass;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Asks for one line of text in the look of the menu, and goes back to where it came from. */
public final class TextScreen extends Screen {
    private static final int W = 260;
    private static final int H = 104;
    private static final int BUTTON_W = 70;
    private static final int BUTTON_H = 18;

    private final Screen parent;
    private final String heading;
    private final String hint;
    private final int longest;
    private final Consumer<String> done;
    private String value;
    private int x, y;

    public TextScreen(Screen parent, String heading, String hint, String value, int longest, Consumer<String> done) {
        super(Component.literal(heading));
        this.parent = parent;
        this.heading = heading;
        this.hint = hint;
        this.value = value;
        this.longest = longest;
        this.done = done;
    }

    @Override
    protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        EditBox box = new EditBox(font, x + 22, y + 51, W - 44, 10, Component.literal(heading));
        box.setBordered(false);
        box.setMaxLength(longest);
        box.setValue(value);
        box.setResponder(s -> value = s);
        Theme t = Theme.byId(Config.get().theme);
        box.setTextColor(t.text() | 0xFF000000);
        box.setTextShadow(!t.glass() && !t.light());
        addRenderableOnly((g, mx, my, pt) -> draw(g, mx, my));
        addRenderableWidget(box);
        button(0, this::save);
        button(1, this::onClose);
        setInitialFocus(box);
    }

    private int buttonX(int i) {
        return x + W - 14 - (2 - i) * BUTTON_W - (1 - i) * 8;
    }

    private void button(int i, Runnable run) {
        addWidget(Button.builder(Component.literal(i == 0 ? "OK" : "Cancel"), b -> run.run()).bounds(buttonX(i), y + H - 28, BUTTON_W, BUTTON_H).build());
    }

    private void draw(GuiGraphics g, int mx, int my) {
        Theme t = Theme.byId(Config.get().theme);
        if (t.glass()) {
            Glass.draw(g, x, y, W, H, 14, t.glassLook().panel(), 1f);
        } else {
            Draw.roundRect(g, x, y, W, H, 14, t.panelBg() | 0xE0000000);
            Draw.roundOutline(g, x, y, W, H, 14, t.panelBorder());
        }
        Draw.string(g, font, Component.literal(SmallCaps.display(heading)).withStyle(ChatFormatting.BOLD), x + 14, y + 12, t.text());
        Draw.string(g, font, Draw.fit(font, SmallCaps.display(hint), W - 28), x + 14, y + 26, t.muted());
        Draw.roundRect(g, x + 14, y + 44, W - 28, 22, 6, t.field());
        for (int i = 0; i < 2; i++) {
            Draw.roundRect(g, buttonX(i), y + H - 28, BUTTON_W, BUTTON_H, BUTTON_H / 2, i == 0 ? t.accent() : t.pill());
            if (Draw.in(mx, my, buttonX(i), y + H - 28, BUTTON_W, BUTTON_H)) {
                Draw.roundRect(g, buttonX(i), y + H - 28, BUTTON_W, BUTTON_H, BUTTON_H / 2, t.veil(0x20));
            }
            String s = SmallCaps.display(i == 0 ? "OK" : "Cancel");
            Draw.string(g, font, s, buttonX(i) + (BUTTON_W - Draw.width(font, s)) / 2, y + H - 23, i == 0 ? t.accentText() : t.text());
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    private void save() {
        done.accept(value.strip());
        Config.save();
        onClose();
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

package com.resurgence.client.ui;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.account.Accounts;
import com.resurgence.client.media.MediaSource;
import com.resurgence.client.media.MediaTexture;
import com.resurgence.client.mixin.TitleScreenAccessor;
import com.resurgence.client.sky.Sky;
import com.resurgence.client.sky.SkyPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The main screen: the one of the game, with the logo, the splash texts and the background of this client and two
 * small buttons more. The game draws and places everything itself, so what other mods add to it (Mod Menu) is here too.
 */
public final class TitleMenu extends TitleScreen {
    /** Escapes, so the encoding of this file never matters. */
    public static final List<String> SPLASHES = List.of(
            "cicca questa citt\u00e0 non \u00e8 fatta per mostri come te",
            "Made by re della mace",
            "NoRiderReborn",
            "nenxitab",
            "TheLast1Standing");

    public static final String PICTURE = "picture";

    private static final MediaTexture picture = new MediaTexture("title", true);
    private static int lastSplash = -1;

    private Button menu;
    private Button account;
    private boolean arranged;

    private TitleMenu(boolean fading) {
        super(fading, new Logo());
    }

    /** The screen to open instead of another one. */
    public static Screen instead(Screen screen) {
        return screen != null && screen.getClass() == TitleScreen.class && Config.get().titleResurgence && !Minecraft.getInstance().isDemo()
                ? new TitleMenu(((TitleScreenAccessor) screen).resurgence$fading()) : screen;
    }

    // ------------------------------------------------------------------ logo and splash

    private static final class Logo extends LogoRenderer {
        private static final Identifier NAME = ResurgenceClient.id("textures/gui/title/resurgence.png");

        Logo() {
            super(false);
        }

        /** The name in the font of the menu, where the game has its own logo. */
        @Override
        public void renderLogo(GuiGraphics g, int width, float alpha, int y) {
            int color = ARGB.white(keepLogoThroughFade() ? 1f : alpha);
            g.blit(RenderPipelines.GUI_TEXTURED, NAME, width / 2 - 128, y, 0f, 0f, 256, 64, 256, 64, color);
        }
    }

    /** Any of them, but not the one of the last time again. */
    private static SplashRenderer splash() {
        int n = SPLASHES.size();
        int next = lastSplash < 0 ? ThreadLocalRandom.current().nextInt(n) : (lastSplash + 1 + ThreadLocalRandom.current().nextInt(n - 1)) % n;
        lastSplash = next;
        return new Splash(SPLASHES.get(next));
    }

    /** Drawn like the ones of the game, but a long one in two lines: in one it would be too small to read. */
    public static final class Splash extends SplashRenderer {
        private static final int LONG = 170;
        private final String text;

        public Splash(String text) {
            super(Component.literal(text).withColor(0xFFFF00));
            this.text = text;
        }

        @Override
        public void render(GuiGraphics g, int width, Font font, float alpha) {
            int middle = text.length() / 2, before = text.lastIndexOf(' ', middle), after = text.indexOf(' ', middle);
            int cut = before < 0 || after >= 0 && after - middle < middle - before ? after : before;
            if (cut < 0 || font.width(text) <= LONG) {
                super.render(g, width, font, alpha);
                return;
            }
            String first = text.substring(0, cut), second = text.substring(cut + 1);
            float beat = 1.8f - Math.abs((float) Math.sin(System.currentTimeMillis() % 1000L / 1000f * Math.PI * 2) * 0.1f);
            float scale = beat * 100f / (Math.max(font.width(first), font.width(second)) + 32);
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(width / 2f + 123f, 69f);
            pose.rotate((float) Math.toRadians(-20));
            pose.scale(scale, scale);
            int color = ARGB.color(alpha, 0xFFFF00);
            g.drawCenteredString(font, first, 0, -13, color);
            g.drawCenteredString(font, second, 0, -3, color);
            pose.popMatrix();
        }
    }

    // ------------------------------------------------------------------ buttons

    @Override
    protected void init() {
        TitleScreenAccessor title = (TitleScreenAccessor) (TitleScreen) this;
        if (title.resurgence$splash() == null) {
            title.resurgence$splash(splash());
        }
        super.init();
        arranged = false;
        menu = addRenderableWidget(new Small("Resurgence menu", () -> minecraft.setScreen(MenuScreen.over(this))) {
            @Override
            void picture(GuiGraphics g, int x, int y, float alpha) {
                Draw.icon(g, x + 4.5f, y + 4.5f, ARGB.white(alpha), Draw.PALETTE);
            }
        });
        account = addRenderableWidget(new Small("Accounts", () -> minecraft.setScreen(MenuScreen.accounts(this))) {
            @Override
            void picture(GuiGraphics g, int x, int y, float alpha) {
                User u = Minecraft.getInstance().getUser();
                PlayerFaceRenderer.draw(g, Accounts.skin(u.getProfileId(), u.getName()), x + 4, y + 4, 12, ARGB.white(alpha));
            }
        });
        account.setTooltip(Tooltip.create(Component.literal("Accounts: " + minecraft.getUser().getName())));
    }

    /** Next to the first two buttons, once other mods have moved them: at the first picture. */
    private void arrange() {
        arranged = true;
        int first = height / 4 + 48, second = first + 24;
        for (GuiEventListener e : children()) {
            if (e instanceof AbstractWidget w && w.getMessage().getContents() instanceof TranslatableContents t) {
                switch (t.getKey()) {
                    case "menu.singleplayer" -> first = w.getY();
                    case "menu.multiplayer" -> second = w.getY();
                    default -> { }
                }
            }
        }
        beside(menu, first);
        beside(account, second);
    }

    private void beside(Button b, int y) {
        int x = width / 2 - 124;
        b.setPosition(x, y);
        while (x > 24 && children().stream().anyMatch(e -> e != b && e instanceof AbstractWidget w && w.visible
                && w.getX() < b.getRight() && b.getX() < w.getRight() && w.getY() < b.getBottom() && b.getY() < w.getBottom())) {
            x -= 24;
            b.setPosition(x, y);
        }
    }

    /** A button of the game with a picture instead of a name. */
    private abstract static class Small extends Button {
        Small(String name, Runnable run) {
            super(0, 0, 20, 20, Component.literal(name), b -> run.run(), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(Component.literal(name)));
        }

        abstract void picture(GuiGraphics g, int x, int y, float alpha);

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float partial) {
            renderDefaultSprite(g);
            picture(g, getX(), getY(), alpha);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (!arranged) {
            arrange();
        }
        super.render(g, mx, my, partial);
    }

    // ------------------------------------------------------------------ background

    /** Every tick: the picture is only kept while there is no world. */
    public static void tickBackground() {
        Config c = Config.get();
        boolean wanted = c.titleResurgence && c.titleBackground.equals(PICTURE) && Minecraft.getInstance().level == null;
        picture.open(wanted ? c.titlePicture : "");
    }

    /** Chooses a file or link; nothing brings the panorama back. */
    public static void choose(String text) {
        Config c = Config.get();
        c.titlePicture = MediaSource.clean(text);
        c.titleBackground = c.titlePicture.isEmpty() ? "panorama" : PICTURE;
        Config.save();
    }

    public static String status() {
        Config c = Config.get();
        return !c.titlePicture.isEmpty() && (!c.titleBackground.equals(PICTURE) || Minecraft.getInstance().level != null)
                ? MediaSource.name(c.titlePicture) : picture.status();
    }

    /** Behind the main screen and all the others outside of a world. False: the panorama of the game is wanted. */
    public static boolean background(GuiGraphics g, int width, int height) {
        Config c = Config.get();
        if (!c.titleResurgence || Minecraft.getInstance().level != null) {
            return false;
        }
        SkyPreset sky = SkyPreset.byId(c.titleBackground);
        if (sky != null) {
            g.fill(0, 0, width, height, 0xFF05070C);
            Sky.preview(g, sky, 0, 0, width, height, 1f);
        } else if (c.titleBackground.equals(PICTURE) && !c.titlePicture.isEmpty() && !picture.failed()) {
            Identifier texture = picture.texture();
            g.fill(0, 0, width, height, 0xFF000000); // while it loads, and behind clear parts
            if (texture != null) {
                fill(g, texture, picture.width(), picture.height(), width, height);
            }
        } else {
            return false;
        }
        return true;
    }

    /** A little darker, so the text stays readable on a bright picture. */
    public static void dim(GuiGraphics g, int width, int height) {
        Config c = Config.get();
        if (c.titleResurgence && c.titleDim > 0 && Minecraft.getInstance().level == null) {
            g.fill(0, 0, width, height, c.titleDim * 255 / 100 << 24);
        }
    }

    /** The whole screen, cut at the sides that are too long. */
    private static void fill(GuiGraphics g, Identifier texture, int w, int h, int width, int height) {
        float scale = Math.max((float) width / w, (float) height / h);
        int wide = Math.max(width, Math.round(w * scale)), high = Math.max(height, Math.round(h * scale));
        g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, (wide - width) / 2f, (high - height) / 2f, width, height, wide, high);
    }
}

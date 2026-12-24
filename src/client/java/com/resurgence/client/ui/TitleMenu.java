package com.resurgence.client.ui;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.account.Accounts;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.media.MediaSource;
import com.resurgence.client.media.MediaTexture;
import com.resurgence.client.mixin.TitleScreenAccessor;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.sky.Sky;
import com.resurgence.client.sky.SkyPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The main screen: the name, one column of buttons, the player at the right, the account in the corner. The buttons are
 * still the ones of the game and of other mods (Mod Menu): they are only moved and drawn in another way.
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
    public static final String WAVES = "waves";

    private static final int ROW_W = 160, ROW_H = 18, STEP = 21, GAP = 7;
    private static final int NAME_W = 192, NAME_H = 30;
    /** Top of the name. */
    private static int nameY;

    private static final MediaTexture picture = new MediaTexture("title", true);
    private static int lastSplash = -1;

    private final Set<AbstractWidget> rows = new HashSet<>();
    private final Set<AbstractWidget> tiles = new HashSet<>();
    private Button menu;
    private Button account;
    private PlayerSkinWidget player;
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
        /** Where the second half of the name begins, in the picture of 256 x 40 (see tools/MakeLogo). */
        private static final int HALF = 125;

        Logo() {
            super(false);
        }

        /** The name, its second half in the chosen color. */
        @Override
        public void renderLogo(GuiGraphics g, int width, float alpha, int y) {
            float a = keepLogoThroughFade() ? 1f : alpha;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate((width - NAME_W) / 2f, nameY);
            pose.scale(NAME_W / 256f, NAME_W / 256f);
            g.blit(RenderPipelines.GUI_TEXTURED, NAME, 0, 0, 0f, 0f, HALF, 40, 256, 40, ARGB.white(a));
            g.blit(RenderPipelines.GUI_TEXTURED, NAME, HALF, 0, HALF, 0f, 256 - HALF, 40, 256, 40, ARGB.color(a, Config.get().titleColor));
            pose.popMatrix();
        }
    }

    /** Any of them, but not the one of the last time again. */
    private static SplashRenderer splash() {
        int n = SPLASHES.size();
        int next = lastSplash < 0 ? ThreadLocalRandom.current().nextInt(n) : (lastSplash + 1 + ThreadLocalRandom.current().nextInt(n - 1)) % n;
        lastSplash = next;
        return new Splash(SPLASHES.get(next));
    }

    /** One straight line below the name: across it, as in the game, it would cover the letters. */
    public static final class Splash extends SplashRenderer {
        private final String text;

        public Splash(String text) {
            super(Component.literal(text));
            this.text = text;
        }

        @Override
        public void render(GuiGraphics g, int width, Font font, float alpha) {
            Draw.string(g, font, text, (width - Draw.width(font, text)) / 2, nameY + NAME_H + 2, ARGB.color(alpha * 0.7f, 0xFFFFFF));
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
        // The small pictures of Realms news stand where the game has its Realms button, which is somewhere else here.
        title.resurgence$realms(null);
        arranged = false;
        rows.clear();
        tiles.clear();
        menu = addRenderableWidget(Button.builder(Component.literal("Resurgence"), b -> minecraft.setScreen(MenuScreen.over(this))).build());
        account = addRenderableWidget(new AccountButton(() -> minecraft.setScreen(MenuScreen.accounts(this))));
        player = null;
        int free = (width - ROW_W) / 2, w = Math.min(free - 16, height / 2);
        if (Config.get().titlePlayer && w >= 50) {
            player = addRenderableWidget(new PlayerSkinWidget(w, Math.min(height * 3 / 4, w * 2), minecraft.getEntityModels(), TitleMenu::skin));
            player.setPosition(width - free / 2 - w / 2, (height - player.getHeight()) / 2 + 8);
        }
    }

    private static PlayerSkin skin() {
        User u = Minecraft.getInstance().getUser();
        return StreamerMode.hideSkins() ? DefaultPlayerSkin.get(u.getProfileId())
                : Looks.skin(u.getProfileId(), Accounts.skin(u.getProfileId(), u.getName()));
    }

    private static boolean named(AbstractWidget w, String key) {
        return w.getMessage().getContents() instanceof TranslatableContents t && t.getKey().equals(key);
    }

    /** At the first picture, once other mods have added their buttons: wide ones in the column, small ones in the corner. */
    private void arrange() {
        arranged = true;
        account.setPosition(width - account.getWidth() - 6, 6); // Mod Menu moves everything a little
        List<AbstractWidget> column = new ArrayList<>();
        int small = 0;
        for (GuiEventListener e : children()) {
            if (!(e instanceof AbstractButton b) || !b.visible || b == account || b == menu || b instanceof PlainTextButton) {
                continue;
            }
            if (b.getWidth() >= 60) {
                column.add(b);
            } else if (b.getWidth() <= 24) {
                b.setPosition(6 + small++ * 23, height - 34);
                tiles.add(b);
            }
        }
        column.sort(Comparator.<AbstractWidget>comparingInt(AbstractWidget::getY).thenComparingInt(AbstractWidget::getX));
        int options = 0;
        while (options < column.size() && !named(column.get(options), "menu.options")) {
            options++;
        }
        column.add(Math.min(options + 1, column.size()), menu);
        rows.addAll(column);

        int above = NAME_H + 20, bottom = 14;
        int step = Math.min(STEP, (height - above - bottom - GAP - 4) / column.size());
        int high = Math.min(ROW_H, step - 1);
        nameY = Math.max(4, (height - above - GAP - step * column.size()) / 2 - 4);
        int y = nameY + above;
        for (int i = 0; i < column.size(); i++) {
            y += i == options ? GAP : 0;
            column.get(i).setRectangle(ROW_W, high, (width - ROW_W) / 2, y);
            y += step;
        }
    }

    // ------------------------------------------------------------------ how they look

    private static void plate(GuiGraphics g, AbstractWidget b, float alpha) {
        boolean on = b.active && b.isHoveredOrFocused();
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight(), color = Config.get().titleColor;
        Draw.roundRect(g, x, y, w, h, 4, ARGB.color(alpha * 0.72f, 0x10151E));
        if (on) {
            Draw.roundRect(g, x, y, w, h, 4, ARGB.color(alpha * 0.22f, color));
        }
        Draw.roundOutline(g, x, y, w, h, 4, on ? ARGB.color(alpha * 0.9f, color) : ARGB.color(alpha * 0.16f, 0xFFFFFF));
    }

    /** Draws a button of the column. False: it is none. */
    public static boolean row(AbstractButton b, GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof TitleMenu t) || !t.rows.contains(b)) {
            return false;
        }
        float alpha = b.getAlpha();
        plate(g, b, alpha);
        String text = Draw.fit(mc.font, b.getMessage().getString(), b.getWidth() - 10);
        Draw.string(g, mc.font, text, b.getX() + (b.getWidth() - Draw.width(mc.font, text)) / 2, b.getY() + (b.getHeight() - 8) / 2,
                ARGB.color(alpha * (b.active ? 1f : 0.4f), 0xFFFFFF));
        return true;
    }

    /** Draws what is behind the picture of a small button. False: it is none of this screen. */
    public static boolean tile(AbstractButton b, GuiGraphics g) {
        if (!(Minecraft.getInstance().screen instanceof TitleMenu t) || !t.tiles.contains(b)) {
            return false;
        }
        plate(g, b, b.getAlpha());
        return true;
    }

    /** The face and the name of the account that is in use. */
    private static final class AccountButton extends Button {
        AccountButton(Runnable run) {
            super(0, 0, 0, ROW_H, Component.literal("Accounts"), b -> run.run(), DEFAULT_NARRATION);
            Minecraft mc = Minecraft.getInstance();
            setWidth(Draw.width(mc.font, mc.getUser().getName()) + 26);
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderContents(GuiGraphics g, int mx, int my, float partial) {
            plate(g, this, alpha);
            PlayerFaceRenderer.draw(g, skin(), getX() + 4, getY() + 3, 12, ARGB.white(alpha));
            Minecraft mc = Minecraft.getInstance();
            Draw.string(g, mc.font, mc.getUser().getName(), getX() + 20, getY() + 5, ARGB.white(alpha));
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

    /** Chooses a file or link; nothing brings the waves back. */
    public static void choose(String text) {
        Config c = Config.get();
        c.titlePicture = MediaSource.clean(text);
        c.titleBackground = c.titlePicture.isEmpty() ? WAVES : PICTURE;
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
        if (c.titleBackground.equals(WAVES)) {
            g.fillGradient(0, 0, width, height, 0xFF0B0E14, 0xFF07090D);
            TitleWaves.draw(g, width, height, c.titleColor, c.titleSparks);
        } else if (sky != null) {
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

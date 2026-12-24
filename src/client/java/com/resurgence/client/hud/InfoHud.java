package com.resurgence.client.hud;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.modules.ChatTimestamps;
import com.resurgence.client.modules.Combo;
import com.resurgence.client.modules.Motion;
import com.resurgence.client.modules.Session;
import com.resurgence.client.ui.Draw;
import com.resurgence.client.ui.HudEditScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The small information boxes: totems, combo, coordinates, ping, direction, speed, clock and session timer. */
public final class InfoHud {
    private InfoHud() {}

    public static final String[] DIRECTION_STYLES = {"Compass", "Text"};
    public static final String[] SPEED_UNITS = {"m/s", "km/h"};
    public static final String[] CLOCK_SOURCES = {"Real time", "Minecraft"};

    static final List<Hud.Module> MODULES = List.of(Hud.Module.TOTEMS, Hud.Module.COMBO, Hud.Module.COORDS,
            Hud.Module.PING, Hud.Module.DIRECTION, Hud.Module.SPEED, Hud.Module.CLOCK, Hud.Module.SESSION);

    private static final String[] WINDS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final String[] WIND_NAMES = {"North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest"};

    private static final int PAD_X = 6;
    private static final int PAD_Y = 4;
    private static final int GAP = 4;
    private static final int LINE = 11;
    private static final int ITEM = 16;
    private static final int ITEM_H = 20;
    private static final int COMPASS_W = 130;
    private static final float DEGREE = 1.2f; // GUI pixels per degree

    /** The number beside the totem, or under it. */
    private static final HudGrid.Space TOTEM_SPACE = new HudGrid.Space(PAD_X, 2, 0, 0);
    /** A compass narrower than this shows nothing useful. */
    private static final float COMPASS_MIN = 60;

    /** The texts change at most once per tick, so they are not built again for every frame. */
    private static final Map<Hud.Module, List<HudText.Line>> LINES = new EnumMap<>(Hud.Module.class);

    /** Called when a setting changes what is in the boxes. */
    static void changed() {
        LINES.clear();
    }

    public static void tick() {
        LINES.clear();
    }

    static void register() {
        for (Hud.Module m : MODULES) {
            HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
                    ResurgenceClient.id(m.name().toLowerCase(Locale.ROOT)), (g, delta) -> {
                        if (Hud.isEnabled(m) && !hidden(m) && !(Minecraft.getInstance().screen instanceof HudEditScreen)) {
                            draw(g, m, Hud.getX(m), Hud.getY(m));
                        }
                    });
        }
    }

    private static boolean hidden(Hud.Module m) {
        Config c = Config.get();
        return (m == Hud.Module.COORDS && com.resurgence.client.modules.StreamerMode.hideCoords())
                || (m == Hud.Module.TOTEMS && c.totemHideEmpty && totems() == 0)
                || (m == Hud.Module.COMBO && c.comboHideEmpty && Combo.count() == 0);
    }

    // ------------------------------------------------------------------ drawing

    private static HudGrid totemGrid(float w, float h) {
        Font font = Minecraft.getInstance().font;
        int text = Math.max(font.width("00"), font.width(totemText()));
        return HudGrid.best(1, new int[][]{{ITEM + GAP + text, ITEM}, {Math.max(ITEM, text), ITEM + 1 + font.lineHeight}}, TOTEM_SPACE, w, h);
    }

    static float contentScale(Hud.Module m, float w, float h) {
        return m == Hud.Module.TOTEMS ? totemGrid(w, h).scale()
                : compass(m) ? Math.min(w / COMPASS_MIN, h / base(m)[1]) : HudText.grid(lines(m), w, h).scale();
    }

    /** A box of another shape: the lines and the totem arrange themselves, the compass shows more or less of the circle. */
    private static void drawShaped(GuiGraphics g, Hud.Module m, int x, int y, int[] own) {
        boolean compass = compass(m);
        if (m != Hud.Module.TOTEMS && !compass) {
            HudText.draw(g, x, y, own, lines(m), background(m));
            return;
        }
        if (background(m)) {
            HudKit.box(g, x, y, own[0], own[1], 3, Hud.BG);
        }
        float scale = contentScale(m, own[0], own[1]);
        HudKit.push(g, x, y, scale);
        Font font = Minecraft.getInstance().font;
        if (compass) {
            g.pose().translate(0f, (own[1] / scale - base(m)[1]) / 2);
            drawCompass(g, font, 0, 0, own[0] / scale);
        } else {
            HudGrid grid = totemGrid(own[0], own[1]);
            boolean under = grid.tile() == 1;
            String n = totemText();
            g.pose().translate(grid.x(0), grid.y(0));
            g.renderItem(Items.TOTEM_OF_UNDYING.getDefaultInstance(), under ? (grid.tileW() - ITEM) / 2 : 0, 0);
            g.drawString(font, n, under ? (grid.tileW() - font.width(n)) / 2 : grid.tileW() - font.width(n), under ? ITEM + 1 : 4,
                    totems() == 0 ? Hud.BAD : Hud.WHITE, true);
        }
        HudKit.pop(g);
    }

    /** In the normal shape at 100%. */
    static int[] base(Hud.Module m) {
        Font font = Minecraft.getInstance().font;
        if (m == Hud.Module.TOTEMS) {
            return new int[]{PAD_X + ITEM + GAP + Math.max(font.width("00"), font.width(totemText())) + PAD_X, ITEM_H};
        }
        if (compass(m)) {
            return new int[]{COMPASS_W, PAD_Y * 2 + font.lineHeight + (Config.get().directionDegrees ? LINE : 0)};
        }
        List<HudText.Line> lines = lines(m);
        int w = 0;
        for (HudText.Line l : lines) {
            w = Math.max(w, font.width(l.label()) + GAP + Math.max(font.width(l.sample()), font.width(l.value())));
        }
        return new int[]{PAD_X * 2 + w, PAD_Y * 2 + font.lineHeight + (lines.size() - 1) * LINE};
    }

    static void draw(GuiGraphics g, Hud.Module m, int x, int y) {
        int[] own = Hud.shape(m);
        if (own != null) {
            drawShaped(g, m, x, y, own);
            return;
        }
        HudKit.push(g, x, y, Hud.scale(m));
        content(g, m, 0, 0);
        HudKit.pop(g);
    }

    private static void content(GuiGraphics g, Hud.Module m, int x, int y) {
        Font font = Minecraft.getInstance().font;
        int[] size = base(m);
        if (background(m)) {
            HudKit.box(g, x, y, size[0], size[1], 3, Hud.BG);
        }
        if (m == Hud.Module.TOTEMS) {
            g.renderItem(Items.TOTEM_OF_UNDYING.getDefaultInstance(), x + PAD_X, y + 2);
            String n = totemText();
            g.drawString(font, n, x + size[0] - PAD_X - font.width(n), y + 6, totems() == 0 ? Hud.BAD : Hud.WHITE, true);
        } else if (compass(m)) {
            drawCompass(g, font, x, y, COMPASS_W);
        } else {
            int ty = y + PAD_Y;
            for (HudText.Line l : lines(m)) {
                g.drawString(font, l.label(), x + PAD_X, ty, Hud.LABEL, true);
                g.drawString(font, l.value(), x + size[0] - PAD_X - font.width(l.value()), ty, l.color(), true);
                ty += LINE;
            }
        }
    }

    /** A strip that slides under a mark in the middle. */
    private static void drawCompass(GuiGraphics g, Font font, int x, int y, float width) {
        float heading = heading();
        float middle = x + width / 2f;
        float reach = width / 2f - 8;
        var pose = g.pose();
        for (int d = 0; d < 360; d += 15) {
            float dx = Mth.wrapDegrees(d - heading) * DEGREE;
            float fade = 1f - Math.abs(dx) / reach;
            if (fade <= 0.05f) {
                continue;
            }
            int alpha = Math.round(255 * Math.min(1f, fade * 2f)) << 24;
            pose.pushMatrix();
            pose.translate(middle + dx, (float) y);
            if (d % 45 == 0) {
                String s = WINDS[d / 45];
                pose.translate(-font.width(s) / 2f, 0f);
                g.drawString(font, s, 0, PAD_Y + 1, alpha | (d % 90 == 0 ? Hud.WHITE : Hud.LABEL) & 0xFFFFFF, true);
            } else {
                g.fill(0, PAD_Y + 3, 1, PAD_Y + 7, alpha | Hud.LABEL & 0xFFFFFF);
            }
            pose.popMatrix();
        }
        int mx = Math.round(middle);
        g.fill(mx - 1, y + 1, mx + 1, y + 4, Hud.ACCENT);
        if (Config.get().directionDegrees) {
            String s = degrees(heading);
            g.drawString(font, s, mx - font.width(s) / 2, y + PAD_Y + LINE + 1, Hud.WHITE, true);
        }
    }

    // ------------------------------------------------------------------ values

    private static boolean compass(Hud.Module m) {
        return m == Hud.Module.DIRECTION && Config.get().directionStyle == 0;
    }

    private static boolean background(Hud.Module m) {
        Config c = Config.get();
        return switch (m) {
            case TOTEMS -> c.totemBackground;
            case COMBO -> c.comboBackground;
            case COORDS -> c.coordsBackground;
            case PING -> c.pingBackground;
            case DIRECTION -> c.directionBackground;
            case SPEED -> c.speedBackground;
            case CLOCK -> c.clockBackground;
            default -> c.sessionBackground;
        };
    }

    private static List<HudText.Line> lines(Hud.Module m) {
        return LINES.computeIfAbsent(m, InfoHud::build);
    }

    private static List<HudText.Line> build(Hud.Module m) {
        Config c = Config.get();
        return switch (m) {
            case COMBO -> List.of(new HudText.Line("Combo", Integer.toString(Combo.count()), "00"));
            case COORDS -> coords(c);
            case PING -> List.of(ping(c));
            case DIRECTION -> List.of(new HudText.Line("Facing", directionText(heading(), c.directionDegrees),
                    c.directionDegrees ? "Northeast 000\u00b0" : "Northeast"));
            case SPEED -> List.of(new HudText.Line("Speed", speedText(Motion.speed(c.speedVertical), c.speedUnit), speedText(20, c.speedUnit)));
            case CLOCK -> {
                LocalTime t = c.clockSource == 0 ? LocalTime.now() : gameTime(dayTime());
                boolean seconds = c.clockSource == 0 && c.clockSeconds; // a Minecraft second is shorter than a tick
                String s = ChatTimestamps.format(t, c.clock24h, seconds);
                yield List.of(new HudText.Line("Time", s, s));
            }
            default -> List.of(new HudText.Line("Session", Session.text(c.sessionSince), "0:00:00"));
        };
    }

    private static List<HudText.Line> coords(Config c) {
        LocalPlayer p = Minecraft.getInstance().player;
        double x = p == null ? 0 : p.getX();
        double y = p == null ? 64 : p.getY();
        double z = p == null ? 0 : p.getZ();
        List<HudText.Line> l = new ArrayList<>();
        if (c.coordsOneLine && Hud.shape(Hud.Module.COORDS) == null) { // a shape of your own puts them where there is room
            l.add(new HudText.Line("XYZ", coord(x, c) + " " + coord(y, c) + " " + coord(z, c), ""));
        } else {
            String sample = coord(-1000, c);
            l.add(new HudText.Line("X", coord(x, c), sample));
            l.add(new HudText.Line("Y", coord(y, c), sample));
            l.add(new HudText.Line("Z", coord(z, c), sample));
        }
        if (p == null) {
            return l;
        }
        if (c.coordsOther) {
            var dim = p.level().dimension();
            if (dim == Level.OVERWORLD) {
                l.add(new HudText.Line("Nether", Mth.floor(x / 8) + " " + Mth.floor(z / 8), ""));
            } else if (dim == Level.NETHER) {
                l.add(new HudText.Line("Overworld", Mth.floor(x * 8) + " " + Mth.floor(z * 8), ""));
            }
        }
        if (c.coordsBiome) {
            String biome = p.level().getBiome(p.blockPosition()).unwrapKey()
                    .map(k -> net.minecraft.network.chat.Component.translatable(k.identifier().toLanguageKey("biome")).getString())
                    .orElse("?");
            l.add(new HudText.Line("Biome", biome, ""));
        }
        return l;
    }

    /** Rounded down like F3, so a block and its coordinates always agree. */
    private static String coord(double v, Config c) {
        return c.coordsDecimals ? String.format(Locale.ROOT, "%.1f", Math.floor(v * 10) / 10) : Integer.toString(Mth.floor(v));
    }

    private static HudText.Line ping(Config c) {
        Minecraft mc = Minecraft.getInstance();
        var info = mc.player == null ? null : mc.player.connection.getPlayerInfo(mc.player.getUUID());
        if (info == null) {
            return new HudText.Line("Ping", "- ms", "000 ms");
        }
        int ms = info.getLatency();
        int color = !c.pingColor ? Hud.WHITE : ms < 80 ? Hud.GOOD : ms < 160 ? Hud.OK : Hud.BAD;
        return new HudText.Line("Ping", ms + " ms", "000 ms", color);
    }

    private static int totems() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? 0 : p.getInventory().countItem(Items.TOTEM_OF_UNDYING); // off hand included
    }

    private static String totemText() {
        return Integer.toString(totems());
    }

    private static long dayTime() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getLevelData().getDayTime(); // the real one, also with a time of your own
    }

    /** Day time 0 is six in the morning. */
    static LocalTime gameTime(long ticks) {
        long t = Math.floorMod(ticks + 6000, 24000L);
        return LocalTime.of((int) (t / 1000), (int) (t % 1000 * 60 / 1000));
    }

    static String speedText(double metresPerSecond, int unit) {
        return String.format(Locale.ROOT, "%.1f %s", unit == 0 ? metresPerSecond : metresPerSecond * 3.6, SPEED_UNITS[unit]);
    }

    /** 0 = north, 90 = east. */
    private static float heading() {
        var camera = Minecraft.getInstance().player;
        return camera == null ? 0f : heading(camera.getYRot());
    }

    static float heading(float yRot) {
        return Mth.positiveModulo(yRot + 180f, 360f);
    }

    static String directionText(float heading, boolean degrees) {
        String name = WIND_NAMES[Math.round(heading / 45f) % 8];
        return degrees ? name + " " + degrees(heading) : name;
    }

    private static String degrees(float heading) {
        return Math.round(heading) % 360 + "\u00b0";
    }
}

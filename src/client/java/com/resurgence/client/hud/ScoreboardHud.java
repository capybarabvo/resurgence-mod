package com.resurgence.client.hud;

import com.resurgence.client.Config;
import com.resurgence.client.ui.HudEditScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The server's sidebar in a movable, scalable box. While the module is off the vanilla one is drawn. */
public final class ScoreboardHud {
    private ScoreboardHud() {}

    private static final int PAD = 4;
    private static final int LINE = 9;
    private static final int MAX_LINES = 15;

    /** Same order as the vanilla sidebar. */
    private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value).reversed()
            .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

    private record Line(Component name, Component score, int scoreWidth) {}

    private record Board(Component title, List<Line> lines, int w, int h) {}

    static void register() {
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, vanilla -> (HudElement) (g, delta) -> {
            if (Config.get().scoreboardEnabled) {
                render(g, delta);
            } else {
                vanilla.render(g, delta);
            }
        });
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (Config.get().scoreboardHide || mc.player == null || mc.screen instanceof HudEditScreen) {
            return;
        }
        Objective o = objective(mc);
        if (o == null) {
            return;
        }
        Board b = read(o, mc.font);
        int[] size = scaled(b);
        g.nextStratum(); // like the vanilla sidebar: above the rest of the HUD
        Config c = Config.get();
        draw(g, mc.font, b, Hud.fitX(c.scoreboardX, size[0]), Hud.fitY(c.scoreboardY, size[1]));
    }

    /** For the Edit HUD screen: the real sidebar, or a sample when there is none. */
    static int[] base() {
        Board b = preview();
        return new int[]{b.w(), b.h()};
    }

    static void drawPreview(GuiGraphics g, int x, int y) {
        draw(g, Minecraft.getInstance().font, preview(), x, y);
    }

    // ------------------------------------------------------------------ content

    private static Objective objective(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        Scoreboard sb = mc.level.getScoreboard();
        PlayerTeam team = sb.getPlayersTeam(mc.player.getScoreboardName());
        if (team != null) {
            DisplaySlot slot = DisplaySlot.teamColorToSlot(team.getColor());
            Objective own = slot == null ? null : sb.getDisplayObjective(slot);
            if (own != null) {
                return own;
            }
        }
        return sb.getDisplayObjective(DisplaySlot.SIDEBAR);
    }

    private static Board read(Objective o, Font font) {
        Scoreboard sb = o.getScoreboard();
        NumberFormat format = o.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        List<Line> lines = new ArrayList<>(MAX_LINES);
        sb.listPlayerScores(o).stream().filter(e -> !e.isHidden()).sorted(ORDER).limit(MAX_LINES).forEach(e -> {
            Component score = e.formatValue(format);
            lines.add(new Line(PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), e.ownerName()),
                    score, font.width(score)));
        });
        return board(o.getDisplayName(), lines, font);
    }

    private static Board board(Component title, List<Line> lines, Font font) {
        boolean numbers = Config.get().scoreboardNumbers;
        int w = font.width(title);
        int gap = font.width(": ");
        for (Line l : lines) {
            w = Math.max(w, font.width(l.name()) + (numbers && l.scoreWidth() > 0 ? gap + l.scoreWidth() : 0));
        }
        return new Board(title, lines, w + PAD * 2, PAD * 2 + LINE + 2 + lines.size() * LINE);
    }

    private static Board preview() {
        Minecraft mc = Minecraft.getInstance();
        Objective o = objective(mc);
        if (o != null) {
            return read(o, mc.font);
        }
        List<Line> lines = new ArrayList<>();
        for (int i = 5; i > 0; i--) {
            Component score = Component.literal(Integer.toString(i)).withStyle(ChatFormatting.RED);
            lines.add(new Line(Component.literal("Player " + (6 - i)), score, mc.font.width(score)));
        }
        return board(Component.literal("Scoreboard"), lines, mc.font);
    }

    // ------------------------------------------------------------------ drawing

    private static int[] scaled(Board b) {
        int[] own = Hud.shape(Hud.Module.SCOREBOARD);
        int s = Hud.scale(Hud.Module.SCOREBOARD);
        return own != null ? own : new int[]{HudKit.scaled(b.w(), s), HudKit.scaled(b.h(), s)};
    }

    /** In a shape of your own the names and scores move apart, and the lines too. */
    private static void draw(GuiGraphics g, Font font, Board b, int x, int y) {
        Config c = Config.get();
        int[] size = scaled(b);
        HudKit.panel(g, x, y, size[0], size[1], c.scoreboardBackground, c.scoreboardOpacity);
        float scale = Hud.shape(Hud.Module.SCOREBOARD) == null ? c.scoreboardScale / 100f
                : Math.min(size[0] / (float) b.w(), size[1] / (float) b.h());
        int w = Math.max(b.w(), Math.round(size[0] / scale));
        float line = LINE + Math.max(0f, size[1] / scale - b.h()) / (b.lines().size() + 1);
        HudKit.push(g, x, y, scale);
        g.drawString(font, b.title(), (w - font.width(b.title())) / 2, PAD + Math.round((line - LINE) / 2), HudKit.WHITE, c.scoreboardShadow);
        float next = PAD + line + 2 + (line - LINE) / 2;
        for (Line l : b.lines()) {
            int ly = Math.round(next);
            g.drawString(font, l.name(), PAD, ly, HudKit.WHITE, c.scoreboardShadow);
            if (c.scoreboardNumbers) {
                g.drawString(font, l.score(), w - PAD - l.scoreWidth(), ly, HudKit.WHITE, c.scoreboardShadow);
            }
            next += line;
        }
        HudKit.pop(g);
    }
}

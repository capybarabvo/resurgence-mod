package com.resurgence.client.hud;

import com.resurgence.client.Config;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Active potion effects: icon, level and time left (normal) or a duration bar (mini). */
public final class PotionHud {
    private PotionHud() {}

    private static final int PAD = 4;
    private static final int ICON = 18;
    /** A shape of your own has room for this many at least, so that one effect alone is not drawn huge. */
    private static final int ROOM = 2;
    private static final int BASE_GAP = 5; // the gap option (-5..5) is added to this, so tiles never overlap
    private static final String[] ROMAN = {"II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};

    /** Sample effects for the Edit HUD screen when the player has none. */
    private static List<MobEffectInstance> samples() {
        return List.of(
                new MobEffectInstance(MobEffects.REGENERATION, 900, 1),
                new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 3600, 0));
    }

    private static List<MobEffectInstance> effects(boolean preview) {
        Config c = Config.get();
        Minecraft mc = Minecraft.getInstance();
        List<MobEffectInstance> out = new ArrayList<>();
        if (mc.player != null) {
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                if ((c.potionHudShowHidden || e.showIcon())
                        && !c.potionHudHiddenEffects.contains(e.getEffect().getRegisteredName())) {
                    out.add(e);
                }
            }
        }
        if (preview && (out.isEmpty() || out.size() < ROOM && Hud.shape(Hud.Module.POTIONS) != null)) {
            for (MobEffectInstance e : samples()) {
                if (out.size() < ROOM && out.stream().noneMatch(o -> o.getEffect().equals(e.getEffect()))) {
                    out.add(e);
                }
            }
        }
        if (out.size() < 2) {
            return out;
        }
        // Longest first; the name keeps equal durations from swapping places.
        out.sort(Comparator.<MobEffectInstance>comparingInt(
                        e -> e.isInfiniteDuration() ? Integer.MAX_VALUE : e.getDuration()).reversed()
                .thenComparing(e -> e.getEffect().getRegisteredName()));
        return out;
    }

    private static String time(MobEffectInstance e) {
        Minecraft mc = Minecraft.getInstance();
        float tickRate = mc.level == null ? 20f : mc.level.tickRateManager().tickrate();
        return MobEffectUtil.formatDuration(e, 1f, tickRate).getString();
    }

    /** Time left of every effect, or nothing in mini mode, which has no text. */
    private static String[] times(List<MobEffectInstance> list) {
        String[] out = new String[Config.get().potionHudMini ? 0 : list.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = time(list.get(i));
        }
        return out;
    }

    private static String level(MobEffectInstance e, boolean allLevels) {
        int level = e.getAmplifier() + 1;
        if (level <= 1) {
            return "";
        }
        if (level <= 9) {
            return ROMAN[level - 2];
        }
        return allLevels ? Integer.toString(level) : "\u221e";
    }

    /** Unscaled size of one effect: the time beside the icon, or under it. */
    private static int[][] tiles(Font font, String[] times) {
        if (Config.get().potionHudMini) {
            return new int[][]{{ICON, ICON + 4}};
        }
        int textW = font.width("00:00");
        for (String time : times) {
            textW = Math.max(textW, font.width(time));
        }
        return new int[][]{{ICON + 4 + textW, ICON}, {Math.max(ICON, textW), ICON + 2 + font.lineHeight}};
    }

    private static HudGrid grid(int count, String[] times, int[] own) {
        Config c = Config.get();
        int[][] tiles = tiles(Minecraft.getInstance().font, times);
        int gap = BASE_GAP + c.potionHudGap;
        HudGrid.Space space = new HudGrid.Space(PAD, PAD, gap, gap);
        if (own != null) {
            return HudGrid.best(Math.max(count, ROOM), tiles, space, own[0], own[1]);
        }
        return HudGrid.fixed(count, c.potionHudHorizontal ? count : 1, tiles, c.potionHudHorizontal ? tiles.length - 1 : 0, space, c.potionHudScale / 100f);
    }

    static float contentScale(float w, float h) {
        List<MobEffectInstance> list = effects(true);
        return grid(list.size(), times(list), new int[]{Math.round(w), Math.round(h)}).scale();
    }

    static int[] base() {
        List<MobEffectInstance> list = effects(true);
        if (list.isEmpty()) {
            return new int[]{0, 0};
        }
        HudGrid grid = grid(list.size(), times(list), null);
        return new int[]{Math.round(grid.w()), Math.round(grid.h())};
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Config c = Config.get();
        if (!c.potionHudEnabled || HudKit.hidden(c.potionHudShowWithDebug)) {
            return;
        }
        draw(g, c.potionHudX, c.potionHudY, false); // draw() keeps the stored position on screen
    }

    static void draw(GuiGraphics g, int x, int y, boolean preview) {
        Config c = Config.get();
        List<MobEffectInstance> list = effects(preview);
        if (list.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        String[] times = times(list);
        HudGrid grid = grid(list.size(), times, Hud.shape(Hud.Module.POTIONS));
        int w = grid.width(list.size());
        int h = grid.height(list.size());
        x = Hud.fitX(x, w);
        y = Hud.fitY(y, h);
        HudKit.panel(g, x, y, w, h, c.potionHudBackground, c.potionHudOpacity);

        HudKit.push(g, x, y, grid.scale());
        var pose = g.pose();
        for (int i = 0; i < list.size(); i++) {
            MobEffectInstance e = list.get(i);
            pose.pushMatrix();
            pose.translate(grid.x(i), grid.y(i));
            int ix = grid.tile() == 1 ? (grid.tileW() - ICON) / 2 : 0;

            g.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(e.getEffect()), ix, 0, ICON, ICON);
            String level = level(e, c.potionHudAllLevels);
            if (!level.isEmpty()) {
                g.drawString(font, level, ix + ICON - font.width(level) + 1, -1, HudKit.WHITE, true);
            }

            if (c.potionHudMini) {
                float left = e.isInfiniteDuration() ? 1f
                        : Math.min(1f, e.getDuration() / (c.potionHudBarSeconds * 20f));
                int color = e.getEffect().value().getColor() | 0xFF000000;
                g.fill(ix, ICON + 2, ix + ICON, ICON + 4, 0x50000000);
                g.fill(ix, ICON + 2, ix + Math.max(1, Math.round(ICON * left)), ICON + 4, color);
            } else {
                String time = times[i];
                if (grid.tile() == 1) {
                    g.drawString(font, time, (grid.tileW() - font.width(time)) / 2, ICON + 2, HudKit.WHITE, true);
                } else {
                    g.drawString(font, time, ICON + 4, 5, HudKit.WHITE, true);
                }
            }
            pose.popMatrix();
        }
        HudKit.pop(g);
    }
}

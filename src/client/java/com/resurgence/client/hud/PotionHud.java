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
        // Longest first; the name keeps equal durations from swapping places.
        out.sort(Comparator.<MobEffectInstance>comparingInt(
                        e -> e.isInfiniteDuration() ? Integer.MAX_VALUE : e.getDuration()).reversed()
                .thenComparing(e -> e.getEffect().getRegisteredName()));
        return preview && out.isEmpty() ? samples() : out;
    }

    private static String time(MobEffectInstance e) {
        Minecraft mc = Minecraft.getInstance();
        float tickRate = mc.level == null ? 20f : mc.level.tickRateManager().tickrate();
        return MobEffectUtil.formatDuration(e, 1f, tickRate).getString();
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

    /** Unscaled size of one effect. */
    private static int[] tile(Font font, List<MobEffectInstance> list) {
        Config c = Config.get();
        if (c.potionHudMini) {
            return new int[]{ICON, ICON + 4};
        }
        int textW = font.width("00:00");
        for (MobEffectInstance e : list) {
            textW = Math.max(textW, font.width(time(e)));
        }
        return c.potionHudHorizontal
                ? new int[]{Math.max(ICON, textW), ICON + 2 + font.lineHeight}
                : new int[]{ICON + 4 + textW, ICON};
    }

    private static int[] box(int[] tile, int count) {
        Config c = Config.get();
        int along = c.potionHudHorizontal ? tile[0] : tile[1];
        int length = count * along + (count - 1) * (BASE_GAP + c.potionHudGap);
        return c.potionHudHorizontal
                ? new int[]{length + PAD * 2, tile[1] + PAD * 2}
                : new int[]{tile[0] + PAD * 2, length + PAD * 2};
    }

    static int[] size(boolean preview) {
        Config c = Config.get();
        List<MobEffectInstance> list = effects(preview);
        if (list.isEmpty()) {
            return new int[]{0, 0};
        }
        int[] box = box(tile(Minecraft.getInstance().font, list), list.size());
        return new int[]{HudKit.scaled(box[0], c.potionHudScale), HudKit.scaled(box[1], c.potionHudScale)};
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Config c = Config.get();
        if (!c.potionHudEnabled || HudKit.hidden(c.potionHudShowWithDebug)) {
            return;
        }
        draw(g, Hud.getX(Hud.Module.POTIONS), Hud.getY(Hud.Module.POTIONS), false);
    }

    static void draw(GuiGraphics g, int x, int y, boolean preview) {
        Config c = Config.get();
        List<MobEffectInstance> list = effects(preview);
        if (list.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int[] tile = tile(font, list);
        int[] box = box(tile, list.size());
        HudKit.panel(g, x, y, HudKit.scaled(box[0], c.potionHudScale), HudKit.scaled(box[1], c.potionHudScale),
                c.potionHudBackground, c.potionHudOpacity);

        HudKit.push(g, x, y, c.potionHudScale);
        int step = (c.potionHudHorizontal ? tile[0] : tile[1]) + BASE_GAP + c.potionHudGap;
        for (int i = 0; i < list.size(); i++) {
            MobEffectInstance e = list.get(i);
            int tx = PAD + (c.potionHudHorizontal ? i * step : 0);
            int ty = PAD + (c.potionHudHorizontal ? 0 : i * step);
            boolean centered = c.potionHudHorizontal && !c.potionHudMini;
            int ix = centered ? tx + (tile[0] - ICON) / 2 : tx;

            g.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(e.getEffect()), ix, ty, ICON, ICON);
            String level = level(e, c.potionHudAllLevels);
            if (!level.isEmpty()) {
                g.drawString(font, level, ix + ICON - font.width(level) + 1, ty - 1, HudKit.WHITE, true);
            }

            if (c.potionHudMini) {
                float left = e.isInfiniteDuration() ? 1f
                        : Math.min(1f, e.getDuration() / (c.potionHudBarSeconds * 20f));
                int color = e.getEffect().value().getColor() | 0xFF000000;
                g.fill(ix, ty + ICON + 2, ix + ICON, ty + ICON + 4, 0x50000000);
                g.fill(ix, ty + ICON + 2, ix + Math.max(1, Math.round(ICON * left)), ty + ICON + 4, color);
            } else {
                String time = time(e);
                if (c.potionHudHorizontal) {
                    g.drawString(font, time, tx + (tile[0] - font.width(time)) / 2, ty + ICON + 2, HudKit.WHITE, true);
                } else {
                    g.drawString(font, time, tx + ICON + 4, ty + 5, HudKit.WHITE, true);
                }
            }
        }
        HudKit.pop(g);
    }
}

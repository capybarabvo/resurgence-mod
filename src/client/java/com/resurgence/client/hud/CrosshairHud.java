package com.resurgence.client.hud;

import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.modules.TournamentMode;
import com.resurgence.client.ui.QuadBatch;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.AttackRange;

/**
 * Custom crosshair. Replaces the vanilla crosshair element while the module is on, and hands the drawing
 * back to the vanilla one when it is off. Settings design inspired by CustomCrosshair
 * (https://modrinth.com/mod/customcrosshairs, MIT, used with the author's permission; no code copied).
 */
public final class CrosshairHud {
    private CrosshairHud() {}

    private static final Identifier INDICATOR_FULL = Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_full");
    private static final Identifier INDICATOR_BACKGROUND =
            Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_background");
    private static final Identifier INDICATOR_PROGRESS =
            Identifier.withDefaultNamespace("hud/crosshair_attack_indicator_progress");

    private static final long FLASH_MS = 120L;
    private static boolean prevLeft = false;
    private static long flashUntil = 0L;

    public static void register() {
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            LocalPlayer player = Minecraft.getInstance().player;
            // Spectators get the vanilla one, which only appears over something they can use.
            if (Config.get().crosshairEnabled && player != null && !player.isSpectator()) {
                render(g);
            } else {
                original.render(g, delta);
            }
        });
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Config cfg = Config.get();
        if (mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()
                || mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR)) {
            return;
        }
        long now = System.currentTimeMillis();

        boolean left = cfg.crosshairAttackFlash && mc.screen == null && mc.mouseHandler.isLeftPressed();
        if (left && !prevLeft) {
            flashUntil = now + FLASH_MS;
        }
        prevLeft = left;

        boolean inReach = !TournamentMode.blocks("crosshairReach") && (cfg.crosshairDynamicColor || cfg.crosshairReachMark != 0)
                && AttackReach.target(mc, cfg.crosshairReachWho) != null
                && (!cfg.crosshairReachCharged || AttackReach.charged(mc.player));
        int color = cfg.crosshairDynamicColor && inReach ? cfg.crosshairEntityColor : Colors.NONE;
        if (cfg.crosshairAttackFlash && now < flashUntil) {
            color = cfg.crosshairFlashColor;
        }
        float s = Math.max(1f, (float) mc.getWindow().getGuiScale());
        // The window itself, not the GUI: that one is up to a GUI pixel larger.
        int cx = mc.getWindow().getWidth() / 2;
        int cy = mc.getWindow().getHeight() / 2;
        draw(g, cfg, cx, cy, s, color, inReach);
        attackIndicator(g, mc);
    }

    private static final QuadBatch BATCH = new QuadBatch();

    /**
     * The crosshair of the settings, in real pixels.
     *
     * @param color for all of it, or Colors.NONE for its own
     * @param mark  with the marks of something in reach
     */
    public static void draw(GuiGraphics g, Config cfg, int cx, int cy, float s, int color, boolean mark) {
        int outline = CrosshairShape.withOpacity(0xE6000000, cfg.crosshairOpacity);
        int extent;
        if (cfg.crosshairStyle == CrosshairShape.DRAWING) {
            int[] rects = CrosshairArt.rectsOf(cfg.crosshairDrawing);
            drawArt(g, rects, cx, cy, s, cfg.crosshairPixel, cfg.crosshairOpacity, color == Colors.NONE ? 0 : Colors.argb(color));
            extent = CrosshairMarks.extent(rects, 5) * cfg.crosshairPixel;
        } else {
            CrosshairShape.Shape shape = CrosshairShape.of(cfg);
            int body = CrosshairShape.withOpacity(Colors.argb(color == Colors.NONE ? cfg.crosshairColor : color), cfg.crosshairOpacity);
            CrosshairShape.draw(g, shape, cx, cy, s, body, outline);
            extent = CrosshairMarks.extent(shape.body(), 4);
        }
        if (mark && cfg.crosshairReachMark != 0) {
            int[] m = CrosshairMarks.rects(cfg.crosshairReachMark, extent, Math.max(1, Math.round(s / 2f)));
            int body = CrosshairShape.withOpacity(Colors.argb(cfg.crosshairEntityColor), cfg.crosshairOpacity);
            CrosshairShape.draw(g, new CrosshairShape.Shape(m, grown(m)), cx, cy, s, body, outline);
        }
    }

    /** One pixel larger on every side. */
    private static int[] grown(int[] rects) {
        int[] out = rects.clone();
        for (int i = 0; i < out.length; i++) {
            out[i] += i % 4 < 2 ? -1 : 1;
        }
        return out;
    }

    /** @param tint 0 = the colors of the drawing */
    public static void drawArt(GuiGraphics g, int[] rects, int cx, int cy, float s, int pixel, int opacity, int tint) {
        g.pose().pushMatrix();
        g.pose().scale(1f / s, 1f / s);
        for (int i = 0; i < rects.length; i += 5) {
            int c = CrosshairShape.withOpacity(tint == 0 ? rects[i + 4] : CrosshairArt.tinted(rects[i + 4], tint), opacity);
            BATCH.fill(cx + rects[i] * pixel, cy + rects[i + 1] * pixel, cx + rects[i + 2] * pixel, cy + rects[i + 3] * pixel, c);
        }
        BATCH.flush(g);
        g.pose().popMatrix();
    }

    /** The attack cooldown below the crosshair: part of the vanilla element this one replaces, so it is drawn here. */
    private static void attackIndicator(GuiGraphics g, Minecraft mc) {
        LocalPlayer player = mc.player;
        if (mc.options.attackIndicator().get() != AttackIndicatorStatus.CROSSHAIR) {
            return;
        }
        float strength = player.getAttackStrengthScale(0f);
        int x = g.guiWidth() / 2 - 8;
        int y = g.guiHeight() / 2 - 7 + 16;
        if (strength < 1f) {
            g.blitSprite(RenderPipelines.CROSSHAIR, INDICATOR_BACKGROUND, x, y, 16, 4);
            g.blitSprite(RenderPipelines.CROSSHAIR, INDICATOR_PROGRESS, 16, 4, 0, 0, x, y, (int) (strength * 17f), 4);
        } else if (mc.crosshairPickEntity instanceof LivingEntity target && target.isAlive()
                && player.getCurrentItemAttackStrengthDelay() > 5f) {
            AttackRange range = player.getActiveItem().get(DataComponents.ATTACK_RANGE);
            if (range == null || range.isInRange(player, mc.hitResult.getLocation())) {
                g.blitSprite(RenderPipelines.CROSSHAIR, INDICATOR_FULL, x, y, 16, 16);
            }
        }
    }
}

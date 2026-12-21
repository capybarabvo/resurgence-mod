package com.resurgence.client.hud;

import com.resurgence.client.Config;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.HitResult;

/**
 * Custom crosshair. Replaces the vanilla crosshair element while the module is on, and hands the drawing
 * back to the vanilla one when it is off. Settings design inspired by CustomCrosshair
 * (https://modrinth.com/mod/customcrosshairs, MIT, used with the author's permission; no code copied).
 */
public final class CrosshairHud {
    private CrosshairHud() {}

    private static final long FLASH_MS = 120L;
    private static boolean prevLeft = false;
    private static long flashUntil = 0L;

    public static void register() {
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            if (Config.get().crosshairEnabled) {
                render(g);
            } else {
                original.render(g, delta);
            }
        });
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Config cfg = Config.get();
        if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        long now = System.currentTimeMillis();

        boolean left = cfg.crosshairAttackFlash && mc.screen == null && mc.mouseHandler.isLeftPressed();
        if (left && !prevLeft) {
            flashUntil = now + FLASH_MS;
        }
        prevLeft = left;

        int color = cfg.crosshairColor;
        if (cfg.crosshairDynamicColor && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY) {
            color = cfg.crosshairEntityColor;
        }
        if (cfg.crosshairAttackFlash && now < flashUntil) {
            color = cfg.crosshairFlashColor;
        }

        int body = CrosshairShape.withOpacity(CrosshairShape.color(color), cfg.crosshairOpacity);
        int outline = CrosshairShape.withOpacity(0xE6000000, cfg.crosshairOpacity);
        float s = Math.max(1f, (float) mc.getWindow().getGuiScale());
        int cx = Math.round(g.guiWidth() * s / 2f);
        int cy = Math.round(g.guiHeight() * s / 2f);
        CrosshairShape.draw(g, CrosshairShape.of(cfg), cx, cy, s, body, outline);
    }
}

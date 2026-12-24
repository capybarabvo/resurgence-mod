package com.resurgence.client.hud;

import com.resurgence.client.Config;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The 27 slots of the main inventory on screen: normal or mini, horizontal or vertical. */
public final class InventoryHud {
    private InventoryHud() {}

    private static final int PAD = 4;
    private static final int FIRST_SLOT = 9; // 0..8 is the hotbar, which vanilla already shows
    private static final int SLOTS = 27;
    private static final int NORMAL_PITCH = 18;
    private static final int MINI_PITCH = 11;
    private static final float MINI_ITEM_SCALE = 0.625f; // 16 px item -> 10 px

    private static final HudGrid.Space SPACE = new HudGrid.Space(PAD, PAD, 0, 0);

    private static int[][] slot() {
        int pitch = Config.get().invHudMini ? MINI_PITCH : NORMAL_PITCH;
        return new int[][]{{pitch, pitch}};
    }

    private static HudGrid normal(float scale) {
        return HudGrid.fixed(SLOTS, Config.get().invHudVertical ? 3 : 9, slot(), 0, SPACE, scale);
    }

    static HudGrid grid(float w, float h) {
        return HudGrid.best(SLOTS, slot(), SPACE, w, h);
    }

    static int[] base() {
        HudGrid grid = normal(1f);
        return new int[]{grid.width(SLOTS), grid.height(SLOTS)};
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Config c = Config.get();
        if (!c.invHudEnabled || HudKit.hidden(c.invHudShowWithDebug)) {
            return;
        }
        draw(g, Hud.getX(Hud.Module.INVENTORY), Hud.getY(Hud.Module.INVENTORY),
                delta.getGameTimeDeltaPartialTick(false), false);
    }

    static void draw(GuiGraphics g, int x, int y, float partialTick, boolean preview) {
        Config c = Config.get();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Inventory inv = mc.player.getInventory();
        if (!preview && c.invHudHideWhenEmpty && isEmpty(inv)) {
            return;
        }

        int[] size = Hud.size(Hud.Module.INVENTORY);
        int[] own = Hud.shape(Hud.Module.INVENTORY);
        HudGrid grid = own != null ? grid(own[0], own[1]) : normal(Hud.scale(Hud.Module.INVENTORY) / 100f);
        HudKit.panel(g, x, y, size[0], size[1], c.invHudBackground, c.invHudOpacity);

        int pitch = c.invHudMini ? MINI_PITCH : NORMAL_PITCH;
        HudKit.push(g, x, y, grid.scale());
        var pose = g.pose();
        for (int i = 0; i < SLOTS; i++) {
            // The normal vertical shape has the rows of the inventory as columns.
            int at = own == null && c.invHudVertical ? i % 9 * 3 + i / 9 : i;
            pose.pushMatrix();
            pose.translate(grid.x(at), grid.y(at));
            if (c.invHudBackground && c.invHudOpacity > 0 && !c.invHudMini) {
                HudKit.slot(g, 1, 1, pitch - 2);
            }
            ItemStack stack = inv.getItem(FIRST_SLOT + i);
            if (!stack.isEmpty()) {
                if (c.invHudMini) {
                    pose.translate(0.5f, 0.5f);
                    pose.scale(MINI_ITEM_SCALE, MINI_ITEM_SCALE);
                } else {
                    pose.translate(1f, 1f);
                }
                item(g, mc, stack, partialTick, c.invHudAnimated);
            }
            pose.popMatrix();
        }
        HudKit.pop(g);
    }

    /** Item at (0,0) with count and durability; "animated" is the vanilla bounce of a freshly picked up stack. */
    private static void item(GuiGraphics g, Minecraft mc, ItemStack stack, float partialTick, boolean animated) {
        float pop = animated ? stack.getPopTime() - partialTick : 0f;
        if (pop > 0f) {
            float squash = 1f + pop / 5f;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(8f, 12f);
            pose.scale(1f / squash, (squash + 1f) / 2f);
            pose.translate(-8f, -12f);
            g.renderItem(stack, 0, 0);
            pose.popMatrix();
        } else {
            g.renderItem(stack, 0, 0);
        }
        g.renderItemDecorations(mc.font, stack, 0, 0);
    }

    private static boolean isEmpty(Inventory inv) {
        for (int i = 0; i < SLOTS; i++) {
            if (!inv.getItem(FIRST_SLOT + i).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}

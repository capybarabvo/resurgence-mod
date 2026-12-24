package com.resurgence.client.hud;

import com.resurgence.client.Config;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Armor, held items, arrows and free inventory slots. The parts are drawn as one list, or, with
 * "Move all" off, each as its own movable box.
 */
public final class ArmorHud {
    private ArmorHud() {}

    public static final int HEAD = 0;
    public static final int CHEST = 1;
    public static final int LEGS = 2;
    public static final int FEET = 3;
    public static final int MAIN_HAND = 4;
    public static final int OFF_HAND = 5;
    public static final int ARROWS = 6;
    public static final int FREE_SLOTS = 7;
    public static final int PARTS = 8;

    /** Values of Config.armorHudDurability. */
    public static final String[] DURABILITY_TYPES = {"Percentage", "Damage", "Damage left", "Off"};
    private static final int PERCENTAGE = 0;
    private static final int DAMAGE = 1;
    private static final int DAMAGE_LEFT = 2;

    private static final int PAD = 4;
    private static final HudGrid.Space SPACE = new HudGrid.Space(PAD, PAD, 6, 2);
    private static final int TEXT_GAP = 4;
    private static final int GOOD = 0xFF7CE38B;
    private static final int OK = 0xFFFFD166;
    private static final int BAD = 0xFFFF6B6B;

    private static final EquipmentSlot[] EQUIPMENT = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final Identifier[] EMPTY_ICONS = {
            sprite("helmet"), sprite("chestplate"), sprite("leggings"),
            sprite("boots"), sprite("sword"), sprite("shield")};

    private static Identifier sprite(String name) {
        return Identifier.withDefaultNamespace("container/slot/" + name);
    }

    /** One line of the HUD. An empty stack draws the empty-slot icon of its part. */
    private record Row(int part, ItemStack stack, String text, int color) {}

    public static boolean partShown(int part) {
        Config c = Config.get();
        return switch (part) {
            case HEAD -> c.armorHudHelmet;
            case CHEST -> c.armorHudChestplate;
            case LEGS -> c.armorHudLeggings;
            case FEET -> c.armorHudBoots;
            case MAIN_HAND -> c.armorHudMainHand;
            case OFF_HAND -> c.armorHudOffHand;
            case ARROWS -> c.armorHudArrows;
            default -> c.armorHudFreeSlots;
        };
    }

    // ------------------------------------------------------------------ rows

    /** @return the line for a part, or null when there is nothing to show */
    private static Row row(Player player, int part, boolean preview) {
        Config c = Config.get();
        if (!partShown(part)) {
            return null;
        }
        Inventory inv = player.getInventory();

        if (part == ARROWS) {
            boolean weapon = player.getMainHandItem().getItem() instanceof ProjectileWeaponItem
                    || player.getOffhandItem().getItem() instanceof ProjectileWeaponItem;
            if (!preview && !weapon && !c.armorHudArrowsWithoutWeapon) {
                return null;
            }
            int arrows = 0;
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.is(ItemTags.ARROWS)) {
                    arrows += s.getCount();
                }
            }
            return new Row(part, arrowIcon(), Integer.toString(arrows), arrows > 0 ? HudKit.WHITE : BAD);
        }

        if (part == FREE_SLOTS) {
            int free = 0;
            for (int i = 0; i < 36; i++) {
                if (inv.getItem(i).isEmpty()) {
                    free++;
                }
            }
            return new Row(part, chestIcon(), Integer.toString(free), free > 0 ? HudKit.WHITE : BAD);
        }

        ItemStack stack = player.getItemBySlot(EQUIPMENT[part]);
        if (stack.isEmpty()) {
            if (preview) {
                stack = sample(part);
            } else {
                return c.armorHudShowEmpty ? new Row(part, stack, "", HudKit.WHITE) : null;
            }
        }

        if (stack.isDamageableItem()) {
            int max = stack.getMaxDamage();
            int left = max - stack.getDamageValue();
            int percent = max <= 0 ? 100 : (int) Math.ceil(left * 100.0 / max);
            if (!preview && percent > c.armorHudHideAbove) {
                return null;
            }
            String text = switch (c.armorHudDurability) {
                case PERCENTAGE -> percent + "%";
                case DAMAGE -> Integer.toString(stack.getDamageValue());
                case DAMAGE_LEFT -> Integer.toString(left);
                default -> "";
            };
            return new Row(part, stack, text, percent > 50 ? GOOD : (percent > 20 ? OK : BAD));
        }

        String text = "";
        boolean hand = part == MAIN_HAND || part == OFF_HAND;
        if (hand && c.armorHudItemCount) {
            int total = 0;
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (ItemStack.isSameItemSameComponents(s, stack)) {
                    total += s.getCount();
                }
            }
            text = Integer.toString(total);
        }
        return new Row(part, stack, text, HudKit.WHITE);
    }

    // Icons of the two counters, made on first use (items do not exist yet when this class is loaded).
    private static ItemStack arrowIcon;
    private static ItemStack chestIcon;

    private static ItemStack arrowIcon() {
        if (arrowIcon == null) {
            arrowIcon = new ItemStack(Items.ARROW);
        }
        return arrowIcon;
    }

    private static ItemStack chestIcon() {
        if (chestIcon == null) {
            chestIcon = new ItemStack(Items.CHEST);
        }
        return chestIcon;
    }

    private static ItemStack sample(int part) {
        return new ItemStack(switch (part) {
            case HEAD -> Items.DIAMOND_HELMET;
            case CHEST -> Items.DIAMOND_CHESTPLATE;
            case LEGS -> Items.DIAMOND_LEGGINGS;
            case FEET -> Items.DIAMOND_BOOTS;
            case MAIN_HAND -> Items.DIAMOND_SWORD;
            default -> Items.SHIELD;
        });
    }

    /** @param part a single part, or -1 for all of them */
    private static List<Row> rows(int part, boolean preview) {
        List<Row> rows = new ArrayList<>();
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return rows;
        }
        for (int p = 0; p < PARTS; p++) {
            if (part < 0 || p == part) {
                Row r = row(player, p, preview);
                if (r != null) {
                    rows.add(r);
                }
            }
        }
        return rows;
    }

    // ------------------------------------------------------------------ drawing

    /** Unscaled size of one part: the text beside the item, or under it. */
    private static int[][] tiles(Font font, List<Row> rows) {
        int textW = 0;
        for (Row r : rows) {
            if (!r.text().isEmpty()) {
                textW = Math.max(textW, Math.max(font.width("100%"), font.width(r.text())));
            }
        }
        return textW == 0 ? new int[][]{{16, 16}}
                : new int[][]{{16 + TEXT_GAP + textW, 16}, {Math.max(16, textW), 17 + font.lineHeight}};
    }

    /** @param count how many parts there is room for in a shape of your own: also those that are not worn now */
    private static HudGrid grid(List<Row> rows, int count, int[] own) {
        int[][] tiles = tiles(Minecraft.getInstance().font, rows);
        return own != null ? HudGrid.best(Math.max(count, rows.size()), tiles, SPACE, own[0], own[1])
                : HudGrid.fixed(rows.size(), 1, tiles, 0, SPACE, Config.get().armorHudScale / 100f);
    }

    static float contentScale(int part, float w, float h) {
        List<Row> rows = rows(part, true);
        return rows.isEmpty() ? 1f : grid(rows, rows.size(), new int[]{Math.round(w), Math.round(h)}).scale();
    }

    static int[] base(int part) {
        List<Row> rows = rows(part, true);
        if (rows.isEmpty()) {
            return new int[]{0, 0};
        }
        HudGrid grid = grid(rows, rows.size(), null);
        return new int[]{Math.round(grid.w()), Math.round(grid.h())};
    }

    private static int shownParts() {
        int n = 0;
        for (int p = 0; p < PARTS; p++) {
            n += partShown(p) ? 1 : 0;
        }
        return n;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Config c = Config.get();
        if (!c.armorHudEnabled || HudKit.hidden(c.armorHudShowWithDebug)) {
            return;
        }
        // Stored positions: draw() keeps them on screen itself, so the inventory is only read once per frame.
        if (c.armorHudMoveAll) {
            draw(g, Hud.Module.ARMOR, c.armorHudX, c.armorHudY, false);
            return;
        }
        for (Hud.Module m : Hud.Module.values()) {
            if (m.armorPart >= 0 && partShown(m.armorPart)) {
                draw(g, m, c.armorPartX[m.armorPart], c.armorPartY[m.armorPart], false);
            }
        }
    }

    static void draw(GuiGraphics g, Hud.Module m, int x, int y, boolean preview) {
        List<Row> rows = rows(m.armorPart, preview);
        if (rows.isEmpty()) {
            return;
        }
        Config c = Config.get();
        Font font = Minecraft.getInstance().font;
        HudGrid grid = grid(rows, m.armorPart >= 0 ? 1 : shownParts(), Hud.shape(m));
        int w = grid.width(rows.size());
        int h = grid.height(rows.size());
        x = Hud.fitX(x, w);
        y = Hud.fitY(y, h);
        HudKit.panel(g, x, y, w, h, c.armorHudBackground, c.armorHudOpacity);

        HudKit.push(g, x, y, grid.scale());
        var pose = g.pose();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            boolean under = grid.tile() == 1;
            pose.pushMatrix();
            pose.translate(grid.x(i), grid.y(i));
            int ix = under ? (grid.tileW() - 16) / 2 : 0;
            ItemStack stack = r.stack();
            if (stack.isEmpty()) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, EMPTY_ICONS[r.part()], ix, 0, 16, 16);
            } else {
                g.renderItem(stack, ix, 0);
                // Our own bar, so that the "Bars" option can turn it off.
                if (c.armorHudBars && stack.isBarVisible()) {
                    g.fill(ix + 2, 13, ix + 15, 15, 0xFF000000);
                    g.fill(ix + 2, 13, ix + 2 + stack.getBarWidth(), 14, stack.getBarColor() | 0xFF000000);
                }
            }
            if (!r.text().isEmpty()) {
                g.drawString(font, r.text(), under ? (grid.tileW() - font.width(r.text())) / 2 : 16 + TEXT_GAP, under ? 17 : 4, r.color(), true);
            }
            pose.popMatrix();
        }
        HudKit.pop(g);
    }
}

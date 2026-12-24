package com.resurgence.client.styles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * One kind of thing that can get another look. The files are below textures/; after the first name come the ones that
 * packs for older versions used. A name that ends in / is a whole folder.
 */
public enum StyleCategory {
    CRYSTAL("Crystals", Shape.CRYSTAL, true, "entity/end_crystal/end_crystal.png|entity/endercrystal/endercrystal.png",
            "entity/end_crystal/end_crystal_beam.png|entity/endercrystal/endercrystal_beam.png", "item/end_crystal.png|items/end_crystal.png"),
    ANCHOR("Anchors", Shape.ANCHOR, true, "block/respawn_anchor_side4.png", "block/respawn_anchor_top.png",
            "block/respawn_anchor_top_off.png", "block/respawn_anchor_side0.png", "block/respawn_anchor_side1.png",
            "block/respawn_anchor_side2.png", "block/respawn_anchor_side3.png", "block/respawn_anchor_bottom.png"),
    GLOWSTONE("Glowstone", Shape.CUBE, true, "block/glowstone.png|blocks/glowstone.png"),
    OBSIDIAN("Obsidian", Shape.CUBE, true, "block/obsidian.png|blocks/obsidian.png"),
    COBWEB("Cobwebs", Shape.FLAT, true, "block/cobweb.png|blocks/web.png"),
    TOTEM("Totems", Shape.FLAT, true, "item/totem_of_undying.png|items/totem_of_undying.png|items/totem.png"),
    PEARL("Ender Pearls", Shape.FLAT, true, "item/ender_pearl.png|items/ender_pearl.png"),
    GAPPLE("Golden Apples", Shape.FLAT, true, "item/golden_apple.png|items/golden_apple.png|items/apple_golden.png"),
    SWORD("Swords", Shape.FLAT, true, tool("sword")),
    PICKAXE("Pickaxes", Shape.FLAT, true, tool("pickaxe")),
    AXE("Axes", Shape.FLAT, true, tool("axe")),
    SHOVEL("Shovels", Shape.FLAT, true, tool("shovel")),
    MACE("Mace", Shape.FLAT, true, "item/mace.png"),
    ARMOR("Armor", Shape.ARMOR, true, armor()),
    SHIELD("Shields", Shape.SHIELD, true, "entity/shield_base_nopattern.png", "entity/shield_base.png"),
    GLINT("Enchant Glint", Shape.FLAT, true, "misc/enchanted_glint_item.png|misc/enchanted_item_glint.png",
            "misc/enchanted_glint_armor.png|misc/enchanted_item_glint.png"),
    FIRE("Fire", Shape.FLAT, true, "block/fire_0.png|blocks/fire_layer_0.png", "block/fire_1.png|blocks/fire_layer_1.png"),
    STONE("Stone", Shape.CUBE, false, "block/stone.png|blocks/stone.png", "block/coal_ore.png|blocks/coal_ore.png",
            "block/iron_ore.png|blocks/iron_ore.png", "block/gold_ore.png|blocks/gold_ore.png",
            "block/redstone_ore.png|blocks/redstone_ore.png", "block/diamond_ore.png|blocks/diamond_ore.png",
            "block/emerald_ore.png|blocks/emerald_ore.png", "block/lapis_ore.png|blocks/lapis_ore.png", "block/copper_ore.png"),
    DEEPSLATE("Deepslate", Shape.DEEPSLATE, false, "block/deepslate.png", "block/deepslate_top.png", "block/cobbled_deepslate.png",
            "block/polished_deepslate.png", "block/deepslate_bricks.png", "block/deepslate_tiles.png", "block/chiseled_deepslate.png",
            "block/cracked_deepslate_bricks.png", "block/cracked_deepslate_tiles.png", "block/deepslate_coal_ore.png",
            "block/deepslate_iron_ore.png", "block/deepslate_copper_ore.png", "block/deepslate_gold_ore.png",
            "block/deepslate_redstone_ore.png", "block/deepslate_emerald_ore.png", "block/deepslate_lapis_ore.png",
            "block/deepslate_diamond_ore.png", "block/reinforced_deepslate_top.png", "block/reinforced_deepslate_side.png",
            "block/reinforced_deepslate_bottom.png"),
    GRASS("Grass Color", Shape.GRASS, false, "colormap/grass.png"),
    SNOW("Snow", Shape.SNOW, false, "block/snow.png|blocks/snow.png", "block/grass_block_snow.png|blocks/grass_side_snowed.png"),
    INVENTORY("Inventory", Shape.INVENTORY, false, "gui/container/inventory.png", "gui/container/", "gui/sprites/container/"),
    HOTBAR("Hotbar", Shape.HOTBAR, true, "gui/sprites/hud/hotbar.png", "gui/sprites/hud/hotbar_selection.png",
            "gui/sprites/hud/hotbar_offhand_left.png", "gui/sprites/hud/hotbar_offhand_right.png"),
    HEARTS("Hearts", Shape.FLAT, true, hearts()),
    HUNGER("Hunger", Shape.FLAT, true, "gui/sprites/hud/food_full.png", "gui/sprites/hud/food_half.png");

    /** How the preview is drawn. */
    enum Shape { FLAT, CUBE, CRYSTAL, ANCHOR, DEEPSLATE, GRASS, SNOW, ARMOR, SHIELD, INVENTORY, HOTBAR }

    public final String label;
    final Shape shape;
    /** Whether recolored copies of the vanilla textures are offered. */
    final boolean colors;
    /** Each with its older names. */
    final List<String[]> files;

    StyleCategory(String label, Shape shape, boolean colors, String... files) {
        this.label = label;
        this.shape = shape;
        this.colors = colors;
        this.files = Arrays.stream(files).map(f -> f.split("\\|")).toList();
    }

    /** The name in the config file, and in front of the names of the styles that come with the mod. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    private static String[] tool(String tool) {
        return new String[] {"item/netherite_" + tool + ".png|items/netherite_" + tool + ".png",
                "item/diamond_" + tool + ".png|items/diamond_" + tool + ".png", "item/iron_" + tool + ".png|items/iron_" + tool + ".png",
                "item/golden_" + tool + ".png|items/gold_" + tool + ".png", "item/stone_" + tool + ".png|items/stone_" + tool + ".png",
                "item/wooden_" + tool + ".png|items/wood_" + tool + ".png"};
    }

    private static String[] armor() {
        List<String> l = new ArrayList<>();
        for (String[] m : new String[][] {{"netherite", "netherite"}, {"diamond", "diamond"}, {"iron", "iron"}, {"golden", "gold"},
                {"chainmail", "chainmail"}}) {
            for (String part : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
                l.add("item/" + m[0] + "_" + part + ".png|items/" + m[1] + "_" + part + ".png");
            }
            l.add("entity/equipment/humanoid/" + m[1] + ".png|models/armor/" + m[1] + "_layer_1.png");
            l.add("entity/equipment/humanoid_leggings/" + m[1] + ".png|models/armor/" + m[1] + "_layer_2.png");
        }
        return l.toArray(String[]::new);
    }

    private static String[] hearts() {
        List<String> l = new ArrayList<>();
        for (String hard : new String[] {"", "hardcore_"}) {
            for (String blink : new String[] {"", "_blinking"}) {
                l.add("gui/sprites/hud/heart/" + hard + "full" + blink + ".png");
                l.add("gui/sprites/hud/heart/" + hard + "half" + blink + ".png");
            }
        }
        return l.toArray(String[]::new);
    }
}

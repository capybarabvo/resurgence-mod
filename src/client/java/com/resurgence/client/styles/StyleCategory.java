package com.resurgence.client.styles;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * One kind of thing that can get another look. The files are below textures/; after the first name come the ones that
 * packs for older versions used. A name that ends in / is a whole folder.
 */
public final class StyleCategory {
    /** All of the below. */
    private static final List<StyleCategory> READY = new ArrayList<>();

    public static final StyleCategory CRYSTAL = new StyleCategory("crystal", "Crystals", Shape.CRYSTAL, true, "entity/end_crystal/end_crystal.png|entity/endercrystal/endercrystal.png",
            "entity/end_crystal/end_crystal_beam.png|entity/endercrystal/endercrystal_beam.png", "item/end_crystal.png|items/end_crystal.png");
    public static final StyleCategory ANCHOR = new StyleCategory("anchor", "Anchors", Shape.ANCHOR, true, "block/respawn_anchor_side4.png", "block/respawn_anchor_top.png",
            "block/respawn_anchor_top_off.png", "block/respawn_anchor_side0.png", "block/respawn_anchor_side1.png",
            "block/respawn_anchor_side2.png", "block/respawn_anchor_side3.png", "block/respawn_anchor_bottom.png");
    public static final StyleCategory GLOWSTONE = new StyleCategory("glowstone", "Glowstone", Shape.CUBE, true, "block/glowstone.png|blocks/glowstone.png");
    public static final StyleCategory OBSIDIAN = new StyleCategory("obsidian", "Obsidian", Shape.CUBE, true, "block/obsidian.png|blocks/obsidian.png");
    public static final StyleCategory COBWEB = new StyleCategory("cobweb", "Cobwebs", Shape.FLAT, true, "block/cobweb.png|blocks/web.png");
    public static final StyleCategory TOTEM = new StyleCategory("totem", "Totems", Shape.FLAT, true, "item/totem_of_undying.png|items/totem_of_undying.png|items/totem.png");
    public static final StyleCategory PEARL = new StyleCategory("pearl", "Ender Pearls", Shape.FLAT, true, "item/ender_pearl.png|items/ender_pearl.png");
    public static final StyleCategory GAPPLE = new StyleCategory("gapple", "Golden Apples", Shape.FLAT, true, "item/golden_apple.png|items/golden_apple.png|items/apple_golden.png");
    public static final StyleCategory SWORD = new StyleCategory("sword", "Swords", Shape.FLAT, true, tool("sword"));
    public static final StyleCategory PICKAXE = new StyleCategory("pickaxe", "Pickaxes", Shape.FLAT, true, tool("pickaxe"));
    public static final StyleCategory AXE = new StyleCategory("axe", "Axes", Shape.FLAT, true, tool("axe"));
    public static final StyleCategory SHOVEL = new StyleCategory("shovel", "Shovels", Shape.FLAT, true, tool("shovel"));
    public static final StyleCategory MACE = new StyleCategory("mace", "Mace", Shape.FLAT, true, "item/mace.png");
    public static final StyleCategory ARMOR = new StyleCategory("armor", "Armor", Shape.ARMOR, true, armor());
    public static final StyleCategory SHIELD = new StyleCategory("shield", "Shields", Shape.SHIELD, true, "entity/shield_base_nopattern.png", "entity/shield_base.png");
    public static final StyleCategory GLINT = new StyleCategory("glint", "Enchant Glint", Shape.FLAT, true, "misc/enchanted_glint_item.png|misc/enchanted_item_glint.png",
            "misc/enchanted_glint_armor.png|misc/enchanted_item_glint.png");
    public static final StyleCategory FIRE = new StyleCategory("fire", "Fire", Shape.FLAT, true, "block/fire_0.png|blocks/fire_layer_0.png", "block/fire_1.png|blocks/fire_layer_1.png");
    public static final StyleCategory STONE = new StyleCategory("stone", "Stone", Shape.CUBE, false, "block/stone.png|blocks/stone.png", "block/coal_ore.png|blocks/coal_ore.png",
            "block/iron_ore.png|blocks/iron_ore.png", "block/gold_ore.png|blocks/gold_ore.png",
            "block/redstone_ore.png|blocks/redstone_ore.png", "block/diamond_ore.png|blocks/diamond_ore.png",
            "block/emerald_ore.png|blocks/emerald_ore.png", "block/lapis_ore.png|blocks/lapis_ore.png", "block/copper_ore.png");
    public static final StyleCategory DEEPSLATE = new StyleCategory("deepslate", "Deepslate", Shape.DEEPSLATE, false, "block/deepslate.png", "block/deepslate_top.png", "block/cobbled_deepslate.png",
            "block/polished_deepslate.png", "block/deepslate_bricks.png", "block/deepslate_tiles.png", "block/chiseled_deepslate.png",
            "block/cracked_deepslate_bricks.png", "block/cracked_deepslate_tiles.png", "block/deepslate_coal_ore.png",
            "block/deepslate_iron_ore.png", "block/deepslate_copper_ore.png", "block/deepslate_gold_ore.png",
            "block/deepslate_redstone_ore.png", "block/deepslate_emerald_ore.png", "block/deepslate_lapis_ore.png",
            "block/deepslate_diamond_ore.png", "block/reinforced_deepslate_top.png", "block/reinforced_deepslate_side.png",
            "block/reinforced_deepslate_bottom.png");
    public static final StyleCategory GRASS = new StyleCategory("grass", "Grass Color", Shape.GRASS, false, "colormap/grass.png");
    public static final StyleCategory SNOW = new StyleCategory("snow", "Snow", Shape.SNOW, false, "block/snow.png|blocks/snow.png", "block/grass_block_snow.png|blocks/grass_side_snowed.png");
    public static final StyleCategory INVENTORY = new StyleCategory("inventory", "Inventory", Shape.INVENTORY, false, "gui/container/inventory.png", "gui/container/", "gui/sprites/container/");
    public static final StyleCategory HOTBAR = new StyleCategory("hotbar", "Hotbar", Shape.HOTBAR, true, "gui/sprites/hud/hotbar.png", "gui/sprites/hud/hotbar_selection.png",
            "gui/sprites/hud/hotbar_offhand_left.png", "gui/sprites/hud/hotbar_offhand_right.png");
    public static final StyleCategory HEARTS = new StyleCategory("hearts", "Hearts", Shape.FLAT, true, hearts());
    public static final StyleCategory HUNGER = new StyleCategory("hunger", "Hunger", Shape.FLAT, true, "gui/sprites/hud/food_full.png", "gui/sprites/hud/food_half.png");
    public static final StyleCategory BUTTONS = new StyleCategory("buttons", "Buttons", Shape.BUTTON, true, "gui/sprites/widget/button.png",
            "gui/sprites/widget/button_highlighted.png", "gui/sprites/widget/button_disabled.png");
    public static final StyleCategory CROSSHAIR = new StyleCategory("crosshair", "Crosshair", Shape.FLAT, true, "gui/sprites/hud/crosshair.png");

    /** How the preview is drawn. */
    enum Shape { FLAT, CUBE, CRYSTAL, ANCHOR, DEEPSLATE, GRASS, SNOW, ARMOR, SHIELD, INVENTORY, HOTBAR, BUTTON }

    private final String id;
    public final String label;
    final Shape shape;
    /** Whether recolored copies of the vanilla textures are offered. */
    final boolean colors;
    /** Each with its older names. */
    final List<String[]> files;

    private StyleCategory(String id, String label, Shape shape, boolean colors, String... files) {
        this(id, label, shape, colors, Arrays.asList(files));
        READY.add(this);
    }

    private StyleCategory(String id, String label, Shape shape, boolean colors, List<String> files) {
        this.id = id;
        this.label = label;
        this.shape = shape;
        this.colors = colors;
        this.files = files.stream().map(f -> f.split("\\|")).toList();
    }

    /** The name in the config file, and in front of the names of the styles that come with the mod. */
    public String id() {
        return id;
    }

    @Override
    public String toString() {
        return id;
    }

    /** The ones that are always there. */
    public static List<StyleCategory> values() {
        return Collections.unmodifiableList(READY);
    }

    /** One for every other item of the game that has a picture of its own, by the name of the item. Not in unit tests. */
    public static Collection<StyleCategory> items() {
        return Items.ALL.values();
    }

    /** Null if there is none. */
    static StyleCategory byId(String id) {
        for (StyleCategory c : READY) {
            if (c.id.equals(id)) {
                return c;
            }
        }
        return Items.ALL.get(id);
    }

    /** Read when they are first asked for: that needs the game and its files. */
    private static final class Items {
        static final Map<String, StyleCategory> ALL = new TreeMap<>();

        static {
            Set<String> taken = new HashSet<>();
            READY.forEach(c -> c.files.forEach(f -> taken.add(f[0])));
            Map<String, List<String>> files = new TreeMap<>();
            Minecraft.getInstance().getVanillaPackResources().listResources(PackType.CLIENT_RESOURCES, "minecraft", "textures/item", (file, in) -> {
                String name = file.getPath().substring("textures/item/".length());
                String item = name.endsWith(".png") ? owner(name.substring(0, name.length() - 4)) : null;
                if (item != null && !taken.contains("item/" + name)) {
                    files.computeIfAbsent(item, k -> new ArrayList<>()).add("item/" + name + "|items/" + name);
                }
            });
            files.forEach((item, l) -> {
                l.sort(Comparator.comparingInt(String::length)); // the plain picture first, it is the preview
                ALL.put(item, new StyleCategory(item, title(item), Shape.FLAT, true, l));
            });
        }

        /** netherite_spear for netherite_spear_in_hand, bow for bow_pulling_0; null for pictures without an item. */
        private static String owner(String name) {
            for (String s = name; !s.isEmpty(); s = s.substring(0, Math.max(0, s.lastIndexOf('_')))) {
                if (BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(s))) {
                    return s;
                }
            }
            return null;
        }

        private static String title(String item) {
            return Arrays.stream(item.split("_")).map(w -> w.isEmpty() ? w : Character.toUpperCase(w.charAt(0)) + w.substring(1))
                    .collect(Collectors.joining(" "));
        }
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

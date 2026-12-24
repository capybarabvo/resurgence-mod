package com.resurgence.client.cosmetics;

import com.mojang.authlib.GameProfile;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.media.MediaTexture;
import com.resurgence.client.modules.StreamerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Another skin, armor and name for yourself, on your own screen only: nothing is sent, and the items in your slots stay what they are. */
public final class Looks {
    private Looks() {}

    public static final String[] SKINS = {"Your picture", "Another player"};
    public static final String[] ARMS = {"Automatic", "Wide", "Slim"};
    public static final int NAME_LENGTH = 32;

    // ------------------------------------------------------------------ skin

    private static final MediaTexture own = MediaTexture.forSkin("skin");

    /** The player whose skin was asked for last, what came of it, and the line for the menu. */
    private static String asked = "";
    private static volatile PlayerSkin found;
    private static volatile String answer = "";

    public static void tick(Minecraft mc) {
        Config c = Config.get();
        own.open(c.selfSkin && c.selfSkinFrom == 0 ? c.selfSkinSource : "");
        String wanted = c.selfSkin && c.selfSkinFrom == 1 ? c.selfSkinPlayer : "";
        if (!wanted.equals(asked)) {
            asked = wanted;
            found = null;
            answer = wanted.isEmpty() ? "" : "Asking Mojang for " + wanted;
            if (!wanted.isEmpty()) {
                Util.nonCriticalIoPool().execute(() -> ask(mc, wanted));
            }
        }
    }

    private static void ask(Minecraft mc, String name) {
        try {
            GameProfile p = mc.services().profileResolver().fetchByName(name).orElse(null);
            if (p == null) {
                answer(name, null, "Mojang knows no player called " + name);
                return;
            }
            mc.getSkinManager().get(p).whenComplete((skin, error) -> {
                PlayerSkin s = skin == null ? null : skin.orElse(null);
                answer(name, s, s == null ? "The skin of " + p.name() + " could not be loaded" : "The skin of " + p.name());
            });
        } catch (RuntimeException e) {
            ResurgenceClient.LOGGER.warn("Could not ask for a skin", e);
            answer(name, null, "Mojang does not answer");
        }
    }

    private static void answer(String name, PlayerSkin skin, String line) {
        Minecraft.getInstance().execute(() -> {
            if (name.equals(asked)) { // not another one meanwhile
                found = skin;
                answer = line;
            }
        });
    }

    public static String skinStatus() {
        Config c = Config.get();
        if (!c.selfSkin) {
            return "Off: the skin of your account";
        }
        if (c.selfSkinFrom == 1) {
            return answer.isEmpty() ? "Type the name of a player" : answer;
        }
        return own.texture() != null && !own.isSkin() ? "Not a skin: it has to be 64 x 64" : own.status();
    }

    /** What stands in for the skin of the account. */
    public static PlayerSkin skin(UUID id, PlayerSkin s) {
        Config c = Config.get();
        if (!c.selfSkin || s == null || StreamerMode.hideSkins() || !Minecraft.getInstance().isLocalPlayer(id)) {
            return s;
        }
        ClientAsset.Texture body;
        PlayerModelType model;
        PlayerSkin other = found;
        if (c.selfSkinFrom == 1) {
            if (other == null) {
                return s;
            }
            body = other.body();
            model = other.model();
        } else {
            Identifier texture = own.texture();
            if (texture == null || !own.isSkin()) {
                return s;
            }
            body = new ClientAsset.ResourceTexture(texture, texture);
            model = own.slim() ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        }
        model = c.selfArms == 1 ? PlayerModelType.WIDE : c.selfArms == 2 ? PlayerModelType.SLIM : model;
        return new PlayerSkin(body, s.cape(), s.elytra(), model, s.secure());
    }

    // ------------------------------------------------------------------ armor

    private static final String AS_IS = "As it is";
    public static final String[] HELMETS = {AS_IS, "Nothing", "Leather", "Copper", "Chainmail", "Iron", "Gold", "Diamond", "Netherite", "Turtle shell"};
    public static final String[] CHESTPLATES = {AS_IS, "Nothing", "Leather", "Copper", "Chainmail", "Iron", "Gold", "Diamond", "Netherite", "Elytra"};
    public static final String[] OTHERS = Arrays.copyOf(HELMETS, 9);

    /** Apart, because the settings are read before there are any items. */
    private static final class Worn {
        static final Item[][] ITEMS = {
                {Items.LEATHER_HELMET, Items.COPPER_HELMET, Items.CHAINMAIL_HELMET, Items.IRON_HELMET, Items.GOLDEN_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET, Items.TURTLE_HELMET},
                {Items.LEATHER_CHESTPLATE, Items.COPPER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE, Items.ELYTRA},
                {Items.LEATHER_LEGGINGS, Items.COPPER_LEGGINGS, Items.CHAINMAIL_LEGGINGS, Items.IRON_LEGGINGS, Items.GOLDEN_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS},
                {Items.LEATHER_BOOTS, Items.COPPER_BOOTS, Items.CHAINMAIL_BOOTS, Items.IRON_BOOTS, Items.GOLDEN_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS}};
    }

    public static final String[] PATTERNS = {"None", "Bolt", "Coast", "Dune", "Eye", "Flow", "Host", "Raiser", "Rib", "Sentry", "Shaper", "Silence", "Snout",
            "Spire", "Tide", "Vex", "Ward", "Wayfinder", "Wild"};
    public static final String[] MATERIALS = {"Amethyst", "Copper", "Diamond", "Emerald", "Gold", "Iron", "Lapis", "Netherite", "Quartz", "Redstone", "Resin"};

    private static List<Integer> madeFor = List.of();
    private static Object madeIn;
    /** Null: as it is. */
    private static final ItemStack[] pieces = new ItemStack[4];

    public static void extract(Avatar avatar, AvatarRenderState state) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.get().selfArmor || avatar != mc.player || mc.level == null) {
            return;
        }
        make(mc);
        if (pieces[0] != null) {
            state.headEquipment = pieces[0];
            state.headItem.clear(); // a pumpkin or a head
            state.wornHeadType = null;
            state.wornHeadProfile = null;
        }
        state.chestEquipment = pieces[1] == null ? state.chestEquipment : pieces[1];
        state.legsEquipment = pieces[2] == null ? state.legsEquipment : pieces[2];
        state.feetEquipment = pieces[3] == null ? state.feetEquipment : pieces[3];
    }

    /** Only again when something was changed, or in another world: the trims belong to it. */
    private static void make(Minecraft mc) {
        Config c = Config.get();
        List<Integer> now = List.of(c.selfHelmet, c.selfChestplate, c.selfLeggings, c.selfBoots, c.selfTrimPattern, c.selfTrimMaterial,
                Colors.argb(c.selfLeather), c.selfArmorGlint ? 1 : 0);
        if (madeIn == mc.level && now.equals(madeFor)) {
            return;
        }
        madeIn = mc.level;
        madeFor = now;
        ArmorTrim trim = c.selfTrimPattern == 0 ? null : trim(mc, PATTERNS[c.selfTrimPattern], MATERIALS[c.selfTrimMaterial]);
        for (int i = 0; i < 4; i++) {
            int n = now.get(i);
            pieces[i] = n == 0 ? null : n == 1 ? ItemStack.EMPTY : new ItemStack(Worn.ITEMS[i][n - 2]);
            if (n > 1) {
                if (trim != null && !pieces[i].is(Items.ELYTRA)) {
                    pieces[i].set(DataComponents.TRIM, trim);
                }
                if (n == 2) {
                    pieces[i].set(DataComponents.DYED_COLOR, new DyedItemColor(Colors.argb(c.selfLeather) & 0xFFFFFF));
                }
                if (c.selfArmorGlint) {
                    pieces[i].set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                }
            }
        }
    }

    private static ArmorTrim trim(Minecraft mc, String pattern, String material) {
        var p = one(mc, Registries.TRIM_PATTERN, pattern);
        var m = one(mc, Registries.TRIM_MATERIAL, material);
        return p == null || m == null ? null : new ArmorTrim(m, p);
    }

    private static <T> Holder<T> one(Minecraft mc, ResourceKey<? extends Registry<T>> registry, String name) {
        return mc.level.registryAccess().lookupOrThrow(registry)
                .get(ResourceKey.create(registry, Identifier.withDefaultNamespace(name.toLowerCase(java.util.Locale.ROOT)))).orElse(null);
    }

    // ------------------------------------------------------------------ name

    public static String cleanName(String s) {
        String t = s == null ? "" : s.replaceAll("[\\p{Cntrl}\u00a7]", "").replaceAll("\\s+", " ").strip();
        return t.length() > NAME_LENGTH ? t.substring(0, NAME_LENGTH).strip() : t;
    }

    /** Null while your name is shown as it is. */
    public static String name() {
        Config c = Config.get();
        return c.selfName && !c.selfNameText.isEmpty() ? c.selfNameText : null;
    }
}

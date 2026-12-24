package com.resurgence.client.modules;

/* Based on Shield Statuses by Walksy (https://github.com/Walksy/ShieldStatus), MIT License, used with the author's permission. */

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.mixin.ShieldRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.object.equipment.ShieldModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.MaterialSet;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.joml.Vector3fc;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/** Colors shields by what they can do: ready, going up, blocking, or knocked out by an axe. */
public final class ShieldStatus {
    private ShieldStatus() {}

    public static final String[] PLAYERS = {"Everyone", "Only you", "Only others"};

    private static final int WHITE = 0xFFFFFFFF;
    /** An axe takes a shield out for five seconds. Servers only tell this to the player who holds it. */
    private static final long DISABLED_NS = 5_000_000_000L;
    private static final double SOUND_RADIUS = 3.0;
    private static final int MAX_PATTERNS = 16;
    private static final float BANNER_ALPHA = 0.45f;
    private static final Identifier BLANK = Identifier.withDefaultNamespace("textures/misc/white.png");

    /** Other players whose shield was knocked out, and when it comes back. */
    private static final Map<UUID, Long> disabledUntil = new HashMap<>();

    // ------------------------------------------------------------------ state

    /**
     * The sound of a shield being knocked out comes from exactly where its owner stands, and it arrives before the news
     * that they lowered it: the closest player who is still holding one up is the one.
     */
    public static void onSound(ClientboundSoundPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.get().shieldStatusEnabled && !Config.get().shieldImageEnabled || mc.level == null || !packet.getSound().is(SoundEvents.SHIELD_BREAK.key())) {
            return;
        }
        Player closest = null;
        double best = SOUND_RADIUS * SOUND_RADIUS;
        for (Player p : mc.level.players()) {
            double d = p.distanceToSqr(packet.getX(), packet.getY(), packet.getZ());
            if (d < best && p.isUsingItem() && p.getUseItem().getItem() instanceof ShieldItem) {
                best = d;
                closest = p;
            }
        }
        if (closest != null && closest != mc.player) { // your own cooldown is known exactly
            disabledUntil.put(closest.getUUID(), System.nanoTime() + DISABLED_NS);
        }
    }

    public static void join() {
        disabledUntil.clear();
    }

    /** How much of the cooldown is left, 1 to 0. */
    static float cooldown(Player player, ItemStack stack) {
        if (player instanceof LocalPlayer) {
            return player.getCooldowns().getCooldownPercent(stack, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        }
        Long until = disabledUntil.get(player.getUUID());
        if (until == null) {
            return 0f;
        }
        long left = until - System.nanoTime();
        if (left <= 0) {
            disabledUntil.remove(player.getUUID());
            return 0f;
        }
        return Math.min(1f, left / (float) DISABLED_NS);
    }

    /** White for a shield that keeps its own look. */
    static int color(Player player, ItemStack stack) {
        Config c = Config.get();
        if (!c.shieldStatusEnabled || player == null) {
            return WHITE;
        }
        boolean you = player == Minecraft.getInstance().player;
        if (c.shieldStatusPlayers == 1 && !you || c.shieldStatusPlayers == 2 && you) {
            return WHITE;
        }
        boolean using = player.isUsingItem() && player.getUseItem().getItem() instanceof ShieldItem;
        return color(c, cooldown(player, stack), using, using && player.isBlocking());
    }

    static int color(Config c, float cooldown, boolean using, boolean blocking) {
        int ready = c.shieldStatusReady ? Hitboxes.color(c.shieldStatusReadyColor, 1f) : WHITE;
        if (cooldown > 0f) {
            int disabled = c.shieldStatusDisabled ? Hitboxes.color(c.shieldStatusDisabledColor, 1f) : WHITE;
            return c.shieldStatusFade ? ARGB.srgbLerp(cooldown, ready, disabled) : disabled;
        }
        if (blocking && c.shieldStatusBlocking) {
            return Hitboxes.color(c.shieldStatusBlockingColor, 1f);
        }
        if (using && !blocking && c.shieldStatusRaising) {
            return Hitboxes.color(c.shieldStatusRaisingColor, 1f);
        }
        return ready;
    }

    // ------------------------------------------------------------------ drawing

    /** What to draw: decided while the item is prepared, when it is still known who holds it. */
    record Look(DataComponentMap components, int color, boolean gray, ShieldImage.Picture picture) {}

    /** The vanilla shield with a color of its own. */
    record Renderer(ShieldSpecialRenderer vanilla) implements SpecialModelRenderer<Look> {
        @Override
        public void submit(Look look, ItemDisplayContext context, PoseStack pose, SubmitNodeCollector out, int light,
                           int overlay, boolean foil, int outline) {
            ShieldModel model = ((ShieldRendererAccessor) vanilla).resurgence$model();
            var materials = ((ShieldRendererAccessor) vanilla).resurgence$materials();
            DataComponentMap components = look.components;
            BannerPatternLayers patterns = components == null ? BannerPatternLayers.EMPTY
                    : components.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            DyeColor base = components == null ? null : components.get(DataComponents.BASE_COLOR);
            boolean banner = !patterns.layers().isEmpty() || base != null;
            Material material = banner ? ModelBakery.SHIELD_BASE : ModelBakery.NO_PATTERN_SHIELD;
            TextureAtlasSprite sprite = materials.get(material);
            RenderType type = model.renderType(material.atlasLocation());
            Identifier gray = look.gray ? Gray.of(sprite, material) : null;
            if (gray != null) {
                sprite = null; // a texture of its own instead of a place in the atlas
                type = model.renderType(gray);
            }

            pose.pushPose();
            pose.scale(1f, -1f, -1f);
            out.submitModelPart(model.handle(), pose, type, light, overlay, sprite, false, false, look.color, null, outline);
            out.submitModelPart(model.plate(), pose, type, light, overlay, sprite, false, foil, look.color, null, outline);
            if (banner) {
                // Like BannerRenderer.submitPatterns, which would draw the shield itself once more without its color.
                layer(materials, pose, out, light, overlay, model, Sheets.SHIELD_BASE, Objects.requireNonNullElse(base, DyeColor.WHITE));
                for (int i = 0; i < Math.min(MAX_PATTERNS, patterns.layers().size()); i++) {
                    BannerPatternLayers.Layer l = patterns.layers().get(i);
                    layer(materials, pose, out, light, overlay, model, Sheets.getShieldMaterial(l.pattern()), l.color());
                }
                if (look.color != WHITE) { // the patterns have colors of their own, so the status goes over them
                    int tint = ARGB.color(BANNER_ALPHA, look.color);
                    out.order(patterns.layers().size() + 2).submitCustomGeometry(pose, RenderTypes.entityTranslucent(BLANK),
                            (p, vertices) -> front(p, vertices, 5f, 10f, 0f, 0f, 1f, 1f, tint, light, overlay));
                }
            }
            if (look.picture != null) {
                ShieldImage.draw(look.picture, pose, out, patterns.layers().size() + 3, light, overlay);
            }
            pose.popPose();
        }

        private static void layer(MaterialSet materials, PoseStack pose, SubmitNodeCollector out, int light, int overlay,
                                  ShieldModel model, Material pattern, DyeColor color) {
            out.submitModel(model, Unit.INSTANCE, pose, pattern.renderType(RenderTypes::entityNoOutline), light, overlay,
                    color.getTextureDiffuseColor(), materials.get(pattern), 0, null);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> out) {
            vanilla.getExtents(out);
        }

        @Override
        public Look extractArgument(ItemStack stack) {
            return new Look(vanilla.extractArgument(stack), WHITE, false, null);
        }
    }

    /** A picture on the front of the plate, this many sixteenths of a block to each side of its middle. */
    static void front(PoseStack.Pose pose, VertexConsumer out, float halfW, float halfH, float u0, float v0, float u1, float v1,
                      int color, int light, int overlay) {
        float x = halfW / 16f;
        float y = halfH / 16f;
        float z = -2f / 16f - 0.0008f;
        vertex(pose, out, x, -y, z, u1, v0, color, light, overlay);
        vertex(pose, out, -x, -y, z, u0, v0, color, light, overlay);
        vertex(pose, out, -x, y, z, u0, v1, color, light, overlay);
        vertex(pose, out, x, y, z, u1, v1, color, light, overlay);
    }

    /** The same on the side of the handle, which is the one you see in first person. */
    static void back(PoseStack.Pose pose, VertexConsumer out, float halfW, float halfH, float u0, float v0, float u1, float v1,
                     int color, int light, int overlay) {
        float x = halfW / 16f;
        float y = halfH / 16f;
        float z = -1f / 16f + 0.0008f;
        vertex(pose, out, -x, -y, z, u1, v0, color, light, overlay);
        vertex(pose, out, x, -y, z, u0, v0, color, light, overlay);
        vertex(pose, out, x, y, z, u0, v1, color, light, overlay);
        vertex(pose, out, -x, y, z, u1, v1, color, light, overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v,
                               int color, int light, int overlay) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 0f, 0f, z < -0.1f ? -1f : 1f);
    }

    /** Gray copies of the shield textures, so that a color on them looks like itself. Made again after a resource reload. */
    private static final class Gray {
        private static final Map<Identifier, TextureAtlasSprite> madeFrom = new HashMap<>();

        static Identifier of(TextureAtlasSprite sprite, Material material) {
            Identifier source = material.texture().withPath(p -> "textures/" + p + ".png");
            Identifier id = Identifier.fromNamespaceAndPath("resurgence-client", "gray/" + material.texture().getPath());
            if (madeFrom.get(id) == sprite) {
                return id;
            }
            Minecraft mc = Minecraft.getInstance();
            try (InputStream in = mc.getResourceManager().open(source)) {
                NativeImage img = NativeImage.read(in);
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        img.setPixel(x, y, ARGB.greyscale(img.getPixel(x, y)));
                    }
                }
                mc.getTextureManager().register(id, new DynamicTexture(id::toString, img));
            } catch (IOException e) {
                ResurgenceClient.LOGGER.warn("No gray copy of {}", source, e);
                return null;
            }
            madeFrom.put(id, sprite);
            return id;
        }
    }
}

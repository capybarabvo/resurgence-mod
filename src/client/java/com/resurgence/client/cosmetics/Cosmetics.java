package com.resurgence.client.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Things to wear that only this client sees: for now weapons on the back. */
public final class Cosmetics {
    private Cosmetics() {}

    public static final String[] WHO = {"You", "Every player"};
    private static final int MAX_FILE = 8 << 20;

    /**
     * @param scale how much bigger the file has to be drawn than it was made
     * @param side  and behind: where it belongs, in pixels from where the file has it
     */
    public record Entry(String id, String name, float scale, float side, float behind) {}

    public static final List<Entry> READY_MADE = List.of(
            new Entry("void_sword", "Void Wyvern", 1f / 0.45f, -3f, 1f),
            new Entry("crystal_greatsword", "Crystal Greatsword", 1.15f, 0f, 0f),
            new Entry("frost_katana", "Frost Katana", 1.1f, 0f, 0f),
            new Entry("reaper_scythe", "Reaper Scythe", 1.05f, 0f, 0f),
            new Entry("ember_axe", "Ember Axe", 1.05f, 0f, 0f),
            new Entry("twin_blades", "Twin Blades", 1.1f, 0f, 0f));

    /** A model and its pictures on the graphics card. */
    public record Loaded(Entry entry, CosmeticModel model, List<Identifier> textures) {}

    /** Null inside: it could not be read, and is not tried again until the folder is read again. */
    private static final Map<String, Loaded> loaded = new HashMap<>();
    private static List<Entry> own;
    private static final Map<UUID, Sway> sways = new HashMap<>();

    // ------------------------------------------------------------------ the models

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("resurgence").resolve("cosmetics");
    }

    /** The .bbmodel files of the player. */
    public static List<Entry> own() {
        if (own == null) {
            List<Entry> l = new ArrayList<>();
            if (Files.isDirectory(folder())) {
                try (var files = Files.list(folder())) {
                    files.map(p -> p.getFileName().toString()).filter(n -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".bbmodel")).sorted()
                            .limit(200).forEach(n -> l.add(new Entry("file:" + n, n.substring(0, n.length() - 8), 1f, 0f, 0f)));
                } catch (IOException e) {
                    ResurgenceClient.LOGGER.warn("Could not read the folder of the cosmetics", e);
                }
            }
            own = l;
        }
        return own;
    }

    /** Reads the folder again the next time; a file may have changed. */
    public static void forgetOwn() {
        own = null;
        var textures = Minecraft.getInstance().getTextureManager();
        loaded.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith("file:")) {
                return false;
            }
            if (e.getValue() != null) {
                e.getValue().textures().forEach(textures::release);
            }
            return true;
        });
    }

    public static Loaded get(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        if (!loaded.containsKey(id)) {
            loaded.put(id, load(id));
        }
        return loaded.get(id);
    }

    private static Loaded load(String id) {
        Entry entry = null;
        for (List<Entry> l : List.of(READY_MADE, own())) {
            for (Entry e : l) {
                if (e.id().equals(id)) {
                    entry = e;
                }
            }
        }
        if (entry == null) {
            return null;
        }
        try {
            CosmeticModel m = CosmeticModel.parse(read(id));
            List<NativeImage> images = new ArrayList<>();
            try {
                for (byte[] png : m.pictures) {
                    images.add(NativeImage.read(png));
                }
            } catch (IOException | RuntimeException e) {
                images.forEach(NativeImage::close);
                throw e;
            }
            List<Identifier> textures = new ArrayList<>();
            for (NativeImage image : images) {
                Identifier at = ResurgenceClient.id("cosmetic/" + Integer.toHexString(id.hashCode()) + "_" + textures.size());
                Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(() -> "Cosmetic " + id, image));
                textures.add(at);
            }
            return new Loaded(entry, m, textures);
        } catch (IOException | RuntimeException e) {
            ResurgenceClient.LOGGER.warn("The cosmetic {} cannot be used: {}", id, e.toString());
            return null;
        }
    }

    private static String read(String id) throws IOException {
        if (id.startsWith("file:")) {
            Path f = folder().resolve(id.substring(5)).normalize();
            if (!folder().equals(f.getParent()) || Files.size(f) > MAX_FILE) {
                throw new IOException("Not a file of the folder, or larger than 8 MB");
            }
            return Files.readString(f);
        }
        try (InputStream in = Cosmetics.class.getResourceAsStream("/resurgence-cosmetics/" + id + ".bbmodel")) {
            if (in == null) {
                throw new IOException("Missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // ------------------------------------------------------------------ in the world

    /** What one player wears in this frame. */
    private record Worn(Loaded look, float out, float side) {}

    private static final RenderStateDataKey<Worn> WORN = RenderStateDataKey.create(() -> "Resurgence cosmetic");

    public static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new Layer(avatar));
            }
        });
    }

    public static void tick(Minecraft mc) {
        Config c = Config.get();
        if (mc.level == null || mc.isPaused() || c.cosmeticBack.isEmpty() || !c.cosmeticSway) {
            if (mc.level == null || !c.cosmeticSway) {
                sways.clear();
            }
            return;
        }
        sways.keySet().removeIf(id -> mc.level.getPlayerByUUID(id) == null);
        for (Player p : mc.level.players()) {
            if (p == mc.player || c.cosmeticWho == 1) {
                double yaw = Math.toRadians(p.yBodyRot);
                double x = p.getX() - p.xo;
                double z = p.getZ() - p.zo;
                sways.computeIfAbsent(p.getUUID(), k -> new Sway())
                        .tick(-x * Math.sin(yaw) + z * Math.cos(yaw), x * Math.cos(yaw) + z * Math.sin(yaw), c);
            }
        }
    }

    public static void extract(Avatar avatar, AvatarRenderState state, float partial) {
        Config c = Config.get();
        Loaded look = null;
        if (!c.cosmeticBack.isEmpty() && avatar instanceof Player p && (c.cosmeticWho == 1 || p == Minecraft.getInstance().player)
                && !(c.cosmeticHideHeld && (weapon(p.getMainHandItem()) || weapon(p.getOffhandItem())))
                && !(c.cosmeticHideElytra && p.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER))) {
            look = get(c.cosmeticBack);
        }
        Sway s = look == null ? null : sways.get(avatar.getUUID());
        ((FabricRenderState) state).setData(WORN, look == null ? null
                : new Worn(look, s == null ? 0f : s.at(0, partial), s == null ? 0f : s.at(1, partial)));
    }

    private static boolean weapon(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS) || s.is(Items.TRIDENT) || s.is(Items.MACE);
    }

    private static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
        @SuppressWarnings("unchecked")
        Layer(LivingEntityRenderer<?, ?, ?> renderer) {
            super((RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) renderer);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yaw, float pitch) {
            Worn worn = ((FabricRenderState) state).getData(WORN);
            if (worn == null || state.isInvisible) {
                return;
            }
            Config c = Config.get();
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            place(pose, worn.look().entry(), worn.out(), worn.side(), state.chestEquipment.isEmpty() ? 0f : 1f, c);
            draw(worn.look(), pose, out, light, LivingEntityRenderer.getOverlayCoords(state, 0f), c);
            pose.popPose();
        }
    }

    /** From the space of the body (y down, blocks) to the one of the model (y up, 16 to a block), with the settings. */
    private static void place(PoseStack pose, Entry e, float out, float side, float armor, Config c) {
        pose.scale(-1f / 16, -1f / 16, 1f / 16);
        pose.translate(0f, 0f, 2.5f); // hangs from the neck, which is at 24 in the model
        pose.mulPose(Axis.ZP.rotationDegrees(side));
        pose.mulPose(Axis.XP.rotationDegrees(out));
        pose.translate(0f, -24f, -2.5f);
        pose.translate(e.side() + c.cosmeticSide, 18f + c.cosmeticHeight, 3.6f + e.behind() + c.cosmeticBehind + armor);
        pose.mulPose(Axis.ZP.rotationDegrees(c.cosmeticAngle));
        float s = e.scale() * c.cosmeticSize / 100f;
        pose.scale(c.cosmeticMirror ? -s : s, s, s);
        pose.translate(0f, -18f, -3.6f);
    }

    private static void draw(Loaded look, PoseStack pose, SubmitNodeCollector out, int light, int overlay, Config c) {
        for (int t = 0; t < look.textures().size(); t++) {
            int texture = t;
            out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(look.textures().get(t)),
                    (at, v) -> vertices(look.model(), texture, at, v, light, overlay, c.cosmeticGlow));
        }
        if (c.cosmeticGlint) {
            out.order(1).submitCustomGeometry(pose, RenderTypes.entityGlint(), (at, v) -> vertices(look.model(), -1, at, v, light, overlay, false));
        }
    }

    private static void vertices(CosmeticModel m, int texture, PoseStack.Pose at, VertexConsumer v, int light, int overlay, boolean glow) {
        for (CosmeticModel.Quad q : m.quads) {
            if (texture >= 0 && q.texture() != texture) {
                continue;
            }
            int l = glow ? LightTexture.FULL_BRIGHT : LightTexture.lightCoordsWithEmission(light, q.glow());
            float[] p = q.corners();
            for (int i = 3; i >= 0; i--) { // counted the other way round: seen from outside
                v.addVertex(at, p[i * 5], p[i * 5 + 1], p[i * 5 + 2]).setColor(-1).setUv(p[i * 5 + 3], p[i * 5 + 4])
                        .setOverlay(overlay).setLight(l).setNormal(at, q.nx(), q.ny(), q.nz());
            }
        }
    }
}

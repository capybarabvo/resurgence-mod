package com.resurgence.client.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.media.MediaTexture;
import com.resurgence.client.modules.ShieldImage;
import com.resurgence.client.ui.MenuScreen;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Which cape a player wears, and how it moves: your own one, one from a file, one from another service, or the one of the game. */
public final class Capes {
    private Capes() {}

    public static final String[] LAYOUTS = {"Automatic", "A picture", "Texture of a cape"};
    public static final String[] PATTERNS = {"Plain", "Fade", "Border", "Stripes", "Halves", "Diamonds"};
    public static final String[] MOVEMENTS = {"Cloth", "Bend"};
    private static final String[] ENDINGS = {".png", ".jpg", ".jpeg", ".gif", ".mp4", ".mov"};
    private static final int MAX_FILES = 12;
    /** Ticks after which a cape nobody looks at is no longer moved. */
    private static final int UNSEEN = 40;

    /** The elytra of the game, for a cape without one. */
    private static final ClientAsset.Texture WINGS = asset(Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png"));

    private static final MediaTexture own = MediaTexture.forCape("cape");

    // ------------------------------------------------------------------ files for certain players

    private static final class Opened {
        final MediaTexture media;
        long used = System.currentTimeMillis();

        Opened(int n) {
            media = MediaTexture.forCape("cape_file_" + n);
        }
    }

    private static Map<String, Path> files;
    private static final Map<Path, Opened> opened = new HashMap<>();
    private static int openedCount;

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("resurgence").resolve("capes");
    }

    /** Names in small letters without the ending. */
    private static Map<String, Path> files() {
        if (files == null) {
            files = new HashMap<>();
            if (Files.isDirectory(folder())) {
                try (var l = Files.list(folder())) {
                    l.limit(2000).forEach(p -> {
                        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                        for (String e : ENDINGS) {
                            if (n.endsWith(e)) {
                                files.put(n.substring(0, n.length() - e.length()), p);
                            }
                        }
                    });
                } catch (IOException e) {
                    ResurgenceClient.LOGGER.warn("Could not read the folder of the capes", e);
                }
            }
        }
        return files;
    }

    /** Reads the folder and asks the services again. */
    public static void again() {
        files = null;
        opened.values().forEach(o -> o.media.open(""));
        opened.clear();
        CapeServices.forget();
    }

    public static String filesStatus() {
        int n = files().size();
        return n == 0 ? "Name a file like the player: Notch.png" : n + (n == 1 ? " file" : " files") + ", named like the players";
    }

    private static MediaTexture fileFor(Player p) {
        Map<String, Path> l = files();
        if (l.isEmpty()) {
            return null;
        }
        Path f = l.get(p.getGameProfile().name().toLowerCase(Locale.ROOT));
        f = f == null ? l.get(p.getUUID().toString()) : f;
        f = f == null ? l.get("everyone") : f;
        if (f == null) {
            return null;
        }
        Opened o = opened.get(f);
        if (o == null) {
            if (opened.size() >= MAX_FILES) {
                return null;
            }
            o = new Opened(openedCount++);
            o.media.open(f.toString());
            opened.put(f, o);
        }
        o.used = System.currentTimeMillis();
        return o.media;
    }

    // ------------------------------------------------------------------ every tick

    private static final class Moving {
        final CapeCloth cloth = new CapeCloth();
        float yaw;
        int unseen;

        Moving(Player p) {
            yaw = p.yBodyRot;
        }
    }

    private static final Map<UUID, Moving> moving = new HashMap<>();

    public static void tick(Minecraft mc) {
        Config c = Config.get();
        own.open(c.capeEnabled ? c.capeSource : "");
        long now = System.currentTimeMillis();
        opened.values().removeIf(o -> {
            boolean old = now - o.used > 30_000;
            if (old) {
                o.media.open("");
            }
            return old;
        });
        if (mc.level == null || !c.capeWave || c.capeMove != 0) {
            moving.clear();
            return;
        }
        boolean paused = mc.isPaused();
        if (paused && !(mc.screen instanceof MenuScreen)) { // the menu shows how it moves
            return;
        }
        CapeCloth.Feel feel = new CapeCloth.Feel(c.capeWind, c.capeFlight, c.capeWeight, c.capeStiffness, c.capeSideways);
        moving.entrySet().removeIf(e -> {
            Player p = mc.level.getPlayerByUUID(e.getKey());
            Moving m = e.getValue();
            if (p == null || ++m.unseen > UNSEEN) {
                return true;
            }
            double yaw = Math.toRadians(p.yBodyRot);
            double x = paused ? 0 : p.getX() - p.xo;
            double y = paused ? 0 : p.getY() - p.yo;
            double z = paused ? 0 : p.getZ() - p.zo;
            float turn = net.minecraft.util.Mth.wrapDegrees(p.yBodyRot - m.yaw);
            m.yaw = p.yBodyRot;
            double pitch = p.isCrouching() ? 0.5 : 0;
            float swim = p.getSwimAmount(1f);
            if (swim > 0) {
                pitch += swim * (Math.PI / 2 + (p.isInWater() ? Math.toRadians(p.getXRot()) : 0) - pitch);
            }
            m.cloth.tick(new CapeCloth.Move(-x * Math.sin(yaw) + z * Math.cos(yaw), y, x * Math.cos(yaw) + z * Math.sin(yaw),
                    turn, pitch, p.isInWater()), feel);
            return false;
        });
    }

    // ------------------------------------------------------------------ in the world

    private record Picture(Identifier texture, ShieldImage.Area area) {}

    /** What one player wears in this frame. A texture in the layout of the game, or colors with a picture on top. */
    private record Worn(Identifier game, Picture picture, float[] shape, boolean blocks, boolean glint, boolean glow) {}

    private static final RenderStateDataKey<Worn> WORN = RenderStateDataKey.create(() -> "Resurgence cape");

    public static void extract(Avatar avatar, AvatarRenderState state, float partial) {
        Worn worn = null;
        if (avatar instanceof Player p && !state.isInvisible && state.showCape) {
            worn = worn(p, state, partial);
        }
        ((FabricRenderState) state).setData(WORN, worn);
    }

    private static Worn worn(Player p, AvatarRenderState state, float partial) {
        Config c = Config.get();
        boolean me = p == Minecraft.getInstance().player;
        boolean mine = c.capeEnabled && (me || c.capeWho == 1);
        boolean painted = false;
        boolean glint = false;
        Picture picture = null;
        MediaTexture media = mine ? own : fileFor(p);
        if (mine || media != null) {
            Identifier texture = media.texture();
            if (texture != null && asCape(media)) {
                state.skin = wearing(state.skin, texture, media.wings());
            } else if (mine || texture != null) {
                painted = true;
                picture = texture == null ? null : new Picture(texture, area(media));
            }
            glint = mine && c.capeGlint;
        } else if (CapeServices.any() && !(c.capeKeepOfficial && state.skin.cape() != null)) {
            CapeServices.Look look = CapeServices.find(p);
            if (look != null) {
                state.skin = wearing(state.skin, look.now(), look.wings());
                glint = look.glint();
            }
        }
        boolean wave = c.capeWave && (me || c.capeWaveWho == 0);
        if (!painted && state.skin.cape() == null || !painted && !wave && !glint && !(mine && c.capeGlow)) {
            return null; // the game does it
        }
        float[] shape;
        if (wave && c.capeMove == 0) {
            Moving m = moving.computeIfAbsent(p.getUUID(), k -> new Moving(p));
            m.unseen = 0;
            shape = m.cloth.shape(partial);
        } else {
            shape = CapeCloth.still(state.capeFlap, state.capeLean, state.capeLean2, wave ? 1f : 0f, wave ? c.capeWind / 100f : 0f, state.ageInTicks);
        }
        return new Worn(painted ? null : state.skin.cape().texturePath(), picture, shape, wave && c.capeBlocks, glint, mine && c.capeGlow);
    }

    private static boolean asCape(MediaTexture m) {
        int layout = Config.get().capeLayout;
        return layout == 2 || layout == 0 && m.looksLikeCape();
    }

    private static ShieldImage.Area area(MediaTexture m) {
        Config c = Config.get();
        return ShieldImage.area(m.width(), m.height(), CapeMesh.HALF, CapeCloth.ROWS / 2f, c.capeFit, c.capeAcross / 100f, c.capeDown / 100f);
    }

    private static ClientAsset.Texture asset(Identifier texture) {
        return new ClientAsset.ResourceTexture(texture, texture);
    }

    private static PlayerSkin wearing(PlayerSkin s, Identifier cape, boolean wings) {
        ClientAsset.Texture elytra = wings && Config.get().capeElytra ? asset(cape) : s.elytra() != null ? s.elytra() : s.cape() != null ? s.cape() : WINGS;
        return new PlayerSkin(s.body(), asset(cape), elytra, s.model(), s.secure());
    }

    /** Whether something is painted where the elytra is. @param w of a picture in the layout of the game */
    public static boolean wings(java.util.function.IntBinaryOperator pixel, int w) {
        int one = Math.max(1, w / 64);
        for (int y = 0; y < 22; y++) {
            for (int x = 22; x < 46; x++) {
                if (pixel.applyAsInt(x * one, y * one) >>> 24 > 10) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Instead of the cape of the game. False: that one is right. */
    public static boolean submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, PlayerModel parent, boolean armor) {
        Worn w = ((FabricRenderState) state).getData(WORN);
        if (w == null) {
            return false;
        }
        Config c = Config.get();
        pose.pushPose();
        if (armor) {
            pose.translate(0f, -0.053125f, 0.06875f);
        }
        parent.body.translateAndRotate(pose);
        int l = w.glow ? LightTexture.FULL_BRIGHT : light;
        int o = OverlayTexture.NO_OVERLAY;
        if (w.game != null) {
            CapeMesh mesh = new CapeMesh(w.shape, w.blocks, -1, l, o);
            out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(w.game), (at, v) -> mesh.whole(at, v, CapeMesh.Skin.GAME));
        } else {
            CapeMesh base = new CapeMesh(w.shape, w.blocks, Colors.argb(c.capeColor), l, o);
            out.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(mask(0)), (at, v) -> base.whole(at, v, CapeMesh.Skin.PLAIN));
            float gap = 0.015f + 0.004f * (float) Math.sqrt(state.distanceToCameraSq); // or they would flicker from afar
            if (c.capePattern > 0) {
                CapeMesh top = new CapeMesh(w.shape, w.blocks, Colors.argb(c.capeColor2), l, o);
                out.order(1).submitCustomGeometry(pose, RenderTypes.entityTranslucent(mask(c.capePattern)), (at, v) -> {
                    top.picture(at, v, CapeMesh.HALF, CapeCloth.ROWS / 2f, FULL, gap, false);
                    top.picture(at, v, CapeMesh.HALF, CapeCloth.ROWS / 2f, FULL, gap, true);
                });
            }
            if (w.picture != null) {
                ShieldImage.Area a = w.picture.area;
                float[] uv = {a.u0(), a.v0(), a.u1(), a.v1()};
                CapeMesh top = new CapeMesh(w.shape, w.blocks, -1, l, o);
                out.order(2).submitCustomGeometry(pose, RenderTypes.entityTranslucent(w.picture.texture), (at, v) -> {
                    top.picture(at, v, a.halfW(), a.halfH(), uv, gap * 2, false);
                    if (c.capeInside) {
                        top.picture(at, v, a.halfW(), a.halfH(), uv, gap * 2, true);
                    }
                });
            }
        }
        if (w.glint) {
            CapeMesh mesh = new CapeMesh(w.shape, w.blocks, -1, l, o);
            out.order(3).submitCustomGeometry(pose, RenderTypes.entityGlint(), (at, v) -> mesh.whole(at, v, CapeMesh.Skin.PLAIN));
        }
        pose.popPose();
        return true;
    }

    private static final float[] FULL = {0, 0, 1, 1};

    // ------------------------------------------------------------------ patterns

    private static final int MASK_W = 80;
    private static final int MASK_H = 128;
    private static final Identifier[] masks = new Identifier[PATTERNS.length];

    /** White where the second color goes. The first one is white all over. */
    private static Identifier mask(int pattern) {
        if (masks[pattern] == null) {
            NativeImage image = new NativeImage(MASK_W, MASK_H, false);
            for (int y = 0; y < MASK_H; y++) {
                for (int x = 0; x < MASK_W; x++) {
                    float part = pattern == 0 ? 1f : (painted(pattern, x + 0.25f, y + 0.25f) + painted(pattern, x + 0.75f, y + 0.25f)
                            + painted(pattern, x + 0.25f, y + 0.75f) + painted(pattern, x + 0.75f, y + 0.75f)) / 4;
                    image.setPixel(x, y, ARGB.color(Math.round(255 * part), 0xFFFFFF));
                }
            }
            Identifier id = ResurgenceClient.id("cape/pattern_" + pattern);
            Minecraft.getInstance().getTextureManager().register(id, new Mask(id, image));
            masks[pattern] = id;
        }
        return masks[pattern];
    }

    private static final class Mask extends DynamicTexture {
        Mask(Identifier id, NativeImage image) {
            super(id::toString, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    /** How much of the second color is here, 0 to 1. Eight points are a sixteenth of a block. */
    static float painted(int pattern, float x, float y) {
        return switch (pattern) {
            case 1 -> Math.max(0f, Math.min(1f, (y / MASK_H - 0.15f) / 0.75f));
            case 2 -> Math.min(Math.min(x, MASK_W - x), Math.min(y, MASK_H - y)) < 6 ? 1 : 0;
            case 3 -> (int) (x / 16) % 2 == 1 ? 1 : 0;
            case 4 -> x >= MASK_W / 2f ? 1 : 0;
            case 5 -> {
                float dx = Math.abs(x % 40 - 20) / 20;
                float dy = Math.abs(y % 64 - 32) / 32;
                yield dx + dy < 0.62f ? 1 : 0;
            }
            default -> 1;
        };
    }

    // ------------------------------------------------------------------ in the menu

    public static String status() {
        Config c = Config.get();
        return !c.capeEnabled && !c.capeSource.isEmpty() ? "Switch your cape on to load it" : own.status();
    }

    /** The outer side of your cape, flat. @param worn with the picture on it; the others only show what they are like */
    public static void draw(GuiGraphics g, int pattern, float x, float y, float h, float alpha, boolean worn) {
        Config c = Config.get();
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(h / 160f, h / 160f); // ten points are a sixteenth of a block
        Identifier texture = worn ? own.texture() : null;
        if (texture != null && asCape(own)) {
            int tw = own.width();
            int th = own.height();
            g.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, tw / 64f, th / 32f, 100, 160, Math.round(tw * 10 / 64f), Math.round(th * 16 / 32f), tw, th,
                    ARGB.white(alpha));
        } else {
            blit(g, mask(0), 0, 0, 100, 160, FULL, fade(Colors.argb(c.capeColor), alpha));
            if (pattern > 0) {
                blit(g, mask(pattern), 0, 0, 100, 160, FULL, fade(Colors.argb(c.capeColor2), alpha));
            }
            if (texture != null) {
                ShieldImage.Area a = area(own);
                int w = Math.round(a.halfW() * 20);
                int hh = Math.round(a.halfH() * 20);
                blit(g, texture, 50 - w / 2, 80 - hh / 2, w, hh, new float[]{a.u0(), a.v0(), a.u1(), a.v1()}, ARGB.white(alpha));
            }
        }
        g.pose().popMatrix();
    }

    private static int fade(int argb, float alpha) {
        return ARGB.color(Math.min(1f, alpha), argb);
    }

    private static void blit(GuiGraphics g, Identifier texture, int x, int y, int w, int h, float[] uv, int color) {
        int size = 4096; // the picture counts as this large, whatever it is
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, uv[0] * size, uv[1] * size, w, h, Math.round((uv[2] - uv[0]) * size),
                Math.round((uv[3] - uv[1]) * size), size, size, color);
    }
}

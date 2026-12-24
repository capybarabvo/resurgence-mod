package com.resurgence.client.modules;

/* The idea of a picture on the shield is from Shield Statuses by Walksy (https://github.com/Walksy/ShieldStatus), MIT License. */

import com.mojang.blaze3d.vertex.PoseStack;
import com.resurgence.client.Config;
import com.resurgence.client.media.MediaTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;

/** Your own picture, GIF or video on the shield. Only you see it. */
public final class ShieldImage {
    private ShieldImage() {}

    public static final String[] PLAYERS = {"Everyone", "Only you"};
    public static final String[] FITS = {"Fill", "Whole picture", "Stretch"};

    private static final MediaTexture main = new MediaTexture("shield");
    private static final MediaTexture disabled = new MediaTexture("shield_disabled");

    /** Half the size on the shield in sixteenths of a block, and the part of the picture that is shown. */
    public record Area(float halfW, float halfH, float u0, float v0, float u1, float v1) {}

    record Picture(Identifier texture, Area area, int color, boolean inside) {}

    /** Every tick: starts loading what was chosen, and frees it when the module is switched off. */
    public static void tick() {
        Config c = Config.get();
        main.open(c.shieldImageEnabled ? c.shieldImageSource : "");
        disabled.open(c.shieldImageEnabled && c.shieldImageOther ? c.shieldImageOtherSource : "");
    }

    public static String status(boolean other) {
        Config c = Config.get();
        if (!c.shieldImageEnabled && !(other ? c.shieldImageOtherSource : c.shieldImageSource).isEmpty()) {
            return "Switch the module on to load it";
        }
        return (other ? disabled : main).status();
    }

    static Picture picture(Player holder, boolean knockedOut) {
        Config c = Config.get();
        if (!c.shieldImageEnabled || c.shieldImagePlayers == 1 && holder != Minecraft.getInstance().player) {
            return null;
        }
        MediaTexture media = main;
        Identifier texture = null;
        if (knockedOut && c.shieldImageOther && !TournamentMode.blocks("shieldImage")) {
            media = disabled;
            texture = media.texture();
        }
        if (texture == null) {
            media = main;
            texture = media.texture();
        }
        if (texture == null) {
            return null;
        }
        Area area = area(media.width(), media.height(), c.shieldImageFull ? 6f : 5f, c.shieldImageFull ? 11f : 10f,
                c.shieldImageFit, c.shieldImageAcross / 100f, c.shieldImageDown / 100f);
        return new Picture(texture, area, ARGB.color(c.shieldImageOpacity / 100f, 0xFFFFFF), c.shieldImageInside);
    }

    public static Area area(int w, int h, float halfW, float halfH, int fit, float across, float down) {
        float picture = (float) w / h;
        float shield = halfW / halfH;
        if (fit == 2) {
            return new Area(halfW, halfH, 0f, 0f, 1f, 1f);
        }
        if (fit == 1) {
            return picture > shield ? new Area(halfW, halfW / picture, 0f, 0f, 1f, 1f) : new Area(halfH * picture, halfH, 0f, 0f, 1f, 1f);
        }
        float partW = Math.min(1f, shield / picture);
        float partH = Math.min(1f, picture / shield);
        float u = (1f - partW) * across;
        float v = (1f - partH) * down;
        return new Area(halfW, halfH, u, v, u + partW, v + partH);
    }

    static void draw(Picture p, PoseStack pose, SubmitNodeCollector out, int order, int light, int overlay) {
        Area a = p.area;
        out.order(order).submitCustomGeometry(pose, RenderTypes.entityTranslucent(p.texture), (at, vertices) -> {
            ShieldStatus.front(at, vertices, a.halfW, a.halfH, a.u0, a.v0, a.u1, a.v1, p.color, light, overlay);
            if (p.inside) {
                ShieldStatus.back(at, vertices, a.halfW, a.halfH, a.u0, a.v0, a.u1, a.v1, p.color, light, overlay);
            }
        });
    }
}

package com.resurgence.client.modules;

/* Features of Custom Hitboxes by Walksy (https://modrinth.com/mod/custom-hitboxes), MIT, used with the author's permission. */

import com.resurgence.client.Colors;
import com.resurgence.client.Config;
import com.resurgence.client.hud.CrosshairShape;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoPrimitives;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

/**
 * Hitboxes in your own style, instead of those of F3+B. They go through the gizmos of Minecraft, like the vanilla
 * ones: hidden behind walls, and drawn correctly with Sodium and Iris.
 */
public final class Hitboxes {
    private Hitboxes() {}

    /** Style 0 is used by every kind of entity that has no style of its own. */
    public static final String[] KINDS = {"Default", "Players", "Hostile mobs", "Other mobs", "End crystals", "Items", "Projectiles", "Other"};
    public static final String[] SHOW = {"Always", "With F3+B"};

    private static final int SLICES = 10; // steps of a gradient
    private static final double FULL_WIDTH_DISTANCE = 5.0;
    private static final double FADE_BLOCKS = 3.0;

    // ------------------------------------------------------------------ styles

    public static HitboxStyle[] defaults() {
        HitboxStyle[] s = new HitboxStyle[KINDS.length];
        for (int i = 0; i < s.length; i++) {
            s[i] = new HitboxStyle();
        }
        return s;
    }

    /** Fills what is missing in the config file. */
    public static HitboxStyle[] repaired(HitboxStyle[] in) {
        HitboxStyle[] s = defaults();
        for (int i = 0; in != null && i < Math.min(in.length, s.length); i++) {
            if (in[i] != null) {
                s[i] = in[i];
                s[i].clamp();
            }
        }
        return s;
    }

    /** The style a kind of entity is drawn with. */
    public static HitboxStyle style(int kind) {
        HitboxStyle[] all = Config.get().hitboxStyles;
        return all[kind].own ? all[kind] : all[0];
    }

    /** The style to change for a kind: it gets its own one, starting as a copy of the default. */
    public static HitboxStyle edit(int kind) {
        if (kind > 0) {
            setOwn(kind, true);
        }
        return Config.get().hitboxStyles[kind];
    }

    public static void setOwn(int kind, boolean own) {
        HitboxStyle s = Config.get().hitboxStyles[kind];
        if (own && !s.own && kind > 0) {
            s.copyLook(Config.get().hitboxStyles[0]);
        }
        s.own = own && kind > 0;
    }

    /** With the default hidden, only the kinds with a style of their own are left. */
    static boolean shown(int kind) {
        HitboxStyle[] all = Config.get().hitboxStyles;
        return all[kind].show && (all[kind].own || all[0].show);
    }

    private static int kind(Entity e) {
        if (e instanceof Player) return 1;
        if (e instanceof Enemy) return 2;
        if (e instanceof Mob) return 3;
        if (e instanceof EndCrystal) return 4;
        if (e instanceof ItemEntity || e instanceof ExperienceOrb) return 5;
        if (e instanceof Projectile) return 6;
        return 7;
    }

    // ------------------------------------------------------------------ drawing

    /** Called by DebugRendererMixin where Minecraft adds its own debug shapes. */
    public static void render(Frustum frustum, double camX, double camY, double camZ, float partial) {
        Config c = Config.get();
        Minecraft mc = Minecraft.getInstance();
        if (!c.hitboxEnabled || mc.level == null || mc.player == null
                || (c.hitboxShow == 1 && !mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES))) {
            return;
        }
        Vec3 camera = new Vec3(camX, camY, camZ);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.isInvisible() || !frustum.isVisible(e.getBoundingBox())
                    || (e == mc.getCameraEntity() && mc.options.getCameraType() == CameraType.FIRST_PERSON)
                    || (e == mc.player && !c.hitboxSelf)
                    || (c.hitboxGliding && e instanceof Player p && !p.isFallFlying())) {
                continue;
            }
            int kind = kind(e);
            if (shown(kind)) {
                draw(mc, c, e, style(kind), camera, partial);
            }
        }
    }

    private static void draw(Minecraft mc, Config c, Entity e, HitboxStyle s, Vec3 camera, float partial) {
        Vec3 pos = e.getPosition(partial);
        double distance = pos.distanceTo(camera);
        float opacity = opacity(s, distance);
        if (opacity <= 0f) {
            return;
        }
        float width = lineWidth(s, distance);
        AABB box = e.getBoundingBox().move(pos.subtract(e.position()));

        int highlight = highlight(mc, e, s);
        int line = highlight >= 0 ? highlight : s.lineColor;
        int lineTop = highlight < 0 && s.lineGradient ? s.lineGradientColor : line;
        int fill = highlight >= 0 ? highlight : s.fillColor;
        int fillTop = highlight < 0 && s.fillGradient ? s.fillGradientColor : fill;
        int l0 = color(line, opacity);
        int l1 = color(lineTop, opacity);
        if (highlight < 0 && c.hitboxTeams && e.getTeam() != null) {
            l0 = l1 = ARGB.color(Math.round(opacity * 255), e.getTeamColor());
        }
        int f0 = color(fill, opacity * s.fillOpacity / 100f);
        int f1 = color(fillTop, opacity * s.fillOpacity / 100f);

        Gizmos.addGizmo(new Box(box, s.lines, l0, l1, width, s.fill, f0, f1));
        if (e instanceof EnderDragon dragon) {
            for (EnderDragonPart part : dragon.getSubEntities()) {
                AABB b = part.getBoundingBox().move(part.getPosition(partial).subtract(part.position()));
                Gizmos.addGizmo(new Box(b, s.lines, l0, l1, width, s.fill, f0, f1));
            }
        }
        if (s.eyes && e instanceof LivingEntity) {
            double y = box.minY + e.getEyeHeight();
            int col = color(s.eyesColor, opacity);
            AABB eyes = new AABB(box.minX, y - 0.01, box.minZ, box.maxX, y + 0.01, box.maxZ).inflate(0.001, 0, 0.001);
            Gizmos.addGizmo(new Box(eyes, !s.eyesFill, col, col, width, s.eyesFill, col, col));
        }
        if (s.look) {
            Vec3 from = pos.add(0, e.getEyeHeight(), 0);
            Vec3 to = from.add(e.getViewVector(partial).scale(s.lookLength / 10.0));
            int col = color(s.lookColor, opacity);
            if (s.lookArrow) {
                Gizmos.arrow(from, to, col, width);
            } else {
                Gizmos.line(from, to, col, width);
            }
        }
    }

    /** Color of what is happening to the entity, or -1. */
    private static int highlight(Minecraft mc, Entity e, HitboxStyle s) {
        if (s.hurt && e instanceof LivingEntity living && living.hurtTime > 0) {
            return s.hurtColor;
        }
        if (s.targeted && targeted(mc.crosshairPickEntity, e)) {
            return s.targetedColor;
        }
        if (s.inRange && e != mc.player
                && e.getBoundingBox().distanceToSqr(mc.player.getEyePosition()) <= Mth.square(mc.player.entityInteractionRange())) {
            return s.inRangeColor;
        }
        return -1;
    }

    private static boolean targeted(Entity target, Entity e) {
        return target == e || (target instanceof EnderDragonPart part && part.parentMob == e);
    }

    /** 0 inside the vanish distance; with "fade" it comes back over the next blocks. */
    static float opacity(HitboxStyle s, double distance) {
        if (!s.vanish) {
            return 1f;
        }
        if (distance <= s.vanishDistance) {
            return 0f;
        }
        return s.vanishFade ? (float) Math.min(1.0, (distance - s.vanishDistance) / FADE_BLOCKS) : 1f;
    }

    /** Thinner far away, otherwise a distant box is one blob of lines. */
    static float lineWidth(HitboxStyle s, double distance) {
        float w = s.lineWidth / 10f;
        return Math.max(Math.min(1f, w), (float) (w * Math.min(1.0, FULL_WIDTH_DISTANCE / Math.max(distance, 0.001))));
    }

    static int color(int value, float opacity) {
        return ARGB.color(Math.round(opacity * 255), Colors.argb(value));
    }

    /** A box whose color can change from the bottom (0) to the top (1). */
    record Box(AABB b, boolean lines, int line0, int line1, float width, boolean fill, int fill0, int fill1) implements Gizmo {
        @Override
        public void emit(GizmoPrimitives out, float alpha) {
            if (fill) { // only the outer side of a quad is drawn, so the order of the corners matters
                int n = fill0 == fill1 ? 1 : SLICES;
                out.addQuad(corner(0, 0), corner(1, 0), corner(2, 0), corner(3, 0), ARGB.multiplyAlpha(fill0, alpha));
                out.addQuad(corner(3, 1), corner(2, 1), corner(1, 1), corner(0, 1), ARGB.multiplyAlpha(fill1, alpha));
                for (int i = 0; i < n; i++) {
                    int c = ARGB.multiplyAlpha(slice(fill0, fill1, i, n), alpha);
                    double y0 = (double) i / n;
                    double y1 = (i + 1.0) / n;
                    for (int k = 0; k < 4; k++) {
                        out.addQuad(corner(k, y0), corner(k, y1), corner(k + 1, y1), corner(k + 1, y0), c);
                    }
                }
            }
            if (lines) {
                int n = line0 == line1 ? 1 : SLICES;
                for (int k = 0; k < 4; k++) {
                    out.addLine(corner(k, 0), corner(k + 1, 0), ARGB.multiplyAlpha(line0, alpha), width);
                    out.addLine(corner(k, 1), corner(k + 1, 1), ARGB.multiplyAlpha(line1, alpha), width);
                    for (int i = 0; i < n; i++) {
                        out.addLine(corner(k, (double) i / n), corner(k, (i + 1.0) / n),
                                ARGB.multiplyAlpha(slice(line0, line1, i, n), alpha), width);
                    }
                }
            }
        }

        /** The four corners in order around the box, at a height from 0 to 1. */
        private Vec3 corner(int k, double height) {
            int i = k & 3;
            return new Vec3(i == 1 || i == 2 ? b.maxX : b.minX, Mth.lerp(height, b.minY, b.maxY), i >= 2 ? b.maxZ : b.minZ);
        }
    }

    static int slice(int from, int to, int i, int n) {
        return n == 1 ? from : ARGB.srgbLerp((i + 0.5f) / n, from, to);
    }
}

package com.resurgence.client.modules;

/* Shield positions from SideShieldTexturePack (https://modrinth.com/resourcepack/sideshieldpack), MIT License, used with the author's permission. */

import com.resurgence.client.Config;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

/**
 * The shield lies on its side in first person and covers less while blocking. The positions are those of the resource
 * pack, but they are chosen for every frame: no pack to load, no reload, and the shield can glide between the two.
 */
public final class SideShield {
    private SideShield() {}

    private static final ItemTransform RIGHT = of(0, 90, 90, 15, 0, 10);
    private static final ItemTransform LEFT = of(0, 90, 90, 15, -20, 10);
    private static final ItemTransform RIGHT_BLOCKING = of(0, 180, -5, -15, 0.75f, -11);
    private static final ItemTransform LEFT_BLOCKING = of(0, 180, -5, 5, 2.5f, -11);

    /** How far each hand (right, left) has raised its shield, 0 to 1, and when that was. */
    private static final float[] raised = new float[2];
    private static final long[] at = new long[2];
    private static final long FORGET_NS = 250_000_000L;

    /** Units of a model file: degrees, and sixteenths of a block. */
    private static ItemTransform of(float rx, float ry, float rz, float x, float y, float z) {
        return new ItemTransform(new Vector3f(rx, ry, rz), new Vector3f(x, y, z).div(16f), new Vector3f(1.25f));
    }

    /** The position for this hand, or null where the shield stays as it is. */
    static ItemTransform transform(ItemDisplayContext context, boolean blocking) {
        if (!context.firstPerson()) {
            return null;
        }
        Config c = Config.get();
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        float p = advance(left ? 1 : 0, blocking, c.sideShieldSmooth ? c.sideShieldTime : 0, System.nanoTime());
        return blend(left ? LEFT : RIGHT, left ? LEFT_BLOCKING : RIGHT_BLOCKING, p);
    }

    static float advance(int hand, boolean blocking, int ms, long now) {
        long passed = now - at[hand];
        at[hand] = now;
        float target = blocking ? 1f : 0f;
        if (ms <= 0 || passed < 0 || passed > FORGET_NS) { // the shield was not on screen: nothing to glide from
            raised[hand] = target;
        } else {
            float step = passed / (ms * 1_000_000f);
            raised[hand] = blocking ? Math.min(1f, raised[hand] + step) : Math.max(0f, raised[hand] - step);
        }
        return raised[hand];
    }

    static ItemTransform blend(ItemTransform from, ItemTransform to, float p) {
        if (p <= 0f) {
            return from;
        }
        if (p >= 1f) {
            return to;
        }
        float s = p * p * (3f - 2f * p);
        return new ItemTransform(from.rotation().lerp(to.rotation(), s, new Vector3f()),
                from.translation().lerp(to.translation(), s, new Vector3f()), from.scale().lerp(to.scale(), s, new Vector3f()));
    }
}

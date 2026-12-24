package com.resurgence.client.modules;

import com.resurgence.client.Colors;

/* Options and default values of Custom Hitboxes by Walksy (https://modrinth.com/mod/custom-hitboxes), MIT, used with the author's permission. */

/** How the hitbox of one kind of entity looks. For the colors see Colors. */
public final class HitboxStyle {
    /** False = this kind of entity looks like the default style. */
    public boolean own = false;
    public boolean show = true;

    public boolean lines = true;
    /** Tenths of a pixel. */
    public int lineWidth = 25;
    public int lineColor = 0;
    public boolean lineGradient = false;
    public int lineGradientColor = 3;

    public boolean fill = false;
    public int fillOpacity = 25;
    public int fillColor = 0;
    public boolean fillGradient = false;
    public int fillGradientColor = 3;

    public boolean hurt = false;
    public int hurtColor = 2;
    public boolean targeted = false;
    public int targetedColor = 4;
    public boolean inRange = false;
    public int inRangeColor = 1;

    public boolean look = false;
    /** Tenths of a block. */
    public int lookLength = 20;
    public int lookColor = 7;
    public boolean lookArrow = true;

    public boolean eyes = false;
    public boolean eyesFill = false;
    public int eyesColor = 2;

    public boolean vanish = false;
    public int vanishDistance = 5;
    public boolean vanishFade = false;

    /** Everything about the look; "own" and "show" stay. */
    void copyLook(HitboxStyle o) {
        boolean keepOwn = own;
        boolean keepShow = show;
        try {
            for (var f : HitboxStyle.class.getFields()) {
                f.set(this, f.get(o));
            }
        } catch (IllegalAccessException e) {
            throw new AssertionError(e); // they are all public
        }
        own = keepOwn;
        show = keepShow;
    }

    /** Repairs values edited by hand in the config file. */
    void clamp() {
        lineWidth = range(lineWidth, 5, 100);
        fillOpacity = range(fillOpacity, 5, 100);
        lookLength = range(lookLength, 5, 100);
        vanishDistance = range(vanishDistance, 1, 30);
        lineColor = Colors.repaired(lineColor);
        lineGradientColor = Colors.repaired(lineGradientColor);
        fillColor = Colors.repaired(fillColor);
        fillGradientColor = Colors.repaired(fillGradientColor);
        hurtColor = Colors.repaired(hurtColor);
        targetedColor = Colors.repaired(targetedColor);
        inRangeColor = Colors.repaired(inRangeColor);
        lookColor = Colors.repaired(lookColor);
        eyesColor = Colors.repaired(eyesColor);
    }

    private static int range(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}

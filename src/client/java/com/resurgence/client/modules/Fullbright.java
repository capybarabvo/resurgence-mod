package com.resurgence.client.modules;

/*
 * Behaviour of Full Brightness Toggle by Serilum (https://modrinth.com/mod/full-brightness-toggle),
 * used with the author's permission: the gamma option is raised far above the vanilla maximum.
 */

import com.resurgence.client.Config;
import com.resurgence.client.mixin.OptionInstanceAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.client.player.LocalPlayer;

/**
 * The game only lets you set brightness up to 100 %, but it accepts more when the value is written
 * directly. While the module is on the brightness is held at Config.fullbrightGamma, and the player's
 * own brightness is kept aside and put back when it is turned off. options.txt never gets the high value.
 */
public final class Fullbright {
    private Fullbright() {}

    /** The player's own brightness (never above 1.0), or -1 before the module has been on. */
    private static double userGamma = -1;
    /** True while we are holding the brightness up. */
    private static boolean applied = false;
    private static double savedForOptionsFile = -1;

    private static double target() {
        return Math.max(1.0, Math.min(15.0, Config.get().fullbrightGamma / 100.0));
    }

    private static double gamma(Options o) {
        return o.gamma().get();
    }

    private static void setGamma(Options o, double value) {
        ((OptionInstanceAccessor) (Object) o.gamma()).resurgence$setValue(value);
    }

    public static void tick(Minecraft mc) {
        Options o = mc.options;
        if (o == null) {
            return;
        }
        double cur = gamma(o);
        double want = target();

        if (Config.get().fullbrightEnabled) {
            if (!applied) {
                userGamma = Math.min(cur, 1.0);
                setGamma(o, want);
                applied = true;
            } else if (cur != want) {
                if (cur > 1.0 || mc.screen == null) {
                    setGamma(o, want); // our value changed (menu) or something reset it
                } else {
                    userGamma = cur;   // the player moved the brightness slider: that is their own value now
                }
            }
        } else if (applied) {
            setGamma(o, userGamma >= 0 ? userGamma : Math.min(cur, 1.0));
            applied = false;
        }

        hideDarkness(mc);
    }

    /**
     * "Hide darkness effect": the dimming (and its fog) only exists while the player has the Darkness
     * effect, so it is dropped on this client every tick. The server still thinks you have it.
     */
    private static void hideDarkness(Minecraft mc) {
        Config cfg = Config.get();
        LocalPlayer p = mc.player;
        if (p != null && applied && cfg.fullbrightHideDarkness && p.hasEffect(MobEffects.DARKNESS)) {
            p.removeEffectNoUpdate(MobEffects.DARKNESS);
        }
    }

    /** Whether the fog should be brightened right now, and by how much (0..1). */
    public static float fogStrength() {
        Config cfg = Config.get();
        return applied && cfg.fullbrightEnabled ? cfg.fullbrightFog / 100f : 0f;
    }

    /** Options.save() is about to run: write the player's brightness, not ours. */
    public static void onOptionsSaveStart(Options o) {
        if (applied && userGamma >= 0) {
            savedForOptionsFile = gamma(o);
            setGamma(o, userGamma);
        }
    }

    public static void onOptionsSaveEnd(Options o) {
        if (savedForOptionsFile >= 0) {
            setGamma(o, savedForOptionsFile);
            savedForOptionsFile = -1;
        }
    }

    /** The game is closing: leave the real brightness behind, so options.txt stays valid. */
    public static void onStopping(Minecraft mc) {
        if (applied && userGamma >= 0 && mc.options != null) {
            setGamma(mc.options, userGamma);
            applied = false;
        }
    }
}

package com.resurgence.client.world;

import com.resurgence.client.Config;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/** What you see when somebody dies. Only pictures and sounds of this client. */
public final class DeathEffects {
    private DeathEffects() {}

    public static final String[] EFFECTS = {"None", "Thunder", "Explosion", "Fireworks", "Souls", "Totem", "Black Hole", "Ice", "Inferno", "Petals"};
    public static final String[] WHO = {"Players", "Everything", "Only your kills"};
    public static final String[] BODIES = {"Normal", "Vanish", "Rise", "Shrink", "Spin away"};
    private static final int THUNDER = 1, EXPLOSION = 2, FIREWORKS = 3, SOULS = 4, TOTEM = 5, HOLE = 6, ICE = 7, INFERNO = 8, PETALS = 9;
    private static final int VANISH = 1, RISE = 2, SHRINK = 3;
    private static final int LENGTH = 24;
    private static final int MOST = 24;

    /** An effect that goes on for a while. */
    private static final class Playing {
        final int effect;
        final double x, y, z;
        final float w, h;
        int age;

        Playing(int effect, double x, double y, double z, float w, float h) {
            this.effect = effect;
            this.x = x;
            this.y = y;
            this.z = z;
            this.w = w;
            this.h = h;
        }
    }

    private static final List<Playing> playing = new ArrayList<>();
    /** The dying ones whose body moves in another way. */
    private static final Set<LivingEntity> bodies = Collections.newSetFromMap(new WeakHashMap<>());
    /** 0..1: how far this body has gone. */
    private static final RenderStateDataKey<Float> GONE = RenderStateDataKey.create(() -> "Resurgence death");

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null) {
                playing.clear();
                bodies.clear();
            } else if (!mc.isPaused()) {
                playing.removeIf(p -> {
                    step(mc.level, p);
                    return ++p.age >= LENGTH;
                });
            }
        });
    }

    // ------------------------------------------------------------------ when

    public static void died(LivingEntity e) {
        Config c = Config.get();
        Minecraft mc = Minecraft.getInstance();
        if ((c.deathEffect == 0 && c.deathBody == 0) || e.level() != mc.level || !wanted(e, c.deathWho, mc)) {
            return;
        }
        if (c.deathBody != 0) {
            bodies.add(e);
        }
        play(mc.level, c.deathEffect, e.getX(), e.getY(), e.getZ(), e.getBbWidth(), e.getBbHeight());
    }

    private static boolean wanted(LivingEntity e, int who, Minecraft mc) {
        return switch (who) {
            case 0 -> e instanceof Player;
            case 1 -> true;
            default -> e != mc.player && e.getLastDamageSource() != null && e.getLastDamageSource().getEntity() == mc.player;
        };
    }

    /** For the button of the menu: a few blocks in front of you. */
    public static void test() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            double yaw = Math.toRadians(mc.player.getYRot());
            play(mc.level, Config.get().deathEffect, mc.player.getX() - Math.sin(yaw) * 5, mc.player.getY(), mc.player.getZ() + Math.cos(yaw) * 5, 0.6f, 1.8f);
        }
    }

    public static int running() {
        return playing.size();
    }

    // ------------------------------------------------------------------ the effects

    private static void play(ClientLevel level, int effect, double x, double y, double z, float w, float h) {
        if (effect == 0) {
            return;
        }
        if (playing.size() >= MOST) { // a mob farm must not cost the frame rate
            playing.removeFirst();
        }
        playing.add(new Playing(effect, x, y, z, w, h));
        RandomSource r = level.random;
        boolean sound = Config.get().deathSound;
        double mid = y + h / 2;
        switch (effect) {
            case THUNDER -> {
                LocalWorld.bolt(level, x, y, z, sound);
                burst(level, ParticleTypes.ELECTRIC_SPARK, x, mid, z, 60, 0.9);
                burst(level, ParticleTypes.LARGE_SMOKE, x, y + 0.2, z, 12, 0.08);
            }
            case EXPLOSION -> {
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, mid, z, 1, 0, 0);
                burst(level, ParticleTypes.FLAME, x, mid, z, 40, 0.35);
                burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, x, mid, z, 10, 0.06);
                sound(level, sound, SoundEvents.GENERIC_EXPLODE.value(), x, y, z, 2f, 0.9f + r.nextFloat() * 0.2f);
            }
            case FIREWORKS -> sound(level, sound, SoundEvents.FIREWORK_ROCKET_LAUNCH, x, y, z, 2f, 1f);
            case SOULS -> sound(level, sound, SoundEvents.SOUL_ESCAPE.value(), x, y, z, 3f, 0.8f);
            case TOTEM -> sound(level, sound, SoundEvents.TOTEM_USE, x, y, z, 0.7f, 1f);
            case HOLE -> sound(level, sound, SoundEvents.BEACON_DEACTIVATE, x, y, z, 2f, 0.6f);
            case ICE -> {
                burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), x, mid, z, 70, 0.3);
                burst(level, ParticleTypes.SNOWFLAKE, x, mid, z, 40, 0.22);
                sound(level, sound, SoundEvents.GLASS_BREAK, x, y, z, 1.6f, 0.7f);
            }
            case INFERNO -> sound(level, sound, SoundEvents.BLAZE_SHOOT, x, y, z, 1.4f, 0.6f);
            case PETALS -> sound(level, sound, SoundEvents.AMETHYST_BLOCK_CHIME, x, y, z, 2f, 0.8f);
            default -> { }
        }
    }

    private static void step(ClientLevel level, Playing p) {
        RandomSource r = level.random;
        float t = p.age / (float) LENGTH;
        double mid = p.y + p.h / 2;
        switch (p.effect) {
            case THUNDER -> burst(level, ParticleTypes.ELECTRIC_SPARK, p.x, mid, p.z, 3, 0.4);
            case FIREWORKS -> {
                if (p.age < 8) { // up, then three bursts of color
                    level.addParticle(ParticleTypes.FIREWORK, p.x, p.y + p.age * 0.7, p.z, r.nextGaussian() * 0.03, -0.15, r.nextGaussian() * 0.03);
                } else if (p.age % 5 == 3) {
                    int color = Mth.hsvToRgb(r.nextFloat(), 0.75f, 1f);
                    double bx = p.x + r.nextGaussian() * 0.8;
                    double by = p.y + 5.5 + r.nextGaussian() * 0.6;
                    double bz = p.z + r.nextGaussian() * 0.8;
                    ball(level, new DustParticleOptions(color, 1.6f), bx, by, bz, 90, 1.6);
                    burst(level, ParticleTypes.FIREWORK, bx, by, bz, 30, 0.22);
                    sound(level, Config.get().deathSound, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, bx, by, bz, 3f, 0.95f + r.nextFloat() * 0.1f);
                }
            }
            case SOULS -> {
                around(level, ParticleTypes.SOUL, p, 2, 0.09);
                around(level, ParticleTypes.SOUL_FIRE_FLAME, p, 3, 0.06);
                if (p.age % 6 == 0) {
                    level.addParticle(ParticleTypes.SCULK_SOUL, p.x, mid, p.z, 0, 0.12, 0);
                }
            }
            case TOTEM -> burst(level, ParticleTypes.TOTEM_OF_UNDYING, p.x, mid, p.z, 7, 0.45);
            case HOLE -> { // rings that fall into the middle, faster and faster
                int n = count(14);
                double far = 2.6 * (1 - t) + 0.2;
                for (int i = 0; i < n; i++) {
                    double a = i * Math.PI * 2 / n + p.age * 0.5;
                    double tilt = Math.sin(a) * 0.35 * far;
                    level.addParticle(i % 3 == 0 ? ParticleTypes.PORTAL : ParticleTypes.REVERSE_PORTAL, p.x + Math.cos(a) * far, mid + tilt,
                            p.z + Math.sin(a) * far, -Math.cos(a) * 0.12, -tilt * 0.1, -Math.sin(a) * 0.12);
                }
                burst(level, ParticleTypes.SQUID_INK, p.x, mid, p.z, 2, 0.015);
                if (p.age == LENGTH - 1) {
                    level.addParticle(ParticleTypes.SONIC_BOOM, p.x, mid, p.z, 0, 0, 0);
                    burst(level, ParticleTypes.END_ROD, p.x, mid, p.z, 40, 0.3);
                }
            }
            case ICE -> around(level, ParticleTypes.SNOWFLAKE, p, 2, -0.02);
            case INFERNO -> {
                int n = count(8);
                for (int i = 0; i < n; i++) { // two snakes of fire around the body
                    double a = p.age * 0.55 + i * 0.12 + (i % 2) * Math.PI;
                    double far = p.w * 0.6 + 0.35;
                    level.addParticle(i % 4 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, p.x + Math.cos(a) * far,
                            p.y + t * (p.h + 1.6), p.z + Math.sin(a) * far, 0, 0.03, 0);
                }
                if (p.age % 5 == 0) {
                    level.addParticle(ParticleTypes.LAVA, p.x, p.y + 0.3, p.z, 0, 0, 0);
                }
            }
            case PETALS -> {
                int n = count(6);
                for (int i = 0; i < n; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double far = r.nextDouble() * 1.3;
                    level.addParticle(ParticleTypes.CHERRY_LEAVES, p.x + Math.cos(a) * far, p.y + p.h + r.nextDouble() * 1.4, p.z + Math.sin(a) * far, 0, 0, 0);
                }
            }
            default -> { }
        }
    }

    private static int count(int n) {
        return Math.max(1, Math.round(n * Config.get().deathAmount / 100f));
    }

    /** From one place in every direction. */
    private static void burst(ClientLevel level, ParticleOptions o, double x, double y, double z, int n, double speed) {
        RandomSource r = level.random;
        for (int i = count(n); i > 0; i--) {
            level.addParticle(o, x + r.nextGaussian() * 0.15, y + r.nextGaussian() * 0.3, z + r.nextGaussian() * 0.15,
                    r.nextGaussian() * speed, r.nextGaussian() * speed, r.nextGaussian() * speed);
        }
    }

    /** An even ball: for particles that do not fly by themselves. */
    private static void ball(ClientLevel level, ParticleOptions o, double x, double y, double z, int n, double radius) {
        n = count(n);
        for (int i = 0; i < n; i++) {
            double up = 1 - 2 * (i + 0.5) / n;
            double flat = Math.sqrt(1 - up * up);
            double a = i * 2.39996323; // the golden angle
            level.addParticle(o, x + Math.cos(a) * flat * radius, y + up * radius, z + Math.sin(a) * flat * radius, 0, 0, 0);
        }
    }

    /** From anywhere in the body, upwards. */
    private static void around(ClientLevel level, ParticleOptions o, Playing p, int n, double up) {
        RandomSource r = level.random;
        for (int i = count(n); i > 0; i--) {
            level.addParticle(o, p.x + (r.nextDouble() - 0.5) * p.w * 1.6, p.y + r.nextDouble() * p.h, p.z + (r.nextDouble() - 0.5) * p.w * 1.6,
                    r.nextGaussian() * 0.015, up, r.nextGaussian() * 0.015);
        }
    }

    private static void sound(ClientLevel level, boolean on, SoundEvent s, double x, double y, double z, float volume, float pitch) {
        if (on) {
            level.playLocalSound(x, y, z, s, SoundSource.PLAYERS, volume, pitch, false);
        }
    }

    // ------------------------------------------------------------------ the body

    public static void extract(LivingEntity e, LivingEntityRenderState state, float partial) {
        Float gone = null;
        if (e.deathTime > 0 && !bodies.isEmpty() && bodies.contains(e)) {
            gone = Math.min(1f, (e.deathTime + partial) / 20f);
            state.deathTime = 0f; // it does not fall over
            state.hasRedOverlay = false;
        }
        ((FabricRenderState) state).setData(GONE, gone);
    }

    public static void move(LivingEntityRenderState state, com.mojang.blaze3d.vertex.PoseStack pose) {
        Float gone = ((FabricRenderState) state).getData(GONE);
        if (gone == null) {
            return;
        }
        float mid = state.boundingBoxHeight / 2;
        float left = Math.max(0.001f, 1f - gone * gone);
        switch (Config.get().deathBody) {
            case VANISH -> pose.scale(0.001f, 0.001f, 0.001f);
            case RISE -> {
                pose.translate(0f, gone * gone * 2.2f, 0f);
                pose.scale(left, 1f + gone * 0.5f, left);
            }
            case SHRINK -> {
                pose.translate(0f, mid * (1f - left), 0f);
                pose.scale(left, left, left);
            }
            default -> {
                pose.translate(0f, gone * 1.4f + mid * (1f - left), 0f);
                pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(gone * gone * 1440f));
                pose.scale(left, left, left);
            }
        }
    }
}

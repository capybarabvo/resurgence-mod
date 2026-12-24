package com.resurgence.client.world;

import com.resurgence.client.Config;
import com.resurgence.client.modules.TournamentMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Time, weather and light of your own screen. The server never hears of it, and what the game decides with
 * them (sleeping, riptide, mobs) keeps the real values: only the pictures and the sounds ask here.
 */
public final class LocalWorld {
    private LocalWorld() {}

    public static final String[] TIMES = {"Server", "Fixed", "Moving"};
    public static final String[] WEATHERS = {"Server", "Clear", "Rain", "Thunderstorm", "Snow"};
    private static final int CLEAR = 1, RAIN = 2, THUNDER = 3, SNOW = 4;

    private static final long DAY = 24000L;
    private static long since = System.currentTimeMillis();
    private static int startedAt = -1;
    /** Ids of things that only exist here: below zero, where a server has none. */
    private static int nextId = -1_000_000;

    private static boolean mine(Level level) {
        return level.isClientSide() && level == Minecraft.getInstance().level;
    }

    // ------------------------------------------------------------------ time

    public static long dayTime(Level level, long real) {
        Config c = Config.get();
        return c.localTime == 0 || !mine(level) || TournamentMode.blocks("localTime") ? real
                : dayTime(real, c.localHour, c.localTime == 2 ? System.currentTimeMillis() - since : 0L, c.localDayMinutes);
    }

    /** The day stays, and with it the moon. @param passed milliseconds of a moving time */
    static long dayTime(long real, int hour, long passed, int dayMinutes) {
        return real - Math.floorMod(real, DAY) + Math.floorMod(hour - 6, 24) * 1000L + passed * DAY / (dayMinutes * 60_000L);
    }

    // ------------------------------------------------------------------ weather

    public static boolean weather(Level level) {
        return Config.get().localWeather != 0 && mine(level) && level.canHaveWeather() && !TournamentMode.blocks("localWeather");
    }

    public static float rain() {
        Config c = Config.get();
        return c.localWeather == CLEAR ? 0f : c.localRain / 100f;
    }

    public static float thunder() {
        return Config.get().localWeather == THUNDER ? rain() : 0f;
    }

    public static Biome.Precipitation precipitation(Level level, Biome.Precipitation real) {
        if (!weather(level)) {
            return real;
        }
        return switch (Config.get().localWeather) {
            case RAIN, THUNDER -> Biome.Precipitation.RAIN;
            case SNOW -> Biome.Precipitation.SNOW;
            default -> Biome.Precipitation.NONE;
        };
    }

    public static void tick(Minecraft mc) {
        Config c = Config.get();
        if (c.localTime != 2 || startedAt != c.localHour) { // a moving time starts at the hour that is set
            startedAt = c.localTime == 2 ? c.localHour : -1;
            since = System.currentTimeMillis();
        }
        if (mc.level == null || mc.player == null || mc.isPaused() || c.localWeather != THUNDER || !c.localLightning || !weather(mc.level)) {
            return;
        }
        RandomSource r = mc.level.random;
        if (r.nextInt(160) == 0) {
            double turn = r.nextDouble() * Math.PI * 2;
            double far = 24 + r.nextDouble() * 90;
            BlockPos at = BlockPos.containing(mc.player.getX() + Math.cos(turn) * far, 0, mc.player.getZ() + Math.sin(turn) * far);
            if (mc.level.hasChunkAt(at)) {
                bolt(mc.level, at.getX() + 0.5, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()), at.getZ() + 0.5, true);
            }
        }
    }

    /** A lightning that only this client sees. */
    static void bolt(ClientLevel level, double x, double y, double z, boolean sound) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt != null) {
            bolt.setId(nextId--);
            bolt.setSilent(!sound);
            bolt.setVisualOnly(true);
            bolt.snapTo(x, y, z);
            level.addEntity(bolt);
        }
    }

    // ------------------------------------------------------------------ light

    private static boolean dark() {
        return TournamentMode.blocks("localLight");
    }

    public static float ambient(float v) {
        return dark() ? v : Math.max(v, Config.get().localLightMinimum / 100f);
    }

    public static float skyLight(float v) {
        return dark() ? v : v * Config.get().localLightSky / 100f;
    }

    public static float blockLight(float v) {
        return dark() ? v : v * Config.get().localLightBlock / 100f;
    }

    /** What red (0), green (1) and blue (2) of the light are multiplied with. */
    public static float warmth(int channel) {
        float w = dark() ? 0f : Config.get().localLightWarmth / 100f;
        return switch (channel) {
            case 0 -> 1f + Math.min(0f, w) * 0.45f;
            case 1 -> 1f - Math.abs(w) * 0.14f;
            default -> 1f - Math.max(0f, w) * 0.55f;
        };
    }
}

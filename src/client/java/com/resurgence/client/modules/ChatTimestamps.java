package com.resurgence.client.modules;

import com.resurgence.client.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Chat Timestamps module: puts the local time in front of every chat line. */
public final class ChatTimestamps {
    private ChatTimestamps() {}

    private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter H24_SEC = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("hh:mm a", java.util.Locale.ENGLISH);
    private static final DateTimeFormatter H12_SEC = DateTimeFormatter.ofPattern("hh:mm:ss a", java.util.Locale.ENGLISH);

    public static Component decorate(Component message) {
        Config cfg = Config.get();
        if (!cfg.chatTimestampsEnabled || message == null) {
            return message;
        }
        return Component.literal("[" + format(LocalTime.now(), cfg.chatTimestamps24h, cfg.chatTimestampsSeconds) + "] ")
                .withStyle(ChatFormatting.GRAY)
                .append(message);
    }

    /** Also used by the Clock module. */
    public static String format(LocalTime time, boolean h24, boolean seconds) {
        return (h24 ? (seconds ? H24_SEC : H24) : (seconds ? H12_SEC : H12)).format(time);
    }
}

package com.resurgence.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MediaPlayerTest {
    private static String line(String... fields) {
        return String.join("\u001f", fields);
    }

    @Test
    void readsTheWindowsLine() {
        MediaPlayer.Track t = MediaPlayer.parseWindows(line("T", "Song", "Artist", "5", "12.5", "200", "3"));
        assertEquals("Song", t.title());
        assertFalse(t.playing());
        assertEquals(12.5, t.position(), 1e-9);
        assertTrue(t.can(MediaPlayer.CAN_NEXT));
        assertFalse(t.can(MediaPlayer.CAN_PREVIOUS));
        assertFalse(t.seekable());
    }

    @Test
    void ignoresNothingPlayingAndBrokenLines() {
        assertNull(MediaPlayer.parseWindows("N"));
        assertNull(MediaPlayer.parseWindows(null));
        assertNull(MediaPlayer.parseWindows(line("T", " ", "", "4", "0", "0", "15")));
        assertNull(MediaPlayer.parsePlayerctl("only a title"));
    }

    @Test
    void playerctlUsesMicroseconds() {
        MediaPlayer.Track t = MediaPlayer.parsePlayerctl(line("Song", "Artist", "Paused", "30000000", "60000000"));
        assertEquals(0.5f, MediaPlayer.progress(t), 1e-6f);
    }

    @Test
    void liveStreamsHaveNoProgress() {
        MediaPlayer.Track t = MediaPlayer.parsePlayerctl(line("Radio", "", "Playing", "", ""));
        assertEquals(-1f, MediaPlayer.progress(t));
        assertFalse(t.seekable());
    }
}

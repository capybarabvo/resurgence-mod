package com.resurgence.client.modules;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StreamerModeTest {
    private static final StreamerMode.Words WORDS = new StreamerMode.Words(Map.of("some_name", "Player", "bob", "Player2"),
            StreamerMode.addresses("play.Example.net:25565"));

    private static String replaced(String s) {
        StringBuilder out = new StringBuilder();
        int at = 0;
        for (int[] f : WORDS.find(s)) {
            out.append(s, at, f[0]).append(WORDS.instead(s, f));
            at = f[1];
        }
        return out.append(s.substring(at)).toString();
    }

    @Test
    void namesAreWholeWords() {
        assertEquals("<Player> hi Player2, not bobby or xbob", replaced("<Some_Name> hi BOB, not bobby or xbob"));
        assertEquals("Player", replaced("some_name"));
        assertEquals("nothing here", replaced("nothing here"));
    }

    @Test
    void colorCodesDoNotHideAName() {
        assertEquals("\u00a7aPlayer\u00a7r joined", replaced("\u00a7asome_name\u00a7r joined"));
        assertEquals("\u00a7", replaced("\u00a7")); // one at the end
    }

    @Test
    void addressesGoAsAWhole() {
        assertEquals("on hidden address!", replaced("on play.example.net:25565!"));
        assertEquals("hidden address", replaced("eu.lobby.EXAMPLE.net"));
        assertEquals("example.network", replaced("example.network"));
        assertEquals("Player at hidden address.", replaced("some_name at example.net."));
    }

    @Test
    void whatIsAnAddress() {
        assertEquals(List.of("play.example.net", "example.net"), StreamerMode.addresses("Play.Example.net:1234"));
        assertEquals(List.of("10.0.0.12"), StreamerMode.addresses("10.0.0.12"));
        assertEquals(List.of(), StreamerMode.addresses(""));
    }

    @Test
    void alias() {
        assertEquals("Player", StreamerMode.cleanAlias(null));
        assertEquals("Player", StreamerMode.cleanAlias("\u00a7 !"));
        assertEquals("The_One", StreamerMode.cleanAlias(" The_One "));
        assertEquals(16, StreamerMode.cleanAlias("a".repeat(40)).length());
    }
}

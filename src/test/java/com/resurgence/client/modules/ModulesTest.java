package com.resurgence.client.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModulesTest {
    @Test
    void autoGgNeverSendsACommandOrAForbiddenCharacter() {
        assertEquals("gg", Modules.cleanMessage("gg"));
        assertEquals("op me", Modules.cleanMessage(" / /op me"));
        assertEquals("agg", Modules.cleanMessage("\u00a7agg\n"));
        assertEquals("", Modules.cleanMessage(null));
        assertEquals(256, Modules.cleanMessage("g".repeat(300)).length());
    }
}

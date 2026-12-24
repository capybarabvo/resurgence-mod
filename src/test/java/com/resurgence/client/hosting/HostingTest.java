package com.resurgence.client.hosting;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostingTest {
    @Test
    void whoIsInTheSameNetwork() {
        for (String s : new String[] {"192.168.1.5", "10.0.0.1", "127.0.0.1", "fd00::1"}) {
            assertTrue(Hosting.near(new InetSocketAddress(s, 1)), s);
        }
        for (String s : new String[] {"203.0.113.7", "100.64.0.1", "2001:db8::1"}) {
            assertFalse(Hosting.near(new InetSocketAddress(s, 1)), s);
        }
    }
}

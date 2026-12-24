package com.resurgence.test;

import net.fabricmc.fabric.impl.client.gametest.threading.NetworkSynchronizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Fabric's NetworkSynchronizer looks at its packets before it takes the lock it waits with. A packet that is handled
 * just in between signals nobody: the wait goes on although there is nothing left to wait for, and after 10 seconds
 * the run ends with "Detected interfacing with packets at a lower level". This wakes such a wait and no other one, so
 * a packet that is really stuck still fails the test.
 */
final class LostSignal {
    private static final Logger LOGGER = LoggerFactory.getLogger("lost-signal");

    private LostSignal() {}

    static void watch() {
        watch("clientbound", NetworkSynchronizer.CLIENTBOUND);
        watch("serverbound", NetworkSynchronizer.SERVERBOUND);
    }

    private static void watch(String name, NetworkSynchronizer sync) {
        ReentrantLock lock = (ReentrantLock) field(sync, "morePacketsLock");
        Condition more = (Condition) field(sync, "morePacketsCondition");
        AtomicInteger inFlight = (AtomicInteger) field(sync, "inFlightPackets");
        Collection<?> queued = (Collection<?>) field(sync, "mainThreadPacketHandlers");
        Thread.ofPlatform().daemon().name("lost-signal-" + name).start(() -> {
            boolean before = false;
            while (true) {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    return;
                }
                lock.lock();
                try {
                    boolean lost = lock.hasWaiters(more) && (inFlight.get() == 0 || !queued.isEmpty());
                    if (lost && before) { // twice: not one that is just waking up
                        LOGGER.warn("Woke a {} wait that had lost its signal", name);
                        more.signalAll();
                    }
                    before = lost && !before;
                } finally {
                    lock.unlock();
                }
            }
        });
    }

    private static Object field(NetworkSynchronizer sync, String name) {
        try {
            Field f = NetworkSynchronizer.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(sync);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}

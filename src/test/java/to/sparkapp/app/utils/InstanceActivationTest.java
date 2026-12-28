package to.sparkapp.app.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstanceActivationTest {
    @TempDir
    Path folder;

    private final BlockingQueue<String> calls = new LinkedBlockingQueue<>();
    private InstanceActivation running;

    @BeforeEach
    void start() throws Exception {
        running = new InstanceActivation(folder.resolve("lock.port").toFile(), Runnable::run);
        running.start();
    }

    @AfterEach
    void stop() throws Exception {
        running.close();
    }

    @Test
    void anotherSparkBringsTheRunningOneToTheFront() throws Exception {
        listen();

        assertTrue(running.signalExistingInstance(running.readPort()));
        assertOnlyCall("activate");
    }

    @Test
    void theInstallerMakesTheRunningOneQuit() throws Exception {
        listen();

        assertTrue(running.askToQuit(running.readPort()));
        assertOnlyCall("quit");
    }

    @Test
    void aRequestMadeWhileSparkStartsIsNotLost() throws Exception {
        assertTrue(running.askToQuit(running.readPort()));
        // The next request is only answered once the one before it was taken.
        assertTrue(running.signalExistingInstance(running.readPort()));

        running.setOnQuit(() -> calls.add("quit"));

        assertOnlyCall("quit");
    }

    @Test
    void withoutARunningSparkNobodyIsAsked() throws Exception {
        var port = running.readPort();
        running.close();

        assertFalse(running.askToQuit(port));
    }

    private void listen() {
        running.setOnActivate(() -> calls.add("activate"));
        running.setOnQuit(() -> calls.add("quit"));
    }

    private void assertOnlyCall(String expected) throws InterruptedException {
        assertEquals(expected, calls.poll(5, TimeUnit.SECONDS));
        assertTrue(calls.isEmpty());
    }
}

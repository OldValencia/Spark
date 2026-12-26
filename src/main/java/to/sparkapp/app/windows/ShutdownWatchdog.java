package to.sparkapp.app.windows;

import java.time.Duration;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Ends the process when a clean shutdown takes too long. */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ShutdownWatchdog {
    private static final Duration TIMEOUT = Duration.ofMillis(1500);

    static void start() {
        var watchdog = new Thread(ShutdownWatchdog::forceExit, "spark-shutdown-watchdog");
        // The fallback must not keep a cleanly stopped application alive.
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void forceExit() {
        try {
            Thread.sleep(TIMEOUT);
        } catch (InterruptedException interrupted) {
            log.warn("The shutdown watchdog was interrupted");
        }

        log.warn("Shutdown timeout reached. Forcing exit.");
        System.exit(0);
    }
}

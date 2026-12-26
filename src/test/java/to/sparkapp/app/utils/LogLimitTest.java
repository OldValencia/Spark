package to.sparkapp.app.utils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogLimitTest {
    @TempDir
    Path folder;

    /** Loads the application's own configuration, so that a mistake in it is found here and not on a user's PC. */
    @Test
    void aStartRemovesTheOldestLogsAboveTheLimit() throws Exception {
        for (var day = 10; day < 22; day++) {
            Files.write(folder.resolve("spark-2026-01-" + day + ".0.log"), new byte[5 * 1024 * 1024]);
        }

        var context = new LoggerContext();
        context.putProperty("log.dir", folder.toString().replace('\\', '/'));
        var configurator = new JoranConfigurator();
        configurator.setContext(context);
        configurator.doConfigure(LogSetup.class.getResource("/app-logback.xml"));
        context.getLogger("test").info("A line");
        context.stop();

        try (var files = Files.list(folder)) {
            var sizes = files.mapToLong(file -> file.toFile().length()).summaryStatistics();

            assertTrue(sizes.getSum() <= 55L * 1024 * 1024, "Logs take " + sizes.getSum());
            assertTrue(sizes.getSum() >= 40L * 1024 * 1024, "Too much was removed: " + sizes.getSum());
        }

        assertFalse(Files.exists(folder.resolve("spark-2026-01-10.0.log")), "The oldest goes first");
        assertTrue(Files.exists(folder.resolve("spark-2026-01-21.0.log")));
    }
}

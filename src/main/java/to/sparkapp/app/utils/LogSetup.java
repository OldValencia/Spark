package to.sparkapp.app.utils;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.core.joran.spi.JoranException;
import to.sparkapp.app.config.AppPaths;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.LoggerFactory;

import java.io.File;

@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class LogSetup {

    public static void init() {
        var logsDirPath = new File(AppPaths.DATA_DIR, "logs").getAbsolutePath();
        var logsDir = new File(logsDirPath);

        if (!logsDir.exists()) {
            logsDir.mkdirs();
        }

        System.setProperty("log.dir", logsDirPath);

        reloadLogbackConfig();
        deleteLogsOfOlderVersions(logsDir);
        log.info("Spark {} started; logs are in {}", SystemUtils.VERSION, AppPaths.displayDir());
        AppPaths.logMigration();
    }

    private static void reloadLogbackConfig() {
        var context = (LoggerContext) LoggerFactory.getILoggerFactory();

        try {
            var configurator = new JoranConfigurator();
            configurator.setContext(context);
            context.reset();

            var configFile = LogSetup.class.getResource("/app-logback.xml");
            if (configFile != null) {
                configurator.doConfigure(configFile);
            }
        } catch (JoranException e) {
            System.out.println("It's impossible to reload config " + e.getMessage());
        }
    }

    /** Spark 0.4.0 and older wrote a file for each start; nothing else would remove the last of them. */
    private static void deleteLogsOfOlderVersions(File directory) {
        var files = directory.listFiles((folder, name) -> name.startsWith("app-") && name.endsWith(".log"));

        if (files == null) {
            return;
        }

        for (var file : files) {
            if (!file.delete()) {
                log.warn("Could not delete the old log {}", file.getName());
            }
        }
    }
}

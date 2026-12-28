package to.sparkapp.app.browser;

import java.nio.file.Path;
import java.util.function.Supplier;

import com.sun.jna.platform.win32.Kernel32;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AppPaths;
import to.sparkapp.app.utils.SystemUtils;

/**
 * Keeps the WebView2 profile among Spark's own data. The native library offers no parameter for it and would use a
 * folder named after the program in AppData\Roaming, but WebView2 itself reads the folder from the environment.
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class BrowserProfileFolder {
    private static final String VARIABLE = "WEBVIEW2_USER_DATA_FOLDER";

    private static int creating;

    /**
     * Creates a browser that uses the folder. The variable is set only meanwhile: programs started from Spark inherit
     * it, and another WebView2 program would open Spark's profile.
     */
    static <T> T use(Supplier<T> creation) {
        // Tests and the packaging run choose a disposable profile themselves.
        if (!SystemUtils.isWindows() || System.getenv(VARIABLE) != null) {
            return creation.get();
        }

        begin();

        try {
            return creation.get();
        } finally {
            end();
        }
    }

    /** Counts instead of locking: creation handles window messages, and a site and a popup may be created at once. */
    private static synchronized void begin() {
        if (creating == 0) {
            setVariable(Holder.FOLDER.toString());
        }

        creating++;
    }

    private static synchronized void end() {
        creating--;

        if (creating == 0) {
            setVariable(null);
        }
    }

    private static void setVariable(String value) {
        if (!Kernel32.INSTANCE.SetEnvironmentVariable(VARIABLE, value)) {
            log.error("Could not set {}, error {}", VARIABLE, Kernel32.INSTANCE.GetLastError());
        }
    }

    /** Resolved with the first browser, when no other Spark runs and nothing holds the profile yet. */
    private static final class Holder {
        private static final Path FOLDER = resolve();

        private static Path resolve() {
            var current = AppPaths.DATA_DIR.toPath().resolve("browser");
            var roaming = System.getenv("APPDATA");

            if (AppPaths.isCustomDir() || roaming == null) {
                return current;
            }

            return new BrowserProfileMigration(Path.of(roaming, "Spark.exe"), current).run();
        }
    }
}

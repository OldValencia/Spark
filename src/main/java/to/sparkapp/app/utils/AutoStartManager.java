package to.sparkapp.app.utils;

import to.sparkapp.app.config.AppPaths;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.FileWriter;

@Slf4j
public class AutoStartManager {
    private static final WindowsRunEntry WINDOWS_ENTRY =
            new WindowsRunEntry("Software\\Microsoft\\Windows\\CurrentVersion\\Run", "Spark");

    public static void setAutoStart(boolean enable) {
        try {
            var executablePath = ProcessHandle.current().info().command().orElse(null);

            if (executablePath == null) {
                log.warn("Can't get executable file path, skipping");
                return;
            }

            if (SystemUtils.isWindows()) {
                handleWindows(enable, executablePath);
            } else if (SystemUtils.isMac()) {
                handleMac(enable, executablePath);
            }
        } catch (Exception e) {
            log.error("Can't set auto start", e);
        }
    }

    /** Points the auto start of Windows at this Spark, as an update may have installed it into another folder. */
    public static void refreshPath() {
        if (!SystemUtils.isWindows()) {
            return;
        }

        try {
            ProcessHandle.current().info().command()
                    .filter(path -> !isJavaLauncher(path))
                    .filter(WINDOWS_ENTRY::moveTo)
                    .ifPresent(path -> log.info("Auto start now points to {}", path));
        } catch (Exception e) {
            log.error("Can't refresh the auto start path", e);
        }
    }

    private static void handleWindows(boolean enable, String path) {
        if (!enable) {
            if (WINDOWS_ENTRY.remove()) {
                log.info("Auto start disabled");
            }

            return;
        }

        if (isJavaLauncher(path)) {
            // Happens when the app runs from a JDK launcher (IDE / Gradle) instead of the
            // installed launcher: registering it would start a bare JVM at logon.
            log.warn("Auto start skipped, not running from the installed launcher: {}", path);
            return;
        }

        WINDOWS_ENTRY.write(path);
        log.info("Auto start enabled for {}", path);
    }

    private static boolean isJavaLauncher(String path) {
        var executable = path.toLowerCase();

        return executable.endsWith("java.exe") || executable.endsWith("javaw.exe");
    }

    private static void handleMac(boolean enable, String path) throws Exception {
        var launchAgentsDir = new File(AppPaths.DATA_DIR, "Library/LaunchAgents");
        if (!launchAgentsDir.exists()) {
            launchAgentsDir.mkdirs();
        }

        var plistFile = new File(launchAgentsDir, "to.sparkapp.app.plist");

        if (enable) {
            var plistContent = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                    <plist version="1.0">
                    <dict>
                        <key>Label</key>
                        <string>to.sparkapp.app</string>
                        <key>ProgramArguments</key>
                        <array>
                            <string>%s</string>
                        </array>
                        <key>RunAtLoad</key>
                        <true/>
                    </dict>
                    </plist>
                    """.formatted(path);

            try (var writer = new FileWriter(plistFile)) {
                writer.write(plistContent);
            }
        } else {
            if (plistFile.exists()) {
                plistFile.delete();
            }
        }
    }
}

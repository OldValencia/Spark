package to.sparkapp.app.config;

import java.io.File;
import java.nio.file.Path;

import to.sparkapp.app.utils.SystemUtils;

public class AppPaths {

    public static final String DIR;
    public static final File DATA_DIR;

    private static final SettingsFolderMigration MIGRATION = migrationFromDocuments();

    static {
        boolean isDev = "Dev-Build".equals(SystemUtils.VERSION) || SystemUtils.VERSION == null;

        if (isCustomDir()) {
            DIR = new File(System.getProperty("spark.dataDir")).getAbsolutePath();
        } else if (SystemUtils.isWindows()) {
            DIR = MIGRATION.run().toString();
        } else if (SystemUtils.isMac() && !isDev) {
            DIR = System.getProperty("user.home") + "/Library/Application Support/OldValencia/Spark";
        } else {
            DIR = System.getProperty("user.home") + "/Documents/OldValencia/Spark";
        }

        DATA_DIR = new File(DIR);
        DATA_DIR.mkdirs();
    }

    /** Whether this run was given a folder of its own, as tests are; it must leave the user's data alone. */
    public static boolean isCustomDir() {
        return !System.getProperty("spark.dataDir", "").isBlank();
    }

    private static SettingsFolderMigration migrationFromDocuments() {
        var home = Path.of(System.getProperty("user.home"));

        return new SettingsFolderMigration(home.resolve("Documents/OldValencia/Spark"),
                home.resolve("AppData/Local/OldValencia/Spark"));
    }

    /** Call it once the log file is open. */
    public static void logMigration() {
        MIGRATION.logOutcome();
    }

    /**
     * The settings folder as a person would type it: %USERPROFILE% on Windows and ~ elsewhere, so
     * it also fits another user's PC.
     */
    public static String displayDir() {
        var home = System.getProperty("user.home");

        if (!DIR.startsWith(home)) {
            return DIR;
        }

        var rest = DIR.substring(home.length());

        if (SystemUtils.isWindows()) {
            return "%USERPROFILE%" + rest.replace('/', '\\');
        }

        return "~" + rest;
    }
}

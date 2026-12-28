package to.sparkapp.app.utils;

import static com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.jna.platform.win32.Advapi32Util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@EnabledOnOs(OS.WINDOWS)
class WindowsRunEntryTest {
    private static final String NAME = "Spark";
    private static final String OLD_PROGRAM = "C:\\Local\\Spark\\Spark.exe";
    private static final String NEW_PROGRAM = "C:\\Local\\Programs\\Spark\\Spark.exe";

    /** A key of its own: the real one would start the test's program at the next sign-in. */
    private final String key = "Software\\SparkTest-" + ProcessHandle.current().pid();
    private final WindowsRunEntry entry = new WindowsRunEntry(key, NAME);

    @BeforeEach
    void createKey() {
        Advapi32Util.registryCreateKey(HKEY_CURRENT_USER, key);
    }

    @AfterEach
    void deleteKey() {
        Advapi32Util.registryDeleteKey(HKEY_CURRENT_USER, key);
    }

    @Test
    void entryFollowsProgramToItsNewFolder() {
        entry.write(OLD_PROGRAM);

        assertTrue(entry.moveTo(NEW_PROGRAM));
        assertEquals("\"" + NEW_PROGRAM + "\"", command());
    }

    @Test
    void entryOfTheSameProgramStays() {
        entry.write(NEW_PROGRAM);

        assertFalse(entry.moveTo(NEW_PROGRAM));
        assertEquals("\"" + NEW_PROGRAM + "\"", command());
    }

    @Test
    void removedEntryDoesNotComeBack() {
        entry.write(OLD_PROGRAM);
        assertTrue(entry.remove());

        assertFalse(entry.moveTo(NEW_PROGRAM));
        assertFalse(Advapi32Util.registryValueExists(HKEY_CURRENT_USER, key, NAME));
    }

    private String command() {
        return Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, key, NAME);
    }
}

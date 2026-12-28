package to.sparkapp.app.utils;

import static com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER;

import com.sun.jna.platform.win32.Advapi32Util;

import lombok.RequiredArgsConstructor;

/** The registry value that makes Windows start a program when the user signs in. */
@RequiredArgsConstructor
final class WindowsRunEntry {
    private final String key;
    private final String name;

    void write(String program) {
        Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, key, name, commandFor(program));
    }

    /** Changes an existing entry to the program. A missing one stays missing: the user may have removed it. */
    boolean moveTo(String program) {
        if (!exists() || commandFor(program).equals(command())) {
            return false;
        }

        write(program);

        return true;
    }

    boolean remove() {
        if (!exists()) {
            return false;
        }

        Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, key, name);

        return true;
    }

    private boolean exists() {
        return Advapi32Util.registryValueExists(HKEY_CURRENT_USER, key, name);
    }

    private String command() {
        return Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, key, name);
    }

    /** Quoted so that Windows does not truncate paths containing spaces. */
    private static String commandFor(String program) {
        return "\"" + program + "\"";
    }
}

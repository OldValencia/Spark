package to.sparkapp.app.utils;

import java.util.concurrent.atomic.AtomicReference;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Gives the keyboard back to the app under Spark without changing the order of other apps' windows. Raising any
 * window but the top one would cover the app in use, as if it had been hidden together with Spark.
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ForegroundHandover {
    private static final int DWMWA_CLOAKED = 14;
    private static final DWORD GW_ENABLEDPOPUP = new DWORD(6);

    private interface Dwm extends StdCallLibrary {
        Dwm INSTANCE = Native.load("dwmapi", Dwm.class, W32APIOptions.DEFAULT_OPTIONS);

        int DwmGetWindowAttribute(HWND window, int attribute, IntByReference value, int size);
    }

    /**
     * Call before Spark's window is hidden: Windows lets only the foreground app choose the next one. Does nothing
     * when another app already has the keyboard.
     *
     * @param openedOver the window that was in the foreground when Spark opened, or 0
     */
    public static void toAppUnderSpark(long openedOver) {
        if (!SystemUtils.isWindows()) {
            return;
        }

        try {
            if (!WindowsInteraction.ownsForeground()) {
                return;
            }

            var target = isAlwaysOnTopApp(openedOver) ? new HWND(new Pointer(openedOver)) : topAppWindow();

            if (target != null) {
                User32.INSTANCE.SetForegroundWindow(enabledWindow(target));
            }
        } catch (RuntimeException | UnsatisfiedLinkError error) {
            log.debug("Could not hand over the foreground", error);
        }
    }

    /** An always-on-top app is above the others anyway, so returning to it covers nothing. */
    private static boolean isAlwaysOnTopApp(long handle) {
        if (handle == 0) {
            return false;
        }

        var window = new HWND(new Pointer(handle));

        return AppWindowRule.isAlwaysOnTop(extendedStyle(window)) && isAppWindow(window);
    }

    /** Windows lists windows from top to bottom; always-on-top ones, such as a floating video, are passed over. */
    private static HWND topAppWindow() {
        var top = new AtomicReference<HWND>();
        User32.INSTANCE.EnumWindows((window, data) -> {
            if (AppWindowRule.isAlwaysOnTop(extendedStyle(window)) || !isAppWindow(window)) {
                return true;
            }

            top.set(window);

            return false;
        }, null);

        return top.get();
    }

    private static boolean isAppWindow(HWND window) {
        var style = User32.INSTANCE.GetWindowLong(window, WinUser.GWL_STYLE);

        return AppWindowRule.isAppWindow(style, extendedStyle(window)) &&
                User32.INSTANCE.GetWindowTextLength(window) > 0 &&
                !isCloaked(window) &&
                !WindowsInteraction.isSparkWindow(window);
    }

    private static int extendedStyle(HWND window) {
        return User32.INSTANCE.GetWindowLong(window, WinUser.GWL_EXSTYLE);
    }

    /** Suspended store apps and windows on other virtual desktops count as visible but are not on screen. */
    private static boolean isCloaked(HWND window) {
        var cloaked = new IntByReference();
        var result = Dwm.INSTANCE.DwmGetWindowAttribute(window, DWMWA_CLOAKED, cloaked, Integer.BYTES);

        return result == 0 && cloaked.getValue() != 0;
    }

    /** A window blocked by its own dialog cannot take the keyboard, but the dialog can. */
    private static HWND enabledWindow(HWND window) {
        if (User32.INSTANCE.IsWindowEnabled(window)) {
            return window;
        }

        var dialog = User32.INSTANCE.GetWindow(window, GW_ENABLEDPOPUP);

        return dialog == null ? window : dialog;
    }
}

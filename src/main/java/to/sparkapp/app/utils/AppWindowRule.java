package to.sparkapp.app.utils;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Tells a window people work in from hidden helpers, overlays and tool windows by its styles.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class AppWindowRule {
    static final int WS_VISIBLE = 0x10000000;
    static final int WS_MINIMIZE = 0x20000000;
    static final int WS_EX_TOPMOST = 0x00000008;
    static final int WS_EX_TOOLWINDOW = 0x00000080;
    static final int WS_EX_NOACTIVATE = 0x08000000;

    static boolean isAppWindow(int style, int extendedStyle) {
        var onScreen = (style & WS_VISIBLE) != 0 && (style & WS_MINIMIZE) == 0;
        var helper = (extendedStyle & (WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE)) != 0;

        return onScreen && !helper;
    }

    static boolean isAlwaysOnTop(int extendedStyle) {
        return (extendedStyle & WS_EX_TOPMOST) != 0;
    }
}

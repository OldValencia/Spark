package to.sparkapp.app.utils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static to.sparkapp.app.utils.AppWindowRule.WS_EX_NOACTIVATE;
import static to.sparkapp.app.utils.AppWindowRule.WS_EX_TOOLWINDOW;
import static to.sparkapp.app.utils.AppWindowRule.WS_EX_TOPMOST;
import static to.sparkapp.app.utils.AppWindowRule.WS_MINIMIZE;
import static to.sparkapp.app.utils.AppWindowRule.WS_VISIBLE;

import org.junit.jupiter.api.Test;

class AppWindowRuleTest {
    @Test
    void visibleWindowIsAnAppWindow() {
        assertTrue(AppWindowRule.isAppWindow(WS_VISIBLE, 0));
        assertTrue(AppWindowRule.isAppWindow(WS_VISIBLE, WS_EX_TOPMOST));
    }

    @Test
    void hiddenAndMinimizedWindowsAreNotOnScreen() {
        assertFalse(AppWindowRule.isAppWindow(0, 0));
        assertFalse(AppWindowRule.isAppWindow(WS_VISIBLE | WS_MINIMIZE, 0));
    }

    @Test
    void toolWindowsAndOverlaysAreNotAppWindows() {
        assertFalse(AppWindowRule.isAppWindow(WS_VISIBLE, WS_EX_TOOLWINDOW));
        assertFalse(AppWindowRule.isAppWindow(WS_VISIBLE, WS_EX_NOACTIVATE));
    }

    @Test
    void onlyTopmostWindowsAreAlwaysOnTop() {
        assertTrue(AppWindowRule.isAlwaysOnTop(WS_EX_TOPMOST | WS_EX_TOOLWINDOW));
        assertFalse(AppWindowRule.isAlwaysOnTop(WS_EX_TOOLWINDOW));
    }
}

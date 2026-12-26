package to.sparkapp.app.windows;

import javafx.application.Platform;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.browser.SiteShortcut;
import to.sparkapp.app.utils.NativeWindowUtils;

/** Carries out the site shortcuts, pressed in Spark's bar or reported by the page. */
@Slf4j
@RequiredArgsConstructor
final class SiteKeyboard {
    private static final long LIST_REPEAT_NANOS = 400_000_000L;

    private final Stage window;
    private final TopBarHost topBar;
    private long listToggledAt;

    /** Site shortcuts while the Spark bar has focus; the browser handles them inside the page. */
    void keyPressed(KeyEvent event) {
        if (!event.isControlDown() || event.isAltDown()) {
            return;
        }

        var shortcut = SiteShortcut.fromKey(event.getCode().getCode(), event.isShiftDown());

        if (shortcut != null) {
            perform(shortcut);
            event.consume();
        }
    }

    void perform(SiteShortcut shortcut) {
        if (shortcut.kind() == SiteShortcut.Kind.LIST) {
            toggleSiteList();
        } else {
            topBar.dock().select(shortcut);
        }
    }

    /**
     * Opens the list of sites from the keyboard. The page may hold the keyboard, so Spark takes it first and opens the
     * list a moment later, letting its search field receive the typing.
     */
    private void toggleSiteList() {
        var now = System.nanoTime();

        // Holding the keys repeats them; a list opened a moment ago is not closed again by a repeat.
        if (now - listToggledAt < LIST_REPEAT_NANOS) {
            return;
        }

        listToggledAt = now;
        log.info("Site list toggled from the keyboard");
        NativeWindowUtils.focusWindow(window);
        Platform.runLater(topBar::openSiteList);
    }
}

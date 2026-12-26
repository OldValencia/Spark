package to.sparkapp.app.browser;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.utils.SystemUtils;

/** Shows and hides the page with Spark's window, moves focus into it and lets a page hidden for long sleep. */
@Slf4j
@RequiredArgsConstructor
final class BrowserVisibility {
    private final BrowserThread thread;
    private final BrowserPageState page;
    private final BrowserPresentation presentation;
    private final StartPageReturn startPageReturn;
    private final AppPreferences appPreferences;

    void setVisible(boolean visible) {
        presentation.requestVisible(visible);
        refresh();
    }

    void updateBounds(int x, int y, int width, int height) {
        presentation.updateBounds(x, y, width, height, thread.isReady());
        refresh();
    }

    void hibernate() {
        presentation.hibernate();
        refresh();
        scheduleSleep();
        startPageReturn.pageHidden();
    }

    /** Checks again once the page has been hidden long enough to sleep and give memory back. */
    private void scheduleSleep() {
        var delay = BrowserPresentation.SLEEP_DELAY.plusSeconds(1).toMillis();
        CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS).execute(() -> {
            if (!thread.isDisposed()) {
                refresh();
            }
        });
    }

    /** Shows the page in the given window; a browser that has stopped is started at the given address. */
    void wakeup(long parentHandle, String address) {
        startPageReturn.pageShown();
        presentation.wakeup(parentHandle, page.canPresent());

        if (thread.isDisposed() || !SystemUtils.isWindows()) {
            return;
        }

        if (!thread.isReady() || presentation.getNativeHandle() == 0 || thread.getWebview() == null) {
            thread.start(address);
        } else {
            presentation.reattach();
            refresh();
        }
    }

    void setAwakeInBackground(boolean awake) {
        presentation.setAwakeInBackground(awake);
        refresh();
    }

    void refresh() {
        // Startup reads the latest request without growing its pending queue.
        if (thread.isReady()) {
            thread.dispatch(this::apply);
        }
    }

    void apply() {
        var webview = thread.getWebview();
        var browserLost = page.isProcessFailed() && page.isBrowserLost();

        if (!thread.isDisposed() && !browserLost && SystemUtils.isWindows() && webview != null) {
            webview.windows().setBackgroundMemoryReduction(appPreferences.isBackgroundMemoryReductionEnabled());
            presentation.apply(webview, thread::isDisposed);
        }
    }

    /**
     * Moves keyboard focus into the page once it is on screen. A request made before the page was
     * hidden again is dropped; showing it again does not cancel the request.
     */
    void focus(Consumer<Boolean> completed) {
        thread.dispatch(() -> {
            if (!canFocus()) {
                return;
            }

            boolean accepted = thread.getWebview().windows().focus();

            if (!accepted) {
                log.debug("Focus skipped because the host is changing visibility");
            }

            if (completed != null) {
                completed.accept(accepted);
            }
        });
    }

    private boolean canFocus() {
        return SystemUtils.isWindows() && presentation.isDisplayed() && !page.isProcessFailed() && page.canPresent();
    }
}

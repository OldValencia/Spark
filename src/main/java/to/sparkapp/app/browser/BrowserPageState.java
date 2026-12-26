package to.sparkapp.app.browser;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javafx.application.Platform;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/** Whether the open page is loading, ready to be shown or failed, as reported by the browser. */
@Slf4j
@RequiredArgsConstructor
final class BrowserPageState {
    private static final String BLANK_PAGE = "about:blank";
    /** Sites often set their title just after the first load; that is not an update yet. */
    private static final long TITLE_QUIET_NANOS = 2_000_000_000L;
    private static final int BROWSER_EXITED = 0;
    private static final int PAGE_EXITED = 1;
    private static final int PAGE_UNRESPONSIVE = 2;

    private final BooleanSupplier disposed;
    /** Receives the address of each page that finished loading, on the JavaFX thread. */
    private final Consumer<String> onNavigated;

    @Getter
    private volatile boolean loading = true;
    @Getter
    private volatile boolean presentable;
    @Getter
    private volatile String loadError;
    @Getter
    private volatile boolean processFailed;
    /** Whether only a new browser can show the page again. */
    @Getter
    private volatile boolean browserLost;
    private volatile boolean firstPageLoaded;
    private volatile long titlesCountFrom;
    private long navigationId;

    @Setter
    private Runnable onPresentable;
    @Setter
    private Consumer<Boolean> onLoadingChanged;
    @Setter
    private Consumer<String> onLoadError;
    /** Runs when a page of the site changes its title after the site first finished loading. */
    @Setter
    private Runnable onPageUpdated;

    void browserStarting() {
        processFailed = false;
        browserLost = false;
    }

    void browserFailed() {
        loadError = "The browser could not start. Try opening the site again.";
        setLoading(false);
        notifyLoadError();
    }

    void retrying() {
        loadError = null;
        setLoading(true);
    }

    /** The page is being loaded again in a browser that survived the failure. */
    void recovered() {
        processFailed = false;
    }

    void setLoading(boolean value) {
        loading = value;
        presentable = !value && loadError == null;

        if (onLoadingChanged != null) {
            Platform.runLater(() -> onLoadingChanged.accept(value));
        }
    }

    boolean canPresent() {
        return presentable && loadError == null;
    }

    void documentReady(long id, Supplier<String> address) {
        if (isStopped() || id != navigationId || loadError != null || BLANK_PAGE.equals(address.get())) {
            return;
        }

        allowPresentation();
    }

    void allowPresentation() {
        if (isStopped() || loadError != null) {
            return;
        }

        presentable = true;

        if (onPresentable != null) {
            Platform.runLater(onPresentable);
        }
    }

    void navigationStarting(long id) {
        if (isStopped()) {
            return;
        }

        navigationId = id;
        loadError = null;
        setLoading(true);
    }

    void navigationCompleted(long id, boolean success, Supplier<String> address) {
        if (isStopped() || id != navigationId) {
            return;
        }

        var url = address.get();

        if (BLANK_PAGE.equals(url)) {
            return;
        }

        Platform.runLater(() -> onNavigated.accept(url));

        if (!firstPageLoaded) {
            titlesCountFrom = System.nanoTime() + TITLE_QUIET_NANOS;
            firstPageLoaded = true;
        }

        if (!success) {
            loadError = "This page could not be loaded. Check your connection and try again.";
            notifyLoadError();
        }

        setLoading(false);
    }

    /** Titles set while the site first loads, or right after, are not news. */
    void titleChanged() {
        var handler = onPageUpdated;

        if (firstPageLoaded && System.nanoTime() - titlesCountFrom >= 0 && handler != null) {
            Platform.runLater(handler);
        }
    }

    /** Treats the next page as the site's first one, whose own title is not news. */
    void expectFirstPage() {
        firstPageLoaded = false;
    }

    void processFailed(int kind) {
        if (disposed.getAsBoolean()) {
            return;
        }

        // Auxiliary/subframe failures do not justify replacing the main page or
        // its draft. Report them without interfering with runtime recovery.
        if (kind != BROWSER_EXITED && kind != PAGE_EXITED && kind != PAGE_UNRESPONSIVE) {
            log.warn("WebView2 reported a recoverable subprocess failure (kind={})", kind);

            return;
        }

        processFailed = true;
        browserLost = kind != PAGE_EXITED;
        navigationId = -1;
        loadError = switch (kind) {
            case BROWSER_EXITED -> "The browser process stopped. Retry reopens this site. Unsent text on" +
                    " affected pages may be lost.";
            case PAGE_UNRESPONSIVE -> "This page is not responding. Retry reopens this site; unsent text may be lost.";
            default -> "This page stopped unexpectedly. Retry reloads this site; unsent text" +
                    " on this page may be lost.";
        };
        log.warn("WebView2 process failure requires user recovery (kind={})", kind);
        setLoading(false);
        notifyLoadError();
    }

    private boolean isStopped() {
        return processFailed || disposed.getAsBoolean();
    }

    private void notifyLoadError() {
        if (onLoadError != null) {
            Platform.runLater(() -> onLoadError.accept(loadError));
        }
    }
}

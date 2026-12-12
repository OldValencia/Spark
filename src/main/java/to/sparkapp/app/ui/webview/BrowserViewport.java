package to.sparkapp.app.ui.webview;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import lombok.Getter;
import lombok.Setter;
import to.sparkapp.app.browser.WebviewManager;
import to.sparkapp.app.utils.FxTimer;
import to.sparkapp.app.utils.NativeWindowUtils;
import to.sparkapp.app.utils.SystemUtils;

final class BrowserViewport {
    /**
     * How long after a show bounds wait for the host's native window to reach its size. Waiting is
     * bounded, so a window that never matches its expected size still gets its bounds.
     */
    private static final long HOST_SETTLE_NANOS = TimeUnit.SECONDS.toNanos(1);

    private final StackPane host;
    private final Supplier<WebviewManager> browser;
    private final BooleanSupplier started;
    /** Not an animation: a running animation would keep JavaFX drawing frames while Spark is idle. */
    private final FxTimer hostGeometryWatchdog = FxTimer.repeating(Duration.millis(400), this::checkHostGeometry);
    @Getter
    @Setter
    private long parentHandle;
    private int lastHostClientWidth = -1;
    private int lastHostClientHeight = -1;
    private int lastHostDpi = -1;
    private long settlingUntil;

    BrowserViewport(StackPane host, Supplier<WebviewManager> browser, BooleanSupplier started) {
        this.host = host;
        this.browser = browser;
        this.started = started;
    }

    void stop() {
        hostGeometryWatchdog.stop();
    }

    int[] currentBounds() {
        return BrowserBounds.calculate(host, parentHandle);
    }

    /** Returns whether the page got the host's bounds; a page squeezed while the host settles keeps its old ones. */
    boolean syncBounds() {
        if (!started.getAsBoolean() || host.getScene() == null || host.getScene().getWindow() == null) {
            return false;
        }

        if (settling() && !BrowserBounds.hostSizeSettled(host.getScene().getWindow(), parentHandle)) {
            return false;
        }

        var bounds = currentBounds();

        if (bounds[2] <= 0 || bounds[3] <= 0) {
            return false;
        }

        browser.get().updateBounds(bounds[0], bounds[1], bounds[2], bounds[3]);

        return true;
    }

    private boolean settling() {
        return System.nanoTime() - settlingUntil < 0;
    }

    void start() {
        if (SystemUtils.isWindows()) {
            hostGeometryWatchdog.start();
        }
    }

    /** Syncs the bounds over the next moments, while a shown or rescaled host window settles. */
    void resync() {
        settlingUntil = System.nanoTime() + HOST_SETTLE_NANOS;
        syncBounds();
        Platform.runLater(this::syncBounds);

        for (int delayMs : new int[]{80, 250, 600}) {
            var delay = new PauseTransition(Duration.millis(delayMs));
            delay.setOnFinished(e -> syncBounds());
            delay.play();
        }
    }

    private void checkHostGeometry() {
        if (!started.getAsBoolean() || parentHandle == 0) {
            return;
        }

        var window = host.getScene() != null ? host.getScene().getWindow() : null;

        if (window == null || !window.isShowing()) {
            return;
        }

        int[] client = NativeWindowUtils.getClientSize(parentHandle);

        if (client == null) {
            return;
        }

        int dpi = NativeWindowUtils.getWindowDpi(parentHandle);

        if (client[0] == lastHostClientWidth && client[1] == lastHostClientHeight && dpi == lastHostDpi) {
            return;
        }

        host.applyCss();
        host.layout();

        // A skipped sync is tried again on the next check.
        if (syncBounds()) {
            lastHostClientWidth = client[0];
            lastHostClientHeight = client[1];
            lastHostDpi = dpi;
        }
    }
}

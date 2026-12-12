package to.sparkapp.app.browser;

import java.time.Duration;
import java.util.function.BooleanSupplier;

import lombok.Getter;
import lombok.Setter;
import to.sparkapp.app.config.AppPreferences;
import to.sparkapp.app.utils.NativeWindowUtils;
import to.sparkapp.app.utils.SystemUtils;

/**
 * Serializes visibility requests so a queued show cannot override a later hide.
 */
final class BrowserPresentation {
    /**
     * How long a hidden page stays awake. Some sites, such as Threads, jump back to the top of their
     * feed when they see the page hidden and shown again, so a page hidden for a short while still
     * reports itself visible, unless the site is set to sleep at once. After that it sleeps and, if
     * allowed, gives memory back.
     */
    static final Duration SLEEP_DELAY = Duration.ofMinutes(15);

    private final Object lock = new Object();
    private final AppPreferences preferences;
    private final Duration sleepDelay;
    @Getter
    @Setter
    private volatile long nativeHandle;
    @Setter
    private volatile boolean awakeInBackground = true;
    @Getter
    private volatile boolean hibernated;
    private volatile long generation;
    private volatile long parentHandle;
    private volatile int x;
    private volatile int y;
    private volatile int width;
    private volatile int height;
    private boolean displayRequested;
    private long hiddenSince;

    BrowserPresentation(AppPreferences preferences) {
        this(preferences, SLEEP_DELAY);
    }

    BrowserPresentation(AppPreferences preferences, Duration sleepDelay) {
        this.preferences = preferences;
        this.sleepDelay = sleepDelay;
    }

    void initialize(long parentHandle, int x, int y, int width, int height) {
        this.parentHandle = parentHandle;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    void attach(boolean hideBeforeReady) {
        if (nativeHandle == 0) {
            return;
        }

        if (hibernated) {
            NativeWindowUtils.setVisible(nativeHandle, false);
            NativeWindowUtils.unparent(nativeHandle);
        } else if (parentHandle != 0) {
            NativeWindowUtils.setParent(nativeHandle, parentHandle);

            if (hideBeforeReady) {
                NativeWindowUtils.setVisible(nativeHandle, false);
            }

            NativeWindowUtils.setBounds(nativeHandle, x, y, width, height);
        }
    }

    void updateBounds(int x, int y, int width, int height, boolean ready) {
        if (width <= 0 || height <= 0) {
            return;
        }

        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;

        if (ready && nativeHandle != 0 && !hibernated) {
            reattach();
        }
    }

    void reattach() {
        if (parentHandle != 0 && !NativeWindowUtils.isChildOf(nativeHandle, parentHandle)) {
            NativeWindowUtils.setParent(nativeHandle, parentHandle);
        }
        // SetWindowPos accepts physical pixels; webview_set_size applies DPI scaling again.

        NativeWindowUtils.setBounds(nativeHandle, x, y, width, height);
    }

    /** Whether the page is meant to be on screen now. */
    boolean isDisplayed() {
        synchronized (lock) {
            return displayRequested && !hibernated;
        }
    }

    void hibernate() {
        synchronized (lock) {
            generation++;
            hibernated = true;
            displayRequested = false;
            hiddenSince = System.nanoTime();
        }

        if (SystemUtils.isWindows() && nativeHandle != 0) {
            NativeWindowUtils.setVisible(nativeHandle, false);
            // Detach before JavaFX destroys its HWND while retaining the live page and viewport.
            NativeWindowUtils.unparent(nativeHandle);
        }
    }

    /** Whether the hidden page should give memory back now. */
    boolean wantsLowMemory() {
        synchronized (lock) {
            return lowMemoryDue();
        }
    }

    /** Whether the page should report itself visible to the site. */
    boolean isAwake() {
        synchronized (lock) {
            return awake();
        }
    }

    /** Called under the lock. A hidden page stays awake for a while; see {@link #SLEEP_DELAY}. */
    private boolean awake() {
        if (hibernated) {
            return awakeInBackground && !hiddenLongEnough();
        }

        return displayRequested;
    }

    /**
     * Called under the lock. Low memory makes the page redraw when Spark opens again, so a page
     * hidden only for a moment keeps its memory, even when it sleeps at once.
     */
    private boolean lowMemoryDue() {
        return hibernated && hiddenLongEnough() && preferences.isBackgroundMemoryReductionEnabled();
    }

    /** Called under the lock. */
    private boolean hiddenLongEnough() {
        return System.nanoTime() - hiddenSince >= sleepDelay.toNanos();
    }

    void wakeup(long parentHandle, boolean readyToShow) {
        synchronized (lock) {
            generation++;

            if (parentHandle != 0) {
                this.parentHandle = parentHandle;
            }

            hibernated = false;
            displayRequested = readyToShow;
        }
    }

    void requestVisible(boolean visible) {
        synchronized (lock) {
            generation++;
            displayRequested = visible;
        }

        if (!visible && nativeHandle != 0) {
            NativeWindowUtils.setVisible(nativeHandle, false);
        }
    }

    void apply(Webview browser, BooleanSupplier disposed) {
        long requestedGeneration;
        boolean show;
        boolean awake;
        boolean lowMemory;
        synchronized (lock) {
            requestedGeneration = generation;
            show = displayRequested && !hibernated;
            awake = awake();
            lowMemory = lowMemoryDue();
        }
        browser.windows().setPresentation(awake, lowMemory);
        synchronized (lock) {
            if (requestedGeneration == generation && !disposed.getAsBoolean() && nativeHandle != 0) {
                NativeWindowUtils.setVisible(nativeHandle, show);
            }
        }
    }
}
